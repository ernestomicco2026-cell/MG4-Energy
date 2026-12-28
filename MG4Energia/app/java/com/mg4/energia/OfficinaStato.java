// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import android.app.AlarmManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.HandlerThread;
import android.provider.Settings;

/**
 * Stato dell'officina comune sull'auto (regole in {@link Officina}). Dalla 0.2.7 l'officina è una sola, comune a tutte
 * le app MG4: la chiave Settings.Global «mg4_officina_fino» si legge all'avvio, se ne seguono i cambi con un
 * ContentObserver, alla scadenza parte un allarme; con il permesso WRITE_SECURE_SETTINGS Energia la accende e la
 * termina. Quando finisce ripartono gli aggiornamenti rimandati.
 */
final class OfficinaStato {
    private static boolean osservata, migrata;
    private static Handler work;
    private static AlarmManager.OnAlarmListener allarme;
    private static long allarmeFine;
    /** Ultimo stato scritto nel log (-1 = nessuno ancora) e giorno dell'ultima riga mentre è attiva. */
    private static long logFine = -1;
    private static String logGiorno = "";
    /** Ultima cosa fatta da Energia (per verifica.officina). */
    private static String fatto = "niente";

    private OfficinaStato() {
    }

    static String comune(Context c) {
        return global(c, Officina.CHIAVE_COMUNE);
    }

    static String da(Context c) {
        return global(c, Officina.CHIAVE_DA);
    }

    private static String global(Context c, String k) {
        try {
            return Settings.Global.getString(c.getContentResolver(), k);
        } catch (Throwable e) {
            return null;
        }
    }

    static long fine(Context c) {
        return Officina.comune(comune(c), System.currentTimeMillis());
    }

    static boolean attiva(Context c) {
        return fine(c) > 0;
    }

    /** Energia ha il permesso di scrivere la chiave comune? */
    static boolean puoScrivere(Context c) {
        return c.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS") == PackageManager.PERMISSION_GRANTED;
    }

    private static boolean scrivi(Context c, String fino) {
        try {
            Settings.Global.putString(c.getContentResolver(), Officina.CHIAVE_COMUNE, fino);
            try {
                Settings.Global.putString(c.getContentResolver(), Officina.CHIAVE_DA, c.getPackageName());
            } catch (Throwable ignored) {   // facoltativa
            }
            return true;
        } catch (Throwable e) {
            Store.event(c, "officina.stato: chiave comune non scritta (" + e.getClass().getSimpleName() + ") · resta «Apri MG4 Store»");
            return false;
        }
    }

    /** «Attiva» dopo la conferma: officina comune per 1, 3 o 7 giorni. */
    static boolean inizia(Context c, int giorni) {
        long f = Officina.nuova(giorni, System.currentTimeMillis());
        if (f == 0 || !scrivi(c, String.valueOf(f))) return false;
        fatto = "accesa per " + giorni + (giorni == 1 ? " giorno" : " giorni");
        controlla(c);
        return true;
    }

    /** «Termina»: scrive «0» (vale per tutte le app MG4). */
    static boolean termina(Context c) {
        if (!scrivi(c, "0")) return false;
        fatto = "terminata con Termina";
        controlla(c);
        return true;
    }

    /**
     * Passaggio dalla vecchia officina di Energia (0.2.6): la sua fine va nella chiave comune solo se più lontana, poi
     * il vecchio stato si cancella. Una volta per processo.
     */
    private static void migra(Context c) {
        if (migrata) return;
        migrata = true;
        long vecchia = Store.officinaFino(c);
        if (vecchia <= 0) return;
        String scrivere = Officina.passaggio(vecchia, comune(c), System.currentTimeMillis());
        boolean ok = scrivere == null || scrivi(c, scrivere);
        Store.removeOfficinaFino(c);
        Store.event(c, "officina.passaggio: vecchia officina di Energia " + (vecchia <= System.currentTimeMillis() ? "già scaduta"
                : scrivere == null ? "fino al " + Officina.ora(vecchia) + ", la comune finisce dopo: niente da scrivere"
                : ok ? "fino al " + Officina.ora(vecchia) + " scritta nella chiave comune" : "non scritta (manca il permesso)")
                + " · vecchio stato cancellato");
        if (scrivere != null && ok) fatto = "vecchia officina passata nella chiave comune";
    }

    /** Cambi e scadenza (osservatore, allarme, letture dell'auto): una riga per cambio, al massimo una al giorno se attiva. */
    static synchronized void controlla(Context c) {
        migra(c);
        long now = System.currentTimeMillis();
        String testo = comune(c);
        long f = Officina.comune(testo, now);
        String giorno = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(new java.util.Date(now));
        if (f > 0 && (f != logFine || !giorno.equals(logGiorno))) {
            Store.event(c, Officina.rigaAccesa(da(c), f));
            logGiorno = giorno;
        } else if (f == 0 && logFine > 0) {
            Store.event(c, Officina.rigaSpenta(testo, da(c), now));
            Updater.get(c).checkIfOld();   // gli aggiornamenti rimandati ripartono
            Updater.get(c).resumePaused();
        }
        logFine = f;
        pianifica(c, f);
    }

    /** Allarme alla scadenza (vive con il processo del servizio, sempre acceso). */
    private static void pianifica(Context c, long f) {
        if (work == null || f == allarmeFine) return;
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        if (allarme != null) am.cancel(allarme);
        allarme = null;
        allarmeFine = f;
        if (f <= 0) return;
        final Context app = c.getApplicationContext();
        allarme = () -> controlla(app);
        try {
            am.setExact(AlarmManager.RTC_WAKEUP, f + 1000, "mg4-energia-officina", allarme, work);
        } catch (Throwable e) {
            allarme = null;
        }
    }

    /** Segue i cambi della chiave comune (una volta per processo). */
    static synchronized void osserva(Context c) {
        if (osservata) return;
        final Context app = c.getApplicationContext();   // Store è nella memoria non cifrata: va bene anche prima dello sblocco
        osservata = true;
        HandlerThread t = new HandlerThread("mg4-energia-officina");
        t.start();
        work = new Handler(t.getLooper());
        try {
            app.getContentResolver().registerContentObserver(Settings.Global.getUriFor(Officina.CHIAVE_COMUNE), false,
                    new ContentObserver(work) {
                        @Override
                        public void onChange(boolean self) {
                            controlla(app);
                        }
                    });
        } catch (Throwable e) {
            Store.event(app, "officina.stato: osservatore della chiave comune non riuscito (" + e.getClass().getSimpleName() + ")");
        }
        work.post(() -> controlla(app));
    }

    /** Riga di verifica.officina. */
    static String verifica(Context c) {
        String com = comune(c);
        long now = System.currentTimeMillis();
        long f = Officina.comune(com, now);
        String chiave = com == null ? "assente" : com.trim().isEmpty() ? "vuota" : com.trim().equals("0") ? "0"
                : f > 0 ? "fino al " + Officina.ora(f) : "passata o non valida";
        String body = "chiave " + chiave + " · da " + (da(c) == null ? "—" : da(c)) + " · permesso di scrittura " + (puoScrivere(c) ? "sì" : "no")
                + " · osservatore " + (osservata ? "sì" : "no") + " · allarme " + (allarme != null ? "sì" : "no")
                + " · fatto da Energia: " + fatto + " · meta-data mg4.officina_comune 1";
        return f > 0 ? Verifiche.SI + " attiva · Guardiano non sostituisce, aggiornamenti, novità e ABRP in pausa · " + body
                : Verifiche.SI + " spenta · " + body;
    }
}
