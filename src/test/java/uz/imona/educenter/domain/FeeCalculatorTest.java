package uz.imona.educenter.domain;

import static java.time.DayOfWeek.FRIDAY;
import static java.time.DayOfWeek.MONDAY;
import static java.time.DayOfWeek.WEDNESDAY;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.Set;
import org.junit.jupiter.api.Test;
import uz.imona.educenter.group.WeeklySlot;
import uz.imona.educenter.payment.FeeCalculator;

class FeeCalculatorTest {

    private static final BigDecimal FEE = new BigDecimal("700000.00");
    private static final WeeklySlot MWF = new WeeklySlot(Set.of(MONDAY, WEDNESDAY, FRIDAY),
            LocalTime.of(14, 0), LocalTime.of(15, 30));
    /** March 2027: 14 lessons on Mon/Wed/Fri. */
    private static final YearMonth MARCH = YearMonth.of(2027, 3);

    @Test
    void fullMonthCostsTheFullFee() {
        assertThat(due(0, LocalDate.of(2027, 1, 10), null)).isEqualByComparingTo("700000");
    }

    @Test
    void discountIsApplied() {
        assertThat(due(20, LocalDate.of(2027, 1, 10), null)).isEqualByComparingTo("560000");
    }

    @Test
    void joiningMidMonthPaysOnlyForRemainingLessons() {
        // From Wed 17 March: 17,19,22,24,26,29,31 = 7 of 14 lessons.
        assertThat(due(0, LocalDate.of(2027, 3, 17), null)).isEqualByComparingTo("350000");
    }

    @Test
    void leavingMidMonthPaysOnlyForLessonsBeforeLeaving() {
        // Up to and including Fri 5 March: 1,3,5 = 3 of 14 lessons -> 150000.
        assertThat(due(0, LocalDate.of(2027, 1, 10), LocalDate.of(2027, 3, 5))).isEqualByComparingTo("150000");
    }

    @Test
    void discountAndProrationCombineAndRoundToWholeSom() {
        // 10% off 700000 = 630000; 7 of 14 lessons = 315000.
        assertThat(due(10, LocalDate.of(2027, 3, 17), null)).isEqualByComparingTo("315000");
        // 3 of 14 lessons of 630000 = 135000.
        assertThat(due(10, LocalDate.of(2027, 1, 1), LocalDate.of(2027, 3, 5))).isEqualByComparingTo("135000");
        // 1 of 14 lessons of 700000 = 50000.
        assertThat(due(0, LocalDate.of(2027, 3, 31), null)).isEqualByComparingTo("50000");
    }

    @Test
    void monthsOutsideTheEnrollmentCostNothing() {
        assertThat(due(0, LocalDate.of(2027, 4, 1), null)).isEqualByComparingTo("0");
        assertThat(due(0, LocalDate.of(2027, 1, 1), LocalDate.of(2027, 2, 26))).isEqualByComparingTo("0");
    }

    private static BigDecimal due(int discount, LocalDate firstDay, LocalDate lastDay) {
        return FeeCalculator.due(FEE, discount, MWF, MARCH, firstDay, lastDay);
    }
}
