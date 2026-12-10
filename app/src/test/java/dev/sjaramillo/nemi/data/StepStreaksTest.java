package dev.sjaramillo.nemi.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public final class StepStreaksTest {
    private static final long TODAY = 100;

    @Test public void givenNoHistory_whenComputing_thenEverythingIsEmpty() {
        // Given
        // When
        var result = StepStreaks.compute(List.of(), 1000, TODAY);

        // Then
        assertEquals(StepStreaks.EMPTY, result);
        assertNull(result.bestSevenDaysEnd());
    }

    @Test public void givenGoalMetThroughToday_whenComputing_thenCurrentStreakIncludesToday() {
        // Given
        var days = days(98, 1200, 99, 1500, 100, 1000);

        // When
        var result = StepStreaks.compute(days, 1000, TODAY);

        // Then
        assertEquals(3, result.current());
        assertEquals(3, result.longest());
    }

    @Test public void givenTodayStillBelowGoal_whenComputing_thenYesterdaysStreakSurvives() {
        // Given
        var days = days(98, 1200, 99, 1500, 100, 40);

        // When
        var result = StepStreaks.compute(days, 1000, TODAY);

        // Then
        assertEquals(2, result.current());
    }

    @Test public void givenMissedYesterday_whenComputing_thenCurrentStreakIsZeroButLongestIsKept() {
        // Given
        var days = days(90, 2000, 91, 2000, 92, 2000, 93, 2000, 99, 10, 100, 10);

        // When
        var result = StepStreaks.compute(days, 1000, TODAY);

        // Then
        assertEquals(0, result.current());
        assertEquals(4, result.longest());
    }

    @Test public void givenGapInDays_whenComputing_thenStreakDoesNotBridgeMissingDates() {
        // Given
        var days = days(10, 5000, 11, 5000, 13, 5000, 14, 5000);

        // When
        var result = StepStreaks.compute(days, 1000, TODAY);

        // Then
        assertEquals(2, result.longest());
    }

    @Test public void givenScatteredDays_whenComputing_thenBestSevenDaysUsesRollingCalendarWindow() {
        // Given
        var days = days(1, 100, 2, 100, 7, 900, 8, 100, 9, 700, 20, 1000);

        // When
        var result = StepStreaks.compute(days, 5000, TODAY);

        // Then
        assertEquals(1700, result.bestSevenDays());
        assertEquals(Long.valueOf(9), result.bestSevenDaysEnd());
    }

    @Test public void givenFutureEntries_whenComputing_thenTheyAreIgnored() {
        // Given
        var days = days(100, 1000, 101, 9999);

        // When
        var result = StepStreaks.compute(days, 1000, TODAY);

        // Then
        assertEquals(1, result.current());
        assertEquals(1000, result.bestSevenDays());
    }

    private static List<DailySteps> days(long... pairs) {
        var list = new ArrayList<DailySteps>();
        for (int index = 0; index < pairs.length; index += 2) {
            list.add(new DailySteps(pairs[index], pairs[index + 1], false));
        }
        return list;
    }
}
