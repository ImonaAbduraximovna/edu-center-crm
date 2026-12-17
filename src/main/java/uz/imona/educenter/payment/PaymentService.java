package uz.imona.educenter.payment;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.imona.educenter.common.BusinessRuleException;
import uz.imona.educenter.common.NotFoundException;
import uz.imona.educenter.group.Enrollment;
import uz.imona.educenter.group.EnrollmentRepository;
import uz.imona.educenter.group.StudyGroup;
import uz.imona.educenter.student.StudentRepository;

@Service
public class PaymentService {

    private final PaymentRepository payments;
    private final EnrollmentRepository enrollments;
    private final StudentRepository students;
    private final Clock clock;

    public PaymentService(PaymentRepository payments, EnrollmentRepository enrollments,
                          StudentRepository students, Clock clock) {
        this.payments = payments;
        this.enrollments = enrollments;
        this.students = students;
        this.clock = clock;
    }

    /**
     * Takes tuition for one month. The enrollment row is locked so two cashiers
     * cannot both accept the last payment for the same month.
     */
    @Transactional
    public PaymentView pay(Long enrollmentId, YearMonth month, BigDecimal amount, Payment.Method method,
                           String receivedBy) {
        Enrollment enrollment = enrollments.lockById(enrollmentId)
                .orElseThrow(() -> new NotFoundException("Enrollment", enrollmentId));
        YearMonth current = YearMonth.now(clock);
        YearMonth first = YearMonth.from(enrollment.firstBillableDay());
        YearMonth last = enrollment.lastBillableMonth(current.plusMonths(1));
        if (month.isBefore(first) || month.isAfter(last)) {
            throw new BusinessRuleException("Payments for this enrollment are accepted for " + first + " to " + last);
        }
        BigDecimal due = dueFor(enrollment, month);
        BigDecimal paid = payments.paidFor(enrollmentId, month.atDay(1));
        BigDecimal left = due.subtract(paid);
        if (amount.compareTo(left) > 0) {
            throw new BusinessRuleException("Only " + left.toPlainString() + " is left to pay for " + month);
        }
        Payment saved = payments.save(new Payment(enrollment, month, amount, method,
                LocalDateTime.now(clock), receivedBy));
        return new PaymentView(saved.getId(), enrollmentId, month.toString(), amount, method,
                due, paid.add(amount), left.subtract(amount), saved.getPaidAt(), receivedBy);
    }

    @Transactional(readOnly = true)
    public StudentBalance balance(Long studentId) {
        var student = students.findById(studentId).orElseThrow(() -> new NotFoundException("Student", studentId));
        List<Enrollment> list = enrollments.findByStudentWithGroups(studentId);
        List<MonthLine> lines = monthLines(list, YearMonth.now(clock));
        BigDecimal debt = lines.stream().map(MonthLine::left).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new StudentBalance(studentId, student.getFullName(), debt, lines);
    }

    /** Every student who owes money for months up to and including this one, biggest debt first. */
    @Transactional(readOnly = true)
    public List<Debtor> debtors() {
        YearMonth current = YearMonth.now(clock);
        Map<Long, List<Enrollment>> byStudent = enrollments.findAllWithDetails().stream()
                .collect(Collectors.groupingBy(e -> e.getStudent().getId()));
        List<Debtor> result = new ArrayList<>();
        byStudent.forEach((studentId, list) -> {
            List<MonthLine> owed = monthLines(list, current).stream()
                    .filter(line -> line.left().signum() > 0).toList();
            if (!owed.isEmpty()) {
                BigDecimal total = owed.stream().map(MonthLine::left).reduce(BigDecimal.ZERO, BigDecimal::add);
                var student = list.get(0).getStudent();
                result.add(new Debtor(studentId, student.getFullName(), student.getPhone(),
                        student.getParentPhone(), total, owed));
            }
        });
        result.sort(Comparator.comparing(Debtor::debt).reversed());
        return result;
    }

    BigDecimal dueFor(Enrollment enrollment, YearMonth month) {
        StudyGroup group = enrollment.getGroup();
        return FeeCalculator.due(group.getCourse().getMonthlyFee(), enrollment.getDiscountPercent(), group.slot(),
                month, enrollment.firstBillableDay(), enrollment.getLeftOn());
    }

    private List<MonthLine> monthLines(List<Enrollment> list, YearMonth until) {
        if (list.isEmpty()) {
            return List.of();
        }
        Map<Long, Map<YearMonth, BigDecimal>> paid = payments
                .findByEnrollments(list.stream().map(Enrollment::getId).toList()).stream()
                .collect(Collectors.groupingBy(p -> p.getEnrollment().getId(),
                        Collectors.groupingBy(Payment::getMonth,
                                Collectors.reducing(BigDecimal.ZERO, Payment::getAmount, BigDecimal::add))));
        List<MonthLine> lines = new ArrayList<>();
        for (Enrollment e : list) {
            YearMonth last = e.lastBillableMonth(until);
            for (YearMonth m = YearMonth.from(e.firstBillableDay()); !m.isAfter(last); m = m.plusMonths(1)) {
                BigDecimal due = dueFor(e, m);
                BigDecimal got = paid.getOrDefault(e.getId(), Map.of()).getOrDefault(m, BigDecimal.ZERO);
                if (due.signum() > 0 || got.signum() > 0) {
                    lines.add(new MonthLine(e.getId(), e.getGroup().getName(), m.toString(), due, got,
                            due.subtract(got)));
                }
            }
        }
        return lines;
    }

    public record PaymentView(Long id, Long enrollmentId, String month, BigDecimal amount, Payment.Method method,
                              BigDecimal due, BigDecimal paidTotal, BigDecimal left, LocalDateTime paidAt,
                              String receivedBy) {
    }

    public record MonthLine(Long enrollmentId, String group, String month, BigDecimal due, BigDecimal paid,
                            BigDecimal left) {
    }

    public record StudentBalance(Long studentId, String fullName, BigDecimal debt, List<MonthLine> months) {
    }

    public record Debtor(Long studentId, String fullName, String phone, String parentPhone, BigDecimal debt,
                         List<MonthLine> months) {
    }
}
