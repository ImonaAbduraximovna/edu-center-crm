package uz.imona.educenter.attendance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import uz.imona.educenter.group.StudyGroup;
import uz.imona.educenter.student.Student;

@Entity
@Table(name = "attendance")
public class Attendance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "group_id")
    private StudyGroup group;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id")
    private Student student;

    @Column(name = "lesson_date", nullable = false)
    private LocalDate lessonDate;

    @Column(nullable = false)
    private boolean present;

    protected Attendance() {
    }

    public Attendance(StudyGroup group, Student student, LocalDate lessonDate, boolean present) {
        this.group = group;
        this.student = student;
        this.lessonDate = lessonDate;
        this.present = present;
    }

    public void mark(boolean present) {
        this.present = present;
    }

    public Student getStudent() {
        return student;
    }

    public LocalDate getLessonDate() {
        return lessonDate;
    }

    public boolean isPresent() {
        return present;
    }
}
