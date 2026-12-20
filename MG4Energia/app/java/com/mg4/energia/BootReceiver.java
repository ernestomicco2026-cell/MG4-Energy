// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** All'accensione (e dopo un aggiornamento) riattiva il Guardiano: la sostituzione resta legata alla verifica. */
public final class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        Diag.init(c);
        Guardiano.ensureEnabled(c);
        Store.event(c, "avvio: " + (i == null ? "?" : i.getAction()));
    }
}
