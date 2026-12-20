// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import java.util.regex.Pattern;

/**
 * 0.2.4: riga di studio consumo.grezzo (SWI69/SWI132 con la lista piena ma nessun valore valido). Prove senza Android:
 * liste vuote, tutti zero, valori ×10, valori normali, NaN, array di interi; nessun dato personale nella riga.
 */
public class ConsumoGrezzoTest {
    private static int fails;

    static void check(String name, boolean ok) {
        System.out.println((ok ? "✓ " : "✗ ") + name);
        if (!ok) fails++;
    }

    /** Nessuna data, ora, posizione, telaio, indirizzo o contatto nella riga. */
    static boolean pulita(String r) {
        Pattern[] vietati = {
                Pattern.compile("\\d{1,2}:\\d{2}"),                 // ore
                Pattern.compile("\\d{1,2}/\\d{1,2}"),               // date
                Pattern.compile("\\d{4}-\\d{2}-\\d{2}"),            // date ISO
                Pattern.compile("\\b[A-HJ-NPR-Z0-9]{17}\\b"),       // telaio (VIN)
                Pattern.compile("@"),                               // indirizzi e-mail
                Pattern.compile("(?i)lat|lon|gps|posizion|via |http"),
        };
        for (Pattern p : vietati) if (p.matcher(r).find()) return false;
        return true;
    }

    public static void main(String[] args) {
        ConsumoGrezzo.Letture vuote = new ConsumoGrezzo.Letture();

        // lista assente e vuota
        String r = ConsumoGrezzo.riga("SWI69", "salvata dall'app (testo)", null, vuote, 0, null);
        check("lista assente: «nessuna»", r.contains("lista salvata dall'app (testo) (nessuna): nessuna"));
        check("lista assente: dist_unit scritta", r.endsWith("dist_unit 0"));
        r = ConsumoGrezzo.lista("servizio SAIC (JSON)", new Object[0]);
        check("lista vuota: 0 valori", r.contains(": 0 valori · zeri 0 · negativi 0 · NaN 0 · min -- · max -- · media≠0 --"));
        check("breve con lista vuota", ConsumoGrezzo.breve(new Object[0]).equals("grezzo: lista vuota")
                && ConsumoGrezzo.breve(null).equals("grezzo: lista vuota"));

        // tutti zero (34 valori come la SWI132)
        Double[] zeri = new Double[34];
        java.util.Arrays.fill(zeri, 0.0);
        r = ConsumoGrezzo.lista("servizio SAIC (JSON)", zeri);
        check("tutti zero: conteggio", r.contains("34 valori · zeri 34 · negativi 0 · NaN 0 · min 0 · max 0 · media≠0 --"));
        check("tutti zero: tipo Double", r.contains("tipi Double 34"));
        check("tutti zero: primi 5 e ultimi 5", r.contains("primi [0.0, 0.0, 0.0, 0.0, 0.0] · ultimi [0.0, 0.0, 0.0, 0.0, 0.0]"));
        check("breve tutti zero", ConsumoGrezzo.breve(zeri).equals("grezzo: min 0 max 0 zeri 34"));

        // valori ×10 (testo salvato dall'app, come la lista di SWI69/SWI132)
        String[] x10 = {"152.0", "148.5", "160.0", "171.2", "149.9", "155.0", "158.3"};
        r = ConsumoGrezzo.lista("salvata dall'app (testo)", x10);
        check("×10: min e max", r.contains("min 148.5 · max 171.2"));
        check("×10: tipo String e contenitore", r.contains("(String[])") && r.contains("tipi String 7"));
        check("×10: ultimi senza ripetere i primi", r.contains("primi [152.0, 148.5, 160.0, 171.2, 149.9] · ultimi [155.0, 158.3]"));
        check("×10: nessun valore entra in 1–100 (Consumo)", Consumo.validi(new float[]{152f, 148.5f, 160f}) == 0);

        // valori normali (float[] da 3 valori: «valori [...]»)
        r = ConsumoGrezzo.lista("salvata dall'app (testo)", new float[]{14.2f, 15.8f, 16.0f});
        check("normali: media≠0", r.contains("media≠0 15.3333"));
        check("normali: pochi valori tutti insieme", r.contains("valori [14.2, 15.8, 16.0]") && !r.contains("primi"));
        check("normali: tipo Float in float[]", r.contains("(float[])") && r.contains("tipi Float 3"));

        // NaN, negativi e testo non numerico
        r = ConsumoGrezzo.lista("salvata dall'app (testo)", new Object[]{Float.NaN, "NaN", -3.5f, "abc", null, 0.15f});
        check("NaN contati (anche il testo «NaN»)", r.contains("NaN 2"));
        check("negativi contati", r.contains("negativi 1"));
        check("non numerici contati (testo e null)", r.contains("non numerici 2"));
        check("valori sotto 1 visibili (es. kWh/km)", r.contains("max 0.15"));
        check("null scritto com'è", r.contains("null"));

        // array di interi: la lista intera come int[] e un elemento che è a sua volta un array
        r = ConsumoGrezzo.lista("servizio SAIC (JSON)", new int[]{150, 0, 162});
        check("int[]: contenitore e tipo Integer", r.contains("(int[])") && r.contains("tipi Integer 3"));
        check("int[]: zeri e media≠0", r.contains("zeri 1") && r.contains("media≠0 156"));
        r = ConsumoGrezzo.lista("servizio SAIC (JSON)", new Object[]{new int[]{1, 2}, 15.0});
        check("elemento array: scritto com'è e non numerico", r.contains("[1, 2]") && r.contains("non numerici 1") && r.contains("int[] 1"));

        // valori lunghi accorciati, niente ';' che rompa il log
        String lungo = ConsumoGrezzo.grezzo("12345678901234567890;abc");
        check("valore lungo accorciato", lungo.length() == ConsumoGrezzo.MAX_CAR && lungo.endsWith("…") && !lungo.contains(";"));

        // letture di PER_KM/PER_KM_V: solo quelle diverse, al massimo 5
        ConsumoGrezzo.Letture l = new ConsumoGrezzo.Letture();
        l.aggiungi(0f, 1);
        l.aggiungi(0f, 1);
        l.aggiungi(152.3f, 0);
        l.aggiungi(null, null);
        String t4 = l.testo();
        check("letture: tipo e validità", t4.contains("152.3 (Float) v0") && t4.contains("null (null) vnull"));
        check("letture: le uguali di fila non si ripetono", t4.contains("ultime 3 diverse su 4 letture"));
        for (int k = 0; k < 4; k++) l.aggiungi((float) k, 1);
        String t = l.testo();
        check("letture: totale contato", l.totale() == 8 && t.contains("su 8 letture"));
        check("letture: al massimo 5 diverse", t.contains("ultime 5 diverse"));
        check("letture: le più vecchie escono", !t.contains("152.3") && t.contains("3.0 (Float) v1]"));

        // riga intera, con errore di lettura
        r = ConsumoGrezzo.riga("SWI132", "salvata dall'app (testo)", x10, l, 1, "IllegalArgumentException");
        check("riga: inizia con consumo.grezzo e il modello", r.startsWith("consumo.grezzo: modello SWI132 · lista"));
        check("riga: errore e unità", r.contains("errore lettura IllegalArgumentException") && r.endsWith("dist_unit 1"));
        check("riga: unità non letta", ConsumoGrezzo.riga("SWI68", "x", null, vuote, -1, null).endsWith("dist_unit non letta"));
        check("riga: nessun dato personale", pulita(r) && pulita(ConsumoGrezzo.riga("SWI68", "servizio SAIC (JSON)", zeri, l, 0, null)));
        check("riga: niente a capo", !r.contains("\n"));

        if (fails > 0) {
            System.out.println(fails + " prove NON riuscite");
            System.exit(1);
        }
        System.out.println("tutte le prove di consumo.grezzo riuscite");
    }
}
