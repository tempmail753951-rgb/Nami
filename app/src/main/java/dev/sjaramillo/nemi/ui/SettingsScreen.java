package dev.sjaramillo.nemi.ui;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
import static dev.sjaramillo.nemi.ui.AppComponents.*;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Switch;
import android.widget.ScrollView;
import android.widget.TextView;
import dev.sjaramillo.nemi.R;
import dev.sjaramillo.nemi.data.BodyProfile;
import dev.sjaramillo.nemi.data.HealthConnectSyncState;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

final class SettingsScreen {
    static final long FIRST_GOAL_REPEAT_DELAY = 150;
    private final Context context;
    private final Palette colors;
    private final Runnable onConnect;
    private final Runnable onRetry;
    private final ScreenLayout screen;
    private final TextView goal;
    private final Button decrease;
    private final Button increase;
    private final EnumMap<AppTheme, RadioButton> themeOptions = new EnumMap<>(AppTheme.class);
    private final LinearLayout healthStatus;
    private final List<View> backupRows = new ArrayList<>();
    private final TextView heightValue;
    private final TextView weightValue;
    private final Button decreaseHeight;
    private final Button increaseHeight;
    private final Button decreaseWeight;
    private final Button increaseWeight;
    private final Switch notificationSwitch;
    private final Consumer<Boolean> onGoalNotifications;
    private final TextView autoStatus;
    private final TextView autoLast;
    private final Button autoOff;
    private final TextView working;
    private final TextView result;
    private final Button dismiss;
    private final TextView version;
    private final LinearLayout healthCard;
    private SettingsUiState previous;

    /** Callbacks for the settings added beyond goal, theme and plain CSV backup. */
    record Actions(IntConsumer onAdjustHeight, IntConsumer onAdjustWeight, Consumer<Boolean> onGoalNotifications,
            Runnable onExportEncrypted, Runnable onImportEncrypted, Runnable onPickBackupFolder,
            Runnable onDisableBackup) {}

    SettingsScreen(Context context, Palette colors, Runnable onBack, Runnable onConnect,
            Runnable onRetry, IntConsumer onAdjustGoal, Consumer<AppTheme> onSetTheme,
            Runnable onImport, Runnable onExport, Runnable onDismissFileMessage, Actions actions) {
        this.context = context;
        this.colors = colors;
        this.onConnect = onConnect;
        this.onRetry = onRetry;
        this.onGoalNotifications = actions.onGoalNotifications();
        screen = new ScreenLayout(context, colors, R.string.settings_title, R.drawable.ic_back,
                R.string.back, true, onBack);
        goal = label(context, "", colors.text(), 24, 600, true);
        decrease = goalButton(-100, onAdjustGoal);
        increase = goalButton(100, onAdjustGoal);
        healthStatus = column(context);
        heightValue = label(context, "", colors.text(), 24, 600, true);
        weightValue = label(context, "", colors.text(), 24, 600, true);
        decreaseHeight = stepButton(-1, actions.onAdjustHeight(), R.string.increase_height, R.string.decrease_height);
        increaseHeight = stepButton(1, actions.onAdjustHeight(), R.string.increase_height, R.string.decrease_height);
        decreaseWeight = stepButton(-1, actions.onAdjustWeight(), R.string.increase_weight, R.string.decrease_weight);
        increaseWeight = stepButton(1, actions.onAdjustWeight(), R.string.increase_weight, R.string.decrease_weight);
        notificationSwitch = new Switch(context);
        autoStatus = label(context, "", colors.text(), 15);
        liveRegion(autoStatus);
        autoLast = label(context, "", colors.secondary(), 13);
        autoOff = action(context, context.getString(R.string.auto_backup_turn_off), colors, actions.onDisableBackup());
        working = label(context, context.getString(R.string.backup_working), colors.text());
        liveRegion(working);
        result = label(context, "", colors.text());
        liveRegion(result);
        dismiss = action(context, context.getString(R.string.dismiss_result), colors, onDismissFileMessage);
        version = label(context, "", colors.secondary(), 13, 400, true);

        var goalCard = card(context, R.string.daily_step_goal, colors);
        item(goalCard, stepper(goal, R.string.steps_per_day, decrease, increase));
        item(screen.content, goalCard);

        var bodyCard = card(context, R.string.body_profile, colors);
        item(bodyCard, label(context, context.getString(R.string.body_profile_summary), colors.secondary(), 14));
        item(bodyCard, stepper(heightValue, R.string.height_label, decreaseHeight, increaseHeight), 12);
        item(bodyCard, stepper(weightValue, R.string.weight_label, decreaseWeight, increaseWeight), 12);
        item(screen.content, bodyCard, 16);

        var notifications = card(context, R.string.notifications, colors);
        item(notifications, notificationRow(), 0);
        item(screen.content, notifications, 16);

        var appearance = card(context, R.string.appearance, colors);
        var group = new RadioGroup(context);
        for (AppTheme theme : AppTheme.values()) {
            if (!themeOptions.isEmpty()) {
                group.addView(divider(context, colors), new RadioGroup.LayoutParams(MATCH_PARENT, dp(context, 1)));
            }
            var button = themeOption(theme, onSetTheme);
            themeOptions.put(theme, button);
            group.addView(button, new RadioGroup.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        }
        item(appearance, group);
        item(screen.content, appearance, 16);

        healthCard = card(context, R.string.health_connect, colors);
        item(healthCard, label(context, context.getString(R.string.health_connect_description), colors.secondary(), 14));
        item(healthCard, healthStatus, 12);
        item(screen.content, healthCard, 16);

        var backup = card(context, R.string.backup, colors);
        item(backup, backupRow(R.string.import_title, R.string.import_summary, onImport));
        item(backup, divider(context, colors), 0, dp(context, 1));
        item(backup, backupRow(R.string.export_title, R.string.export_summary, onExport));
        item(backup, divider(context, colors), 0, dp(context, 1));
        item(backup, backupRow(R.string.export_encrypted_title, R.string.export_encrypted_summary,
                actions.onExportEncrypted()));
        item(backup, divider(context, colors), 0, dp(context, 1));
        item(backup, backupRow(R.string.import_encrypted_title, R.string.import_encrypted_summary,
                actions.onImportEncrypted()));
        item(backup, working, 6);
        item(backup, result, 6);
        item(backup, dismiss);
        item(screen.content, backup, 16);

        var auto = card(context, R.string.auto_backup, colors);
        item(auto, autoStatus);
        item(auto, autoLast, 4);
        item(auto, backupRow(R.string.auto_backup_choose_title, R.string.auto_backup_choose_summary,
                actions.onPickBackupFolder()), 8);
        item(auto, autoOff, 4);
        item(screen.content, auto, 16);

        var about = card(context, R.string.about, colors);
        item(about, version);
        item(about, label(context, context.getString(R.string.about_text), colors.text(), 14), 16);
        item(screen.content, about, 16);
    }

    void bind(SettingsUiState state) {
        SettingsUiState old = previous;
        if (state.equals(old)) {
            return;
        }
        previous = state;
        if (old == null || old.goal() != state.goal()) {
            goal.setText(context.getString(R.string.selected_goal, state.goal()));
            decrease.setEnabled(NemiPreferences.adjustGoal(state.goal(), -100) != state.goal());
            increase.setEnabled(NemiPreferences.adjustGoal(state.goal(), 100) != state.goal());
        }
        if (old == null || old.theme() != state.theme()) {
            themeOptions.forEach((theme, button) -> {
                boolean selected = theme == state.theme();
                button.setChecked(selected);
                int tint = selected ? colors.accent() : withAlpha(colors.text(), 0.40f);
                var ring = new GradientDrawable();
                ring.setShape(GradientDrawable.OVAL);
                ring.setStroke(dp(context, selected ? 7 : 1), tint);
                ring.setBounds(0, 0, dp(context, 20), dp(context, 20));
                button.setCompoundDrawablesRelative(null, null, ring, null);
            });
        }
        if (old == null || old.sync() != state.sync()) {
            bindHealthStatus(state.sync());
        }
        if (old == null || !old.version().equals(state.version())) {
            version.setText(context.getString(R.string.about_app_version, state.version()));
        }
        if (old == null || !old.profile().equals(state.profile())) {
            BodyProfile profile = state.profile();
            heightValue.setText(context.getString(R.string.height_value, profile.heightCm()));
            weightValue.setText(context.getString(R.string.weight_value, profile.weightKg()));
            decreaseHeight.setEnabled(profile.heightCm() > BodyProfile.MIN_HEIGHT);
            increaseHeight.setEnabled(profile.heightCm() < BodyProfile.MAX_HEIGHT);
            decreaseWeight.setEnabled(profile.weightKg() > BodyProfile.MIN_WEIGHT);
            increaseWeight.setEnabled(profile.weightKg() < BodyProfile.MAX_WEIGHT);
        }
        if (old == null || old.goalNotifications() != state.goalNotifications()) {
            notificationSwitch.setOnCheckedChangeListener(null);
            notificationSwitch.setChecked(state.goalNotifications());
            notificationSwitch.setOnCheckedChangeListener((button, checked) -> onGoalNotifications.accept(checked));
        }
        if (old == null || !Objects.equals(old.autoBackupFolder(), state.autoBackupFolder())
                || old.lastAutoBackup() != state.lastAutoBackup()) {
            boolean on = state.autoBackupFolder() != null;
            autoStatus.setText(on ? context.getString(R.string.auto_backup_on_summary, state.autoBackupFolder())
                    : context.getString(R.string.auto_backup_off_summary));
            autoLast.setVisibility(on ? View.VISIBLE : View.GONE);
            autoLast.setText(state.lastAutoBackup() == 0 ? context.getString(R.string.auto_backup_never)
                    : context.getString(R.string.auto_backup_last, DateTimeFormatter
                            .ofLocalizedDateTime(FormatStyle.MEDIUM)
                            .format(Instant.ofEpochMilli(state.lastAutoBackup()).atZone(ZoneId.systemDefault()))));
            autoOff.setVisibility(on ? View.VISIBLE : View.GONE);
        }
        if (old == null || !old.file().equals(state.file())) {
            for (View row : backupRows) {
                row.setEnabled(!state.file().busy());
            }
            working.setVisibility(state.file().busy() ? View.VISIBLE : View.GONE);
            result.setText(state.file().message());
            result.setVisibility(state.file().message() == null ? View.GONE : View.VISIBLE);
            dismiss.setVisibility(result.getVisibility());
        }
    }

    View root() {
        return screen.root;
    }

    ScrollView scroll() {
        return screen.scroll;
    }

    void restoreScroll(int position) {
        screen.restoreScroll(position);
    }

    void revealHealthConnect() {
        var scroll = screen.scroll;
        scroll.post(() -> {
            if (scroll.isLaidOut() && !scroll.isLayoutRequested()) {
                scrollToHealthConnect();
            } else {
                scroll.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
                    @Override public void onLayoutChange(View view, int left, int top, int right,
                            int bottom, int oldLeft, int oldTop, int oldRight, int oldBottom) {
                        view.removeOnLayoutChangeListener(this);
                        scrollToHealthConnect();
                    }
                });
            }
        });
    }

    private void scrollToHealthConnect() {
        var bounds = new Rect();
        screen.scroll.offsetDescendantRectToMyCoords(healthCard, bounds);
        screen.scroll.smoothScrollTo(0, bounds.top - screen.scroll.getPaddingTop());
    }

    private void bindHealthStatus(HealthConnectSyncState status) {
        healthStatus.removeAllViews();
        String message = context.getString(statusMessage(status));
        boolean connected = status == HealthConnectSyncState.Ready;
        boolean showBadge = connected || status == HealthConnectSyncState.PermissionRequired;
        var row = row(context);
        liveRegion(row);
        row.setBackground(rounded(context, colors.background(), 16));
        pad(row, 12);
        var dot = new View(context);
        dot.setBackground(rounded(context, connected ? colors.accent() : withAlpha(colors.text(), 0.55f), 4));
        var dotParams = new LinearLayout.LayoutParams(dp(context, 8), dp(context, 8));
        dotParams.setMarginEnd(dp(context, 8));
        row.addView(dot, dotParams);
        var labels = column(context);
        item(labels, label(context, context.getString(R.string.health_connect_status), colors.text(), 13, 600, false));
        if (!showBadge) {
            item(labels, label(context, message, colors.secondary(), 13), 6);
        }
        weighted(row, labels);
        if (showBadge) {
            var badge = label(context, message, connected ? colors.accent() : colors.text(), 13, 600, false);
            badge.setBackground(rounded(context, connected ? colors.track() : colors.divider(), 24));
            pad(badge, 10, 4);
            row.addView(badge);
        }
        item(healthStatus, row);
        if (status == HealthConnectSyncState.PermissionRequired) {
            var button = action(context, context.getString(R.string.allow_steps_access), colors, onConnect);
            button.setTextColor(colors.background());
            button.setBackground(ripple(context, colors.background(), 12, colors.accent()));
            button.setGravity(Gravity.CENTER);
            pad(button, 16, 4);
            item(healthStatus, button, 12);
        } else if (status == HealthConnectSyncState.Error) {
            var button = action(context, context.getString(R.string.retry), colors, onRetry);
            pad(button, 0, 4);
            item(healthStatus, button, 12);
        }
    }

    private RadioButton themeOption(AppTheme theme, Consumer<AppTheme> onSetTheme) {
        var button = new RadioButton(context);
        button.setId(View.generateViewId());
        button.setButtonDrawable((android.graphics.drawable.Drawable) null);
        button.setBackground(ripple(context, colors.accent(), 8, null));
        button.setMinHeight(dp(context, 56));
        pad(button, 0, 8);
        button.setText(theme.label());
        button.setTextColor(colors.text());
        button.setTextSize(15);
        button.setIncludeFontPadding(false);
        button.setOnClickListener(view -> onSetTheme.accept(theme));
        return button;
    }

    private View backupRow(int title, int subtitle, Runnable onClick) {
        var row = row(context);
        String description = context.getString(title);
        String summary = context.getString(subtitle);
        row.setContentDescription(description + ", " + summary);
        row.setScreenReaderFocusable(true);
        row.setMinimumHeight(dp(context, 60));
        row.setBackground(ripple(context, colors.accent(), 8, null));
        pad(row, 0, 10);
        var labels = column(context);
        labels.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        item(labels, label(context, description, colors.accent(), 15, 600, false));
        item(labels, label(context, summary, colors.secondary(), 13), 3);
        weighted(row, labels);
        var arrow = label(context, "›", colors.secondary(), 22);
        arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(arrow);
        row.setOnClickListener(view -> onClick.run());
        backupRows.add(row);
        return row;
    }

    private Button goalButton(int amount, IntConsumer onAdjust) {
        return stepButton(amount, onAdjust, R.string.increase_goal, R.string.decrease_goal);
    }

    private LinearLayout stepper(TextView value, int caption, Button decrease, Button increase) {
        var stepper = row(context);
        stepper.setBackground(rounded(context, colors.track(), 16));
        pad(stepper, 8);
        stepper.addView(decrease);
        var labels = column(context);
        liveRegion(labels);
        pad(labels, 8, 0);
        item(labels, value);
        item(labels, label(context, context.getString(caption), colors.secondary(), 14, 400, true));
        weighted(stepper, labels);
        stepper.addView(increase);
        return stepper;
    }

    private View notificationRow() {
        var row = row(context);
        row.setMinimumHeight(dp(context, 60));
        row.setBackground(ripple(context, colors.accent(), 8, null));
        pad(row, 0, 10);
        var labels = column(context);
        item(labels, label(context, context.getString(R.string.goal_notification_title), colors.text(), 15, 600, false));
        item(labels, label(context, context.getString(R.string.goal_notification_summary), colors.secondary(), 13), 3);
        weighted(row, labels);
        var states = new int[][] {{android.R.attr.state_checked}, {}};
        notificationSwitch.setThumbTintList(new ColorStateList(states, new int[] {colors.accent(), colors.secondary()}));
        notificationSwitch.setTrackTintList(new ColorStateList(states,
                new int[] {withAlpha(colors.accent(), 0.4f), withAlpha(colors.text(), 0.2f)}));
        notificationSwitch.setContentDescription(context.getString(R.string.goal_notification_title));
        row.addView(notificationSwitch);
        row.setOnClickListener(view -> notificationSwitch.toggle());
        return row;
    }

    private Button stepButton(int amount, IntConsumer onAdjust, int increaseDescription, int decreaseDescription) {
        boolean increasing = amount > 0;
        var button = action(context, increasing ? "+" : "−", colors, () -> onAdjust.accept(amount));
        button.setContentDescription(context.getString(
                increasing ? increaseDescription : decreaseDescription, Math.abs(amount)));
        button.setTextSize(24);
        button.setGravity(Gravity.CENTER);
        button.setBackground(ripple(context, colors.accent(), 24, colors.surface()));
        class Repeat implements Runnable {
            private long delay;

            @Override public void run() {
                if (button.isAttachedToWindow() && button.isEnabled() && button.isPressed()) {
                    onAdjust.accept(amount);
                    button.postDelayed(this, delay);
                    delay = nextGoalRepeatDelay(delay);
                }
            }

            void start() {
                delay = nextGoalRepeatDelay(FIRST_GOAL_REPEAT_DELAY);
                button.postDelayed(this, FIRST_GOAL_REPEAT_DELAY);
            }
        }
        var repeat = new Repeat();
        button.setOnTouchListener((view, event) -> {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                button.removeCallbacks(repeat);
            }
            return false;
        });
        button.setOnLongClickListener(view -> {
            onAdjust.accept(amount);
            repeat.start();
            return true;
        });
        return button;
    }

    static long nextGoalRepeatDelay(long delayMillis) {
        return Math.max(45, delayMillis - 15);
    }

    private static void liveRegion(View view) {
        view.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
    }

    static int statusMessage(HealthConnectSyncState status) {
        return switch (status) {
            case Loading, Syncing -> R.string.health_connect_syncing;
            case PermissionRequired -> R.string.health_connect_disconnected;
            case Unavailable -> R.string.health_connect_unavailable;
            case UpdateRequired -> R.string.health_connect_update_required;
            case NoStepCounter -> R.string.health_connect_no_step_counter;
            case Error -> R.string.health_connect_error;
            case Ready -> R.string.health_connect_connected;
        };
    }
}
