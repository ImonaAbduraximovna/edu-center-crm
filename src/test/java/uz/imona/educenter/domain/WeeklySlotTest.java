package uz.imona.educenter.domain;

import static java.time.DayOfWeek.FRIDAY;
import static java.time.DayOfWeek.MONDAY;
import static java.time.DayOfWeek.SATURDAY;
import static java.time.DayOfWeek.THURSDAY;
import static java.time.DayOfWeek.TUESDAY;
import static java.time.DayOfWeek.WEDNESDAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.Set;
import org.junit.jupiter.api.Test;
import uz.imona.educenter.group.WeeklySlot;

class WeeklySlotTest {

    private static final WeeklySlot MWF_14 = new WeeklySlot(Set.of(MONDAY, WEDNESDAY, FRIDAY),
            LocalTime.of(14, 0), LocalTime.of(15, 30));

    @Test
    void overlappingHoursOnASharedDayClash() {
        WeeklySlot monThu = new WeeklySlot(Set.of(MONDAY, THURSDAY), LocalTime.of(15, 0), LocalTime.of(16, 30));
        assertThat(MWF_14.clashesWith(monThu)).isTrue();
        assertThat(monThu.clashesWith(MWF_14)).isTrue();
    }

    @Test
    void differentDaysDoNotClash() {
        WeeklySlot tts = new WeeklySlot(Set.of(TUESDAY, THURSDAY, SATURDAY), LocalTime.of(14, 0), LocalTime.of(15, 30));
        assertThat(MWF_14.clashesWith(tts)).isFalse();
    }

    @Test
    void backToBackLessonsDoNotClash() {
        WeeklySlot after = new WeeklySlot(Set.of(MONDAY), LocalTime.of(15, 30), LocalTime.of(17, 0));
        assertThat(MWF_14.clashesWith(after)).isFalse();
    }

    @Test
    void countsLessonsInAMonth() {
        // March 2027 starts on a Monday: 5 Mondays, 5 Wednesdays, 4 Fridays.
        assertThat(MWF_14.lessonsIn(YearMonth.of(2027, 3))).hasSize(14);
        assertThat(MWF_14.isLessonDay(LocalDate.of(2027, 3, 1))).isTrue();
        assertThat(MWF_14.isLessonDay(LocalDate.of(2027, 3, 2))).isFalse();
    }

    @Test
    void storesDaysInWeekOrder() {
        WeeklySlot slot = new WeeklySlot(Set.of(FRIDAY, MONDAY), LocalTime.of(9, 0), LocalTime.of(10, 0));
        assertThat(slot.daysAsText()).isEqualTo("MONDAY,FRIDAY");
        assertThat(WeeklySlot.parseDays("MONDAY,FRIDAY")).containsExactlyInAnyOrder(MONDAY, FRIDAY);
    }

    @Test
    void rejectsEmptyDaysAndInvertedHours() {
        assertThatThrownBy(() -> new WeeklySlot(Set.of(), LocalTime.of(9, 0), LocalTime.of(10, 0)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new WeeklySlot(Set.of(MONDAY), LocalTime.of(10, 0), LocalTime.of(9, 0)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
