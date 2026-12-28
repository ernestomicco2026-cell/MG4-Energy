// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

/**
 * 0.2.7 (regola comune): «Salta questa versione» di MG4 Store. Lo Store scrive Settings.Global
 * «mg4_salta_com.mg4.energia» = versione saltata (testo); l'app non la propone né la installa da sola. La versione
 * successiva sì, e un aggiornamento obbligatorio (sotto la «minima») non si salta mai. Logica pura.
 */
final class Salta {
    static final String CHIAVE = "mg4_salta_com.mg4.energia";

    private Salta() {
    }

    static boolean salta(String saltata, String ultima, boolean obbligatoria) {
        if (obbligatoria || saltata == null || ultima == null) return false;
        String a = norm(saltata), b = norm(ultima);
        return !a.isEmpty() && a.equals(b);
    }

    private static String norm(String v) {
        String s = v.trim();
        if (s.startsWith("v") || s.startsWith("V")) s = s.substring(1);
        return s;
    }
}
