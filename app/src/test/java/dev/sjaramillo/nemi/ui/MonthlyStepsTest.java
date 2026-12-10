package dev.sjaramillo.nemi.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import dev.sjaramillo.nemi.data.DailySteps;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.junit.Test;

public final class MonthlyStepsTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 10);

    @Test public void givenCurrentMonth_whenBuilt_thenFutureDaysHaveNoTotalAndAverageStopsAtToday() {
        // Given
        var entries = List.of(entry(LocalDate.of(2026, 12, 1), 10_000), entry(LocalDate.of(2026, 12, 10), 5_000));

        // When
        var month = MonthlySteps.of(YearMonth.of(2026, 12), entries, TODAY, false);

        // Then
        assertEquals(31, month.days().size());
        assertNull(month.days().get(15).total());
        assertEquals(15_000, month.total());
        assertEquals(1_500, month.average());
    }

    @Test public void givenGoal_whenCountingGoalDays_thenOnlyDaysAtOrAboveGoalCount() {
        // Given
        var entries = List.of(entry(LocalDate.of(2026, 12, 1), 10_000), entry(LocalDate.of(2026, 12, 2), 9_999),
                entry(LocalDate.of(2026, 12, 3), 12_000));

        // When
        var month = MonthlySteps.of(YearMonth.of(2026, 12), entries, TODAY, false);

        // Then
        assertEquals(2, month.goalDays(10_000));
    }

    @Test public void givenDifferentFirstDays_whenGridIsBuilt_thenLeadingBlanksMatchTheWeekStart() {
        // Given
        var month = MonthlySteps.of(YearMonth.of(2026, 12), List.of(), TODAY, false);

        // When
        int monday = month.leadingBlanks(DayOfWeek.MONDAY);
        int sunday = month.leadingBlanks(DayOfWeek.SUNDAY);

        // Then
        assertEquals(1, monday);
        assertEquals(2, sunday);
    }

    @Test public void givenSelection_whenMovingBackAndForward_thenItNeverPassesTheCurrentMonth() {
        // Given
        var selection = new MonthSelection();

        // When
        var earlier = selection.previous().previous();
        var restored = earlier.next().next().next();

        // Then
        assertEquals(YearMonth.of(2026, 10), earlier.month(TODAY));
        assertTrue(earlier.canGoNext());
        assertEquals(YearMonth.of(2026, 12), restored.month(TODAY));
        assertFalse(restored.canGoNext());
    }

    @Test public void givenPastMonth_whenReadingRange_thenItCoversTheWholeMonth() {
        // Given
        var selection = new MonthSelection(1);

        // When
        LocalDate start = selection.start(TODAY);
        LocalDate through = selection.through(TODAY);

        // Then
        assertEquals(LocalDate.of(2026, 11, 1), start);
        assertEquals(LocalDate.of(2026, 11, 30), through);
        assertEquals(TODAY, new MonthSelection().through(TODAY));
    }

    private static DailySteps entry(LocalDate date, long steps) {
        return new DailySteps(date.toEpochDay(), steps, false);
    }
}
