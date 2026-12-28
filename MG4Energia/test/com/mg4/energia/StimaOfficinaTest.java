// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import java.util.Arrays;
import java.util.Collections;

/** 0.2.6: stima dei kWh di un buco nelle letture e modalità officina, prove senza Android. */
public class StimaOfficinaTest {
    private static int fails;

    static void check(String name, boolean ok) {
        System.out.println((ok ? "✓ " : "✗ ") + name);
        if (!ok) fails++;
    }

    static boolean eq(float a, float b) {
        return Math.abs(a - b) < 0.01f;
    }

    public static void main(String[] args) {
        // ---- capacità dalle ricariche intere
        StimaRicarica.Dato lr = new StimaRicarica.Dato(41.6f, 18f, 80f, true);    // 67,1 kWh → 64 kWh (61,7)
        StimaRicarica.Dato lr2 = new StimaRicarica.Dato(23.7f, 24f, 65f, true);   // 57,8 → 61,7
        StimaRicarica.Dato corta = new StimaRicarica.Dato(1.3f, 45f, 48f, true);  // 3 punti: non conta
        StimaRicarica.Dato parz = new StimaRicarica.Dato(0.04f, 56f, 56f, false); // parziale: non conta
        check("capacità da ricariche intere: 64 kWh", eq(StimaRicarica.capacita(Arrays.asList(lr, lr2, corta, parz)), 61.7f));
        check("capacità: 51 kWh LFP", eq(StimaRicarica.capacita(Collections.singletonList(new StimaRicarica.Dato(24.5f, 30f, 80f, true))), 49f));
        check("capacità: 77 kWh", eq(StimaRicarica.capacita(Collections.singletonList(new StimaRicarica.Dato(52f, 20f, 90f, true))), 74.4f));
        check("capacità: nessuna ricarica intera = non si sa", Float.isNaN(StimaRicarica.capacita(Arrays.asList(corta, parz)))
                && Float.isNaN(StimaRicarica.capacita(null)));
        check("capacità: valore assurdo = non si sa", Float.isNaN(StimaRicarica.capacita(Collections.singletonList(
                new StimaRicarica.Dato(120f, 10f, 90f, true)))));
        check("nome della batteria", "64 kWh".equals(StimaRicarica.nome(61.7f)) && StimaRicarica.nome(55f) == null);

        // ---- kWh del buco = punti di percentuale × capacità
        check("buco 56 % → 90 % con 61,7 kWh = 20,98 kWh", eq(StimaRicarica.kwhBuco(56f, 90f, 61.7f), 20.978f));
        check("buco senza percentuale finale: non stimabile", Float.isNaN(StimaRicarica.kwhBuco(56f, Float.NaN, 61.7f)));
        check("buco senza percentuale di prima: non stimabile", Float.isNaN(StimaRicarica.kwhBuco(Float.NaN, 80f, 61.7f)));
        check("percentuale scesa: 0 kWh, mai negativi", eq(StimaRicarica.kwhBuco(80f, 79f, 61.7f), 0f));

        // ---- «con stima» / «parziale» nella colonna del registro
        check("intera = 0", StimaRicarica.colonna(false, false) == 0);
        check("con stima = 2", StimaRicarica.colonna(false, true) == 2);
        check("parziale = 1 (anche se c'era una stima)", StimaRicarica.colonna(true, true) == 1);

        // ---- fine stimata
        long t0 = 1_000_000_000L, ora = t0 + 10 * 3_600_000L;
        check("fine stimata: 21 kWh a 7 kW = 3 h dopo l'ultima lettura",
                StimaRicarica.fineStimata(t0, ora, 21f, 7f) == t0 + 3 * 3_600_000L);
        check("fine stimata mai oltre la lettura successiva", StimaRicarica.fineStimata(t0, t0 + 3_600_000L, 21f, 7f) == t0 + 3_600_000L);
        check("senza potenza: si resta all'ultima lettura", StimaRicarica.fineStimata(t0, ora, 21f, Float.NaN) == t0);
        String r = StimaRicarica.riga(3 * 3_600_000L + 12 * 60_000L, 18.4f, 61.7f, false);
        check("riga di log senza orari", r.equals("buco 3 h 12 min · +18.40 kWh stimati (64 kWh)") && !r.matches(".*\\d{1,2}:\\d{2}.*"));
        check("riga con capacità presunta", StimaRicarica.riga(90_000, 1f, 61.7f, true).contains("capacità presunta"));

        // ---- officina
        long now = 1_766_500_000_000L;
        long tre = Officina.nuova(3, now);
        check("officina di 3 giorni", tre == now + 3 * Officina.GIORNO_MS && Officina.attiva(String.valueOf(tre), now));
        check("solo 1, 3 o 7 giorni", Officina.nuova(2, now) == 0 && Officina.nuova(7, now) == now + 7 * Officina.GIORNO_MS);
        check("chiave futura = attiva", Officina.attiva(String.valueOf(now + 60_000), now));
        check("chiave a 0, vuota, assente o testo = spenta", !Officina.attiva("0", now) && !Officina.attiva("", now)
                && !Officina.attiva(null, now) && !Officina.attiva("domani", now));
        check("chiave già passata = spenta", !Officina.attiva(String.valueOf(now - 1), now));
        check("chiave con spazi intorno", Officina.attiva(" " + (now + 1000) + " ", now));
        check("scadenza: un istante dopo la fine non è più attiva", !Officina.attiva(String.valueOf(tre), tre));
        check("passaggio: vecchia più lontana si scrive", String.valueOf(now + 9000).equals(Officina.passaggio(now + 9000, String.valueOf(now + 5000), now)));
        check("passaggio: comune più lontana resta", Officina.passaggio(now + 5000, String.valueOf(now + 9000), now) == null);
        check("passaggio: vecchia scaduta non si scrive", Officina.passaggio(now - 1, null, now) == null && Officina.passaggio(0, "0", now) == null);
        check("passaggio: comune vuota", String.valueOf(now + 9000).equals(Officina.passaggio(now + 9000, "", now)));
        check("riga accesa", Officina.rigaAccesa("com.mg4.energia", 0).equals("officina.stato = accesa da com.mg4.energia fino al 1970-01-01 00:00 UTC"));
        check("riga Termina", Officina.rigaSpenta("0", "com.mg4.store", now).equals("officina.stato = spenta (Termina da com.mg4.store)"));
        check("riga scaduta", Officina.rigaSpenta(String.valueOf(now - 5), "com.mg4.store", now).equals("officina.stato = spenta (scaduta)"));
        check("ora di fine in UTC", Officina.ora(0).equals("1970-01-01 00:00 UTC"));

        if (fails > 0) {
            System.out.println(fails + " prove NON riuscite");
            System.exit(1);
        }
        System.out.println("tutte le prove di stima e officina riuscite");
    }
}
