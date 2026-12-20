// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import android.app.job.JobParameters;
import android.app.job.JobService;

/**
 * 0.2.0: parte quando c'è una rete senza limiti (Wi-Fi, NETWORK_TYPE_UNMETERED) e riprende gli scaricamenti messi in
 * pausa perché la rete era passata ai dati: aggiornamento dell'app e pacchetto dell'animazione, da dove erano rimasti.
 */
public final class ReteJob extends JobService {
    @Override
    public boolean onStartJob(JobParameters params) {
        try {
            Store.event(this, "aggiornamento.rete: wifi tornato, riprendo gli scaricamenti in pausa");
            Updater.get(this).resumePaused();
            ChargePack.resumePaused(this);
        } catch (Throwable e) {
            Store.event(this, "aggiornamento.rete: ripresa non riuscita " + e);
        }
        return false;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return false;
    }
}
