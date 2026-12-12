package com.olro.expenses;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

/** The short "recorded" notification after a payment was added in the background. */
final class Notifier {
    private static final String CH = "recorded";
    private static int next = 1000;

    private Notifier() {
    }

    static boolean allowed(Context c) {
        try {
            if (Build.VERSION.SDK_INT >= 33
                    && c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            return nm != null && nm.areNotificationsEnabled();
        } catch (Exception e) {
            return false;
        }
    }

    static void added(Context ctx, String text) {
        try {
            if (text == null || text.trim().isEmpty() || !allowed(ctx)) return;
            Context c = ctx.getApplicationContext();
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            if (nm.getNotificationChannel(CH) == null) {
                NotificationChannel ch = new NotificationChannel(CH, c.getString(R.string.app_name), NotificationManager.IMPORTANCE_LOW);
                nm.createNotificationChannel(ch);
            }
            Intent open = new Intent(c, MainActivity.class);
            open.putExtra("go", "home");
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent pi = PendingIntent.getActivity(c, 0, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            String t = text.length() > 300 ? text.substring(0, 300) : text;
            Notification n = new Notification.Builder(c, CH)
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle(c.getString(R.string.app_name))
                    .setContentText(t)
                    .setStyle(new Notification.BigTextStyle().bigText(t))
                    .setContentIntent(pi)
                    .setAutoCancel(true)
                    .build();
            nm.notify(next++, n);
        } catch (Exception ignored) {
        }
    }
}
