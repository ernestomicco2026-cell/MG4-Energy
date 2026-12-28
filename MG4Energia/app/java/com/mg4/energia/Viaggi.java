// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * 0.2.7: storico dei consumi (decisione di Ernesto del 28/12: lo storico sta in Energia, non nel launcher). Logica pura,
 * senza Android, provata da test/ViaggiTest.java. Un viaggio va dall'accensione allo spegnimento: energia da tensione ×
 * corrente del pacco (come le ricariche: positiva = consumo, negativa = recupero), distanza dal contachilometri se c'è,
 * altrimenti dall'integrazione della velocità. Un punto del grafico ogni 2 s = energia / distanza del tratto, in
 * kWh/100 km (punto vuoto se il tratto è sotto i 10 m).
 */
final class Viaggi {
    private Viaggi() {
    }

    static final long PUNTO_MS = 2000;
    /** Oltre questo tempo tra due letture il tratto non si integra (buco di letture). */
    static final long BUCO_MS = 30_000;
    /** Spenta da più di questo (riavvio dell'infotainment): il viaggio in corso si chiude all'ultima lettura. */
    static final long SPENTA_MS = 10 * 60_000L;
    static final float PUNTO_MIN_KM = 0.01f;
    /** Scala del grafico come il launcher: fissa da −10 a 30 kWh/100 km. */
    static final float SCALA_MIN = -10, SCALA_MAX = 30;
    /** Un viaggio sotto i 100 m non si salva: auto accesa e ferma (anche col riscaldamento acceso). */
    static final float MIN_KM = 0.1f;
    static final int PUNTI_MAX = 21_600;   // 12 ore a un punto ogni 2 s

    /** Un viaggio. CSV: inizio,fine,km,kwh_usati,kwh_recuperati,perc_da,perc_a,punti,buchi,fonte_km. */
    static final class Viaggio {
        long start, end;
        float km, used, regen, socFrom = Float.NaN, socTo = Float.NaN;
        int points, gaps;
        /** 0 velocità integrata, 1 contachilometri. */
        int kmSource;

        float net() {
            return used - regen;
        }

        /** Media in kWh/100 km (NaN sotto i 100 m). */
        float avg() {
            return km >= MIN_KM ? net() / km * 100f : Float.NaN;
        }

        float socUsed() {
            return Float.isNaN(socFrom) || Float.isNaN(socTo) ? Float.NaN : socFrom - socTo;
        }

        long minutes() {
            return Math.max(0, (end - start) / 60_000L);
        }

        String csv() {
            return String.format(Locale.ROOT, "%d,%d,%.3f,%.3f,%.3f,%s,%s,%d,%d,%d", start, end, km, used, regen,
                    f1(socFrom), f1(socTo), points, gaps, kmSource);
        }

        static Viaggio parse(String line) {
            String[] p = line.trim().split(",");
            if (p.length < 10) return null;
            try {
                Viaggio v = new Viaggio();
                v.start = Long.parseLong(p[0]);
                v.end = Long.parseLong(p[1]);
                v.km = Float.parseFloat(p[2]);
                v.used = Float.parseFloat(p[3]);
                v.regen = Float.parseFloat(p[4]);
                v.socFrom = p[5].isEmpty() ? Float.NaN : Float.parseFloat(p[5]);
                v.socTo = p[6].isEmpty() ? Float.NaN : Float.parseFloat(p[6]);
                v.points = Integer.parseInt(p[7]);
                v.gaps = Integer.parseInt(p[8]);
                v.kmSource = Integer.parseInt(p[9]);
                return v.start > 0 && v.end >= v.start ? v : null;
            } catch (RuntimeException e) {
                return null;
            }
        }
    }

    static final String CSV_HEADER = "inizio,fine,km,kwh_usati,kwh_recuperati,percentuale_da,percentuale_a,punti,buchi,fonte_km";

    private static String f1(float v) {
        return Float.isNaN(v) ? "" : String.format(Locale.ROOT, "%.1f", v);
    }

    /** Valore di un punto: kWh/100 km del tratto, NaN se il tratto è sotto i 10 m. */
    static float punto(double kwh, double km) {
        return km < PUNTO_MIN_KM ? Float.NaN : (float) (kwh / km * 100.0);
    }

    /** Posizione di un valore nella scala fissa del grafico (0 = −10, 1 = 30), fuori scala tenuto al bordo. */
    static float scala(float v) {
        float t = (v - SCALA_MIN) / (SCALA_MAX - SCALA_MIN);
        return Math.max(0f, Math.min(1f, t));
    }

    /**
     * Segue il viaggio lettura dopo lettura. on = auto accesa (READY) e non collegata al cavo. Restituisce il viaggio
     * appena chiuso (da salvare) oppure null.
     */
    static final class Tracker {
        Viaggio cur;
        long lastAt;
        float lastSpeed = Float.NaN, odoStart = Float.NaN, odoLast = Float.NaN;
        double kmSpeed;
        int offCount;
        // tratto del punto in corso
        long ptAt;
        double ptKwh, ptKm;
        final List<Float> pts = new ArrayList<>();
        /** Motivo dell'ultimo buco di letture (per la verifica). */
        long longestGap;

        Viaggio step(long at, boolean on, float speedKmh, float powerKw, float soc, float odoKm) {
            if (!on) {
                if (cur == null) return null;
                if (++offCount >= 2) return close(lastAt);
                return null;
            }
            offCount = 0;
            Viaggio closed = null;
            if (cur != null && at - lastAt > SPENTA_MS) closed = close(lastAt);   // infotainment spento a lungo
            if (cur == null) {
                cur = new Viaggio();
                cur.start = at;
                cur.end = at;
                cur.socFrom = valid(soc) ? soc : Float.NaN;
                odoStart = okOdo(odoKm) ? odoKm : Float.NaN;
                odoLast = odoStart;
                kmSpeed = 0;
                lastAt = at;
                lastSpeed = speedKmh;
                ptAt = at;
                ptKwh = 0;
                ptKm = 0;
                pts.clear();
                longestGap = 0;
                return closed;
            }
            long dt = at - lastAt;
            if (dt <= 0) return closed;
            if (dt > BUCO_MS) {
                cur.gaps++;
                longestGap = Math.max(longestGap, dt);
                ptAt = at;   // il punto ricomincia dopo il buco
                ptKwh = 0;
                ptKm = 0;
            } else {
                double h = dt / 3_600_000.0;
                if (!Float.isNaN(powerKw)) {
                    double e = powerKw * h;
                    if (e > 0) cur.used += (float) e;
                    else cur.regen += (float) -e;
                    ptKwh += e;
                }
                float sp = Float.isNaN(speedKmh) ? 0 : Math.max(0, speedKmh);
                float sp0 = Float.isNaN(lastSpeed) ? sp : Math.max(0, lastSpeed);
                double d = (sp + sp0) / 2.0 * h;
                kmSpeed += d;
                ptKm += d;
                while (at - ptAt >= PUNTO_MS) {
                    if (pts.size() < PUNTI_MAX) pts.add(punto(ptKwh, ptKm));
                    ptAt += PUNTO_MS;
                    ptKwh = 0;
                    ptKm = 0;
                }
            }
            if (valid(soc)) cur.socTo = soc;
            if (okOdo(odoKm)) {
                if (Float.isNaN(odoStart)) odoStart = odoKm;
                odoLast = odoKm;
            }
            cur.end = at;
            lastAt = at;
            lastSpeed = speedKmh;
            return closed;
        }

        /** Chiude il viaggio in corso; null se è troppo corto per essere salvato. */
        Viaggio close(long end) {
            Viaggio v = cur;
            cur = null;
            offCount = 0;
            if (v == null) return null;
            v.end = Math.max(v.start, end);
            v.km = km(odoStart, odoLast, kmSpeed);
            v.kmSource = usaOdo(odoStart, odoLast, kmSpeed) ? 1 : 0;
            v.points = pts.size();
            return v.km < MIN_KM ? null : v;
        }

        /** Viaggio in corso con i km di adesso (per la schermata), o null. */
        Viaggio current() {
            Viaggio v = cur;
            if (v == null) return null;
            Viaggio c = new Viaggio();
            c.start = v.start;
            c.end = v.end;
            c.used = v.used;
            c.regen = v.regen;
            c.socFrom = v.socFrom;
            c.socTo = v.socTo;
            c.gaps = v.gaps;
            c.km = km(odoStart, odoLast, kmSpeed);
            c.kmSource = usaOdo(odoStart, odoLast, kmSpeed) ? 1 : 0;
            c.points = pts.size();
            return c;
        }

        float[] points() {
            float[] out = new float[pts.size()];
            for (int i = 0; i < out.length; i++) out[i] = pts.get(i);
            return out;
        }
    }

    private static boolean valid(float soc) {
        return !Float.isNaN(soc) && soc >= 0 && soc <= 100;
    }

    private static boolean okOdo(float km) {
        return !Float.isNaN(km) && km > 0 && km < 2_000_000;
    }

    /**
     * Contachilometri solo se ha contato almeno 5 km e non si discosta troppo dalla velocità integrata (fra metà e il
     * doppio): il contachilometri dell'auto va a km interi, per i viaggi brevi la velocità è più precisa.
     */
    static boolean usaOdo(float odoStart, float odoEnd, double kmSpeed) {
        if (!okOdo(odoStart) || !okOdo(odoEnd)) return false;
        double d = odoEnd - odoStart;
        if (d < 5) return false;
        return kmSpeed <= 0.5 || d >= kmSpeed * 0.5 && d <= kmSpeed * 2;
    }

    static float km(float odoStart, float odoEnd, double kmSpeed) {
        return usaOdo(odoStart, odoEnd, kmSpeed) ? odoEnd - odoStart : (float) kmSpeed;
    }

    // ---- medie per giorno, settimana e mese --------------------------------------------------------------------

    static final int GIORNI = 14, SETTIMANE = 8, MESI = 12;
    static final int MODO_GIORNI = 0, MODO_SETTIMANE = 1, MODO_MESI = 2;

    /** Inizio dei periodi (dal più vecchio al più recente). */
    static long[] periodi(int modo, int n, long now, TimeZone tz) {
        Calendar c = Calendar.getInstance(tz, Locale.ROOT);
        c.setTimeInMillis(now);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        if (modo == MODO_SETTIMANE) {
            c.setFirstDayOfWeek(Calendar.MONDAY);
            while (c.get(Calendar.DAY_OF_WEEK) != Calendar.MONDAY) c.add(Calendar.DAY_OF_MONTH, -1);
        } else if (modo == MODO_MESI) {
            c.set(Calendar.DAY_OF_MONTH, 1);
        }
        long[] out = new long[n];
        for (int k = n - 1; k >= 0; k--) {
            out[k] = c.getTimeInMillis();
            if (modo == MODO_GIORNI) c.add(Calendar.DAY_OF_MONTH, -1);
            else if (modo == MODO_SETTIMANE) c.add(Calendar.DAY_OF_MONTH, -7);
            else c.add(Calendar.MONTH, -1);
        }
        return out;
    }

    /** {km, kWh netti, media kWh/100 km (NaN sotto 1 km), viaggi} per periodo. */
    static float[][] medie(List<Viaggio> list, int modo, int n, long now, TimeZone tz) {
        long[] st = periodi(modo, n, now, tz);
        float[][] out = new float[4][n];
        for (int k = 0; k < n; k++) out[2][k] = Float.NaN;
        if (list == null) return out;
        for (Viaggio v : list) {
            for (int k = n - 1; k >= 0; k--) {
                long end = k == n - 1 ? Long.MAX_VALUE : st[k + 1];
                if (v.start >= st[k] && v.start < end) {
                    out[0][k] += v.km;
                    out[1][k] += v.net();
                    out[3][k]++;
                    break;
                }
            }
        }
        for (int k = 0; k < n; k++) if (out[0][k] >= 1) out[2][k] = out[1][k] / out[0][k] * 100f;
        return out;
    }

    /** Punti salvati: una riga, valori con un decimale separati da «;», vuoto = punto vuoto. */
    static String puntiCsv(float[] p) {
        StringBuilder b = new StringBuilder(p.length * 5);
        for (int i = 0; i < p.length; i++) {
            if (i > 0) b.append(';');
            if (!Float.isNaN(p[i])) b.append(String.format(Locale.ROOT, "%.1f", Math.max(-99f, Math.min(999f, p[i]))));
        }
        return b.toString();
    }

    static float[] puntiDa(String s) {
        if (s == null || s.trim().isEmpty()) return new float[0];
        String[] p = s.trim().split(";", -1);
        float[] out = new float[p.length];
        for (int i = 0; i < p.length; i++) {
            try {
                out[i] = p[i].isEmpty() ? Float.NaN : Float.parseFloat(p[i]);
            } catch (NumberFormatException e) {
                out[i] = Float.NaN;
            }
        }
        return out;
    }

    /** Riduce i punti a n colonne per il disegno (media dei punti non vuoti di ogni colonna). */
    static float[] riduci(float[] p, int n) {
        if (p.length <= n) return p;
        float[] out = new float[n];
        for (int c = 0; c < n; c++) {
            int a = (int) ((long) c * p.length / n), b = (int) ((long) (c + 1) * p.length / n);
            double s = 0;
            int k = 0;
            for (int i = a; i < b; i++) {
                if (!Float.isNaN(p[i])) {
                    s += p[i];
                    k++;
                }
            }
            out[c] = k == 0 ? Float.NaN : (float) (s / k);
        }
        return out;
    }
}
