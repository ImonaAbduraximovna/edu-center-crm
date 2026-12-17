package uz.imona.educenter.group;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * When a group meets each week, e.g. Mon/Wed/Fri 14:00-15:30.
 * Plain Java: used for clash detection, attendance checks and fee proration.
 */
public record WeeklySlot(Set<DayOfWeek> days, LocalTime start, LocalTime end) {

    public WeeklySlot {
        if (days == null || days.isEmpty()) {
            throw new IllegalArgumentException("A group needs at least one lesson day");
        }
        if (!start.isBefore(end)) {
            throw new IllegalArgumentException("Lessons must start before they end");
        }
        days = Collections.unmodifiableSet(EnumSet.copyOf(days));
    }

    /** True when the two slots share a weekday and their hours overlap. */
    public boolean clashesWith(WeeklySlot other) {
        boolean sharedDay = days.stream().anyMatch(other.days::contains);
        return sharedDay && start.isBefore(other.end) && other.start.isBefore(end);
    }

    public boolean isLessonDay(LocalDate date) {
        return days.contains(date.getDayOfWeek());
    }

    /** Lesson dates within [from, to], both inclusive. */
    public List<LocalDate> lessonsBetween(LocalDate from, LocalDate to) {
        List<LocalDate> dates = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            if (isLessonDay(d)) {
                dates.add(d);
            }
        }
        return dates;
    }

    public List<LocalDate> lessonsIn(YearMonth month) {
        return lessonsBetween(month.atDay(1), month.atEndOfMonth());
    }

    /** Storage form: "MONDAY,WEDNESDAY,FRIDAY". */
    public String daysAsText() {
        return days.stream().sorted().map(DayOfWeek::name).collect(Collectors.joining(","));
    }

    public static Set<DayOfWeek> parseDays(String text) {
        Set<DayOfWeek> parsed = EnumSet.noneOf(DayOfWeek.class);
        Arrays.stream(text.split(",")).map(String::trim).filter(s -> !s.isEmpty())
                .map(DayOfWeek::valueOf).forEach(parsed::add);
        return parsed;
    }
}
