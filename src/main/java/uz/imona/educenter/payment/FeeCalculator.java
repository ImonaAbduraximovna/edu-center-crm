package uz.imona.educenter.payment;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import uz.imona.educenter.group.WeeklySlot;

/**
 * Monthly tuition for one enrollment.
 *
 * <p>A student pays for the lessons they could attend: joining on the 15th of a month
 * with 12 lessons, 6 of them still ahead, costs half the monthly fee. The discount is
 * applied first, then the proration, and the result is rounded to whole som.
 */
public final class FeeCalculator {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private FeeCalculator() {
    }

    /**
     * @param firstDay first day the student is billed for (later of joining and group start)
     * @param lastDay  last day the student is billed for, or {@code null} while still enrolled
     */
    public static BigDecimal due(BigDecimal monthlyFee, int discountPercent, WeeklySlot slot, YearMonth month,
                                 LocalDate firstDay, LocalDate lastDay) {
        if (discountPercent < 0 || discountPercent > 100) {
            throw new IllegalArgumentException("discount must be 0..100");
        }
        int lessonsInMonth = slot.lessonsIn(month).size();
        LocalDate from = later(month.atDay(1), firstDay);
        LocalDate to = lastDay == null ? month.atEndOfMonth() : earlier(month.atEndOfMonth(), lastDay);
        if (lessonsInMonth == 0 || from.isAfter(to)) {
            return money(BigDecimal.ZERO);
        }
        int billable = slot.lessonsBetween(from, to).size();
        BigDecimal discounted = monthlyFee.multiply(HUNDRED.subtract(BigDecimal.valueOf(discountPercent)))
                .divide(HUNDRED, 10, RoundingMode.HALF_UP);
        BigDecimal prorated = discounted.multiply(BigDecimal.valueOf(billable))
                .divide(BigDecimal.valueOf(lessonsInMonth), 10, RoundingMode.HALF_UP);
        return money(prorated.setScale(0, RoundingMode.HALF_UP));
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private static LocalDate later(LocalDate a, LocalDate b) {
        return a.isAfter(b) ? a : b;
    }

    private static LocalDate earlier(LocalDate a, LocalDate b) {
        return a.isBefore(b) ? a : b;
    }
}
