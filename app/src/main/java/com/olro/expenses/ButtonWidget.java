package com.olro.expenses;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.widget.RemoteViews;

/** Base for the optional one-button widgets (add expense / add income). */
public class ButtonWidget extends AppWidgetProvider {

    static void push(Context c, Class<?> cls, String label, String go, int code) {
        try {
            Context app = c.getApplicationContext();
            AppWidgetManager m = AppWidgetManager.getInstance(app);
            ComponentName cn = new ComponentName(app, cls);
            int[] ids = m.getAppWidgetIds(cn);
            if (ids == null || ids.length == 0) return;
            Bitmap b = NeonRenderer.renderButton(label, WidgetStore.getColor(app), WidgetStore.getAlpha(app));
            RemoteViews v = new RemoteViews(app.getPackageName(), R.layout.widget_balance);
            v.setImageViewBitmap(R.id.wimg, b);
            Intent i = new Intent(app, MainActivity.class);
            i.putExtra("go", go);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            v.setOnClickPendingIntent(R.id.wm, PendingIntent.getActivity(app, code, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
            m.updateAppWidget(cn, v);
        } catch (Throwable ignored) {
        }
    }

    static void pushAll(Context c) {
        push(c, ExpenseWidget.class, "\u05D4\u05D5\u05E6\u05D0\u05D4", "expense", 11);
        push(c, IncomeWidget.class, "\u05D4\u05DB\u05E0\u05E1\u05D4", "income", 12);
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        pushAll(context);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (intent != null && Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction())) pushAll(context);
    }
}
