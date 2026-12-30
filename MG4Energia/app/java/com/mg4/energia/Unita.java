// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import java.util.Locale;

/**
 * 0.2.8 (issue #4): unità del consumo scelta in Aspetto e lingua. Logica pura, provata da test/prove.sh.
 * <p>
 * Dentro l'app il consumo resta sempre in kWh/100 km (medie calcolate come energia / distanza); si converte solo per
 * scriverlo. mi/kWh = 62,137 / (kWh/100 km): più alto = meglio. Da fermo, con consumo nullo o negativo (recupero) o
 * con un risultato fuori misura il valore in mi/kWh non esiste e si scrive «—».
 */
final class Unita {
    static final int KWH100 = 0, MIKWH = 1;
    /** Miglia in 100 km: 100 / 1,609344. */
    static final double MI_PER_100KM = 62.137119;
    /** Oltre 99,9 mi/kWh (sotto circa 0,62 kWh/100 km) il numero non ha senso per un'auto: «—». */
    static final double MAX_MIKWH = 99.9;
    static final String NIENTE = "—";

    private Unita() {
    }

    static int norm(int u) {
        return u == MIKWH ? MIKWH : KWH100;
    }

    /** kWh/100 km → mi/kWh; NaN se non esiste (NaN, infinito, ≤ 0 o fuori misura). */
    static double miKwh(double kwh100) {
        if (Double.isNaN(kwh100) || Double.isInfinite(kwh100) || kwh100 <= 0) return Double.NaN;
        double v = MI_PER_100KM / kwh100;
        return v > MAX_MIKWH ? Double.NaN : v;
    }

    /** Valore nell'unità scelta (kWh/100 km resta com'è, anche negativo). */
    static double valore(double kwh100, int unita) {
        return norm(unita) == MIKWH ? miKwh(kwh100) : kwh100;
    }

    /** Testo con un decimale: «--» se il dato manca, «—» se in mi/kWh non esiste (fermo, recupero, fuori misura). */
    static String testo(double kwh100, int unita, Locale loc) {
        if (Double.isNaN(kwh100)) return "--";
        double v = valore(kwh100, unita);
        if (Double.isNaN(v)) return NIENTE;
        return String.format(loc, "%.1f", v);
    }

    /** Media di un periodo: si calcola sempre in energia / distanza e si converte solo alla fine. */
    static double media(double kwh, double km, int unita) {
        if (!(km > 0)) return Double.NaN;
        return valore(kwh / km * 100.0, unita);
    }

    /** Riga di verifica.unita. */
    static String verifica(int unita) {
        double p = miKwh(16.0);
        boolean ok = Math.abs(p - 3.88) < 0.005 && Double.isNaN(miKwh(0)) && Double.isNaN(miKwh(-5));
        return (ok ? "✓" : "✗") + " unità " + (norm(unita) == MIKWH ? "mi/kWh" : "kWh/100 km")
                + " · prova 16,0 kWh/100 km = " + String.format(Locale.US, "%.2f", p) + " mi/kWh · fermo e recupero «—»";
    }
}
