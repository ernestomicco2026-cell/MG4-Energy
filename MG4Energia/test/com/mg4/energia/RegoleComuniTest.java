// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

/** 0.2.7: prove del tema dal launcher (mg4_tema) e di «Salta questa versione», senza Android. */
public class RegoleComuniTest {
    private static int failed;

    private static void check(String what, boolean ok) {
        if (!ok) {
            failed++;
            System.out.println("NO  " + what);
        }
    }

    public static void main(String[] a) {
        check("tema: giorno", Boolean.TRUE.equals(TemaLauncher.valore("giorno")));
        check("tema: notte", Boolean.FALSE.equals(TemaLauncher.valore("notte")));
        check("tema: vuota = non vale", TemaLauncher.valore("") == null);
        check("tema: valore strano = non vale", TemaLauncher.valore("Notte!") == null && TemaLauncher.valore("1") == null);
        check("tema: launcher assente (chiave null)", TemaLauncher.valore(null) == null);
        check("tema: spazi intorno", Boolean.TRUE.equals(TemaLauncher.valore(" giorno ")));
        check("fonte: launcher vince sulla scelta", TemaLauncher.FONTE_LAUNCHER.equals(TemaLauncher.fonte("notte", true)));
        check("fonte: scelta dell'app senza launcher", TemaLauncher.FONTE_SCELTA.equals(TemaLauncher.fonte("", true)));
        check("fonte: sistema", TemaLauncher.FONTE_SISTEMA.equals(TemaLauncher.fonte(null, false)));
        check("riga tema.cambio", TemaLauncher.riga(false, "launcher", 120).equals("tema.cambio = notte · fonte launcher · 120 ms dopo il cambio della chiave")
                && TemaLauncher.riga(true, "sistema", -1).equals("tema.cambio = giorno · fonte sistema"));
        check("salta: stessa versione", Salta.salta("0.2.8", "0.2.8", false));
        check("salta: la successiva no", !Salta.salta("0.2.8", "0.2.9", false));
        check("salta: obbligatoria mai", !Salta.salta("0.2.8", "0.2.8", true));
        check("salta: chiave vuota o assente", !Salta.salta("", "0.2.8", false) && !Salta.salta(null, "0.2.8", false));
        check("salta: con la v davanti", Salta.salta("v0.2.8", "0.2.8", false));
        if (failed > 0) {
            System.out.println("RegoleComuniTest: " + failed + " prove non riuscite");
            System.exit(1);
        }
        System.out.println("RegoleComuniTest: tutto a posto");
    }
}
