package com.olro.expenses;

import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RectF;
import android.graphics.Typeface;

/** Draws the widget as one picture: dark rounded background, neon digits and the two side labels. */
final class NeonRenderer {
    static final int W = 720;
    static final int H = 200;

    private static final float[][] P0 = {{.3f, .05f}, {.52f, .12f}, {.58f, .35f}, {.58f, .65f}, {.52f, .88f}, {.3f, .95f}, {.08f, .88f}, {.02f, .65f}, {.02f, .35f}, {.08f, .12f}, {.3f, .05f}};
    private static final float[][] P1 = {{.12f, .22f}, {.32f, .06f}, {.32f, .95f}};
    private static final float[][] P2 = {{.04f, .22f}, {.14f, .08f}, {.3f, .04f}, {.46f, .08f}, {.55f, .22f}, {.5f, .4f}, {.04f, .95f}, {.58f, .95f}};
    private static final float[][] P3 = {{.05f, .12f}, {.2f, .05f}, {.4f, .05f}, {.54f, .15f}, {.52f, .32f}, {.35f, .46f}, {.54f, .6f}, {.58f, .76f}, {.5f, .9f}, {.3f, .96f}, {.1f, .9f}, {.03f, .8f}};
    private static final float[][] P4 = {{.46f, .95f}, {.46f, .05f}, {.03f, .66f}, {.6f, .66f}};
    private static final float[][] P5 = {{.54f, .05f}, {.12f, .05f}, {.08f, .48f}, {.28f, .42f}, {.46f, .46f}, {.56f, .6f}, {.58f, .76f}, {.5f, .9f}, {.3f, .96f}, {.1f, .9f}, {.03f, .8f}};
    private static final float[][] P6 = {{.5f, .08f}, {.3f, .04f}, {.12f, .14f}, {.04f, .4f}, {.03f, .7f}, {.1f, .9f}, {.3f, .96f}, {.5f, .9f}, {.58f, .74f}, {.5f, .56f}, {.3f, .5f}, {.1f, .58f}, {.04f, .7f}};
    private static final float[][] P7 = {{.04f, .05f}, {.58f, .05f}, {.22f, .95f}};
    private static final float[][] P8 = {{.3f, .5f}, {.12f, .42f}, {.1f, .25f}, {.18f, .1f}, {.3f, .04f}, {.42f, .1f}, {.5f, .25f}, {.48f, .42f}, {.3f, .5f}, {.08f, .6f}, {.02f, .78f}, {.1f, .92f}, {.3f, .96f}, {.5f, .92f}, {.58f, .78f}, {.52f, .6f}, {.3f, .5f}};
    private static final float[][] MINUS = {{.05f, .5f}, {.55f, .5f}};

    private NeonRenderer() {
    }

    private static float[][] glyph(char ch) {
        switch (ch) {
            case '0': return P0;
            case '1': return P1;
            case '2': return P2;
            case '3': return P3;
            case '4': return P4;
            case '5': return P5;
            case '6': return P6;
            case '7': return P7;
            case '8': return P8;
            case '9': {
                float[][] r = new float[P6.length][2];
                for (int i = 0; i < P6.length; i++) {
                    r[i][0] = .6f - P6[i][0];
                    r[i][1] = 1f - P6[i][1];
                }
                return r;
            }
            case '-': return MINUS;
            default: return null;
        }
    }

    private static Path build(float[][] pts, float ox, float oy, float w, float h) {
        Path p = new Path();
        float[] x = new float[pts.length];
        float[] y = new float[pts.length];
        for (int i = 0; i < pts.length; i++) {
            x[i] = ox + pts[i][0] / .6f * w;
            y[i] = oy + pts[i][1] * h;
        }
        p.moveTo(x[0], y[0]);
        for (int i = 1; i < pts.length - 1; i++) {
            float mx = (x[i] + x[i + 1]) / 2f;
            float my = (y[i] + y[i + 1]) / 2f;
            p.quadTo(x[i], y[i], mx, my);
        }
        p.lineTo(x[pts.length - 1], y[pts.length - 1]);
        return p;
    }

    private static Paint stroke(int color, float width, float blur) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(color);
        p.setStrokeWidth(width);
        if (blur > 0) p.setMaskFilter(new BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL));
        return p;
    }

    private static String format(double v) {
        double r = Math.round(v * 100d) / 100d;
        String s = String.format(java.util.Locale.US, "%.2f", Math.abs(r));
        if (r < 0) s = "-" + s;
        return s;
    }

    /**
     * @param spark position (0..1) of the travelling light, or a negative number for none
     */
    static Bitmap render(double value, int rgb, int alphaPct, float spark) {
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor((Math.round(alphaPct * 2.55f) << 24) | (rgb & 0xFFFFFF));
        c.drawRoundRect(new RectF(0, 0, W, H), 40, 40, bg);

        String s = format(value);
        int digits = 0;
        int dots = 0;
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) == '.') dots++;
            else digits++;
        }
        float area = W - 90f;
        float dw = Math.min(84f, area / (digits * 1.28f + dots * 0.5f));
        float dh = Math.min(H * 0.72f, dw * 2.5f);
        float gap = dw * 0.28f;
        float total = digits * dw + (digits - 1) * gap + dots * (dw * 0.5f - gap);
        float x = (W - total) / 2f;
        float y = (H - dh) / 2f;

        Paint outer = stroke(0x8CFF281E, dh * 0.10f, dh * 0.12f);
        Paint mid = stroke(0xFFFF3B2F, dh * 0.055f, dh * 0.03f);
        Paint core = stroke(0xFFFFB199, dh * 0.02f, 0);
        Paint light = stroke(0xFFFFF7F2, dh * 0.035f, dh * 0.02f);

        int idx = 0;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '.') {
                Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
                dot.setColor(0xFFFF5A48);
                dot.setMaskFilter(new BlurMaskFilter(dh * 0.06f, BlurMaskFilter.Blur.NORMAL));
                c.drawCircle(x + dw * 0.08f, y + dh * 0.95f, dh * 0.055f, dot);
                Paint dot2 = new Paint(Paint.ANTI_ALIAS_FLAG);
                dot2.setColor(0xFFFFB199);
                c.drawCircle(x + dw * 0.08f, y + dh * 0.95f, dh * 0.03f, dot2);
                x += dw * 0.5f - gap;
                continue;
            }
            float[][] g = glyph(ch);
            if (g == null) continue;
            Path p = build(g, x, y, dw, dh);
            c.drawPath(p, outer);
            c.drawPath(p, mid);
            c.drawPath(p, core);
            if (spark >= 0f) {
                PathMeasure pm = new PathMeasure(p, false);
                float len = pm.getLength();
                float seg = len * 0.16f;
                float st = ((spark + idx * 0.17f) % 1f) * len;
                Path part = new Path();
                pm.getSegment(st, Math.min(len, st + seg), part, true);
                if (st + seg > len) pm.getSegment(0, st + seg - len, part, true);
                c.drawPath(part, light);
            }
            idx++;
            x += dw + gap;
        }
        return bmp;
    }

    /** A small neon button (label only) for the add-expense / add-income widgets. */
    static Bitmap renderButton(String text, int rgb, int alphaPct) {
        int bw = 360;
        Bitmap bmp = Bitmap.createBitmap(bw, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor((Math.round(alphaPct * 2.55f) << 24) | (rgb & 0xFFFFFF));
        c.drawRoundRect(new RectF(0, 0, bw, H), 40, 40, bg);
        Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow.setTypeface(Typeface.DEFAULT_BOLD);
        glow.setTextAlign(Paint.Align.CENTER);
        float size = 84f;
        glow.setTextSize(size);
        while (glow.measureText(text) > bw - 60 && size > 30) {
            size -= 4;
            glow.setTextSize(size);
        }
        glow.setColor(0xFFFF3B2F);
        glow.setShadowLayer(26, 0, 0, 0xFFFF1A1A);
        float ty = H / 2f + size * 0.34f;
        c.drawText(text, bw / 2f, ty, glow);
        glow.setShadowLayer(10, 0, 0, 0xFFFF1A1A);
        glow.setColor(0xFFFF5A48);
        c.drawText(text, bw / 2f, ty, glow);
        return bmp;
    }
}
