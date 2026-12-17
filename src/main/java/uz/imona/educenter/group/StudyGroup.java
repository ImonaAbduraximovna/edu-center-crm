package uz.imona.educenter.group;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalTime;
import uz.imona.educenter.catalog.Course;
import uz.imona.educenter.catalog.Room;
import uz.imona.educenter.catalog.Teacher;

@Entity
@Table(name = "study_group")
public class StudyGroup {

    public enum Status { ACTIVE, FINISHED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id")
    private Course course;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "teacher_id")
    private Teacher teacher;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id")
    private Room room;

    /** Stored as "MONDAY,WEDNESDAY,FRIDAY"; use {@link #slot()} to work with it. */
    @Column(name = "lesson_days", nullable = false)
    private String lessonDays;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.ACTIVE;

    protected StudyGroup() {
    }

    public StudyGroup(String name, Course course, Teacher teacher, Room room, WeeklySlot slot, LocalDate startDate) {
        this.name = name;
        this.course = course;
        this.teacher = teacher;
        this.room = room;
        this.lessonDays = slot.daysAsText();
        this.startTime = slot.start();
        this.endTime = slot.end();
        this.startDate = startDate;
    }

    public WeeklySlot slot() {
        return new WeeklySlot(WeeklySlot.parseDays(lessonDays), startTime, endTime);
    }

    public void finish() {
        status = Status.FINISHED;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public Course getCourse() {
        return course;
    }

    public Teacher getTeacher() {
        return teacher;
    }

    public Room getRoom() {
        return room;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public Status getStatus() {
        return status;
    }
}
