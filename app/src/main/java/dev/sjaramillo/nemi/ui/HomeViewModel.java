package dev.sjaramillo.nemi.ui;

import dev.sjaramillo.nemi.R;
import dev.sjaramillo.nemi.State;
import dev.sjaramillo.nemi.data.BodyProfile;
import dev.sjaramillo.nemi.data.DailySteps;
import dev.sjaramillo.nemi.data.HealthConnectSyncCoordinator;
import dev.sjaramillo.nemi.data.HealthConnectSyncState;
import dev.sjaramillo.nemi.data.StepHistoryStats;
import dev.sjaramillo.nemi.data.StepStreaks;
import dev.sjaramillo.nemi.data.StepsRepository;
import dev.sjaramillo.nemi.walk.WalkState;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.WeekFields;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Supplier;

public final class HomeViewModel {
    private final NemiPreferences preferences;
    private final StepsHistory steps;
    private final HealthConnectSyncCoordinator coordinator;
    private final Executor worker;
    private final Executor main;
    private final Runnable stopGoal;
    private final Runnable stopSync;
    private final Runnable stopSteps;
    private final Runnable stopProfile;
    private final Runnable stopWalk;
    private final HourlySource hourlySource;
    private final State<WalkState> walk;
    private final GoalAlert alert;
    private final Supplier<LocalDate> clock;
    private LocalDate date;
    private LocalDate displayedDate;
    private DayOfWeek firstDay = WeekFields.of(Locale.getDefault()).getFirstDayOfWeek();
    private WeekSelection selection = new WeekSelection();
    private long dayRequest;
    private long weekRequest;
    private long historyRequest;
    private long insightsRequest;
    private long hourlyRequest;
    private MonthSelection monthSelection = new MonthSelection();
    private List<DailySteps> allDays = List.of();
    private List<Long> hourly = List.of();
    private StepStreaks streaks = StepStreaks.EMPTY;
    private MonthlySteps month;
    private WeekRange requestedRange;
    private DailySteps today;
    private WeeklySteps week;
    private StepHistoryStats history;
    final State<HomeUiState> uiState;

    public HomeViewModel(NemiPreferences preferences, StepsRepository steps,
            HealthConnectSyncCoordinator coordinator, Executor worker, Executor main,
            HourlySource hourlySource, State<WalkState> walk, GoalAlert alert) {
        this(preferences, new StepsHistory() {
            @Override public Runnable observeChanges(Runnable observer) {
                return steps.observeChanges(observer);
            }
            @Override public List<DailySteps> readDays(LocalDate start, LocalDate end) {
                return steps.readDays(start, end);
            }
            @Override public List<DailySteps> readAll() {
                return steps.getAll();
            }
            @Override public StepHistoryStats historyStats() {
                return steps.historyStats();
            }
        }, coordinator, worker, main, LocalDate::now, hourlySource, walk, alert);
    }

    HomeViewModel(NemiPreferences preferences, StepsHistory steps,
            HealthConnectSyncCoordinator coordinator, Executor worker, Executor main,
            Supplier<LocalDate> clock) {
        this(preferences, steps, coordinator, worker, main, clock,
                day -> CompletableFuture.completedFuture(List.of()), new State<>(WalkState.IDLE), steps1 -> {});
    }

    HomeViewModel(NemiPreferences preferences, StepsHistory steps,
            HealthConnectSyncCoordinator coordinator, Executor worker, Executor main,
            Supplier<LocalDate> clock, HourlySource hourlySource, State<WalkState> walk,
            GoalAlert alert) {
        this.clock = clock;
        this.hourlySource = hourlySource;
        this.walk = walk;
        this.alert = alert;
        date = displayedDate = clock.get();
        week = selection.range(date, firstDay).withEntries(List.of());
        this.preferences = preferences;
        this.steps = steps;
        this.coordinator = coordinator;
        this.worker = worker;
        this.main = main;
        recomputeInsights();
        uiState = new State<>(snapshot());
        stopGoal = preferences.goal.observe(ignored -> {
            recomputeInsights();
            publish();
        });
        stopProfile = preferences.profile.observe(ignored -> publish());
        stopWalk = walk.observe(ignored -> publish());
        stopSync = coordinator.observe(ignored -> {
            publish();
            readHourly();
        });
        stopSteps = steps.observeChanges(() -> {
            readToday();
            readWeek(true);
            readHistory();
            readInsights();
            readHourly();
        });
    }

    void previousMonth() {
        monthSelection = monthSelection.previous();
        recomputeInsights();
        publish();
    }

    void nextMonth() {
        MonthSelection next = monthSelection.next();
        if (!monthSelection.equals(next)) {
            monthSelection = next;
            recomputeInsights();
            publish();
        }
    }

    void updateFirstDayOfWeek(DayOfWeek value) {
        if (firstDay != value) {
            firstDay = value;
            readWeek(false);
        }
    }

    void previousWeek() {
        selection = selection.previous(date, firstDay);
        readWeek(false);
    }

    void nextWeek() {
        WeekSelection next = selection.next(date, firstDay);
        if (!selection.equals(next)) {
            selection = next;
            readWeek(false);
        }
    }

    void refresh() {
        refresh(false);
    }

    void refresh(boolean restart) {
        LocalDate current = clock.get();
        if (!date.equals(current)) {
            date = current;
            readToday();
            readWeek(false);
            readInsights();
        } else if (!restart && coordinator.isActive()) {
            return;
        }
        coordinator.refresh();
    }

    void close() {
        dayRequest++;
        weekRequest++;
        historyRequest++;
        insightsRequest++;
        hourlyRequest++;
        coordinator.cancel();
        stopGoal.run();
        stopProfile.run();
        stopWalk.run();
        stopSync.run();
        stopSteps.run();
    }

    private void readToday() {
        long request = ++dayRequest;
        LocalDate day = date;
        worker.execute(() -> {
            var totals = steps.readDays(day, day);
            main.execute(() -> {
                if (request == dayRequest) {
                    displayedDate = day;
                    today = totals.isEmpty() ? null : totals.get(0);
                    publish();
                    maybeNotifyGoal();
                }
            });
        });
    }

    private void readWeek(boolean force) {
        WeekRange range = selection.range(date, firstDay);
        if (!force && range.equals(requestedRange)) {
            return;
        }
        requestedRange = range;
        long request = ++weekRequest;
        worker.execute(() -> {
            var days = range.withEntries(steps.readDays(range.start(), range.through()));
            main.execute(() -> {
                if (request == weekRequest) {
                    week = days;
                    publish();
                }
            });
        });
    }

    private void readHistory() {
        long request = ++historyRequest;
        worker.execute(() -> {
            var stats = steps.historyStats();
            main.execute(() -> {
                if (request == historyRequest) {
                    history = stats;
                    publish();
                }
            });
        });
    }

    private void readInsights() {
        long request = ++insightsRequest;
        worker.execute(() -> {
            var all = steps.readAll();
            main.execute(() -> {
                if (request == insightsRequest) {
                    allDays = all;
                    recomputeInsights();
                    publish();
                }
            });
        });
    }

    private void recomputeInsights() {
        streaks = StepStreaks.compute(allDays, preferences.goal.value(), date.toEpochDay());
        month = MonthlySteps.of(monthSelection.month(date), allDays, date, monthSelection.canGoNext());
    }

    private void readHourly() {
        long request = ++hourlyRequest;
        if (coordinator.state() != HealthConnectSyncState.Ready) {
            return;
        }
        CompletableFuture<List<Long>> future;
        try {
            future = hourlySource.read(date);
        } catch (RuntimeException error) {
            future = CompletableFuture.failedFuture(error);
        }
        future.whenCompleteAsync((hours, failure) -> {
            if (request == hourlyRequest) {
                hourly = failure != null || hours == null ? List.of() : hours;
                publish();
            }
        }, main);
    }

    private void maybeNotifyGoal() {
        if (today == null || today.fromBackup() || !displayedDate.equals(date)
                || !preferences.goalNotifications.value() || today.steps() < preferences.goal.value()) {
            return;
        }
        long day = displayedDate.toEpochDay();
        if (preferences.lastGoalNotificationDay() != day) {
            preferences.setLastGoalNotificationDay(day);
            alert.goalReached(today.steps());
        }
    }

    private void publish() {
        uiState.set(snapshot());
    }

    private HomeUiState snapshot() {
        return new HomeUiState(displayedDate, week, today, preferences.goal.value(), coordinator.state(),
                history == null ? null : history.bestDay(),
                history == null ? null : history.lifetimeSteps(),
                new HomeExtras(preferences.profile.value(), hourly, streaks, month, walk.value()));
    }

    interface StepsHistory {
        Runnable observeChanges(Runnable observer);
        List<DailySteps> readDays(LocalDate start, LocalDate end);
        List<DailySteps> readAll();
        StepHistoryStats historyStats();
    }

    /** Reads steps for each hour of a day, or fails when Health Connect cannot answer. */
    public interface HourlySource {
        CompletableFuture<List<Long>> read(LocalDate day);
    }

    /** Called once per day when the step goal is first reached while the app is refreshing. */
    public interface GoalAlert {
        void goalReached(long steps);
    }
}

/** Everything the home screen shows beyond the daily, weekly and lifetime totals. */
record HomeExtras(BodyProfile profile, List<Long> hourly, StepStreaks streaks, MonthlySteps month,
        WalkState walk) {
    static final HomeExtras EMPTY =
            new HomeExtras(BodyProfile.DEFAULT, List.of(), StepStreaks.EMPTY, null, WalkState.IDLE);
}

record HomeUiState(LocalDate date, WeeklySteps week, DailySteps today, int goal,
        HealthConnectSyncState sync, DailySteps bestDay, Long lifetimeSteps, HomeExtras extras) {
    HomeUiState(LocalDate date, WeeklySteps week, DailySteps today, int goal,
            HealthConnectSyncState sync, DailySteps bestDay, Long lifetimeSteps) {
        this(date, week, today, goal, sync, bestDay, lifetimeSteps, HomeExtras.EMPTY);
    }

    Integer todayEmptyMessage() {
        if (today != null) {
            return null;
        }
        return sync == HealthConnectSyncState.Ready ? R.string.no_steps_today : R.string.no_step_total_today;
    }

    float progress() {
        return (float) Math.max(0, Math.min(1, (today == null ? 0 : (double) today.steps()) / goal));
    }

    boolean reachedGoal(long steps) {
        return steps >= goal;
    }
}
