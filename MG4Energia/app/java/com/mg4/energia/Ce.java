// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.File;

/**
 * 0.2.8: unica porta verso la memoria cifrata (CE) dell'app: file, cache e preferenze normali. Prima dello sblocco
 * nessuno deve arrivarci (i chiamanti passano prima da {@link AvvioBloccato#pronto}); se succede lo stesso, conta una
 * violazione (verifica.avvioBloccato e le prove lo controllano) ma non ferma l'app.
 */
final class Ce {
    private Ce() {
    }

    private static void controlla(Context c, String punto) {
        if (!Utente.sbloccato(c)) AvvioBloccato.violazione(punto);
    }

    static File files(Context c, String punto) {
        controlla(c, punto);
        return c.getFilesDir();
    }

    static File cache(Context c, String punto) {
        controlla(c, punto);
        return c.getCacheDir();
    }

    static SharedPreferences prefs(Context c, String name) {
        controlla(c, name);
        return c.getSharedPreferences(name, Context.MODE_PRIVATE);
    }
}
