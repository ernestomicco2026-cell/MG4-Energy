package com.mg4.energia;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;

/**
 * Palette MG4 (fissa, da ui/Theme.java del launcher SWI68: nessun colore nuovo) e primitive di disegno delle schermate
 * (pannelli, chip, interruttori, barre, icone), come nelle bozze approvate. Coordinate in px della schermata 1920×720.
 */
final class Ui {
    final boolean day;
    final int bg, panel, chip, track, text, sub, glow, shadow, battery, warm, warmBg, overlay;

    Ui(boolean day) {
        this.day = day;
        if (day) {
            bg = 0xFFE6E8EB; panel = 0xFFFFFFFF; chip = 0xFFF1F3F5; track = 0xFFE1E4E8; text = 0xFF111318; sub = 0xFF555C66;
            glow = 0xFFC9D3E0; overlay = 0xEBFFFFFF; shadow = 0x1A000000; battery = 0xFF1E9E5A; warm = 0xFFFF7A3D; warmBg = 0xFFFFF1EA;
        } else {
            bg = 0xFF0A0B0D; panel = 0xFF15171B; chip = 0xFF1E2126; track = 0xFF262A30; text = 0xFFF2F3F5; sub = 0xFF9BA1A9;
            glow = 0xFF1F2A3A; overlay = 0xEB15171B; shadow = 0x8C000000; battery = 0xFF34C77B; warm = 0xFFFF7A3D; warmBg = 0xFF2E241F;
        }
    }

    static final Typeface REG = Typeface.create("sans-serif", Typeface.NORMAL);
    static final Typeface MED = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    static final Typeface BOLD = Typeface.create("sans-serif", Typeface.BOLD);

    Canvas c;
    final Paint f = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    void panel(float l, float tp, float rt, float b) {
        f.setStyle(Paint.Style.FILL);
        f.setColor(shadow);
        r.set(l, tp + 4, rt, b + 6);
        c.drawRoundRect(r, 28, 28, f);
        f.setColor(panel);
        r.set(l, tp, rt, b);
        c.drawRoundRect(r, 28, 28, f);
    }

    void rect(float l, float tp, float rt, float b, float rad, int color) {
        f.setStyle(Paint.Style.FILL);
        f.setColor(color);
        r.set(l, tp, rt, b);
        c.drawRoundRect(r, rad, rad, f);
    }

    void line(float l, float y, float rt, int color) {
        f.setStyle(Paint.Style.FILL);
        f.setColor(color);
        c.drawRect(l, y - 1, rt, y + 1, f);
    }

    float text(String s, float x, float y, float size, int color, Typeface tf) {
        prep(size, color, tf, Paint.Align.LEFT);
        c.drawText(s, x, y, t);
        return t.measureText(s);
    }

    void textC(String s, float cx, float y, float size, int color, Typeface tf) {
        prep(size, color, tf, Paint.Align.CENTER);
        c.drawText(s, cx, y, t);
    }

    void textR(String s, float rx, float y, float size, int color, Typeface tf) {
        prep(size, color, tf, Paint.Align.RIGHT);
        c.drawText(s, rx, y, t);
    }

    /** Testo che non supera la larghezza (rimpicciolito fino a 0,7 e poi tagliato). */
    float textFit(String s, float x, float y, float size, float maxW, int color, Typeface tf) {
        float sz = size;
        while (sz > size * 0.7f && width(s, sz, tf) > maxW) sz -= 1;
        String out = s;
        while (out.length() > 2 && width(out, sz, tf) > maxW) out = out.substring(0, out.length() - 2) + "…";
        return text(out, x, y, sz, color, tf);
    }

    /** Testo su più righe (a capo sulle parole); restituisce la y dopo l'ultima riga. */
    float wrap(String s, float x, float y, float size, float maxW, float lineH, int color, Typeface tf) {
        String[] words = s.split(" ");
        StringBuilder row = new StringBuilder();
        for (String w : words) {
            String next = row.length() == 0 ? w : row + " " + w;
            if (width(next, size, tf) > maxW && row.length() > 0) {
                text(row.toString(), x, y, size, color, tf);
                y += lineH;
                row = new StringBuilder(w);
            } else {
                row = new StringBuilder(next);
            }
        }
        if (row.length() > 0) {
            text(row.toString(), x, y, size, color, tf);
            y += lineH;
        }
        return y;
    }

    private void prep(float size, int color, Typeface tf, Paint.Align a) {
        t.setTextSize(size);
        t.setColor(color);
        t.setTypeface(tf);
        t.setTextAlign(a);
    }

    float width(String s, float size, Typeface tf) {
        t.setTextSize(size);
        t.setTypeface(tf);
        return t.measureText(s);
    }

    /** Chip: selezionato = sfondo testo e scritta pannello (accento = testo). enabled=false: scritta attenuata. */
    void chip(String s, float l, float tp, float w, float h, boolean sel, boolean enabled) {
        rect(l, tp, l + w, tp + h, h / 2, sel ? (enabled ? text : sub) : chip);
        int col = sel ? panel : enabled ? text : sub;
        float size = 28;
        while (size > 18 && width(s, size, MED) > w - 24) size -= 1;
        textC(s, l + w / 2, tp + h / 2 + size * 0.36f, size, col, MED);
    }

    void button(String s, float l, float tp, float w, float h, boolean filled, boolean enabled) {
        float size = 30;
        while (size > 20 && width(s, size, BOLD) > w - 32) size -= 1;
        if (filled) {
            rect(l, tp, l + w, tp + h, h / 2, enabled ? text : track);
            textC(s, l + w / 2, tp + h / 2 + size * 0.36f, size, enabled ? panel : sub, BOLD);
        } else {
            rect(l, tp, l + w, tp + h, h / 2, chip);
            textC(s, l + w / 2, tp + h / 2 + size * 0.36f, size, enabled ? text : sub, BOLD);
        }
    }

    void toggle(float l, float tp, boolean on, boolean enabled) {
        rect(l, tp, l + 88, tp + 48, 24, on ? (enabled ? text : sub) : track);
        f.setColor(on ? panel : 0xFFFFFFFF);
        c.drawCircle(on ? l + 64 : l + 24, tp + 24, 19, f);
    }

    /** Barra: riempimento fino a value, segno sul limite (mark) con l'etichetta, tacche ogni step. */
    void slider(float l, float tp, float rt, int min, int max, float value, int mark, int fill, int step, String markLabel, boolean enabled) {
        float h = 20;
        rect(l, tp, rt, tp + h, h / 2, track);
        if (!Float.isNaN(value) && value > min) {
            float xv = l + (rt - l) * (Math.min(value, max) - min) / (max - min);
            rect(l, tp, xv, tp + h, h / 2, fill);
        }
        if (mark >= min && mark <= max) {
            float xm = l + (rt - l) * (mark - min) / (float) (max - min);
            int col = enabled ? text : sub;
            f.setColor(col);
            c.drawCircle(xm, tp + h / 2, 22, f);
            f.setColor(panel);
            c.drawCircle(xm, tp + h / 2, 12, f);
            float w = Math.max(104, width(markLabel, 26, BOLD) + 32);
            rect(xm - w / 2, tp - 70, xm + w / 2, tp - 30, 20, col);
            textC(markLabel, xm, tp - 40, 26, panel, BOLD);
        }
        for (int v = min; v <= max; v += step) {
            float x = l + (rt - l) * (v - min) / (float) (max - min);
            textC(String.valueOf(v), x, tp + h + 40, 22, sub, REG);
        }
    }

    void bitmap(Bitmap b, float l, float tp, float w, float h) {
        if (b == null || b.isRecycled()) return;
        r.set(l, tp, l + w, tp + h);
        c.drawBitmap(b, null, r, new Paint(Paint.FILTER_BITMAP_FLAG));
    }

    void dashed(float x1, float y1, float x2, float y2, int color) {
        Paint d = new Paint(Paint.ANTI_ALIAS_FLAG);
        d.setColor(color);
        d.setStrokeWidth(3);
        d.setStyle(Paint.Style.STROKE);
        d.setPathEffect(new DashPathEffect(new float[]{12, 10}, 0));
        c.drawLine(x1, y1, x2, y2, d);
    }

    void polyline(float[] xs, float[] ys, int color, float width) {
        if (xs.length < 2) return;
        Path p = new Path();
        p.moveTo(xs[0], ys[0]);
        for (int k = 1; k < xs.length; k++) p.lineTo(xs[k], ys[k]);
        Paint s = new Paint(Paint.ANTI_ALIAS_FLAG);
        s.setStyle(Paint.Style.STROKE);
        s.setStrokeWidth(width);
        s.setColor(color);
        s.setStrokeJoin(Paint.Join.ROUND);
        s.setStrokeCap(Paint.Cap.ROUND);
        c.drawPath(p, s);
    }

    // ---- icone semplici (tratto) ---------------------------------------------------------------------------------

    private Paint ink(int color) {
        Paint s = new Paint(Paint.ANTI_ALIAS_FLAG);
        s.setColor(color);
        s.setStyle(Paint.Style.STROKE);
        s.setStrokeWidth(5);
        s.setStrokeCap(Paint.Cap.ROUND);
        s.setStrokeJoin(Paint.Join.ROUND);
        return s;
    }

    void icon(String name, float cx, float cy, int color) {
        Paint s = ink(color);
        Path pa = new Path();
        switch (name) {
            case "bolt":
                pa.moveTo(cx + 6, cy - 26); pa.lineTo(cx - 14, cy + 4); pa.lineTo(cx + 2, cy + 4);
                pa.lineTo(cx - 6, cy + 26); pa.lineTo(cx + 14, cy - 4); pa.lineTo(cx - 2, cy - 4); pa.close();
                c.drawPath(pa, s);
                break;
            case "clock":
                c.drawCircle(cx, cy, 24, s);
                c.drawLine(cx, cy, cx, cy - 14, s);
                c.drawLine(cx, cy, cx + 11, cy + 6, s);
                break;
            case "chart":
                c.drawLine(cx - 24, cy + 24, cx + 24, cy + 24, s);
                c.drawLine(cx - 14, cy + 24, cx - 14, cy + 2, s);
                c.drawLine(cx, cy + 24, cx, cy - 18, s);
                c.drawLine(cx + 14, cy + 24, cx + 14, cy - 6, s);
                break;
            case "plug":
                r.set(cx - 16, cy - 8, cx + 16, cy + 14);
                c.drawRoundRect(r, 6, 6, s);
                c.drawLine(cx - 8, cy - 8, cx - 8, cy - 22, s);
                c.drawLine(cx + 8, cy - 8, cx + 8, cy - 22, s);
                c.drawLine(cx, cy + 14, cx, cy + 26, s);
                break;
            case "gear":
                c.drawCircle(cx, cy, 10, s);
                for (int i = 0; i < 8; i++) {
                    double a = Math.PI * i / 4;
                    c.drawLine(cx + (float) (16 * Math.cos(a)), cy + (float) (16 * Math.sin(a)),
                            cx + (float) (25 * Math.cos(a)), cy + (float) (25 * Math.sin(a)), s);
                }
                c.drawCircle(cx, cy, 17, s);
                break;
            case "heat":
                for (int i = -1; i <= 1; i++) {
                    float x = cx + i * 14;
                    pa.reset();
                    pa.moveTo(x, cy + 22);
                    pa.cubicTo(x - 10, cy + 8, x + 10, cy - 6, x, cy - 22);
                    c.drawPath(pa, s);
                }
                break;
            case "close":
                c.drawLine(cx - 14, cy - 14, cx + 14, cy + 14, s);
                c.drawLine(cx + 14, cy - 14, cx - 14, cy + 14, s);
                break;
            default:
                break;
        }
    }
}
