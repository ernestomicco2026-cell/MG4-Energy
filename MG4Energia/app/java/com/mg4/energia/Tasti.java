// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 0.2.4: regola comune di tutte le app MG4 (19/12) per la X e l'ingranaggio, senza Android (prove in test/prove.sh).
 * <ul>
 * <li>TASTO GRANDE (X della schermata principale): riquadro 72×72, angoli 22, fondo «chip», X di MG4 Clima (ic_x,
 * viewport 40) da 54×40 al centro in «sub», a 40 dal bordo in alto e a 40 da destra.</li>
 * <li>TASTO PICCOLO (X di impostazioni, pannelli e finestre): cerchio 64, fondo «chip», ic_close del launcher
 * (viewport 24) da 30 al centro in «text», nell'intestazione a destra del titolo (come le impostazioni: centro a 76
 * dal bordo destro del pannello e a 66 da quello in alto).</li>
 * <li>L'ingranaggio di Energia resta nel menu a schede a sinistra (scelta di Ernesto): ic_gear del launcher.</li>
 * </ul>
 * EnergiaView registra quello che disegna davvero in un {@link Disegno}; {@link #verifica} lo confronta con la regola.
 */
final class Tasti {
    static final float GRANDE = 72, GRANDE_ANGOLI = 22, GRANDE_BORDO = 40, X_W = 54, X_H = 40;
    static final float PICCOLO_R = 32, PICCOLO_ICONA = 30, PICCOLO_DA_DESTRA = 76, PICCOLO_DA_SOPRA = 66;
    /** Spazio di tocco in più per lato attorno al tasto piccolo. */
    static final float TOCCO = 8;

    private Tasti() {
    }

    /** Cosa è stato disegnato per un tasto (posizione, misura, disegno e colori). */
    static final class Disegno {
        final String dove, icona, fondo, colore;
        final float l, t, w, h, angoli, iconaW, iconaH, rifDestra, rifSopra;

        /**
         * @param l,t,w,h     riquadro del tasto (per il cerchio: il quadrato che lo contiene)
         * @param angoli      raggio degli angoli (per il cerchio = metà del lato)
         * @param rifDestra   bordo destro di riferimento (schermo o pannello)
         * @param rifSopra    bordo in alto di riferimento (schermo o pannello)
         */
        Disegno(String dove, float l, float t, float w, float h, float angoli, String icona, float iconaW, float iconaH,
                String fondo, String colore, float rifDestra, float rifSopra) {
            this.dove = dove;
            this.l = l;
            this.t = t;
            this.w = w;
            this.h = h;
            this.angoli = angoli;
            this.icona = icona;
            this.iconaW = iconaW;
            this.iconaH = iconaH;
            this.fondo = fondo;
            this.colore = colore;
            this.rifDestra = rifDestra;
            this.rifSopra = rifSopra;
        }
    }

    /** Motivi per cui un TASTO GRANDE non segue la regola (vuoto = giusto). viewport = viewport del disegno della X. */
    static List<String> grande(Disegno d, int viewport) {
        List<String> no = new ArrayList<>();
        if (d == null) {
            no.add("non disegnato");
            return no;
        }
        if (!eq(d.w, GRANDE) || !eq(d.h, GRANDE)) no.add("misura " + n(d.w) + "×" + n(d.h) + " invece di 72×72");
        if (!eq(d.angoli, GRANDE_ANGOLI)) no.add("angoli " + n(d.angoli) + " invece di 22");
        if (!eq(d.t - d.rifSopra, GRANDE_BORDO)) no.add("in alto a " + n(d.t - d.rifSopra) + " invece di 40");
        if (!eq(d.rifDestra - (d.l + d.w), GRANDE_BORDO)) no.add("da destra a " + n(d.rifDestra - d.l - d.w) + " invece di 40");
        if (!"x".equals(d.icona) || viewport != 40) no.add("disegno " + d.icona + " viewport " + viewport + " invece della X di Clima");
        if (!eq(d.iconaW, X_W) || !eq(d.iconaH, X_H)) no.add("X " + n(d.iconaW) + "×" + n(d.iconaH) + " invece di 54×40");
        if (!"chip".equals(d.fondo)) no.add("fondo " + d.fondo + " invece di chip");
        if (!"sub".equals(d.colore)) no.add("colore " + d.colore + " invece di sub");
        return no;
    }

    /** Motivi per cui un TASTO PICCOLO non segue la regola (vuoto = giusto). */
    static List<String> piccolo(Disegno d, int viewport) {
        List<String> no = new ArrayList<>();
        if (d == null) {
            no.add("non disegnato");
            return no;
        }
        float cx = d.l + d.w / 2, cy = d.t + d.h / 2;
        if (!eq(d.w, 2 * PICCOLO_R) || !eq(d.h, 2 * PICCOLO_R) || !eq(d.angoli, PICCOLO_R))
            no.add("misura " + n(d.w) + " (angoli " + n(d.angoli) + ") invece del cerchio 64");
        if (!eq(d.rifDestra - cx, PICCOLO_DA_DESTRA) || !eq(cy - d.rifSopra, PICCOLO_DA_SOPRA))
            no.add("centro a " + n(d.rifDestra - cx) + " da destra e " + n(cy - d.rifSopra) + " dall'alto invece di 76 e 66");
        if (!"close".equals(d.icona) || viewport != 24) no.add("disegno " + d.icona + " viewport " + viewport + " invece di ic_close del launcher");
        if (!eq(d.iconaW, PICCOLO_ICONA) || !eq(d.iconaH, PICCOLO_ICONA)) no.add("icona " + n(d.iconaW) + " invece di 30");
        if (!"chip".equals(d.fondo)) no.add("fondo " + d.fondo + " invece di chip");
        if (!"text".equals(d.colore)) no.add("colore " + d.colore + " invece di text");
        return no;
    }

    /**
     * Riga di verifica.tasti: ✓ se X grande, X piccole e ingranaggio seguono la regola, ✗ con i motivi.
     *
     * @param grande   X della schermata principale
     * @param piccoli  X piccole (impostazioni, curva salvata, licenza...); null = non ancora disegnate
     * @param vX       viewport di ic_x
     * @param vClose   viewport di ic_close
     * @param vGear    viewport di ic_gear (24 = disegno del launcher)
     * @param gearMenu true se l'ingranaggio è disegnato nel menu a schede
     */
    static String verifica(Disegno grande, List<Disegno> piccoli, int vX, int vClose, int vGear, boolean gearMenu) {
        List<String> no = new ArrayList<>();
        StringBuilder ok = new StringBuilder();
        List<String> g = grande(grande, vX);
        if (g.isEmpty()) ok.append("X grande 72 angoli 22 a 40/40, X di Clima 54×40 sub su chip");
        else no.add("X grande: " + String.join(", ", g));
        int nP = 0;
        if (piccoli != null) {
            for (Disegno d : piccoli) {
                List<String> p = piccolo(d, vClose);
                if (p.isEmpty()) nP++;
                else no.add("X piccola " + (d == null ? "?" : d.dove) + ": " + String.join(", ", p));
            }
        }
        if (nP > 0) ok.append(ok.length() > 0 ? " · " : "").append("X piccole giuste ").append(nP)
                .append(" (cerchio 64, ic_close 30 text su chip)");
        if (piccoli == null || piccoli.isEmpty()) ok.append(ok.length() > 0 ? " · " : "").append("X piccole non ancora aperte");
        if (vGear != 24) no.add("ingranaggio con viewport " + vGear + " invece di ic_gear del launcher");
        else if (gearMenu) ok.append(" · ingranaggio ic_gear del launcher nel menu a schede (scelta del progetto)");
        else ok.append(" · ingranaggio ic_gear del launcher (menu a schede non ancora disegnato)");
        return no.isEmpty() ? "✓ " + ok : "✗ " + String.join(" · ", no);
    }

    private static boolean eq(float a, float b) {
        return Math.abs(a - b) < 0.5f;
    }

    private static String n(float v) {
        return v == Math.round(v) ? String.valueOf(Math.round(v)) : String.format(Locale.US, "%.1f", v);
    }
}
