// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import java.util.Locale;

/**
 * 0.2.3 (issue #2): «Consumo medio» della scheda Consumi, senza Android (prove in test/prove.sh).
 * <p>
 * L'auto dà il consumo al km valido solo per un attimo, quando ne calcola uno nuovo; il resto del tempo la validità
 * (PER_KM_V) non è buona e fino alla 0.2.2 la scheda mostrava «--». Le app originali non mostrano il valore di
 * quell'istante: la SWI68 (VehicleSettings, EnergyLineChart) e EvCharge (SWI69/SWI132) mostrano la media della lista
 * degli ultimi consumi, la stessa della linea tratteggiata del grafico. Qui: media dei valori validi della lista; se la
 * lista è vuota l'ultimo valore valido letto (conservato con l'ora); se non c'è mai stato un valore, «--».
 */
final class Consumo {
    /** Valori accettati (kWh/100 km): zeri, negativi e valori fuori da 1–100 non contano. */
    static final float MIN = 1f, MAX = 100f;
    static final int NESSUNO = 0, DA_LISTA = 1, ULTIMO = 2;

    private Consumo() {
    }

    // ---- 0.2.5: lista salvata con la virgola ------------------------------------------------------------------------
    // Su SWI69/SWI132 la lista è salvata dall'app come testo («41.1;37.7;…»). Una versione precedente alla 0.2.0 l'ha
    // scritta con la virgola della lingua dell'auto («41,1;37,7;…»): Float.parseFloat dava errore, il valore diventava 0
    // (non valido) e il consumo medio restava «--». Ora si legge sia il punto sia la virgola, e la lista si riscrive una
    // volta col punto (Locale.ROOT).

    /** Un numero salvato: cifre con al massimo un separatore decimale, punto o virgola. */
    private static final java.util.regex.Pattern NUMERO = java.util.regex.Pattern.compile("-?\\d{1,6}(?:[.,]\\d{1,6})?");

    /** Valore di un pezzo della lista: punto o virgola come separatore decimale; NaN per testo sporco o vuoto. */
    static float leggi(String t) {
        if (t == null) return Float.NaN;
        t = t.trim();
        if (!NUMERO.matcher(t).matches()) return Float.NaN;   // niente «NaN», «1e3», «1.5f», «1.234,5», lettere
        try {
            return Float.parseFloat(t.replace(',', '.'));
        } catch (NumberFormatException e) {
            return Float.NaN;
        }
    }

    /** Lista salvata («v;v;v») in numeri: i pezzi illeggibili diventano 0, che non è valido (come prima). */
    static float[] leggiLista(String h) {
        if (h == null || h.isEmpty()) return null;
        String[] p = h.split(";");
        float[] out = new float[p.length];
        for (int k = 0; k < p.length; k++) {
            float v = leggi(p[k]);
            out[k] = Float.isNaN(v) ? 0 : v;
        }
        return out;
    }

    /** Come si salva un valore della lista (punto, sempre: Locale.ROOT). */
    static String scrivi(float v) {
        return String.format(Locale.ROOT, "%.1f", v);
    }

    /** Esito della riscrittura: lista nuova e quanti pezzi con la virgola sono passati al punto. */
    static final class Riscrittura {
        final String lista;
        final int cambiati;

        Riscrittura(String lista, int cambiati) {
            this.lista = lista;
            this.cambiati = cambiati;
        }
    }

    /**
     * Riscrive col punto i pezzi scritti con la virgola, senza perdere niente: stesso numero di pezzi, stesso ordine,
     * i pezzi già col punto e quelli illeggibili restano come sono.
     */
    static Riscrittura riscrivi(String h) {
        if (h == null || h.isEmpty()) return new Riscrittura(h == null ? "" : h, 0);
        String[] p = h.split(";", -1);
        int n = 0;
        for (int k = 0; k < p.length; k++) {
            if (p[k].indexOf(',') < 0) continue;
            float v = leggi(p[k]);
            if (Float.isNaN(v)) continue;
            p[k] = scrivi(v);
            n++;
        }
        return new Riscrittura(n == 0 ? h : String.join(";", p), n);
    }

    static boolean buono(float v) {
        return !Float.isNaN(v) && v >= MIN && v <= MAX;
    }

    /** Quanti valori validi ha la lista. */
    static int validi(float[] lista) {
        int n = 0;
        if (lista != null) for (float v : lista) if (buono(v)) n++;
        return n;
    }

    /** Media dei valori validi della lista (la stessa del grafico); NaN se non ce ne sono. */
    static float media(float[] lista) {
        if (lista == null) return Float.NaN;
        double sum = 0;
        int n = 0;
        for (float v : lista) {
            if (!buono(v)) continue;
            sum += v;
            n++;
        }
        return n == 0 ? Float.NaN : (float) (sum / n);
    }

    /** Cosa mostrare e da dove viene. */
    static final class Scelta {
        final int fonte;
        final float valore;

        Scelta(int fonte, float valore) {
            this.fonte = fonte;
            this.valore = valore;
        }
    }

    /** Media della lista; se è vuota l'ultimo valore valido; altrimenti niente («--»). */
    static Scelta scegli(float[] lista, float ultimo) {
        float m = media(lista);
        if (!Float.isNaN(m)) return new Scelta(DA_LISTA, m);
        if (buono(ultimo)) return new Scelta(ULTIMO, ultimo);
        return new Scelta(NESSUNO, Float.NaN);
    }

    /** Testo del numero (per le prove e i log): una cifra decimale, «--» se non c'è. */
    static String testo(Scelta s) {
        return s.fonte == NESSUNO ? "--" : String.format(Locale.ROOT, "%.1f", s.valore);
    }

    /**
     * Ultimo valore valido con la sua ora (si salva, così resta anche dopo lo spegnimento) e contatori delle letture da
     * quando l'app è partita (quelli non si salvano).
     */
    static final class Memoria {
        float ultimo = Float.NaN;
        long alle;
        int validi, nonValidi;

        /**
         * Una lettura: valore grezzo e validità (null = non letta). Restituisce true se è un valore valido diverso
         * dall'ultimo (da aggiungere alla lista dei consumi).
         */
        boolean leggi(float grezzo, Boolean valido, long ora) {
            if (valido == null) return false;
            if (!valido || !buono(grezzo)) {
                nonValidi++;
                return false;
            }
            validi++;
            boolean nuovo = Float.isNaN(ultimo) || Math.abs(grezzo - ultimo) > 0.001f;
            ultimo = grezzo;
            alle = ora;
            return nuovo;
        }

        /**
         * SWI69/SWI132: un valore valido arrivato con l'avviso di CarService (non è una lettura: i contatori non
         * cambiano). Restituisce true se è diverso dall'ultimo.
         */
        boolean avviso(float v, long ora) {
            if (!buono(v)) return false;
            boolean nuovo = Float.isNaN(ultimo) || Math.abs(v - ultimo) > 0.001f;
            ultimo = v;
            alle = ora;
            return nuovo;
        }

        /** «valore;ora» da salvare nelle preferenze. */
        String salva() {
            return Float.isNaN(ultimo) ? "" : String.format(Locale.ROOT, "%.2f;%d", ultimo, alle);
        }

        static Memoria carica(String s) {
            Memoria m = new Memoria();
            if (s == null || s.isEmpty()) return m;
            try {
                String[] p = s.split(";");
                float v = Consumo.leggi(p[0]);   // 0.2.5: punto o virgola (si scrive sempre col punto)
                long t = Long.parseLong(p[1]);
                if (buono(v)) {
                    m.ultimo = v;
                    m.alle = t;
                }
            } catch (RuntimeException ignored) {
                // dato rovinato: si riparte senza ultimo valore
            }
            return m;
        }
    }
}
