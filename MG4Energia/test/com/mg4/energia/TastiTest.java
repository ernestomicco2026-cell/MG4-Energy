// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import java.util.Arrays;
import java.util.Collections;

/** 0.2.4: regola comune della X e dell'ingranaggio (Tasti), prove senza Android. */
public class TastiTest {
    private static int fails;

    static void check(String name, boolean ok) {
        System.out.println((ok ? "✓ " : "✗ ") + name);
        if (!ok) fails++;
    }

    static Tasti.Disegno grande(float l, float t, float s, float r, String icona, float iw, float ih, String fondo, String col) {
        return new Tasti.Disegno("schermata", l, t, s, s, r, icona, iw, ih, fondo, col, 1920, 0);
    }

    /** X piccola come la disegna EnergiaView.smallClose in un pannello. */
    static Tasti.Disegno piccola(String dove, float panelRight, float panelTop) {
        float cx = panelRight - 76, cy = panelTop + 66;
        return new Tasti.Disegno(dove, cx - 32, cy - 32, 64, 64, 32, "close", 30, 30, "chip", "text", panelRight, panelTop);
    }

    public static void main(String[] args) {
        Tasti.Disegno ok = grande(1920 - 40 - 72, 40, 72, 22, "x", 54, 40, "chip", "sub");
        check("X grande giusta", Tasti.grande(ok, 40).isEmpty());
        check("X grande: riquadro 72 sbagliato", !Tasti.grande(grande(1920 - 40 - 64, 40, 64, 22, "x", 54, 40, "chip", "sub"), 40).isEmpty());
        check("X grande: angoli 20", Tasti.grande(grande(1808, 40, 72, 20, "x", 54, 40, "chip", "sub"), 40).get(0).startsWith("angoli 20"));
        check("X grande: a 60 dal bordo", !Tasti.grande(grande(1920 - 60 - 72, 40, 72, 22, "x", 54, 40, "chip", "sub"), 40).isEmpty());
        check("X grande: disegno del launcher (viewport 24)", !Tasti.grande(ok, 24).isEmpty());
        check("X grande: colore text", Tasti.grande(grande(1808, 40, 72, 22, "x", 54, 40, "chip", "text"), 40).contains("colore text invece di sub"));
        check("X grande: non disegnata", Tasti.grande(null, 40).contains("non disegnato"));

        Tasti.Disegno imp = piccola("impostazioni", 1900, 20), curva = piccola("curva salvata", 1780, 60);
        check("X piccola delle impostazioni giusta (1824, 86)", Tasti.piccolo(imp, 24).isEmpty() && imp.l + 32 == 1824 && imp.t + 32 == 86);
        check("X piccola della curva salvata giusta", Tasti.piccolo(curva, 24).isEmpty());
        Tasti.Disegno vecchia = new Tasti.Disegno("curva salvata", 1780 - 40 - 72, 84, 72, 72, 22, "x", 54, 40, "chip", "sub", 1780, 60);
        check("vecchia X della curva (riquadro 72): non va", Tasti.piccolo(vecchia, 40).size() >= 3);

        String v = Tasti.verifica(ok, Arrays.asList(imp, curva), 40, 24, 24, true);
        check("verifica tutta giusta: ✓", v.startsWith("✓ ") && v.contains("X piccole giuste 2") && v.contains("menu a schede") && !v.contains("Ernesto"));
        v = Tasti.verifica(ok, Collections.singletonList(vecchia), 40, 24, 24, true);
        check("verifica con la vecchia X: ✗ con il motivo", v.startsWith("✗ ") && v.contains("X piccola curva salvata"));
        v = Tasti.verifica(ok, Collections.<Tasti.Disegno>emptyList(), 40, 24, 30, true);
        check("verifica con l'ingranaggio sbagliato: ✗", v.startsWith("✗ ") && v.contains("ingranaggio"));
        v = Tasti.verifica(ok, null, 40, 24, 24, false);
        check("verifica prima di aprire i pannelli: ✓ con nota", v.startsWith("✓ ") && v.contains("non ancora aperte"));

        if (fails > 0) {
            System.out.println(fails + " prove NON riuscite");
            System.exit(1);
        }
        System.out.println("tutte le prove dei tasti riuscite");
    }
}
