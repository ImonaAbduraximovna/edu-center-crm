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
import jakarta.persistence.Version;
import java.time.LocalDate;
import java.time.YearMonth;
import uz.imona.educenter.common.BusinessRuleException;
import uz.imona.educenter.student.Student;

/** A student's place in a group, from the day they join until the day they leave. */
@Entity
@Table(name = "enrollment")
public class Enrollment {

    public enum Status { ACTIVE, LEFT }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id")
    private Student student;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "group_id")
    private StudyGroup group;

    @Column(name = "joined_on", nullable = false)
    private LocalDate joinedOn;

    @Column(name = "left_on")
    private LocalDate leftOn;

    @Column(name = "discount_percent", nullable = false)
    private int discountPercent;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.ACTIVE;

    @Version
    private Long version;

    protected Enrollment() {
    }

    public Enrollment(Student student, StudyGroup group, LocalDate joinedOn, int discountPercent) {
        this.student = student;
        this.group = group;
        this.joinedOn = joinedOn;
        this.discountPercent = discountPercent;
    }

    public void leave(LocalDate date) {
        if (status == Status.LEFT) {
            throw new BusinessRuleException("The student has already left this group");
        }
        if (date.isBefore(joinedOn)) {
            throw new BusinessRuleException("Leaving date cannot be before the joining date " + joinedOn);
        }
        leftOn = date;
        status = Status.LEFT;
    }

    /** First day tuition is charged: lessons before the group starts are free. */
    public LocalDate firstBillableDay() {
        return joinedOn.isAfter(group.getStartDate()) ? joinedOn : group.getStartDate();
    }

    public boolean coversDate(LocalDate date) {
        return !date.isBefore(joinedOn) && (leftOn == null || !date.isAfter(leftOn));
    }

    /** Months the student can be charged for, up to {@code until}. */
    public YearMonth lastBillableMonth(YearMonth until) {
        if (leftOn == null) {
            return until;
        }
        YearMonth leftMonth = YearMonth.from(leftOn);
        return leftMonth.isBefore(until) ? leftMonth : until;
    }

    public Long getId() {
        return id;
    }

    public Student getStudent() {
        return student;
    }

    public StudyGroup getGroup() {
        return group;
    }

    public LocalDate getJoinedOn() {
        return joinedOn;
    }

    public LocalDate getLeftOn() {
        return leftOn;
    }

    public int getDiscountPercent() {
        return discountPercent;
    }

    public Status getStatus() {
        return status;
    }
}
