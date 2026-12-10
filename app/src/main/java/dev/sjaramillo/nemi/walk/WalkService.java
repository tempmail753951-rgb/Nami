package dev.sjaramillo.nemi.walk;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.drawable.Icon;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import dev.sjaramillo.nemi.NemiApplication;
import dev.sjaramillo.nemi.R;
import dev.sjaramillo.nemi.ui.MainActivity;
import java.util.Locale;

/**
 * Records a walk from GPS while it runs. Uses only the on-device location provider, with no
 * network, and stops when the person ends the walk.
 */
public final class WalkService extends Service implements LocationListener {
    public static final String ACTION_STOP = "dev.sjaramillo.nemi.action.STOP_WALK";
    private static final String CHANNEL = "walk";
    private static final int NOTIFICATION_ID = 2;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private WalkSession session;
    private LocationManager locations;
    private int ticks;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            session.tick(SystemClock.elapsedRealtime());
            if (++ticks % 5 == 0) {
                getSystemService(NotificationManager.class).notify(NOTIFICATION_ID, notification());
            }
            handler.postDelayed(this, 1000);
        }
    };

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        session = ((NemiApplication) getApplication()).walk();
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopWalk();
            return START_NOT_STICKY;
        }
        if (session.isActive()) {
            return START_NOT_STICKY;
        }
        getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel(CHANNEL, getString(R.string.walk_channel), NotificationManager.IMPORTANCE_LOW));
        session.begin(System.currentTimeMillis(), SystemClock.elapsedRealtime());
        startForeground(NOTIFICATION_ID, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
        locations = getSystemService(LocationManager.class);
        try {
            locations.requestLocationUpdates(LocationManager.GPS_PROVIDER, 2000, 0, this, Looper.getMainLooper());
        } catch (SecurityException | IllegalArgumentException error) {
            stopWalk();
            return START_NOT_STICKY;
        }
        handler.postDelayed(tick, 1000);
        return START_NOT_STICKY;
    }

    @Override public void onLocationChanged(Location location) {
        session.onFix(location.getLatitude(), location.getLongitude(), location.getElapsedRealtimeMillis(),
                location.hasAccuracy() ? location.getAccuracy() : Float.MAX_VALUE);
    }

    @Override public void onDestroy() {
        handler.removeCallbacks(tick);
        if (locations != null) {
            locations.removeUpdates(this);
        }
        if (session != null) {
            session.finish(SystemClock.elapsedRealtime());
        }
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) {
        return null;
    }

    private void stopWalk() {
        handler.removeCallbacks(tick);
        if (locations != null) {
            locations.removeUpdates(this);
        }
        session.finish(SystemClock.elapsedRealtime());
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    private Notification notification() {
        var state = session.state.value();
        String text = state.hasFix()
                ? String.format(Locale.getDefault(), "%.2f km · %d:%02d", state.distanceMeters() / 1000.0,
                        state.durationMillis() / 60_000, state.durationMillis() / 1000 % 60)
                : getString(R.string.walk_waiting_for_gps);
        var open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE);
        var stop = PendingIntent.getService(this, 1,
                new Intent(this, WalkService.class).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(getString(R.string.walk_notification_title))
                .setContentText(text)
                .setContentIntent(open)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
                .addAction(new Notification.Action.Builder(
                        Icon.createWithResource(this, R.drawable.ic_notification),
                        getString(R.string.stop_walk), stop).build())
                .build();
    }
}
