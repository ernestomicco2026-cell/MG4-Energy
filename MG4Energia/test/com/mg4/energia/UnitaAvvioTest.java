// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import java.util.List;
import java.util.Locale;

/** 0.2.8: unità mi/kWh (conversione e casi limite) e coda dei lavori rimandati allo sblocco, senza Android. */
public class UnitaAvvioTest {
    private static int failed;

    private static void check(String what, boolean ok) {
        if (!ok) {
            failed++;
            System.out.println("NO  " + what);
        }
    }

    public static void main(String[] a) {
        // ---- unità
        check("16,0 kWh/100 km = 3,88 mi/kWh", Math.abs(Unita.miKwh(16.0) - 3.8836) < 0.001);
        check("testo 3,9 in italiano", Unita.testo(16.0, Unita.MIKWH, Locale.ITALY).equals("3,9"));
        check("testo 3.9 in inglese", Unita.testo(16.0, Unita.MIKWH, Locale.UK).equals("3.9"));
        check("kWh/100 km resta com'è", Unita.testo(16.04, Unita.KWH100, Locale.UK).equals("16.0"));
        check("fermo (0) = —", Unita.testo(0, Unita.MIKWH, Locale.UK).equals(Unita.NIENTE));
        check("recupero (negativo) = —", Unita.testo(-8.5, Unita.MIKWH, Locale.UK).equals(Unita.NIENTE));
        check("recupero in kWh/100 km resta negativo", Unita.testo(-8.5, Unita.KWH100, Locale.UK).equals("-8.5"));
        check("valore quasi nullo (fuori misura) = —", Unita.testo(0.01, Unita.MIKWH, Locale.UK).equals(Unita.NIENTE));
        check("valore enorme = 0,0 (mai infinito)", Unita.testo(1e9, Unita.MIKWH, Locale.UK).equals("0.0"));
        check("infinito = —", Unita.testo(Double.POSITIVE_INFINITY, Unita.MIKWH, Locale.UK).equals(Unita.NIENTE));
        check("dato mancante = --", Unita.testo(Double.NaN, Unita.MIKWH, Locale.UK).equals("--"));
        check("più consumo = meno mi/kWh", Unita.miKwh(20) < Unita.miKwh(14));
        check("media in energia/distanza poi convertita", Math.abs(Unita.media(3.2, 20, Unita.MIKWH) - 62.137119 / 16.0) < 1e-6);
        check("media senza distanza = NaN", Double.isNaN(Unita.media(1, 0, Unita.MIKWH)));
        check("unità sconosciuta = kWh/100 km", Unita.norm(7) == Unita.KWH100);
        check("verifica.unita", Unita.verifica(Unita.MIKWH).startsWith("✓ unità mi/kWh · prova 16,0 kWh/100 km = 3.88 mi/kWh"));

        // ---- avvio → eventi prima dello sblocco → ACTION_USER_UNLOCKED
        AvvioCoda q = new AvvioCoda();
        int[] runs = new int[3];
        check("prima dello sblocco: in coda", !q.rimanda("ricariche.elenco", () -> runs[0]++, false));
        check("stesso punto due volte: un solo lavoro", !q.rimanda("ricariche.elenco", () -> runs[0]++, false));
        check("altro punto in coda", !q.rimanda("tema.calcolo", () -> runs[1]++, false));
        check("punto senza lavoro (registro)", !q.rimanda("ricariche.registro", null, false));
        check("niente eseguito prima dello sblocco", runs[0] == 0 && runs[1] == 0 && q.rimandati() == 4 && q.inCoda() == 2);
        List<Runnable> l = q.sblocca();
        for (Runnable r : l) r.run();
        check("allo sblocco ogni lavoro una volta sola", runs[0] == 1 && runs[1] == 1 && q.eseguiti() == 2);
        for (Runnable r : q.sblocca()) r.run();
        check("un secondo sblocco non li ripete", runs[0] == 1 && runs[1] == 1 && q.eseguiti() == 2);
        check("dopo lo sblocco si lavora subito", q.rimanda("viaggi.elenco", () -> runs[2]++, false) && runs[2] == 0 && q.inCoda() == 0);
        check("nessuna violazione", q.violazioni() == 0);
        q.violazione("prova");
        check("violazione contata", q.violazioni() == 1 && q.punti().contains("!prova"));

        if (failed > 0) {
            System.out.println("UnitaAvvioTest: " + failed + " prove non riuscite");
            System.exit(1);
        }
        System.out.println("UnitaAvvioTest: tutto a posto");
    }
}
