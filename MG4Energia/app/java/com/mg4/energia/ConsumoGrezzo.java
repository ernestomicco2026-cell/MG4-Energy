// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 0.2.4: riga di studio «consumo.grezzo» per i log, senza Android (prove in test/prove.sh).
 * <p>
 * Sulla 0.2.3 SWI69 e SWI132 hanno la lista dei consumi piena ma nessun valore entra nella regola 1–100 kWh/100 km
 * (Consumo.buono). Prima di correggere si guardano i numeri così come arrivano: per la lista quanti sono, zeri,
 * negativi, NaN, minimo, massimo, media dei valori diversi da zero, tipi Java, i primi 5 e gli ultimi 5; per il
 * consumo al km (PER_KM) e la sua validità (PER_KM_V) gli ultimi 5 valori diversi letti, con il tipo; l'unità di
 * distanza (DIST_UNIT). Solo numeri e nomi di tipo: nessuna data, ora, posizione o altro dato personale. La schermata
 * non cambia: nessuna regola nuova di conversione.
 */
final class ConsumoGrezzo {
    /** Valori mostrati all'inizio e alla fine della lista. */
    static final int MOSTRA = 5;
    /** Lunghezza massima di un singolo valore nella riga (un testo strano non riempie il log). */
    static final int MAX_CAR = 16;

    private ConsumoGrezzo() {
    }

    // ---- lista ------------------------------------------------------------------------------------------------------

    /** Elementi della lista come arrivano: array Java, lista, Object[] o un valore solo. null = nessuna lista. */
    static Object[] elementi(Object raw) {
        if (raw == null) return null;
        if (raw instanceof Object[]) return (Object[]) raw;
        if (raw instanceof List) return ((List<?>) raw).toArray();
        if (raw.getClass().isArray()) {
            int n = java.lang.reflect.Array.getLength(raw);
            Object[] out = new Object[n];
            for (int k = 0; k < n; k++) out[k] = java.lang.reflect.Array.get(raw, k);
            return out;
        }
        return new Object[]{raw};
    }

    /** Tipo del contenitore: "float[]", "int[]", "Object[]", "ArrayList"... */
    static String contenitore(Object raw) {
        return raw == null ? "nessuna" : raw.getClass().getSimpleName();
    }

    /** Valore numerico di un elemento: numeri e testi con un numero; NaN per il resto (array, null, testo). */
    static double numero(Object e) {
        if (e instanceof Number) return ((Number) e).doubleValue();
        if (e instanceof String) {
            try {
                return Double.parseDouble(((String) e).trim());
            } catch (NumberFormatException ignored) {
                return Double.NaN;
            }
        }
        return Double.NaN;
    }

    /** true se l'elemento non è un numero (array, null, testo non numerico): conta a parte da NaN. */
    static boolean nonNumerico(Object e) {
        if (e instanceof Number) return false;
        if (e instanceof String) return Double.isNaN(numero(e)) && !"NaN".equals(((String) e).trim());
        return true;
    }

    /** Un elemento scritto così com'è arrivato (array compresi), accorciato a MAX_CAR caratteri. */
    static String grezzo(Object e) {
        String t;
        if (e == null) t = "null";
        else if (e instanceof Object[]) t = java.util.Arrays.deepToString((Object[]) e);
        else if (e.getClass().isArray()) t = java.util.Arrays.deepToString(elementi(e));
        else t = String.valueOf(e);
        t = t.replace(';', ',').replace('\n', ' ');
        return t.length() > MAX_CAR ? t.substring(0, MAX_CAR - 1) + "…" : t;
    }

    /** Nome del tipo Java di un elemento ("Float", "Double", "Integer", "String", "int[]", "null"). */
    static String tipo(Object e) {
        return e == null ? "null" : e.getClass().getSimpleName();
    }

    /**
     * Riassunto della lista: «lista <fonte> <contenitore>: N valori · zeri · negativi · NaN · non numerici · min · max ·
     * media≠0 · tipi · primi […] · ultimi […]». Con N ≤ 5 solo «valori […]»; gli ultimi non ripetono i primi.
     */
    static String lista(String fonte, Object raw) {
        Object[] el = elementi(raw);
        StringBuilder b = new StringBuilder("lista ").append(fonte).append(" (").append(contenitore(raw)).append(')');
        if (el == null) return b.append(": nessuna").toString();
        int n = el.length, zeri = 0, neg = 0, nan = 0, nonNum = 0, nz = 0;
        double min = Double.NaN, max = Double.NaN, sum = 0;
        Map<String, Integer> tipi = new LinkedHashMap<>();
        for (Object e : el) {
            String t = tipo(e);
            tipi.put(t, tipi.containsKey(t) ? tipi.get(t) + 1 : 1);
            if (nonNumerico(e)) {
                nonNum++;
                continue;
            }
            double v = numero(e);
            if (Double.isNaN(v) || Double.isInfinite(v)) {
                nan++;
                continue;
            }
            if (v == 0) zeri++;
            else {
                if (v < 0) neg++;
                sum += v;
                nz++;
            }
            if (Double.isNaN(min) || v < min) min = v;
            if (Double.isNaN(max) || v > max) max = v;
        }
        b.append(": ").append(n).append(" valori · zeri ").append(zeri).append(" · negativi ").append(neg)
                .append(" · NaN ").append(nan);
        if (nonNum > 0) b.append(" · non numerici ").append(nonNum);
        b.append(" · min ").append(num(min)).append(" · max ").append(num(max))
                .append(" · media≠0 ").append(nz == 0 ? "--" : num(sum / nz));
        b.append(" · tipi ");
        boolean first = true;
        for (Map.Entry<String, Integer> t : tipi.entrySet()) {
            if (!first) b.append(", ");
            b.append(t.getKey()).append(' ').append(t.getValue());
            first = false;
        }
        if (n == 0) return b.toString();
        if (n <= MOSTRA) return b.append(" · valori ").append(parte(el, 0, n)).toString();
        b.append(" · primi ").append(parte(el, 0, MOSTRA));
        int from = Math.max(MOSTRA, n - MOSTRA);
        return b.append(" · ultimi ").append(parte(el, from, n)).toString();
    }

    /** Breve per verifica.consumo: «grezzo: min … max … zeri …» (o «grezzo: lista vuota»). */
    static String breve(Object raw) {
        Object[] el = elementi(raw);
        if (el == null || el.length == 0) return "grezzo: lista vuota";
        int zeri = 0;
        double min = Double.NaN, max = Double.NaN;
        for (Object e : el) {
            if (nonNumerico(e)) continue;
            double v = numero(e);
            if (Double.isNaN(v) || Double.isInfinite(v)) continue;
            if (v == 0) zeri++;
            if (Double.isNaN(min) || v < min) min = v;
            if (Double.isNaN(max) || v > max) max = v;
        }
        return "grezzo: min " + num(min) + " max " + num(max) + " zeri " + zeri;
    }

    private static String parte(Object[] el, int from, int to) {
        StringBuilder b = new StringBuilder("[");
        for (int k = from; k < to; k++) {
            if (k > from) b.append(", ");
            b.append(grezzo(el[k]));
        }
        return b.append(']').toString();
    }

    /** Numero calcolato (min, max, media): fino a 4 decimali, punto decimale. */
    static String num(double v) {
        if (Double.isNaN(v)) return "--";
        String t = String.format(Locale.US, "%.4f", v);
        t = t.replaceAll("0+$", "");
        return t.endsWith(".") ? t.substring(0, t.length() - 1) : t;
    }

    // ---- letture di PER_KM e PER_KM_V -------------------------------------------------------------------------------

    /**
     * Ultime letture diverse di consumo al km e validità (una lettura uguale alla precedente non si aggiunge: con le
     * letture ogni 2–30 s le ultime 5 sarebbero quasi sempre uguali). Conta anche le letture totali.
     */
    static final class Letture {
        private final ArrayDeque<String> ultime = new ArrayDeque<>();
        private String prima;
        private int totale;

        synchronized void aggiungi(Object valore, Object validita) {
            totale++;
            String t = grezzo(valore) + " (" + tipo(valore) + ") v" + grezzo(validita);
            if (t.equals(prima)) return;
            prima = t;
            if (ultime.size() >= MOSTRA) ultime.pollFirst();
            ultime.addLast(t);
        }

        synchronized int totale() {
            return totale;
        }

        /** «per_km ultime 5 diverse su N letture: [12.3 (Float) v0, …]». */
        synchronized String testo() {
            StringBuilder b = new StringBuilder("per_km ultime ").append(ultime.size()).append(" diverse su ")
                    .append(totale).append(" letture: [");
            boolean first = true;
            for (String t : ultime) {
                if (!first) b.append(", ");
                b.append(t);
                first = false;
            }
            return b.append(']').toString();
        }
    }

    // ---- riga intera ------------------------------------------------------------------------------------------------

    /**
     * «consumo.grezzo: modello X · lista … · per_km … · validità: 0 = valido · dist_unit N». errore = errore della
     * lettura del consumo al km (nome della classe dell'eccezione) o null.
     */
    static String riga(String modello, String fonte, Object lista, Letture letture, int distUnit, String errore) {
        return "consumo.grezzo: modello " + modello + " · " + lista(fonte, lista) + " · " + letture.testo()
                + " (v0 = valido)" + (errore == null ? "" : " · errore lettura " + errore)
                + " · dist_unit " + (distUnit < 0 ? "non letta" : String.valueOf(distUnit));
    }
}
