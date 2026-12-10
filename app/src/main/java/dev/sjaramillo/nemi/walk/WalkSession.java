package dev.sjaramillo.nemi.walk;

import dev.sjaramillo.nemi.State;
import dev.sjaramillo.nemi.data.BodyProfile;
import java.util.concurrent.Executor;
import java.util.function.Supplier;

/** The walk in progress. Owned by the main thread; the foreground service feeds it GPS fixes. */
public final class WalkSession {
    /** Walks shorter than this and without any distance are not worth keeping. */
    private static final long MIN_KEPT_MILLIS = 30_000;

    public final State<WalkState> state = new State<>(WalkState.IDLE);
    private final WalkStore store;
    private final Supplier<BodyProfile> profile;
    private final Executor worker;
    private final Executor main;
    private WalkTrack track;
    private boolean fix;
    private long startWall;
    private long startElapsed;
    private WalkSummary last;

    public WalkSession(WalkStore store, Supplier<BodyProfile> profile, Executor worker, Executor main) {
        this.store = store;
        this.profile = profile;
        this.worker = worker;
        this.main = main;
        worker.execute(() -> {
            var latest = store.latest();
            main.execute(() -> {
                last = latest;
                publish(0);
            });
        });
    }

    public boolean isActive() {
        return track != null;
    }

    public void begin(long wallMillis, long elapsedMillis) {
        if (track != null) {
            return;
        }
        track = new WalkTrack(profile.get());
        fix = false;
        startWall = wallMillis;
        startElapsed = elapsedMillis;
        publish(elapsedMillis);
    }

    public void onFix(double latitude, double longitude, long elapsedMillis, float accuracyMeters) {
        if (track == null) {
            return;
        }
        if (accuracyMeters <= WalkTrack.MAX_ACCURACY_METERS) {
            fix = true;
        }
        track.add(latitude, longitude, elapsedMillis, accuracyMeters);
        publish(elapsedMillis);
    }

    public void tick(long elapsedMillis) {
        if (track != null) {
            publish(elapsedMillis);
        }
    }

    public void finish(long elapsedMillis) {
        if (track == null) {
            return;
        }
        long duration = Math.max(0, elapsedMillis - startElapsed);
        var summary = new WalkSummary(startWall, duration, track.distanceMeters(), track.steps(), track.kcal());
        track = null;
        fix = false;
        if (summary.distanceMeters() > 0 || duration >= MIN_KEPT_MILLIS) {
            last = summary;
            worker.execute(() -> store.insert(summary));
        }
        publish(elapsedMillis);
    }

    private void publish(long elapsedMillis) {
        if (track == null) {
            state.set(new WalkState(false, false, 0, 0, 0, 0, last));
        } else {
            state.set(new WalkState(true, fix, Math.max(0, elapsedMillis - startElapsed),
                    track.distanceMeters(), track.steps(), track.kcal(), last));
        }
    }
}
