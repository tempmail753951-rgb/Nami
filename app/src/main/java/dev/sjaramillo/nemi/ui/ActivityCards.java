package dev.sjaramillo.nemi.ui;

import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
import static dev.sjaramillo.nemi.ui.AppComponents.*;
import static dev.sjaramillo.nemi.ui.StatsSummary.metricPair;
import static dev.sjaramillo.nemi.ui.StatsSummary.stepMetric;
import static dev.sjaramillo.nemi.ui.StepCharts.weekNavigation;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import dev.sjaramillo.nemi.R;
import dev.sjaramillo.nemi.walk.WalkSummary;
import java.text.NumberFormat;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;

/** Cards for estimates, the hourly chart, the monthly view and the walk tracker. */
final class ActivityCards {
    private ActivityCards() {}

    private static Locale locale(Context context) {
        return context.getResources().getConfiguration().getLocales().get(0);
    }

    private static String kilometers(Context context, double km) {
        var format = NumberFormat.getNumberInstance(locale(context));
        format.setMaximumFractionDigits(1);
        format.setMinimumFractionDigits(1);
        return context.getString(R.string.distance_km, format.format(km));
    }

    private static String kcal(Context context, double value) {
        return context.getString(R.string.energy_kcal,
                NumberFormat.getIntegerInstance(locale(context)).format(Math.round(value)));
    }

    static String duration(long millis, Locale locale) {
        long total = millis / 1000;
        long hours = total / 3600;
        long minutes = total % 3600 / 60;
        long seconds = total % 60;
        return hours > 0 ? String.format(locale, "%d:%02d:%02d", hours, minutes, seconds)
                : String.format(locale, "%d:%02d", minutes, seconds);
    }

    static View activity(Context context, HomeUiState state, Palette colors) {
        var profile = state.extras().profile();
        var today = state.today();
        long weekSteps = state.week().total();
        var card = card(context, R.string.activity_title, colors);
        item(card, metricPair(context, colors,
                stepMetric(context, R.string.distance, today == null ? "—" : kilometers(context, profile.distanceKm(today.steps())),
                        context.getString(R.string.today_label), colors),
                stepMetric(context, R.string.active_energy, today == null ? "—" : kcal(context, profile.activeKcal(today.steps())),
                        context.getString(R.string.today_label), colors)));
        item(card, divider(context, colors), 16, dp(context, 1));
        item(card, metricPair(context, colors,
                stepMetric(context, R.string.distance, kilometers(context, profile.distanceKm(weekSteps)),
                        context.getString(R.string.selected_week_label), colors),
                stepMetric(context, R.string.active_energy, kcal(context, profile.activeKcal(weekSteps)),
                        context.getString(R.string.selected_week_label), colors)), 16);
        item(card, label(context, context.getString(R.string.estimate_note), colors.secondary(), 13, 400, true), 12);
        return card;
    }

    /** Returns null when there is no hourly data to show. */
    static View hourly(Context context, HomeUiState state, Palette colors) {
        List<Long> hours = state.extras().hourly();
        if (hours.size() != 24) {
            return null;
        }
        long max = hours.stream().mapToLong(Long::longValue).max().orElse(0);
        var locale = locale(context);
        var card = card(context, R.string.hourly_title, colors);
        String description = context.getString(R.string.hourly_description);
        int peak = 0;
        for (int hour = 1; hour < 24; hour++) {
            if (hours.get(hour) > hours.get(peak)) {
                peak = hour;
            }
        }
        String peakText = null;
        if (max > 0) {
            String time = DateTimeFormatter.ofPattern("h a", locale).format(java.time.LocalTime.of(peak, 0));
            peakText = context.getString(R.string.hourly_peak, time, NumberFormat.getIntegerInstance(locale).format(max));
            description += ", " + peakText;
        }
        var bars = new HourlyBars(context, colors, hours, max, LocalDateTime.now().getHour(), locale);
        bars.setContentDescription(description);
        item(card, bars, 0, dp(context, 112));
        if (peakText != null) {
            item(card, label(context, peakText, colors.secondary(), 13, 400, true), 12);
        }
        return card;
    }

    static View month(Context context, HomeUiState state, Palette colors, Runnable onPrevious, Runnable onNext) {
        var month = state.extras().month();
        if (month == null) {
            return null;
        }
        var locale = locale(context);
        var numbers = NumberFormat.getIntegerInstance(locale);
        String unit = context.getString(R.string.steps_unit);
        var card = card(context, R.string.monthly_title, colors);
        var navigation = row(context);
        navigation.addView(weekNavigation(context, R.string.previous_month, false, colors, true, onPrevious));
        var title = label(context, month.month().format(DateTimeFormatter.ofPattern("LLLL yyyy", locale)),
                colors.secondary(), 14, 400, true);
        title.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        weighted(navigation, title);
        navigation.addView(weekNavigation(context, R.string.next_month, true, colors, month.canGoNext(), onNext));
        item(card, navigation);
        if (month.isEmpty()) {
            var empty = label(context, context.getString(R.string.no_steps_for_month), colors.text());
            pad(empty, 16, 0);
            item(card, empty, 12);
        }
        DayOfWeek firstDay = state.week().range().start().getDayOfWeek();
        var grid = new MonthGrid(context, colors, month, state.goal(), firstDay, locale);
        int goalDays = month.goalDays(state.goal());
        long elapsed = month.days().stream().filter(day -> !day.date().isAfter(month.today())).count();
        grid.setContentDescription(month.month().format(DateTimeFormatter.ofPattern("LLLL yyyy", locale)) + ", "
                + context.getString(R.string.goal_days, goalDays, elapsed));
        item(card, grid, 12);
        item(card, divider(context, colors), 12, dp(context, 1));
        item(card, metricPair(context, colors,
                stepMetric(context, R.string.month_total, numbers.format(month.total()), unit, colors),
                stepMetric(context, R.string.month_average, numbers.format(month.average()), unit, colors)), 12);
        item(card, label(context, context.getString(R.string.goal_days, goalDays, elapsed),
                colors.secondary(), 13, 400, true), 12);
        return card;
    }

    /** Fills the live part of the walk card. The start and stop button lives in HomeScreen. */
    static void walkInfo(Context context, HomeUiState state, Palette colors, LinearLayout target) {
        var walk = state.extras().walk();
        var locale = locale(context);
        if (walk.active()) {
            if (!walk.hasFix()) {
                var waiting = label(context, context.getString(R.string.walk_waiting_for_gps), colors.secondary(), 14, 400, true);
                waiting.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
                item(target, waiting);
            }
            double hours = walk.durationMillis() / 3_600_000.0;
            double speed = hours > 0 ? walk.distanceMeters() / 1000.0 / hours : 0;
            var pace = NumberFormat.getNumberInstance(locale);
            pace.setMaximumFractionDigits(1);
            pace.setMinimumFractionDigits(1);
            var numbers = NumberFormat.getIntegerInstance(locale);
            item(target, metricPair(context, colors,
                    stepMetric(context, R.string.distance, kilometers(context, walk.distanceMeters() / 1000.0),
                            context.getString(R.string.pace_value, pace.format(speed)), colors),
                    stepMetric(context, R.string.walk_time, duration(walk.durationMillis(), locale),
                            kcal(context, walk.kcal()), colors)), 12);
            item(target, label(context, context.getString(R.string.walk_steps) + ": " + numbers.format(walk.steps()),
                    colors.secondary(), 13, 400, true), 12);
        } else {
            item(target, label(context, context.getString(R.string.walk_description), colors.secondary(), 14));
            WalkSummary last = walk.last();
            if (last != null) {
                var numbers = NumberFormat.getIntegerInstance(locale);
                var distance = NumberFormat.getNumberInstance(locale);
                distance.setMaximumFractionDigits(2);
                distance.setMinimumFractionDigits(2);
                item(target, label(context, context.getString(R.string.last_walk) + ": "
                        + context.getString(R.string.last_walk_summary, distance.format(last.distanceMeters() / 1000.0),
                        duration(last.durationMillis(), locale), numbers.format(last.steps()),
                        numbers.format(Math.round(last.kcal()))), colors.text(), 14), 12);
            }
        }
    }

    static Button primaryButton(Context context, Palette colors, int title, Runnable onClick) {
        var button = action(context, context.getString(title), colors, onClick);
        button.setTextColor(colors.background());
        button.setBackground(ripple(context, colors.background(), 12, colors.accent()));
        button.setGravity(Gravity.CENTER);
        pad(button, 16, 4);
        return button;
    }

    private static final class HourlyBars extends View {
        private final Palette colors;
        private final List<Long> hours;
        private final long max;
        private final int currentHour;
        private final Locale locale;
        private final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);

        HourlyBars(Context context, Palette colors, List<Long> hours, long max, int currentHour, Locale locale) {
            super(context);
            this.colors = colors;
            this.hours = hours;
            this.max = Math.max(max, 1);
            this.currentHour = currentHour;
            this.locale = locale;
            text.setTextAlign(Paint.Align.CENTER);
            text.setTextSize(dp(context, 11));
            text.setColor(colors.secondary());
        }

        @Override protected void onDraw(Canvas canvas) {
            Context context = getContext();
            float labels = dp(context, 18);
            float bottom = getHeight() - labels;
            float slot = getWidth() / 24f;
            float width = slot * 0.62f;
            float radius = Math.min(dp(context, 4), width / 2);
            for (int hour = 0; hour < 24; hour++) {
                long steps = hours.get(hour);
                float height = steps == 0 ? dp(context, 1)
                        : Math.max(dp(context, 2), (bottom - dp(context, 4)) * steps / max);
                float left = hour * slot + (slot - width) / 2;
                bar.setColor(hour == currentHour ? colors.accent() : colors.bar());
                canvas.drawRoundRect(left, bottom - height, left + width, bottom, radius, radius, bar);
            }
            for (int hour = 0; hour <= 18; hour += 6) {
                canvas.drawText(String.format(locale, "%d", hour), hour * slot + slot / 2,
                        getHeight() - dp(context, 3), text);
            }
        }
    }

    private static final class MonthGrid extends View {
        private final Palette colors;
        private final MonthlySteps month;
        private final int goal;
        private final String[] weekdays = new String[7];
        private final int leading;
        private final int rows;
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);

        MonthGrid(Context context, Palette colors, MonthlySteps month, int goal, DayOfWeek firstDay, Locale locale) {
            super(context);
            this.colors = colors;
            this.month = month;
            this.goal = goal;
            leading = month.leadingBlanks(firstDay);
            rows = (leading + month.days().size() + 6) / 7;
            for (int index = 0; index < 7; index++) {
                weekdays[index] = firstDay.plus(index).getDisplayName(TextStyle.NARROW_STANDALONE, locale);
            }
            text.setTextAlign(Paint.Align.CENTER);
            text.setTextSize(dp(context, 13));
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        }

        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            Context context = getContext();
            setMeasuredDimension(MeasureSpec.getSize(widthSpec), dp(context, 22) + rows * dp(context, 40));
        }

        @Override protected void onDraw(Canvas canvas) {
            Context context = getContext();
            float cell = getWidth() / 7f;
            float header = dp(context, 22);
            float rowHeight = dp(context, 40);
            text.setColor(colors.secondary());
            for (int column = 0; column < 7; column++) {
                canvas.drawText(weekdays[column], column * cell + cell / 2, header - dp(context, 6), text);
            }
            float radius = Math.min(cell, rowHeight) / 2 - dp(context, 3);
            float baseline = -(text.ascent() + text.descent()) / 2;
            for (int index = 0; index < month.days().size(); index++) {
                var day = month.days().get(index);
                int position = leading + index;
                float x = position % 7 * cell + cell / 2;
                float y = header + position / 7 * rowHeight + rowHeight / 2;
                boolean reached = day.total() != null && day.steps() >= goal;
                if (day.total() != null) {
                    float share = Math.min(1f, (float) day.steps() / goal);
                    fill.setStyle(Paint.Style.FILL);
                    fill.setColor(reached ? colors.accent() : withAlpha(colors.accent(), 0.12f + 0.45f * share));
                    canvas.drawCircle(x, y, radius, fill);
                }
                if (day.date().equals(month.today())) {
                    fill.setStyle(Paint.Style.STROKE);
                    fill.setStrokeWidth(dp(context, 2));
                    fill.setColor(colors.accent());
                    canvas.drawCircle(x, y, radius, fill);
                }
                text.setColor(reached ? colors.background()
                        : day.total() == null && day.date().isAfter(month.today()) ? withAlpha(colors.text(), 0.38f)
                        : colors.text());
                canvas.drawText(Integer.toString(day.date().getDayOfMonth()), x, y + baseline, text);
            }
        }
    }
}
