// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import java.util.Locale;

/**
 * 0.2.6: modalità officina, parte senza Android (prove in test/prove.sh). Lo stato vero è in {@link OfficinaStato}.
 * <ul>
 * <li>Officina di Energia: 1, 3 o 7 giorni da Impostazioni → Sistema (come il launcher), «Termina» la chiude prima.</li>
 * <li>Officina comune con MG4 Store: Settings.Global «mg4_officina_fino» = ora di fine in millisecondi UTC, come testo.
 * Vuota, 0, non numerica o già passata = nessuna officina comune. La scrive lo Store; Energia la legge e non la scrive
 * mai.</li>
 * <li>Attiva se è attiva la sua OPPURE quella comune; fine = la più lontana delle due.</li>
 * </ul>
 * In officina: l'originale si apre come prima (Guardiano non sostituisce, senza mai disattivarla), aggiornamenti
 * automatici e avvisi sospesi, invio ad ABRP in pausa.
 */
final class Officina {
    static final String CHIAVE_COMUNE = "mg4_officina_fino";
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

    /** Fine dell'officina di Energia se è attiva adesso, altrimenti 0. */
    static long propria(long fino, long ora) {
        return fino > ora ? fino : 0;
    }

    /** Fine dell'officina in vigore (la più lontana delle due), 0 = nessuna. */
    static long fine(long propriaFino, String comuneTesto, long ora) {
        return Math.max(propria(propriaFino, ora), comune(comuneTesto, ora));
    }

    static boolean attiva(long propriaFino, String comuneTesto, long ora) {
        return fine(propriaFino, comuneTesto, ora) > 0;
    }

    /** Da dove viene: "Energia", "comune", "Energia e comune", null se nessuna. */
    static String fonte(long propriaFino, String comuneTesto, long ora) {
        boolean p = propria(propriaFino, ora) > 0, c = comune(comuneTesto, ora) > 0;
        return p && c ? "Energia e comune" : p ? "Energia" : c ? "comune" : null;
    }

    /** Fine di una nuova officina di Energia di n giorni (solo 1, 3 o 7; altrimenti 0). */
    static long nuova(int giorni, long ora) {
        for (int g : GIORNI) if (g == giorni) return ora + giorni * GIORNO_MS;
        return 0;
    }

    /** Ora di fine per i log, in UTC con Locale.US (non è un dato personale: è una scelta dell'app). */
    static String ora(long ms) {
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm 'UTC'", Locale.US);
        f.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
        return f.format(new java.util.Date(ms));
    }
}
