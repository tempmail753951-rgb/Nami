package dev.sjaramillo.nemi.data;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Goal streaks and the best rolling seven-day total, derived from resolved daily totals. */
public record StepStreaks(int current, int longest, long bestSevenDays, Long bestSevenDaysEnd) {
    public static final StepStreaks EMPTY = new StepStreaks(0, 0, 0, null);

    /**
     * Uses the current goal for every day. Today does not break the current streak until it ends,
     * so an unfinished day keeps yesterday's streak alive.
     */
    public static StepStreaks compute(List<DailySteps> days, int goal, long today) {
        var sorted = days.stream().filter(entry -> entry.day() <= today)
                .sorted(Comparator.comparingLong(DailySteps::day)).toList();
        if (sorted.isEmpty()) {
            return EMPTY;
        }
        Set<Long> met = new HashSet<>();
        int longest = 0;
        int run = 0;
        long previous = Long.MIN_VALUE;
        for (DailySteps entry : sorted) {
            if (entry.steps() >= goal) {
                met.add(entry.day());
                run = entry.day() == previous + 1 ? run + 1 : 1;
                previous = entry.day();
                longest = Math.max(longest, run);
            }
        }
        long cursor = met.contains(today) ? today : today - 1;
        int current = 0;
        while (met.contains(cursor)) {
            current++;
            cursor--;
        }
        long sum = 0;
        long best = 0;
        Long bestEnd = null;
        int low = 0;
        for (int high = 0; high < sorted.size(); high++) {
            sum += sorted.get(high).steps();
            while (sorted.get(high).day() - sorted.get(low).day() > 6) {
                sum -= sorted.get(low++).steps();
            }
            if (sum > best) {
                best = sum;
                bestEnd = sorted.get(high).day();
            }
        }
        return new StepStreaks(current, longest, best, bestEnd);
    }
}
