package uz.imona.educenter.group;

import java.time.LocalDate;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.imona.educenter.auth.CurrentUser;
import uz.imona.educenter.catalog.Course;
import uz.imona.educenter.catalog.CourseRepository;
import uz.imona.educenter.catalog.Room;
import uz.imona.educenter.catalog.RoomRepository;
import uz.imona.educenter.catalog.Teacher;
import uz.imona.educenter.catalog.TeacherRepository;
import uz.imona.educenter.common.BusinessRuleException;
import uz.imona.educenter.common.ConflictException;
import uz.imona.educenter.common.NotFoundException;
import uz.imona.educenter.student.Student;
import uz.imona.educenter.student.StudentRepository;

@Service
public class GroupService {

    private final StudyGroupRepository groups;
    private final EnrollmentRepository enrollments;
    private final CourseRepository courses;
    private final TeacherRepository teachers;
    private final RoomRepository rooms;
    private final StudentRepository students;

    public GroupService(StudyGroupRepository groups, EnrollmentRepository enrollments, CourseRepository courses,
                        TeacherRepository teachers, RoomRepository rooms, StudentRepository students) {
        this.groups = groups;
        this.enrollments = enrollments;
        this.courses = courses;
        this.teachers = teachers;
        this.rooms = rooms;
        this.students = students;
    }

    /**
     * Opens a group. The room and teacher rows are locked first, so two managers
     * scheduling into the same room at the same moment are handled one after the other.
     */
    @Transactional
    public GroupView create(String name, Long courseId, Long teacherId, Long roomId,
                            Set<DayOfWeek> days, LocalTime start, LocalTime end, LocalDate startDate) {
        WeeklySlot slot;
        try {
            slot = new WeeklySlot(days, start, end);
        } catch (IllegalArgumentException e) {
            throw new BusinessRuleException(e.getMessage());
        }
        Course course = courses.findById(courseId).orElseThrow(() -> new NotFoundException("Course", courseId));
        Room room = rooms.lockById(roomId).orElseThrow(() -> new NotFoundException("Room", roomId));
        Teacher teacher = teachers.lockById(teacherId).orElseThrow(() -> new NotFoundException("Teacher", teacherId));
        if (!teacher.isActive()) {
            throw new BusinessRuleException(teacher.getFullName() + " is not teaching at the moment");
        }
        for (StudyGroup other : groups.findActiveSharingRoomOrTeacher(roomId, teacherId)) {
            if (other.slot().clashesWith(slot)) {
                String shared = other.getRoom().getId().equals(roomId) ? "room " + room.getName()
                        : "teacher " + teacher.getFullName();
                throw new ConflictException("Clashes with group " + other.getName() + " (same " + shared + ")");
            }
        }
        StudyGroup group = groups.save(new StudyGroup(name, course, teacher, room, slot, startDate));
        return GroupView.of(group, 0);
    }

    @Transactional(readOnly = true)
    public List<GroupView> list(CurrentUser user) {
        List<StudyGroup> found = user.isTeacher()
                ? groups.findAllForTeacher(user.teacherId())
                : groups.findAllWithDetails();
        return found.stream().map(g -> GroupView.of(g, enrollments.countActiveInGroup(g.getId()))).toList();
    }

    @Transactional(readOnly = true)
    public GroupDetails details(Long groupId, CurrentUser user) {
        StudyGroup group = find(groupId);
        GroupAccess.checkTeacher(group, user);
        List<GroupDetails.Member> members = enrollments.findByGroupWithStudents(groupId).stream()
                .map(e -> new GroupDetails.Member(e.getId(), e.getStudent().getId(), e.getStudent().getFullName(),
                        e.getStudent().getPhone(), e.getJoinedOn(), e.getLeftOn(), e.getDiscountPercent(),
                        e.getStatus()))
                .toList();
        long active = members.stream().filter(m -> m.status() == Enrollment.Status.ACTIVE).count();
        return new GroupDetails(GroupView.of(group, active), members);
    }

    /** Adds a student; the group row is locked so the last free seat cannot be sold twice. */
    @Transactional
    public GroupDetails.Member enroll(Long groupId, Long studentId, LocalDate joinedOn, int discountPercent) {
        StudyGroup group = groups.lockById(groupId).orElseThrow(() -> new NotFoundException("Group", groupId));
        Student student = students.findById(studentId).orElseThrow(() -> new NotFoundException("Student", studentId));
        if (group.getStatus() != StudyGroup.Status.ACTIVE) {
            throw new BusinessRuleException("Group " + group.getName() + " has finished");
        }
        if (enrollments.countActive(groupId, studentId) > 0) {
            throw new ConflictException(student.getFullName() + " is already in " + group.getName());
        }
        int capacity = group.getRoom().getCapacity();
        if (enrollments.countActiveInGroup(groupId) >= capacity) {
            throw new BusinessRuleException("Group " + group.getName() + " is full (" + capacity + " seats)");
        }
        Enrollment saved = enrollments.save(new Enrollment(student, group, joinedOn, discountPercent));
        return new GroupDetails.Member(saved.getId(), student.getId(), student.getFullName(), student.getPhone(),
                saved.getJoinedOn(), null, saved.getDiscountPercent(), saved.getStatus());
    }

    @Transactional
    public void leave(Long enrollmentId, LocalDate leftOn) {
        Enrollment enrollment = enrollments.lockById(enrollmentId)
                .orElseThrow(() -> new NotFoundException("Enrollment", enrollmentId));
        enrollment.leave(leftOn);
    }

    @Transactional
    public GroupView finish(Long groupId) {
        StudyGroup group = find(groupId);
        group.finish();
        return GroupView.of(group, enrollments.countActiveInGroup(groupId));
    }

    StudyGroup find(Long groupId) {
        return groups.findById(groupId).orElseThrow(() -> new NotFoundException("Group", groupId));
    }

    public record GroupView(Long id, String name, String course, String teacher, String room, int capacity,
                            long students, Set<DayOfWeek> days, LocalTime start, LocalTime end,
                            LocalDate startDate, StudyGroup.Status status) {

        static GroupView of(StudyGroup g, long students) {
            WeeklySlot slot = g.slot();
            return new GroupView(g.getId(), g.getName(), g.getCourse().getName(), g.getTeacher().getFullName(),
                    g.getRoom().getName(), g.getRoom().getCapacity(), students, slot.days(), slot.start(),
                    slot.end(), g.getStartDate(), g.getStatus());
        }
    }

    public record GroupDetails(GroupView group, List<Member> members) {

        public record Member(Long enrollmentId, Long studentId, String fullName, String phone, LocalDate joinedOn,
                             LocalDate leftOn, int discountPercent, Enrollment.Status status) {
        }
    }
}
