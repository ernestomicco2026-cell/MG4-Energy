// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import android.content.Context;
import android.os.UserManager;

/**
 * 0.2.7: l'utente ha già sbloccato la memoria cifrata (CE)? Prima dello sblocco (LOCKED_BOOT_COMPLETED, servizio
 * directBootAware) preferenze e file normali non si possono leggere: chi li usa all'accensione aspetta.
 */
final class Utente {
    private Utente() {
    }

    static boolean sbloccato(Context c) {
        try {
            UserManager um = (UserManager) c.getSystemService(Context.USER_SERVICE);
            return um == null || um.isUserUnlocked();
        } catch (Throwable e) {
            return true;
        }
    }
}
