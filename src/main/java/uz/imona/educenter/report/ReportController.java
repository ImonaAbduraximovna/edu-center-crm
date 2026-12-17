package uz.imona.educenter.report;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import uz.imona.educenter.catalog.Teacher;
import uz.imona.educenter.payment.Payment;
import uz.imona.educenter.payment.PaymentRepository;
import uz.imona.educenter.payment.PaymentService;
import uz.imona.educenter.payment.PaymentService.Debtor;

@RestController
@RequestMapping("/api/reports")
@PreAuthorize("hasRole('ADMIN')")
public class ReportController {

    private final PaymentService paymentService;
    private final PaymentRepository payments;

    public ReportController(PaymentService paymentService, PaymentRepository payments) {
        this.paymentService = paymentService;
        this.payments = payments;
    }

    /** Who owes what, so the front desk knows whom to call. */
    @GetMapping("/debtors")
    public List<Debtor> debtors() {
        return paymentService.debtors();
    }

    /** Tuition collected for a month and each teacher's share of it. */
    @GetMapping("/monthly")
    @Transactional(readOnly = true)
    public MonthlyReport monthly(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        List<Payment> list = payments.findForMonth(month.atDay(1));
        Map<Long, TeacherLine> byTeacher = new TreeMap<>();
        for (Payment p : list) {
            Teacher t = p.getEnrollment().getGroup().getTeacher();
            BigDecimal share = p.getAmount().multiply(t.getSharePercent())
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
            byTeacher.merge(t.getId(), new TeacherLine(t.getId(), t.getFullName(), t.getSharePercent(),
                    p.getAmount(), share), TeacherLine::plus);
        }
        BigDecimal collected = list.stream().map(Payment::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal teacherPay = byTeacher.values().stream().map(TeacherLine::payout)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new MonthlyReport(month.toString(), list.size(), collected, teacherPay,
                collected.subtract(teacherPay),
                byTeacher.values().stream().sorted(Comparator.comparing(TeacherLine::collected).reversed()).toList());
    }

    public record MonthlyReport(String month, int payments, BigDecimal collected, BigDecimal teacherPayouts,
                                BigDecimal centerIncome, List<TeacherLine> teachers) {
    }

    public record TeacherLine(Long teacherId, String teacher, BigDecimal sharePercent, BigDecimal collected,
                              BigDecimal payout) {

        TeacherLine plus(TeacherLine other) {
            return new TeacherLine(teacherId, teacher, sharePercent, collected.add(other.collected),
                    payout.add(other.payout));
        }
    }
}
