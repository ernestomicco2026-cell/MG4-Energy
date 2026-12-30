// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.List;

/**
 * 0.2.8 (regola comune «avvio prima dello sblocco»): all'accensione la memoria cifrata (CE) dell'app non c'è per
 * qualche secondo. Chi ne ha bisogno passa da {@link #pronto}: prima dello sblocco il lavoro va in coda e parte una
 * volta sola a ACTION_USER_UNLOCKED (ricevitore registrato: questo evento non arriva ai ricevitori del manifesto) o,
 * se il processo nasce dopo, al BOOT_COMPLETED o al primo uso a utente sbloccato. Una riga di log per accensione.
 */
final class AvvioBloccato {
    private static AvvioCoda CODA = new AvvioCoda();
    private static boolean registrato, visto, scritto;
    private static long bloccatoDa = -1, sbloccatoDopoMs = -1;

    private AvvioBloccato() {
    }

    /**
     * true se la memoria cifrata si può usare adesso. Altrimenti mette il lavoro in coda (per chiave), si iscrive allo
     * sblocco e restituisce false: il chiamante si ferma lì.
     */
    static boolean pronto(Context c, String punto, Runnable lavoro) {
        boolean ok = Utente.sbloccato(c);
        if (ok) {
            if (!CODA.sbloccato()) sblocca(c.getApplicationContext());
            return true;
        }
        visto = true;
        if (bloccatoDa < 0) bloccatoDa = SystemClock.elapsedRealtime();
        CODA.rimanda(punto, lavoro, false);
        iscrivi(c.getApplicationContext());
        return false;
    }

    /** Usata da {@link Ce} quando qualcuno apre la memoria cifrata senza esser passato da {@link #pronto}. */
    static void violazione(String punto) {
        CODA.violazione(punto);
    }

    private static synchronized void iscrivi(Context app) {
        if (registrato) return;
        registrato = true;
        try {
            app.registerReceiver(new BroadcastReceiver() {
                @Override
                public void onReceive(Context c, Intent i) {
                    sblocca(c.getApplicationContext());
                }
            }, new IntentFilter(Intent.ACTION_USER_UNLOCKED), null, new Handler(Looper.getMainLooper()));
        } catch (Throwable e) {
            registrato = false;
        }
    }

    /** Sblocco arrivato (ricevitore, BOOT_COMPLETED o primo uso a utente sbloccato): lavori rimandati, una volta sola. */
    static void sblocca(Context app) {
        if (!Utente.sbloccato(app)) return;
        List<Runnable> l = CODA.sblocca();
        if (visto && sbloccatoDopoMs < 0 && bloccatoDa >= 0) sbloccatoDopoMs = SystemClock.elapsedRealtime() - bloccatoDa;
        for (Runnable r : l) {
            try {
                r.run();
            } catch (Throwable e) {
                Store.event(app, "avvio.bloccato: lavoro rimandato non riuscito (" + e.getClass().getSimpleName() + ")");
            }
        }
        if (visto && !scritto) {   // una riga per accensione, solo se l'app è partita prima dello sblocco
            scritto = true;
            Store.event(app, riga());
        }
    }

    static String riga() {
        return "avvio.bloccato: sblocco dopo " + secondi() + " · accessi rimandati " + CODA.rimandati()
                + " (" + CODA.punti() + ") · lavori eseguiti allo sblocco " + CODA.eseguiti()
                + " · accessi alla memoria cifrata prima dello sblocco " + CODA.violazioni();
    }

    private static String secondi() {
        if (sbloccatoDopoMs < 0) return visto ? "non ancora arrivato" : "—";
        return String.format(java.util.Locale.US, "%.1f s", sbloccatoDopoMs / 1000.0);
    }

    /** Riga di verifica.avvioBloccato. */
    static String verifica() {
        if (!visto) return "✓ app partita a utente già sbloccato (nessun accesso da rimandare)";
        return (CODA.violazioni() == 0 ? "✓ " : "✗ ") + "rimandati " + CODA.rimandati() + " accessi · sblocco dopo " + secondi()
                + " · lavori eseguiti " + CODA.eseguiti() + " · in coda " + CODA.inCoda() + " · accessi prima dello sblocco "
                + CODA.violazioni() + " (" + CODA.punti() + ")";
    }

    /** Solo per le prove: una nuova accensione nello stesso processo (nella vita vera l'utente non si riblocca). */
    static synchronized void azzeraPerProve() {
        CODA = new AvvioCoda();
        visto = false;
        scritto = false;
        bloccatoDa = -1;
        sbloccatoDopoMs = -1;
    }

    /** Solo per le prove. */
    static int violazioni() {
        return CODA.violazioni();
    }

    static int eseguiti() {
        return CODA.eseguiti();
    }
}
