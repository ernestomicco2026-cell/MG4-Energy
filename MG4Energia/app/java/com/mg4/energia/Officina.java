// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import java.util.Locale;

/**
 * Modalità officina, parte senza Android (prove in test/prove.sh). Lo stato vero è in {@link OfficinaStato}.
 * <p>
 * 0.2.7 (regola comune, allegato 1): c'è una sola officina, comune a tutte le app MG4.
 * <ul>
 * <li>Settings.Global «mg4_officina_fino» = ora di fine in millisecondi UTC, come testo. Vuota, «0», non numerica o
 * già passata = spenta. «mg4_officina_da» = pacchetto che l'ha accesa (facoltativa).</li>
 * <li>Energia la può accendere (1, 3 o 7 giorni) e terminare (scrive «0») se ha il permesso di scrittura; altrimenti
 * mostra lo stato e «Apri MG4 Store».</li>
 * <li>La vecchia officina di Energia (0.2.6, salvata nelle preferenze) passa nella chiave comune solo se finisce più
 * tardi, poi il suo stato si cancella.</li>
 * </ul>
 * In officina: l'originale si apre come prima (Guardiano non sostituisce, senza mai disattivarla), aggiornamenti
 * automatici, novità e avvisi sospesi, invio ad ABRP in pausa.
 */
final class Officina {
    static final String CHIAVE_COMUNE = "mg4_officina_fino", CHIAVE_DA = "mg4_officina_da";
    static final int[] GIORNI = {1, 3, 7};
    static final long GIORNO_MS = 24L * 3600 * 1000;

    private Officina() {
    }

    /** Fine dell'officina comune (ms) se è attiva adesso, altrimenti 0. */
    static long comune(String testo, long ora) {
        if (testo == null) return 0;
        try {
            long v = Long.parseLong(testo.trim());
            return v > ora ? v : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    static boolean attiva(String testo, long ora) {
        return comune(testo, ora) > 0;
    }

    /** Fine di una nuova officina di n giorni (solo 1, 3 o 7; altrimenti 0). */
    static long nuova(int giorni, long ora) {
        for (int g : GIORNI) if (g == giorni) return ora + giorni * GIORNO_MS;
        return 0;
    }

    /**
     * Passaggio dalla vecchia officina di Energia: il testo da scrivere nella chiave comune, o null se non c'è niente da
     * scrivere (vecchia spenta o scaduta, oppure la comune finisce già dopo).
     */
    static String passaggio(long vecchiaFino, String comuneTesto, long ora) {
        if (vecchiaFino <= ora) return null;
        return vecchiaFino > comune(comuneTesto, ora) ? String.valueOf(vecchiaFino) : null;
    }

    /** Ora di fine per i log, in UTC con Locale.US (non è un dato personale: è una scelta dell'utente). */
    static String ora(long ms) {
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm 'UTC'", Locale.US);
        f.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
        return f.format(new java.util.Date(ms));
    }

    /** Riga «officina.stato» quando è accesa. */
    static String rigaAccesa(String da, long fine) {
        return "officina.stato = accesa da " + (da == null || da.trim().isEmpty() ? "app sconosciuta" : da.trim()) + " fino al " + ora(fine);
    }

    /** Riga «officina.stato» quando si spegne: scaduta, oppure «Termina» dall'app che ha scritto «0». */
    static String rigaSpenta(String testo, String da, long ora) {
        boolean zero = testo != null && testo.trim().equals("0");
        if (zero && da != null && !da.trim().isEmpty()) return "officina.stato = spenta (Termina da " + da.trim() + ")";
        if (zero || testo == null || testo.trim().isEmpty()) return "officina.stato = spenta (Termina)";
        return "officina.stato = spenta (scaduta)";
    }
}
