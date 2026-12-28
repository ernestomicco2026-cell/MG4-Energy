// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import java.util.Arrays;
import java.util.TimeZone;

/** 0.2.7: calcoli dei viaggi, prove senza Android (viaggio breve, fermo, recupero, buchi, contachilometri, medie). */
public class ViaggiTest {
    private static int fails;

    static void check(String name, boolean ok) {
        System.out.println((ok ? "✓ " : "✗ ") + name);
        if (!ok) fails++;
    }

    static boolean near(double a, double b, double tol) {
        return Math.abs(a - b) <= tol;
    }

    /** Guida a velocità e potenza costanti per «secondi», una lettura ogni 2 s. */
    static long guida(Viaggi.Tracker t, long at, int secondi, float kmh, float kw, float soc, float odo) {
        for (int s = 2; s <= secondi; s += 2) t.step(at + s * 1000L, true, kmh, kw, soc, odo);
        return at + secondi * 1000L;
    }

    public static void main(String[] args) {
        long t0 = 1_766_000_000_000L;

        // ---- viaggio normale: 10 minuti a 60 km/h e 12 kW → 10 km, 2 kWh, 20 kWh/100 km
        Viaggi.Tracker t = new Viaggi.Tracker();
        t.step(t0, true, 60, 12, 80, Float.NaN);
        long at = guida(t, t0, 600, 60, 12, 78, Float.NaN);
        t.step(at + 2000, false, 0, 0, 78, Float.NaN);
        Viaggi.Viaggio v = t.step(at + 4000, false, 0, 0, 78, Float.NaN);
        check("viaggio chiuso dopo due letture «spenta»", v != null);
        check("km dalla velocità ≈ 10", v != null && near(v.km, 10, 0.05));
        check("kWh usati ≈ 2", v != null && near(v.used, 2, 0.02));
        check("media ≈ 20 kWh/100 km", v != null && near(v.avg(), 20, 0.3));
        check("% batteria usata = 2", v != null && near(v.socUsed(), 2, 0.01));
        check("fonte km: velocità", v != null && v.kmSource == 0);
        check("punti ogni 2 s ≈ 300", v != null && v.points >= 299 && v.points <= 301);
        check("durata 10 min", v != null && v.minutes() == 10);

        // ---- punti: ogni punto vale 20 kWh/100 km
        t = new Viaggi.Tracker();
        t.step(t0, true, 60, 12, 80, Float.NaN);
        guida(t, t0, 20, 60, 12, 80, Float.NaN);
        float[] p = t.points();
        check("punti del grafico = 20 kWh/100 km", p.length == 10 && near(p[5], 20, 0.1));

        // ---- recupero in discesa: potenza negativa
        t = new Viaggi.Tracker();
        t.step(t0, true, 50, -15, 60, Float.NaN);
        at = guida(t, t0, 120, 50, -15, 61, Float.NaN);
        at = guida(t, at, 240, 50, 10, 60, Float.NaN);
        v = t.close(at);
        check("recupero ≈ 0,5 kWh", v != null && near(v.regen, 0.5, 0.01));
        check("usati ≈ 0,67 kWh", v != null && near(v.used, 0.667, 0.01));
        check("netti = usati − recuperati", v != null && near(v.net(), v.used - v.regen, 1e-6));
        float[] pr = t.points();
        check("punti del recupero sotto lo zero (−30 kWh/100 km)", pr.length > 0 && near(pr[10], -30, 0.2));
        check("scala fissa: −30 tenuto al bordo basso", Viaggi.scala(-30) == 0f && near(Viaggi.scala(10), 0.5, 1e-6) && Viaggi.scala(45) == 1f);

        // ---- auto accesa e ferma: niente viaggio salvato
        t = new Viaggi.Tracker();
        t.step(t0, true, 0, 0.4f, 70, Float.NaN);
        at = guida(t, t0, 240, 0, 0.4f, 70, Float.NaN);
        v = t.close(at);
        check("ferma 4 min con 0,4 kW: non si salva (0 km, 0,03 kWh)", v == null);
        t = new Viaggi.Tracker();
        t.step(t0, true, 0, 3, 70, Float.NaN);
        at = guida(t, t0, 600, 0, 3, 69, Float.NaN);
        check("ferma 10 min col riscaldamento a 3 kW: non è un viaggio", t.close(at) == null);
        t = new Viaggi.Tracker();
        t.step(t0, true, 0, 0, 70, Float.NaN);
        guida(t, t0, 10, 0, 0, 70, Float.NaN);
        p = t.points();
        check("da ferma i punti sono vuoti (sotto i 10 m)", p.length == 5 && Float.isNaN(p[0]));

        // ---- viaggio breve: 300 m
        t = new Viaggi.Tracker();
        t.step(t0, true, 18, 4, 70, Float.NaN);
        at = guida(t, t0, 60, 18, 4, 70, Float.NaN);
        v = t.close(at);
        check("viaggio breve di 300 m si salva", v != null && near(v.km, 0.3, 0.01));

        // ---- buco di letture: 5 minuti senza dati non si integrano
        t = new Viaggi.Tracker();
        t.step(t0, true, 60, 12, 80, Float.NaN);
        at = guida(t, t0, 60, 60, 12, 80, Float.NaN);
        at += 300_000;
        t.step(at, true, 60, 12, 79, Float.NaN);
        at = guida(t, at, 60, 60, 12, 79, Float.NaN);
        v = t.close(at);
        check("buco contato", v != null && v.gaps == 1);
        check("buco non integrato: 2 km, non 7", v != null && near(v.km, 2, 0.05));
        check("buco più lungo 5 min", t.longestGap == 300_000);

        // ---- infotainment spento a lungo (riavvio): il viaggio si chiude all'ultima lettura e ne parte un altro
        t = new Viaggi.Tracker();
        t.step(t0, true, 60, 12, 80, Float.NaN);
        at = guida(t, t0, 120, 60, 12, 80, Float.NaN);
        v = t.step(at + 30 * 60_000L, true, 0, 0.3f, 79, Float.NaN);
        check("dopo 30 min spenta: viaggio chiuso all'ultima lettura", v != null && v.end == at && near(v.km, 2, 0.05));
        check("e ne inizia uno nuovo", t.current() != null && t.current().start == at + 30 * 60_000L);

        // ---- contachilometri: si usa solo da 5 km in su e se torna con la velocità
        check("odo 12 km contro 11,6 dalla velocità: odo", Viaggi.usaOdo(1000, 1012, 11.6));
        check("odo 3 km: troppo pochi, velocità", !Viaggi.usaOdo(1000, 1003, 3.2));
        check("odo 40 km contro 10 dalla velocità: non torna, velocità", !Viaggi.usaOdo(1000, 1040, 10));
        check("odo assente: velocità", Viaggi.km(Float.NaN, Float.NaN, 7.5) == 7.5f);
        t = new Viaggi.Tracker();
        t.step(t0, true, 90, 18, 80, 20000);
        at = guida(t, t0, 360, 90, 18, 76, 20009);
        v = t.close(at);
        check("odo 9 km contro 9 dalla velocità: fonte contachilometri", v != null && v.kmSource == 1 && near(v.km, 9, 0.01));

        // ---- salvataggio e lettura
        Viaggi.Viaggio r = Viaggi.Viaggio.parse(v.csv());
        check("csv: va e torna", r != null && r.start == v.start && near(r.km, v.km, 0.001) && near(r.socFrom, 80, 0.05) && r.kmSource == 1);
        check("csv rotto: scartato", Viaggi.Viaggio.parse("abc,1") == null);
        float[] pp = {12.3f, Float.NaN, -4.5f};
        float[] back = Viaggi.puntiDa(Viaggi.puntiCsv(pp));
        check("punti: va e tornano (vuoto compreso)", back.length == 3 && near(back[0], 12.3, 0.01) && Float.isNaN(back[1]) && near(back[2], -4.5, 0.01));
        float[] rid = Viaggi.riduci(new float[]{10, 20, Float.NaN, Float.NaN, 30, 50}, 3);
        check("riduzione per il disegno: medie dei punti non vuoti", rid.length == 3 && near(rid[0], 15, 1e-4) && Float.isNaN(rid[1]) && near(rid[2], 40, 1e-4));

        // ---- medie per giorno, settimana e mese
        TimeZone tz = TimeZone.getTimeZone("Europe/Rome");
        long now = 1_766_929_200_000L;   // 28/12/2026 14:40 a Roma
        Viaggi.Viaggio a = new Viaggi.Viaggio(), b = new Viaggi.Viaggio(), c = new Viaggi.Viaggio();
        a.start = now - 3_600_000L; a.km = 20; a.used = 4; a.regen = 0.6f;         // oggi
        b.start = now - 26 * 3_600_000L; b.km = 50; b.used = 9; b.regen = 1;       // ieri
        c.start = now - 40L * 86_400_000L; c.km = 100; c.used = 18; c.regen = 2;    // più di un mese fa
        float[][] g = Viaggi.medie(Arrays.asList(a, b, c), Viaggi.MODO_GIORNI, Viaggi.GIORNI, now, tz);
        check("giorni: oggi 17 kWh/100 km", near(g[2][Viaggi.GIORNI - 1], 17, 0.01));
        check("giorni: ieri 16 kWh/100 km", near(g[2][Viaggi.GIORNI - 2], 16, 0.01));
        check("giorni: giorno senza viaggi = vuoto", Float.isNaN(g[2][0]));
        float[][] m = Viaggi.medie(Arrays.asList(a, b, c), Viaggi.MODO_MESI, Viaggi.MESI, now, tz);
        check("mesi: dicembre (oggi e ieri) ≈ 16,3", near(m[2][Viaggi.MESI - 1], (3.4 + 8) / 70.0 * 100, 0.01));
        check("mesi: novembre 16 (40 giorni fa)", near(m[2][Viaggi.MESI - 2], 16, 0.01));
        long[] wk = Viaggi.periodi(Viaggi.MODO_SETTIMANE, Viaggi.SETTIMANE, now, tz);
        java.util.Calendar cal = java.util.Calendar.getInstance(tz);
        cal.setTimeInMillis(wk[Viaggi.SETTIMANE - 1]);
        check("settimane: iniziano di lunedì", cal.get(java.util.Calendar.DAY_OF_WEEK) == java.util.Calendar.MONDAY);

        System.out.println(fails == 0 ? "ViaggiTest: tutto a posto" : "ViaggiTest: " + fails + " prove fallite");
        if (fails > 0) System.exit(1);
    }
}
