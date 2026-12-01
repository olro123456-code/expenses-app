package com.olro.expenses;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.widget.RemoteViews;

/** Home-screen widget that shows the account balance as neon digits. */
public class BalanceWidget extends AppWidgetProvider {

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        push(context, WidgetStore.getBalance(context), -1f);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (intent != null && Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction())) {
            push(context, WidgetStore.getBalance(context), -1f);
            ButtonWidget.pushAll(context);
        }
    }

    private static PendingIntent open(Context c, String go, int code) {
        Intent i = new Intent(c, MainActivity.class);
        i.putExtra("go", go);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(c, code, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Draws the widget with the given value; spark below zero means no moving light. */
    static void push(Context c, double value, float spark) {
        try {
            Context app = c.getApplicationContext();
            AppWidgetManager m = AppWidgetManager.getInstance(app);
            ComponentName cn = new ComponentName(app, BalanceWidget.class);
            int[] ids = m.getAppWidgetIds(cn);
            if (ids == null || ids.length == 0) return;
            Bitmap b = NeonRenderer.render(value, WidgetStore.getColor(app), WidgetStore.getAlpha(app), spark);
            RemoteViews v = new RemoteViews(app.getPackageName(), R.layout.widget_balance);
            v.setImageViewBitmap(R.id.wimg, b);
            v.setOnClickPendingIntent(R.id.wm, open(app, "home", 2));
            m.updateAppWidget(cn, v);
        } catch (Throwable ignored) {
        }
    }
}
