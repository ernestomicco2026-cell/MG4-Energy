// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageInstaller;
import android.os.Handler;
import android.os.Looper;

/**
 * 0.2.6: «Disinstalla» come MG4 Store (Installer.uninstall): PackageInstaller.uninstall con DELETE_PACKAGES (firma
 * platform, nessuna conferma di sistema). Prima si usava ACTION_DELETE, che con targetSdk 28 e senza
 * REQUEST_DELETE_PACKAGES il sistema ignorava (SWI133). Se riesce il processo finisce subito: per questo la riga
 * «disinstallazione esito: avviata» parte prima nei log; se dopo 10 s l'app è ancora qui o arriva un errore, si scrive
 * l'esito e si mostra il messaggio con «Disinstalla da MG4 Store».
 */
final class Disinstalla {
    private Disinstalla() {
    }

    interface Esito {
        /** Sul thread principale: solo se la disinstallazione non è riuscita. */
        void fallita(String motivo);
    }

    private static final String ACTION = "com.mg4.energia.DISINSTALLA";
    private static final long ATTESA_MS = 10_000;

    static void avvia(Context ctx, Esito cb) {
        final Context app = ctx.getApplicationContext();
        final Handler h = new Handler(Looper.getMainLooper());
        final boolean[] chiuso = {false};
        final BroadcastReceiver[] rec = new BroadcastReceiver[1];
        final Runnable fine = () -> {
            if (chiuso[0]) return;
            chiuso[0] = true;
            try {
                app.unregisterReceiver(rec[0]);
            } catch (Throwable ignored) {
            }
        };
        rec[0] = new BroadcastReceiver() {
            @Override
            public void onReceive(Context c, Intent i) {
                int st = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
                if (st == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                    // senza il permesso concesso il sistema chiede conferma: si apre la sua finestra
                    Intent confirm = i.getParcelableExtra(Intent.EXTRA_INTENT);
                    Store.event(app, "disinstallazione esito: conferma di sistema richiesta");
                    if (confirm != null) app.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    return;
                }
                if (chiuso[0]) return;
                fine.run();
                if (st == PackageInstaller.STATUS_SUCCESS) {
                    Store.event(app, "disinstallazione esito: riuscita");
                    return;
                }
                String msg = i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
                Store.event(app, "disinstallazione esito: non riuscita (stato " + st + (msg != null ? ", " + msg : "") + ")");
                LogSend.send(app, "disinstallazione", null);
                cb.fallita(msg != null ? msg : "stato " + st);
            }
        };
        app.registerReceiver(rec[0], new IntentFilter(ACTION));
        Store.event(app, "disinstallazione esito: avviata (PackageInstaller)");
        // se riesce il processo finisce subito: prima si lascia partire questa riga dei log (al massimo 3 s)
        final boolean[] partita = {false};
        final Runnable vai = () -> {
            if (partita[0]) return;
            partita[0] = true;
            try {
                PendingIntent pend = PendingIntent.getBroadcast(app, 26,
                        new Intent(ACTION).setPackage(app.getPackageName()), PendingIntent.FLAG_UPDATE_CURRENT);
                app.getPackageManager().getPackageInstaller().uninstall(app.getPackageName(), pend.getIntentSender());
            } catch (Throwable e) {
                fine.run();
                Store.event(app, "disinstallazione esito: non riuscita (" + e.getClass().getSimpleName() + ")");
                LogSend.send(app, "disinstallazione", null);
                cb.fallita(e.getClass().getSimpleName());
                return;
            }
            h.postDelayed(() -> {
                if (chiuso[0]) return;
                fine.run();
                Store.event(app, "disinstallazione esito: nessuna risposta dopo 10 s (app ancora installata)");
                LogSend.send(app, "disinstallazione", null);
                cb.fallita("timeout");
            }, ATTESA_MS);
        };
        LogSend.send(app, "disinstallazione", r -> h.post(vai));
        h.postDelayed(vai, 3000);
    }
}
