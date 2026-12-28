// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 0.2.7 (issue #2, statistiche a zero su SWI69/SWI132): studio in sola lettura delle proprietà del CarService di
 * consumi e distanze. Per ognuna: letta o no, primo e ultimo valore, se cambia. Dei contachilometri (ODO, MILEAGE) nei
 * log va solo «letto» e di quanto cambia, mai il valore totale dell'auto. Nessuna data, nessun orario.
 */
final class StudioConsumi {
    private StudioConsumi() {
    }

    private static final class Voce {
        float first = Float.NaN, last = Float.NaN;
        int letture;
    }

    private static final Map<String, Voce> VOCI = new LinkedHashMap<>();

    static synchronized void prova(String nome, float v) {
        Voce x = VOCI.get(nome);
        if (x == null) VOCI.put(nome, x = new Voce());
        if (Float.isNaN(v)) return;
        if (Float.isNaN(x.first)) x.first = v;
        x.last = v;
        x.letture++;
    }

    private static boolean soloVariazione(String nome) {
        return nome.contains("ODO") || nome.contains("MILEAGE");
    }

    private static String num(float v) {
        return v == Math.rint(v) ? String.format(Locale.US, "%.0f", v) : String.format(Locale.US, "%.2f", v);
    }

    /** Riga per il log: «nome = valore» per ogni proprietà letta, «non letta» per le altre. */
    static synchronized String riga(String modello) {
        StringBuilder b = new StringBuilder(modello);
        int lette = 0;
        for (Map.Entry<String, Voce> e : VOCI.entrySet()) {
            Voce x = e.getValue();
            b.append(" · ").append(e.getKey()).append(" = ");
            if (x.letture == 0) {
                b.append("non letta");
                continue;
            }
            lette++;
            b.append(soloVariazione(e.getKey()) ? "letto" : num(x.last));
        }
        return b.append(" · lette ").append(lette).append(" di ").append(VOCI.size()).toString();
    }

    /** Per la verifica: se ogni proprietà letta cambia durante l'accensione (primo → ultimo). */
    static synchronized String cambi() {
        if (VOCI.isEmpty()) return "non ancora letto (si legge alla terza lettura del CarService)";
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, Voce> e : VOCI.entrySet()) {
            Voce x = e.getValue();
            if (x.letture == 0) continue;
            if (b.length() > 0) b.append(" · ");
            boolean cambia = x.first != x.last;
            b.append(e.getKey()).append(cambia ? " cambia " : " ferma ");
            b.append(soloVariazione(e.getKey()) ? (cambia ? "(+" + num(x.last - x.first) + ")" : "") : "(" + num(x.first) + (cambia ? " → " + num(x.last) : "") + ")");
            b.append(" in ").append(x.letture).append(" letture");
        }
        return b.length() == 0 ? "nessuna proprietà letta" : b.toString();
    }
}
