package dev.sjaramillo.nemi.ui;

import static dev.sjaramillo.nemi.data.HealthConnectSyncCoordinatorTest.withoutPermission;
import static org.junit.Assert.assertEquals;

import dev.sjaramillo.nemi.State;
import dev.sjaramillo.nemi.data.DailySteps;
import dev.sjaramillo.nemi.data.StepHistoryStats;
import dev.sjaramillo.nemi.walk.WalkState;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.junit.Test;

public final class GoalAlertTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 10);

    @Test public void givenAlertEnabledAndGoalReached_whenRefreshingTwice_thenItNotifiesOncePerDay() {
        // Given
        var fixture = new Fixture(true, new DailySteps(TODAY.toEpochDay(), 10_500, false));

        // When
        fixture.history.change();
        fixture.history.change();

        // Then
        assertEquals(List.of(10_500L), fixture.alerts);
    }

    @Test public void givenAlertDisabled_whenGoalIsReached_thenNothingIsPosted() {
        // Given
        var fixture = new Fixture(false, new DailySteps(TODAY.toEpochDay(), 12_000, false));

        // When
        fixture.history.change();

        // Then
        assertEquals(List.of(), fixture.alerts);
    }

    @Test public void givenGoalNotYetReached_whenRefreshing_thenNothingIsPosted() {
        // Given
        var fixture = new Fixture(true, new DailySteps(TODAY.toEpochDay(), 9_999, false));

        // When
        fixture.history.change();

        // Then
        assertEquals(List.of(), fixture.alerts);
    }

    @Test public void givenTodayCameFromABackup_whenRefreshing_thenNothingIsPosted() {
        // Given
        var fixture = new Fixture(true, new DailySteps(TODAY.toEpochDay(), 20_000, true));

        // When
        fixture.history.change();

        // Then
        assertEquals(List.of(), fixture.alerts);
    }

    private static final class Fixture {
        final List<Long> alerts = new ArrayList<>();
        final History history;

        Fixture(boolean enabled, DailySteps today) {
            history = new History(today);
            var preferences = new NemiPreferences(NemiPreferencesTest.inMemoryPreferences(new HashMap<>()));
            preferences.setGoalNotifications(enabled);
            new HomeViewModel(preferences, history, withoutPermission(), Runnable::run, Runnable::run,
                    () -> TODAY, day -> CompletableFuture.completedFuture(List.of()),
                    new State<>(WalkState.IDLE), alerts::add);
        }
    }

    private static final class History implements HomeViewModel.StepsHistory {
        private final List<DailySteps> entries;
        private Runnable observer;

        History(DailySteps today) {
            entries = List.of(today);
        }

        void change() {
            observer.run();
        }

        @Override public Runnable observeChanges(Runnable listener) {
            observer = listener;
            return () -> observer = null;
        }

        @Override public List<DailySteps> readDays(LocalDate start, LocalDate end) {
            return entries.stream().filter(day -> day.day() >= start.toEpochDay() && day.day() <= end.toEpochDay())
                    .toList();
        }

        @Override public List<DailySteps> readAll() {
            return entries;
        }

        @Override public StepHistoryStats historyStats() {
            return new StepHistoryStats(entries.stream().mapToLong(DailySteps::steps).sum(), entries.get(0));
        }
    }
}
