// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

/**
 * 0.2.7 (regola comune «tema dal launcher»): MG4 Launcher scrive Settings.Global «mg4_tema» = «giorno» o «notte»
 * («» quando smette). Logica pura, provata da test/prove.sh.
 */
final class TemaLauncher {
    static final String KEY = "mg4_tema";
    static final String FONTE_LAUNCHER = "launcher", FONTE_SISTEMA = "sistema", FONTE_SCELTA = "scelta dell'app";

    private TemaLauncher() {
    }

    /** true = giorno, false = notte, null = la chiave non vale (vuota, assente o con un altro valore). */
    static Boolean valore(String v) {
        if (v == null) return null;
        String s = v.trim();
        if (s.equals("giorno")) return Boolean.TRUE;
        if (s.equals("notte")) return Boolean.FALSE;
        return null;
    }

    /** Fonte del tema: il launcher vince; poi la scelta a mano dell'app; altrimenti il tema di sistema/orario. */
    static String fonte(String chiave, boolean sceltaAMano) {
        if (valore(chiave) != null) return FONTE_LAUNCHER;
        return sceltaAMano ? FONTE_SCELTA : FONTE_SISTEMA;
    }

    /** Riga di log tema.cambio. */
    static String riga(boolean giorno, String fonte, long msDopo) {
        return "tema.cambio = " + (giorno ? "giorno" : "notte") + " · fonte " + fonte
                + (msDopo >= 0 ? " · " + msDopo + " ms dopo il cambio della chiave" : "");
    }
}
