package dev.sjaramillo.nemi.ui;

import dev.sjaramillo.nemi.data.DailySteps;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/** One calendar month of daily totals. Days after today carry no total. */
record MonthlySteps(YearMonth month, List<MonthDay> days, LocalDate today, boolean canGoNext) {
    static MonthlySteps of(YearMonth month, List<DailySteps> entries, LocalDate today, boolean canGoNext) {
        var byDay = new HashMap<Long, DailySteps>();
        for (DailySteps entry : entries) {
            byDay.put(entry.day(), entry);
        }
        var days = new ArrayList<MonthDay>(month.lengthOfMonth());
        for (int number = 1; number <= month.lengthOfMonth(); number++) {
            LocalDate date = month.atDay(number);
            days.add(new MonthDay(date, date.isAfter(today) ? null : byDay.get(date.toEpochDay())));
        }
        return new MonthlySteps(month, List.copyOf(days), today, canGoNext);
    }

    boolean isEmpty() {
        return days.stream().allMatch(day -> day.total() == null);
    }

    long total() {
        return days.stream().mapToLong(MonthDay::steps).sum();
    }

    long average() {
        long elapsed = days.stream().filter(day -> !day.date().isAfter(today)).count();
        return total() / Math.max(elapsed, 1);
    }

    int goalDays(int goal) {
        return (int) days.stream().filter(day -> day.total() != null && day.steps() >= goal).count();
    }

    /** Empty cells before the first of the month in a grid that starts on {@code firstDay}. */
    int leadingBlanks(DayOfWeek firstDay) {
        return Math.floorMod(month.atDay(1).getDayOfWeek().getValue() - firstDay.getValue(), 7);
    }
}

record MonthDay(LocalDate date, DailySteps total) {
    long steps() {
        return total == null ? 0 : total.steps();
    }
}

/** How many months back from the current month the person is looking. */
record MonthSelection(int monthsBack) {
    MonthSelection() {
        this(0);
    }

    YearMonth month(LocalDate today) {
        return YearMonth.from(today).minusMonths(monthsBack);
    }

    MonthSelection previous() {
        return new MonthSelection(monthsBack + 1);
    }

    MonthSelection next() {
        return new MonthSelection(Math.max(0, monthsBack - 1));
    }

    boolean canGoNext() {
        return monthsBack > 0;
    }

    LocalDate start(LocalDate today) {
        return month(today).atDay(1);
    }

    LocalDate through(LocalDate today) {
        LocalDate end = month(today).atEndOfMonth();
        return end.isAfter(today) ? today : end;
    }
}
