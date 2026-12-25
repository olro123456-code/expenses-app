package com.olro.expenses;

import android.app.Notification;
import android.app.PendingIntent;
import android.content.pm.ApplicationInfo;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

public class NotifService extends NotificationListenerService {

    /** Tap-actions of recent notifications, so the app can jump to the original message. */
    private static final java.util.LinkedHashMap<String, PendingIntent> TAPS = new java.util.LinkedHashMap<String, PendingIntent>();

    static synchronized void remember(String pkg, long when, PendingIntent pi) {
        if (pi == null) return;
        TAPS.put(pkg + "|" + when, pi);
        while (TAPS.size() > 80) {
            String first = TAPS.keySet().iterator().next();
            TAPS.remove(first);
        }
    }

    static synchronized PendingIntent find(String pkg, long when) {
        return TAPS.get(pkg + "|" + when);
    }

    private static boolean blocked(String pkg) {
        return pkg.equals("android")
                || pkg.startsWith("com.anthropic")
                || pkg.startsWith("com.android.systemui")
                || pkg.startsWith("com.whatsapp")
                || pkg.startsWith("org.telegram")
                || pkg.startsWith("com.facebook")
                || pkg.startsWith("com.instagram")
                || pkg.equals("com.google.android.youtube")
                || pkg.equals("com.google.android.gm")
                || pkg.equals("com.google.android.apps.maps");
    }

    private static String str(CharSequence c) {
        return c == null ? "" : c.toString().trim();
    }

    private static String newestMessage(Bundle e) {
        try {
            android.os.Parcelable[] msgs = e.getParcelableArray(Notification.EXTRA_MESSAGES);
            if (msgs == null || msgs.length == 0) return "";
            String best = "";
            long bestTime = Long.MIN_VALUE;
            for (android.os.Parcelable p : msgs) {
                if (!(p instanceof Bundle)) continue;
                Bundle m = (Bundle) p;
                String t = str(m.getCharSequence("text"));
                long when = m.getLong("time", 0L);
                if (!t.isEmpty() && when >= bestTime) {
                    best = t;
                    bestTime = when;
                }
            }
            return best;
        } catch (Exception ignored) {
            return "";
        }
    }

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        BgRunner.kick(this);
    }

    /** If the system unbinds the listener (memory, battery), ask to be connected again. */
    @Override
    public void onListenerDisconnected() {
        super.onListenerDisconnected();
        try {
            requestRebind(new android.content.ComponentName(this, NotifService.class));
        } catch (Exception ignored) {
        }
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        try {
            String pkg = sbn.getPackageName();
            if (pkg == null || pkg.equals(getPackageName()) || blocked(pkg)) return;
            Notification n = sbn.getNotification();
            if (n == null) return;
            if ((n.flags & Notification.FLAG_ONGOING_EVENT) != 0) return;
            if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
            Bundle e = n.extras;
            if (e == null) return;
            String title = str(e.getCharSequence(Notification.EXTRA_TITLE));
            String text = str(e.getCharSequence(Notification.EXTRA_TEXT));
            String big = str(e.getCharSequence(Notification.EXTRA_BIG_TEXT));
            // SMS apps group messages: the text can be "2 new messages" and the real
            // message sits in the message list. Take the newest one in that case.
            if (!text.matches("(?s).*\\d.*")) {
                String last = newestMessage(e);
                if (!last.isEmpty()) text = last;
            }
            StringBuilder sb = new StringBuilder();
            if (!title.isEmpty()) sb.append(title).append('\n');
            if (!text.isEmpty()) sb.append(text);
            if (!big.isEmpty() && !big.equals(text)) sb.append('\n').append(big);
            String all = sb.toString().trim();
            if (all.length() < 5) return;
            String app = pkg;
            try {
                @SuppressWarnings("deprecation")
                ApplicationInfo ai = (ApplicationInfo) e.getParcelable("android.appInfo");
                if (ai != null) {
                    CharSequence lbl = ai.loadLabel(getPackageManager());
                    if (lbl != null && lbl.length() > 0) app = lbl.toString();
                }
            } catch (Exception ignored2) {
            }
            // Claude's own chat app talks about money but never charges anything
            if (app.trim().equalsIgnoreCase("Claude")) return;
            remember(pkg, sbn.getPostTime(), n.contentIntent);
            NotifQueue.put(this, pkg, app, title, all, sbn.getPostTime());
            BgRunner.kick(this);
        } catch (Exception ignored) {
        }
    }
}
