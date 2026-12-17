package uz.imona.educenter.attendance;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.imona.educenter.auth.CurrentUser;
import uz.imona.educenter.common.BusinessRuleException;
import uz.imona.educenter.common.NotFoundException;
import uz.imona.educenter.group.Enrollment;
import uz.imona.educenter.group.EnrollmentRepository;
import uz.imona.educenter.group.GroupAccess;
import uz.imona.educenter.group.StudyGroup;
import uz.imona.educenter.group.StudyGroupRepository;
import uz.imona.educenter.group.WeeklySlot;

@Service
public class AttendanceService {

    private final StudyGroupRepository groups;
    private final EnrollmentRepository enrollments;
    private final AttendanceRepository attendance;
    private final Clock clock;

    public AttendanceService(StudyGroupRepository groups, EnrollmentRepository enrollments,
                             AttendanceRepository attendance, Clock clock) {
        this.groups = groups;
        this.enrollments = enrollments;
        this.attendance = attendance;
        this.clock = clock;
    }

    /**
     * Saves the register for one lesson. Marking the same lesson again updates it,
     * so a teacher can correct a mistake.
     */
    @Transactional
    public LessonSheet mark(Long groupId, LocalDate date, Map<Long, Boolean> presence, CurrentUser user) {
        StudyGroup group = groups.findById(groupId).orElseThrow(() -> new NotFoundException("Group", groupId));
        GroupAccess.checkTeacher(group, user);
        WeeklySlot slot = group.slot();
        if (!slot.isLessonDay(date)) {
            throw new BusinessRuleException(group.getName() + " has no lesson on " + date.getDayOfWeek());
        }
        if (date.isBefore(group.getStartDate()) || date.isAfter(LocalDate.now(clock))) {
            throw new BusinessRuleException("Attendance can be marked only for lessons that have taken place");
        }
        Map<Long, Enrollment> onRoll = enrollments.findByGroupWithStudents(groupId).stream()
                .filter(e -> e.coversDate(date))
                .collect(Collectors.toMap(e -> e.getStudent().getId(), Function.identity(), (a, b) -> a));
        for (Long studentId : presence.keySet()) {
            if (!onRoll.containsKey(studentId)) {
                throw new BusinessRuleException("Student " + studentId + " was not in the group on " + date);
            }
        }
        Map<Long, Attendance> existing = new HashMap<>();
        for (Attendance a : attendance.findForGroup(groupId, date, date)) {
            existing.put(a.getStudent().getId(), a);
        }
        presence.forEach((studentId, present) -> {
            Attendance record = existing.get(studentId);
            if (record == null) {
                attendance.save(new Attendance(group, onRoll.get(studentId).getStudent(), date, present));
            } else {
                record.mark(present);
            }
        });
        long presentCount = presence.values().stream().filter(Boolean::booleanValue).count();
        return new LessonSheet(groupId, date, presence.size(), presentCount);
    }

    /** One month of attendance per student, counting only lessons already held. */
    @Transactional(readOnly = true)
    public MonthSheet month(Long groupId, YearMonth month, CurrentUser user) {
        StudyGroup group = groups.findById(groupId).orElseThrow(() -> new NotFoundException("Group", groupId));
        GroupAccess.checkTeacher(group, user);
        LocalDate today = LocalDate.now(clock);
        LocalDate from = month.atDay(1).isBefore(group.getStartDate()) ? group.getStartDate() : month.atDay(1);
        LocalDate to = month.atEndOfMonth().isAfter(today) ? today : month.atEndOfMonth();
        List<LocalDate> lessons = from.isAfter(to) ? List.of() : group.slot().lessonsBetween(from, to);
        Map<Long, Long> presentByStudent = from.isAfter(to) ? Map.of() : attendance.findForGroup(groupId, from, to)
                .stream().filter(Attendance::isPresent)
                .collect(Collectors.groupingBy(a -> a.getStudent().getId(), Collectors.counting()));
        List<MonthSheet.Line> lines = enrollments.findByGroupWithStudents(groupId).stream()
                .map(e -> {
                    long held = lessons.stream().filter(e::coversDate).count();
                    long attended = presentByStudent.getOrDefault(e.getStudent().getId(), 0L);
                    int rate = held == 0 ? 0 : (int) Math.round(attended * 100.0 / held);
                    return new MonthSheet.Line(e.getStudent().getId(), e.getStudent().getFullName(), held, attended, rate);
                })
                .toList();
        return new MonthSheet(groupId, month.toString(), lessons.size(), lines);
    }

    public record LessonSheet(Long groupId, LocalDate date, int marked, long present) {
    }

    public record MonthSheet(Long groupId, String month, int lessonsHeld, List<Line> students) {

        public record Line(Long studentId, String fullName, long lessons, long attended, int ratePercent) {
        }
    }
}
