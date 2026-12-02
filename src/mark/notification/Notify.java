package mark.notification;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/**
 * 统一的通知投递逻辑，主界面和选字入口共用。
 */
public final class Notify {

    public static final String CHANNEL_ID = "notice";
    public static final int NOTIFY_ID = 1;

    private Notify() {
    }

    public static void post(Context ctx, String title, String msg) {
        if (title == null) title = "";
        if (msg == null) msg = "";
        if (title.length() == 0 && msg.length() == 0) return;
        if (title.length() == 0) title = ctx.getString(R.string.no_title);
        if (msg.length() == 0) msg = ctx.getString(R.string.no_msg);

        NotificationManager nm =
                (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);

        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID,
                    ctx.getString(R.string.app_name),
                    NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false);
            ch.enableLights(false);
            ch.enableVibration(false);
            ch.setSound(null, null);
            nm.createNotificationChannel(ch);
            builder = new Notification.Builder(ctx, CHANNEL_ID);
        } else {
            builder = new Notification.Builder(ctx);
        }

        Intent i = new Intent(ctx, Main.class);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);

        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) piFlags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getActivity(ctx, 0, i, piFlags);

        builder.setSmallIcon(R.drawable.ic_notice)
                .setContentTitle(title)
                .setContentText(msg)
                .setContentIntent(pi)
                .setOngoing(true)
                .setShowWhen(true)
                .setWhen(System.currentTimeMillis());

        nm.notify(NOTIFY_ID, builder.build());
    }

    /** 把第 2 行到第 7 行的非空值用换行拼成一段正文。 */
    public static String joinBody(String[] lines) {
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i < lines.length; i++) {
            String s = lines[i] == null ? "" : lines[i].trim();
            if (s.length() == 0) continue;
            if (sb.length() > 0) sb.append('\n');
            sb.append(s);
        }
        return sb.toString();
    }
}
