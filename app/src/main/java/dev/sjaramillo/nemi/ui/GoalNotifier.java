package dev.sjaramillo.nemi.ui;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import dev.sjaramillo.nemi.R;
import java.text.NumberFormat;

/** Posts the local "goal reached" notification. It never leaves the device. */
public final class GoalNotifier {
    private static final String CHANNEL = "goal";
    private static final int NOTIFICATION_ID = 1;

    private GoalNotifier() {}

    public static void post(Context context, long steps) {
        var manager = context.getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(CHANNEL,
                context.getString(R.string.goal_channel), NotificationManager.IMPORTANCE_DEFAULT));
        var open = PendingIntent.getActivity(context, 0, new Intent(context, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE);
        var count = NumberFormat.getIntegerInstance().format(steps);
        manager.notify(NOTIFICATION_ID, new Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.getString(R.string.goal_reached_title))
                .setContentText(context.getString(R.string.goal_reached_text, count))
                .setContentIntent(open)
                .setAutoCancel(true)
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .build());
    }
}
