// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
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

    /** 0.2.0: rosso per le azioni che cancellano (Disinstalla, Cancella), Confirm.DANGER del launcher SWI68. */
    static final int DANGER = 0xFFE5484D;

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
    /** Come il launcher MG4: niente grassetto, i titoli sono medium e i numeri grandi light. */
    static final Typeface LIGHT = Typeface.create("sans-serif-light", Typeface.NORMAL);
    static final Typeface BOLD = MED;

    Canvas c;
    final Paint f = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    void panel(float l, float tp, float rt, float b) {
        panel(l, tp, rt, b, panel);
    }

    /** Riquadro con un colore preciso (solo per il riquadro dell'animazione: il bordo vero delle clip). */
    void panel(float l, float tp, float rt, float b, int color) {
        f.setStyle(Paint.Style.FILL);
        f.setColor(shadow);
        r.set(l, tp + 4, rt, b + 6);
        c.drawRoundRect(r, 28, 28, f);
        f.setColor(color);
        r.set(l, tp, rt, b);
        c.drawRoundRect(r, 28, 28, f);
    }

    void rect(float l, float tp, float rt, float b, float rad, int color) {
        f.setStyle(Paint.Style.FILL);
        f.setColor(color);
        r.set(l, tp, rt, b);
        c.drawRoundRect(r, rad, rad, f);
    }

    void circle(float cx, float cy, float rad, int color) {
        f.setStyle(Paint.Style.FILL);
        f.setColor(color);
        c.drawCircle(cx, cy, rad, f);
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

    /** Numeri e valori grandi (da 44 px in su) in light, come «278 km» e l'orologio del launcher. */
    private static Typeface face(float size, Typeface tf) {
        return size >= 44 && tf != REG ? LIGHT : tf;
    }

    private void prep(float size, int color, Typeface tf, Paint.Align a) {
        t.setTextSize(size);
        t.setColor(color);
        t.setTypeface(face(size, tf));
        t.setTextAlign(a);
    }

    float width(String s, float size, Typeface tf) {
        t.setTextSize(size);
        t.setTypeface(face(size, tf));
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

    /** 0.2.0: pulsante pieno rosso (conferma di Disinstalla e Cancella). */
    void dangerButton(String s, float l, float tp, float w, float h) {
        float size = 30;
        while (size > 20 && width(s, size, BOLD) > w - 32) size -= 1;
        rect(l, tp, l + w, tp + h, h / 2, DANGER);
        textC(s, l + w / 2, tp + h / 2 + size * 0.36f, size, 0xFFFFFFFF, BOLD);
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

    /**
     * Bottone di scelta come nelle impostazioni del launcher: angoli arrotondati, scelto = pieno scuro (chiaro di notte),
     * gli altri del colore del riquadro. danger = pieno rosso DANGER (Disinstalla, Cancella; 0.2.0).
     */
    void choice(String s, float l, float tp, float w, float h, boolean sel, boolean enabled, boolean danger) {
        rect(l, tp, l + w, tp + h, 14, sel ? (enabled ? text : sub) : panel);
        if (danger && enabled && !sel) {   // 0.2.0: pieno rosso con il testo bianco, come nel launcher
            rect(l, tp, l + w, tp + h, 14, DANGER);
            float sz = 24;
            while (sz > 16 && width(s, sz, REG) > w - 24) sz -= 1;
            textC(s, l + w / 2, tp + h / 2 + sz * 0.36f, sz, 0xFFFFFFFF, MED);
            return;
        }
        int col = sel ? panel : !enabled ? sub : text;
        float size = 24;
        while (size > 16 && width(s, size, REG) > w - 24) size -= 1;
        textC(s, l + w / 2, tp + h / 2 + size * 0.36f, size, col, REG);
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

    /** Contesto per le icone (impostato dalla schermata). */
    static android.content.Context res;
    private static final java.util.Map<String, android.graphics.drawable.Drawable> icons = new java.util.HashMap<>();

    /**
     * Icone vettoriali dello stesso disegno del launcher MG4 (stessi file ic_*.xml: 24×24, contorno 1.8, estremità
     * arrotondate), colorate con la palette. size = lato in px (di serie 48).
     */
    void icon(String name, float cx, float cy, int color) {
        icon(name, cx, cy, 48, color);
    }

    void icon(String name, float cx, float cy, float size, int color) {
        android.graphics.drawable.Drawable d = drawable(name);
        if (d == null) return;
        int h = Math.round(size / 2);
        draw(d, Math.round(cx) - h, Math.round(cy) - h, Math.round(cx) + h, Math.round(cy) + h, color);
    }

    /** 0.1.7: icona in un riquadro w×h (come icon() di MG4 Clima, per la X di chiusura). */
    void iconBox(String name, float l, float tp, float w, float h, int color) {
        android.graphics.drawable.Drawable d = drawable(name);
        if (d != null) draw(d, Math.round(l), Math.round(tp), Math.round(l + w), Math.round(tp + h), color);
    }

    private static android.graphics.drawable.Drawable drawable(String name) {
        if (res == null) return null;
        android.graphics.drawable.Drawable d = icons.get(name);
        if (d != null) return d;
        int id = id(name);
        if (id == 0) return null;
        try {
            d = res.getDrawable(id).mutate();
        } catch (Throwable e) {
            return null;
        }
        icons.put(name, d);
        return d;
    }

    /** Risorsa del disegno di un'icona (0 = nome sconosciuto). */
    private static int id(String name) {
        int id;
        switch (name) {
            case "bolt": id = R.drawable.ic_bolt; break;
            case "clock": id = R.drawable.ic_clock; break;
            case "chart": id = R.drawable.ic_chart; break;
            case "plug": id = R.drawable.ic_plug; break;
            case "gear": id = R.drawable.ic_gear; break;
            case "heat": id = R.drawable.ic_thermo; break;
            case "close": id = R.drawable.ic_close; break;
            case "check": id = R.drawable.ic_check; break;
            case "info": id = R.drawable.ic_info; break;
            case "palette": id = R.drawable.ic_palette; break;
            case "swap": id = R.drawable.ic_swap; break;
            case "x": id = R.drawable.ic_x; break;
            case "link": id = R.drawable.ic_link; break;   // 0.2.6: sezione Collegamenti
            case "bars": id = R.drawable.ic_bars; break;   // 0.1.8: scheda Statistiche   // 0.1.7: la X di MG4 Clima (tratto più spesso)
            default: return 0;
        }
        return id;
    }

    // ---- 0.2.4: regola delle icone col tema (verifica.icone) -------------------------------------------------------

    /** Icone disegnate con un colore della palette del tema in uso e con un colore fisso (da quando l'app è partita). */
    static final java.util.concurrent.atomic.AtomicInteger iconsTheme = new java.util.concurrent.atomic.AtomicInteger(),
            iconsFixed = new java.util.concurrent.atomic.AtomicInteger();
    /** Nome dell'ultima icona disegnata con un colore fuori dalla palette (null = nessuna). */
    static volatile String iconFixedName;

    /** Nome del colore nella palette del tema in uso ("chip", "sub", "text"...), "altro" se non è della palette. */
    String name(int color) {
        if (color == chip) return "chip";
        if (color == sub) return "sub";
        if (color == text) return "text";
        if (color == panel) return "panel";
        if (color == bg) return "bg";
        if (color == track) return "track";
        if (color == battery) return "battery";
        if (color == warm) return "warm";
        if (color == glow) return "glow";
        if (color == DANGER) return "danger";
        return "altro";
    }

    /** Viewport del disegno di un'icona (24 = icone del launcher, 40 = X di MG4 Clima); -1 se non si carica. */
    static int viewport(String name) {
        // un disegno nuovo, non quello della cache: la verifica gira fuori dal thread della schermata
        android.content.Context c = res;
        int id = id(name);
        if (c == null || id == 0) return -1;
        try {
            android.graphics.drawable.Drawable d = c.getDrawable(id);
            return d == null ? -1 : Math.round(d.getIntrinsicWidth() / c.getResources().getDisplayMetrics().density);
        } catch (Throwable e) {
            return -1;
        }
    }

    private void draw(android.graphics.drawable.Drawable d, int l, int t, int r, int b, int color) {
        if ("altro".equals(name(color))) {
            iconsFixed.incrementAndGet();
            for (java.util.Map.Entry<String, android.graphics.drawable.Drawable> e : icons.entrySet())
                if (e.getValue() == d) iconFixedName = e.getKey();
        } else {
            iconsTheme.incrementAndGet();
        }
        d.setBounds(l, t, r, b);
        d.setTint(color);
        d.draw(c);
    }
}
