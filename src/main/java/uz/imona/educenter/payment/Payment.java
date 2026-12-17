package uz.imona.educenter.payment;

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
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import uz.imona.educenter.group.Enrollment;

/** One tuition payment for one month of one enrollment. Payments are never edited, only added. */
@Entity
@Table(name = "payment")
public class Payment {

    public enum Method { CASH, CARD, TRANSFER }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "enrollment_id")
    private Enrollment enrollment;

    /** First day of the month this payment covers. */
    @Column(name = "billing_month", nullable = false)
    private LocalDate billingMonth;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Method method;

    @Column(name = "paid_at", nullable = false)
    private LocalDateTime paidAt;

    @Column(name = "received_by", nullable = false)
    private String receivedBy;

    protected Payment() {
    }

    public Payment(Enrollment enrollment, YearMonth month, BigDecimal amount, Method method,
                   LocalDateTime paidAt, String receivedBy) {
        this.enrollment = enrollment;
        this.billingMonth = month.atDay(1);
        this.amount = amount;
        this.method = method;
        this.paidAt = paidAt;
        this.receivedBy = receivedBy;
    }

    public Long getId() {
        return id;
    }

    public Enrollment getEnrollment() {
        return enrollment;
    }

    public YearMonth getMonth() {
        return YearMonth.from(billingMonth);
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public Method getMethod() {
        return method;
    }

    public LocalDateTime getPaidAt() {
        return paidAt;
    }

    public String getReceivedBy() {
        return receivedBy;
    }
}
