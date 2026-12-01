package com.olro.expenses;

import android.content.Context;
import android.content.SharedPreferences;

/** Small storage for the home-screen widget. */
final class WidgetStore {
    private static final String FILE = "WidgetStore";

    private WidgetStore() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    static boolean hasBalance(Context c) {
        return sp(c).contains("bal");
    }

    static double getBalance(Context c) {
        try {
            return Double.parseDouble(sp(c).getString("bal", "0"));
        } catch (Exception e) {
            return 0;
        }
    }

    static void setBalance(Context c, double v) {
        sp(c).edit().putString("bal", String.valueOf(v)).apply();
    }

    static int getColor(Context c) {
        return sp(c).getInt("color", 0x0A0A10);
    }

    static int getAlpha(Context c) {
        return sp(c).getInt("alpha", 62);
    }

    static void setStyle(Context c, int rgb, int alphaPct) {
        sp(c).edit().putInt("color", rgb & 0xFFFFFF).putInt("alpha", Math.max(0, Math.min(100, alphaPct))).apply();
    }
}
