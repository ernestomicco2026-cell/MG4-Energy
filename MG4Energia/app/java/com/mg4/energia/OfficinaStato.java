// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import android.content.Context;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;

/**
 * 0.2.6: stato della modalità officina sull'auto (regole in {@link Officina}). La propria fine sta in Store; quella
 * comune si legge da Settings.Global «mg4_officina_fino» (la scrive MG4 Store, Energia non la scrive mai) e se ne
 * seguono i cambi con un ContentObserver. La scadenza si controlla a ogni lettura dell'auto (thread di Auto), quindi
 * torna tutto com'era da solo anche dopo un riavvio dell'auto.
 */
final class OfficinaStato {
    private static boolean osservata;
    /** Ultimo stato scritto nel log (per scrivere solo i cambi). */
    private static long logFine = -1;
    private static String logFonte;

    private OfficinaStato() {
    }

    static String comune(Context c) {
        try {
            return Settings.Global.getString(c.getContentResolver(), Officina.CHIAVE_COMUNE);
        } catch (Throwable e) {
            return null;
        }
    }

    static long fine(Context c) {
        return Officina.fine(Store.officinaFino(c), comune(c), System.currentTimeMillis());
    }

    static boolean attiva(Context c) {
        return fine(c) > 0;
    }

    /** "Energia", "comune", "Energia e comune" o null. */
    static String fonte(Context c) {
        return Officina.fonte(Store.officinaFino(c), comune(c), System.currentTimeMillis());
    }

    /** Officina di Energia per 1, 3 o 7 giorni (non tocca quella comune). */
    static void inizia(Context c, int giorni) {
        long f = Officina.nuova(giorni, System.currentTimeMillis());
        if (f == 0) return;
        Store.setOfficinaFino(c, f);
        Store.event(c, "officina: attiva fino a " + Officina.ora(f) + " (" + giorni + (giorni == 1 ? " giorno" : " giorni") + ", fonte Energia)");
        controlla(c);
    }

    /** «Termina»: chiude l'officina di Energia. Quella comune la chiude solo lo Store. */
    static void termina(Context c) {
        boolean era = Officina.propria(Store.officinaFino(c), System.currentTimeMillis()) > 0;
        Store.setOfficinaFino(c, 0);
        if (era) Store.event(c, "officina: annullata (fonte Energia)");
        if (Officina.comune(comune(c), System.currentTimeMillis()) > 0)
            Store.event(c, "officina: resta attiva quella comune (la chiude MG4 Store)");
        controlla(c);
    }

    /**
     * Scadenze e cambi (da Auto a ogni lettura e dall'osservatore): l'officina di Energia scaduta si azzera, e nel log
     * va una riga solo quando lo stato cambia.
     */
    static synchronized void controlla(Context c) {
        long now = System.currentTimeMillis();
        long p = Store.officinaFino(c);
        if (p > 0 && p <= now) {
            Store.setOfficinaFino(c, 0);
            Store.event(c, "officina: finita (fonte Energia, scaduta)");
        }
        long f = fine(c);
        String fo = fonte(c);
        if (logFine < 0) {   // primo controllo dopo l'avvio
            logFine = f;
            logFonte = fo;
            if (f > 0) Store.event(c, "officina: attiva fino a " + Officina.ora(f) + " (fonte " + fo + ")");
            return;
        }
        if (f == logFine && (fo == null ? logFonte == null : fo.equals(logFonte))) return;
        if (f > 0) Store.event(c, "officina: attiva fino a " + Officina.ora(f) + " (fonte " + fo + ")");
        else if (logFine > 0) Store.event(c, "officina: finita (fonte " + logFonte + ")");
        logFine = f;
        logFonte = fo;
    }

    /** Segue i cambi della chiave comune (una volta per processo). */
    static synchronized void osserva(Context c) {
        if (osservata) return;
        osservata = true;
        final Context app = c.getApplicationContext();
        try {
            app.getContentResolver().registerContentObserver(Settings.Global.getUriFor(Officina.CHIAVE_COMUNE), false,
                    new ContentObserver(new Handler(Looper.getMainLooper())) {
                        @Override
                        public void onChange(boolean self) {
                            new Thread(() -> controlla(app), "mg4-energia-officina").start();
                        }
                    });
        } catch (Throwable e) {
            Store.event(app, "officina: osservatore della chiave comune non riuscito (" + e.getClass().getSimpleName() + ")");
        }
        controlla(app);
    }

    /** Riga di verifica.officina. */
    static String verifica(Context c) {
        long p = Store.officinaFino(c);
        String com = comune(c);
        long now = System.currentTimeMillis();
        long f = Officina.fine(p, com, now);
        String body = "propria " + (Officina.propria(p, now) > 0 ? "fino a " + Officina.ora(p) : "spenta")
                + " · comune " + (Officina.comune(com, now) > 0 ? "fino a " + Officina.ora(Officina.comune(com, now))
                : com == null || com.trim().isEmpty() ? "assente" : "non attiva (" + (com.trim().equals("0") ? "0" : "passata o non valida") + ")")
                + " · osservatore " + (osservata ? "sì" : "no") + " · meta-data mg4.officina_comune 1";
        return f > 0 ? "attiva (fonte " + Officina.fonte(p, com, now) + ") · Guardiano non sostituisce, aggiornamenti e ABRP in pausa · " + body
                : Verifiche.SI + " non attiva · " + body;
    }
}
