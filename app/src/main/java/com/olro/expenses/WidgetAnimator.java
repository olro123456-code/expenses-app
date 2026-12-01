package com.olro.expenses;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

/** Counts the widget number from the old balance to the new one, with the light running only during the count. */
final class WidgetAnimator {
    private static final Handler H = new Handler(Looper.getMainLooper());
    private static Runnable running;

    private WidgetAnimator() {
    }

    /** Sets a new balance: counts to it if it changed, otherwise just redraws. */
    static void update(final Context ctx, final double to) {
        final Context app = ctx.getApplicationContext();
        H.post(new Runnable() {
            @Override
            public void run() {
                boolean had = WidgetStore.hasBalance(app);
                final double from = WidgetStore.getBalance(app);
                WidgetStore.setBalance(app, to);
                if (!had || Math.abs(from - to) < 0.005) {
                    stop();
                    BalanceWidget.push(app, to, -1f);
                    return;
                }
                start(app, from, to);
            }
        });
    }

    /** Redraws with the stored balance (used when the colour changes). */
    static void redraw(Context ctx) {
        final Context app = ctx.getApplicationContext();
        H.post(new Runnable() {
            @Override
            public void run() {
                stop();
                BalanceWidget.push(app, WidgetStore.getBalance(app), -1f);
                ButtonWidget.pushAll(app);
            }
        });
    }

    private static void stop() {
        if (running != null) {
            H.removeCallbacks(running);
            running = null;
        }
    }

    private static void start(final Context app, final double from, final double to) {
        stop();
        final long t0 = SystemClock.uptimeMillis();
        final long dur = 1400;
        running = new Runnable() {
            @Override
            public void run() {
                long el = SystemClock.uptimeMillis() - t0;
                if (el >= dur) {
                    running = null;
                    BalanceWidget.push(app, to, -1f);
                    return;
                }
                double p = (double) el / dur;
                double e = 1 - Math.pow(1 - p, 3);
                double v = from + (to - from) * e;
                BalanceWidget.push(app, v, (float) ((el % 700) / 700.0));
                H.postDelayed(this, 70);
            }
        };
        H.post(running);
    }
}
