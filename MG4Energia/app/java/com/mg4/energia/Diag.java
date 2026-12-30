// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import android.content.Context;

/** Righe di diagnostica dei file presi dal launcher (ChargePack, ChargeFrames, ChargeAnimView): vanno negli eventi. */
final class Diag {
    private static volatile Context ctx;
    private static final java.util.Map<String, String> LAST = new java.util.concurrent.ConcurrentHashMap<>();

    private Diag() {
    }

    static void init(Context c) {
        ctx = c.getApplicationContext();
    }

    static void put(String key, String value) {
        if (value == null || value.equals(LAST.put(key, value))) return;   // solo quando cambia
        Context c = ctx;
        if (c != null) Store.event(c, key + " = " + value);
    }

    /**
     * 0.2.7: come put, ma la stessa riga al massimo una volta al giorno anche fra un riavvio e l'altro (regola dei log:
     * un errore che si ripete una sola volta al giorno). Il giorno si salva solo dopo lo sblocco dell'utente.
     */
    static void putDaily(String key, String value) {
        if (value == null || value.equals(LAST.get(key))) return;
        Context c = ctx;
        if (c == null) return;
        try {
            // 0.2.8: prima dello sblocco il giorno salvato non si legge: la riga si riprova alla prossima occasione
            if (!AvvioBloccato.pronto(c, "diag.giorno", null)) return;
            LAST.put(key, value);
            android.content.SharedPreferences sp = Ce.prefs(c, "mg4energia_diag");
            String day = new java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(new java.util.Date());
            String mark = day + "|" + value;
            if (mark.equals(sp.getString("giorno." + key, null))) return;
            sp.edit().putString("giorno." + key, mark).apply();
        } catch (Throwable ignored) {
        }
        Store.event(c, key + " = " + value);
    }

    static void error(String key, String value) {
        put(key, "errore " + value);
    }
}
