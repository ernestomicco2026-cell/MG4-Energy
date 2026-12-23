// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * 0.2.6: kWh di un tratto di ricarica senza letture, senza Android (prove in test/prove.sh).
 * <p>
 * Segnalazione SWI132 R25 (e log di tutti i modelli: SWI69 11 «parziali» su 21): la ricarica AC a casa si fa ad auto
 * spenta, e con l'auto spenta l'infotainment si spegne del tutto (a ogni accensione LOCKED_BOOT_COMPLETED). Nessuna app
 * può leggere in quel tempo. Prima il tratto mancante non si contava e la ricarica era «parziale». Ora a fine ricarica
 * i kWh del tratto mancante si stimano dalla differenza di percentuale × capacità utile della batteria, e la ricarica
 * è «con stima». «Parziale» resta solo se manca la percentuale finale (o quella di prima del buco).
 * <p>
 * La capacità: Model.java riconosce il software, non la batteria (ogni software ha 51, 64 o 77 kWh). Si ricava dalle
 * ricariche registrate per intero (kWh entrati × 100 / punti di percentuale, almeno 10 punti), mediana, arrotondata al
 * taglio più vicino (capacità utili 49, 61,7, 74,4 kWh). Senza ricariche intere: capacità presunta (Long Range).
 */
final class StimaRicarica {
    /** Capacità utili (kWh) delle tre batterie della MG4: 51 kWh LFP, 64 kWh, 77 kWh. */
    static final float[] UTILI = {49.0f, 61.7f, 74.4f};
    static final String[] NOMI = {"51 kWh", "64 kWh", "77 kWh"};
    /** Capacità presunta quando non ci sono ricariche intere (la più diffusa, 64 kWh). */
    static final float PRESUNTA = 61.7f;
    /** Punti di percentuale minimi perché una ricarica intera serva a calcolare la capacità. */
    static final float MIN_PUNTI = 10f;

    private StimaRicarica() {
    }

    /** Una ricarica salvata, quanto serve per la capacità. */
    static final class Dato {
        final float kwh, da, a;
        final boolean intera;

        Dato(float kwh, float da, float a, boolean intera) {
            this.kwh = kwh;
            this.da = da;
            this.a = a;
            this.intera = intera;
        }
    }

    /**
     * Capacità utile ricavata dalle ricariche intere, arrotondata al taglio più vicino; NaN se non ce ne sono abbastanza
     * o se il valore è lontano da tutti i tagli (più del 20 %).
     */
    static float capacita(List<Dato> ricariche) {
        List<Float> v = new ArrayList<>();
        if (ricariche != null) {
            for (Dato d : ricariche) {
                if (!d.intera || Float.isNaN(d.da) || Float.isNaN(d.a) || d.kwh <= 0) continue;
                float punti = d.a - d.da;
                if (punti < MIN_PUNTI) continue;
                v.add(d.kwh * 100f / punti);
            }
        }
        if (v.isEmpty()) return Float.NaN;
        Collections.sort(v);
        float med = v.size() % 2 == 1 ? v.get(v.size() / 2) : (v.get(v.size() / 2 - 1) + v.get(v.size() / 2)) / 2f;
        int best = -1;
        float diff = Float.MAX_VALUE;
        for (int k = 0; k < UTILI.length; k++) {
            float d = Math.abs(med - UTILI[k]);
            if (d < diff) {
                diff = d;
                best = k;
            }
        }
        return diff <= UTILI[best] * 0.20f ? UTILI[best] : Float.NaN;
    }

    /** Nome della batteria per una capacità utile ("64 kWh"), null se non è uno dei tagli. */
    static String nome(float cap) {
        for (int k = 0; k < UTILI.length; k++) if (Math.abs(cap - UTILI[k]) < 0.05f) return NOMI[k];
        return null;
    }

    /** kWh del tratto senza letture: (percentuale dopo − percentuale prima) / 100 × capacità; NaN se manca un dato. */
    static float kwhBuco(float socPrima, float socDopo, float cap) {
        if (Float.isNaN(socPrima) || Float.isNaN(socDopo) || Float.isNaN(cap) || cap <= 0) return Float.NaN;
        return Math.max(0f, socDopo - socPrima) / 100f * cap;
    }

    /**
     * Fine stimata della ricarica dopo un buco: dall'ultima lettura si aggiunge il tempo che serve a caricare i kWh del
     * buco alla potenza vista prima (kW), senza mai andare oltre la lettura successiva (ora). Senza potenza: ultima
     * lettura (la durata non si inventa).
     */
    static long fineStimata(long ultimaLettura, long ora, float kwhBuco, float kw) {
        if (Float.isNaN(kwhBuco) || Float.isNaN(kw) || kw <= 0.3f) return ultimaLettura;
        long ms = (long) (kwhBuco / kw * 3_600_000f);
        return Math.min(ora, ultimaLettura + Math.max(0, ms));
    }

    /** Valore della colonna «parziale» del registro: 0 intera, 1 parziale, 2 con stima. */
    static int colonna(boolean parziale, boolean stima) {
        return parziale ? 1 : stima ? 2 : 0;
    }

    /** Riga breve per i log: «buco 3 h 12 min · +18.4 kWh stimati (64 kWh)» (niente orari). */
    static String riga(long buco, float kwh, float cap, boolean presunta) {
        long min = Math.max(0, buco / 60_000);
        String t = min >= 60 ? (min / 60) + " h " + (min % 60) + " min" : min + " min";
        String c = nome(cap);
        return "buco " + t + (Float.isNaN(kwh) ? " · kWh non stimabili"
                : String.format(Locale.US, " · +%.2f kWh stimati (%s%s)", kwh, c == null ? "?" : c, presunta ? ", capacità presunta" : ""));
    }
}
