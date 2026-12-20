// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

/**
 * 0.2.3 (issue #2): «Consumo medio» che non sparisce. Prove senza Android della regola in Consumo.
 */
public class ConsumoTest {
    private static int fails;

    static void check(String name, boolean ok) {
        System.out.println((ok ? "✓ " : "✗ ") + name);
        if (!ok) fails++;
    }

    static boolean eq(float a, float b) {
        return Math.abs(a - b) < 0.0001f;
    }

    public static void main(String[] args) {
        // lista piena (50 valori come il servizio SAIC)
        float[] piena = new float[50];
        float somma = 0;
        for (int i = 0; i < 50; i++) {
            piena[i] = 14f + (i % 5);
            somma += piena[i];
        }
        Consumo.Scelta sc = Consumo.scegli(piena, Float.NaN);
        check("lista piena: media dei 50 valori", sc.fonte == Consumo.DA_LISTA && eq(sc.valore, somma / 50));
        check("lista piena: la media mostrata è quella del grafico", eq(sc.valore, Consumo.media(piena)));

        // lista vuota: ultimo valore valido letto
        sc = Consumo.scegli(new float[0], 17.3f);
        check("lista vuota: si usa l'ultimo valore valido", sc.fonte == Consumo.ULTIMO && eq(sc.valore, 17.3f));
        sc = Consumo.scegli(null, 17.3f);
        check("lista assente: si usa l'ultimo valore valido", sc.fonte == Consumo.ULTIMO && eq(sc.valore, 17.3f));

        // mai un valore: «--»
        sc = Consumo.scegli(null, Float.NaN);
        check("mai un valore: niente da mostrare", sc.fonte == Consumo.NESSUNO && Float.isNaN(sc.valore));

        // zeri, negativi e valori assurdi non contano (né nella media né come ultimo valore)
        float[] sporca = {0f, -3f, 15f, 250f, 1023f, Float.NaN, 17f, 0.5f, 100f};
        check("zeri, negativi e fuori da 1–100 non contano", eq(Consumo.media(sporca), (15f + 17f + 100f) / 3f) && Consumo.validi(sporca) == 3);
        sc = Consumo.scegli(new float[]{0f, 0f, 1023f}, Float.NaN);
        check("lista con soli valori assurdi e nessun ultimo: «--»", sc.fonte == Consumo.NESSUNO);
        sc = Consumo.scegli(new float[]{0f, 0f, 1023f}, 16f);
        check("lista con soli valori assurdi: si usa l'ultimo valido", sc.fonte == Consumo.ULTIMO && eq(sc.valore, 16f));
        sc = Consumo.scegli(null, 0f);
        check("ultimo valore a zero non conta", sc.fonte == Consumo.NESSUNO);

        // valore valido per una sola lettura, poi non valido: il numero resta
        Consumo.Memoria m = new Consumo.Memoria();
        boolean nuovo1 = m.leggi(18.4f, Boolean.TRUE, 1000);
        boolean nuovo2 = m.leggi(0f, Boolean.FALSE, 3000);
        boolean nuovo3 = m.leggi(18.4f, Boolean.FALSE, 5000);
        sc = Consumo.scegli(null, m.ultimo);
        check("valido una volta: è un valore nuovo da salvare", nuovo1 && !nuovo2 && !nuovo3);
        check("valido una volta e poi non valido: il numero resta", sc.fonte == Consumo.ULTIMO && eq(sc.valore, 18.4f) && m.alle == 1000);
        check("contatori: 1 valida, 2 non valide", m.validi == 1 && m.nonValidi == 2);
        check("lo stesso valore valido di nuovo non è un valore nuovo", !m.leggi(18.4f, Boolean.TRUE, 7000) && m.alle == 7000);
        check("validità buona ma valore assurdo: non vale", !m.leggi(0f, Boolean.TRUE, 8000) && eq(m.ultimo, 18.4f) && m.nonValidi == 3);
        check("validità non letta: non si conta", !m.leggi(20f, null, 9000) && m.validi == 2 && m.nonValidi == 3);

        // SWI69/SWI132: valore arrivato con l'avviso di CarService
        Consumo.Memoria e = new Consumo.Memoria();
        check("avviso: valore valido nuovo, senza contarlo come lettura", e.avviso(16.2f, 500) && e.validi == 0 && e.nonValidi == 0 && eq(e.ultimo, 16.2f));
        check("avviso: stesso valore non è nuovo, valore assurdo ignorato", !e.avviso(16.2f, 600) && !e.avviso(0f, 700) && eq(e.ultimo, 16.2f) && e.alle == 600);

        // riavvio dell'app: l'ultimo valore e la sua ora restano, i contatori ripartono
        String salvato = m.salva();
        Consumo.Memoria r = Consumo.Memoria.carica(salvato);
        check("riavvio: ultimo valore e ora ritrovati", eq(r.ultimo, 18.4f) && r.alle == 7000);
        check("riavvio: contatori da zero", r.validi == 0 && r.nonValidi == 0);
        check("riavvio senza niente salvato", Float.isNaN(Consumo.Memoria.carica(null).ultimo) && Float.isNaN(Consumo.Memoria.carica("").ultimo));
        check("riavvio con dato rovinato", Float.isNaN(Consumo.Memoria.carica("abc;x").ultimo));
        check("riavvio con un valore assurdo salvato: non si usa", Float.isNaN(Consumo.Memoria.carica("500.0;123").ultimo));

        // valore intermittente: con la lista piena la media non cambia tra lettura valida e non valida
        Consumo.Memoria q = new Consumo.Memoria();
        String prima = null;
        boolean fermo = true;
        for (int k = 0; k < 10; k++) {
            q.leggi(k % 2 == 0 ? 19f : 0f, k % 2 == 0, k * 2000L);
            String ora = Consumo.testo(Consumo.scegli(piena, q.ultimo));
            if (prima != null && !prima.equals(ora)) fermo = false;
            prima = ora;
        }
        check("valore intermittente: il numero non lampeggia", fermo && !"--".equals(prima));

        // ---- 0.2.5: lista salvata con il punto, con la virgola, mista, listaSporca, vuota -----------------------------
        float[] punto = Consumo.leggiLista("49.8;24.8;2.1");
        check("lista col punto: letta", punto.length == 3 && eq(punto[0], 49.8f) && eq(punto[2], 2.1f));
        float[] virgola = Consumo.leggiLista("41,1;37,7;23,2;4,9;5,2");
        check("lista con la virgola: letta (prima tutti 0)", Consumo.validi(virgola) == 5 && eq(virgola[0], 41.1f));
        check("lista con la virgola: media come col punto",
                eq(Consumo.media(virgola), Consumo.media(Consumo.leggiLista("41.1;37.7;23.2;4.9;5.2"))));
        float[] mista = Consumo.leggiLista("12.5;13,5;14");
        check("lista mista: tutti letti", Consumo.validi(mista) == 3 && eq(mista[1], 13.5f) && eq(mista[2], 14f));
        float[] listaSporca = Consumo.leggiLista("abc;1.234,5;1,2,3;NaN;1e3;1.5f;;15,0; 16.0 ");
        check("testo sporco scartato (diventa 0)", eq(listaSporca[0], 0) && eq(listaSporca[1], 0) && eq(listaSporca[2], 0)
                && eq(listaSporca[3], 0) && eq(listaSporca[4], 0) && eq(listaSporca[5], 0) && eq(listaSporca[6], 0));
        check("testo sporco: i numeri buoni restano", eq(listaSporca[7], 15f) && eq(listaSporca[8], 16f) && Consumo.validi(listaSporca) == 2);
        check("lista vuota: null", Consumo.leggiLista("") == null && Consumo.leggiLista(null) == null);
        check("un valore solo: leggi", eq(Consumo.leggi("7,25"), 7.25f) && Float.isNaN(Consumo.leggi("7.2.5")) && Float.isNaN(Consumo.leggi("")));

        // riscrittura: col punto, senza perdere niente, una volta sola
        Consumo.Riscrittura rs = Consumo.riscrivi("41,1;37,7;abc;12.5;5,2");
        check("riscrittura: virgole al punto, il resto com'è", rs.lista.equals("41.1;37.7;abc;12.5;5.2") && rs.cambiati == 3);
        check("riscrittura: stesso numero di pezzi", rs.lista.split(";", -1).length == 5);
        Consumo.Riscrittura r2 = Consumo.riscrivi(rs.lista);
        check("riscrittura: la seconda volta non cambia niente", r2.cambiati == 0 && r2.lista.equals(rs.lista));
        check("riscrittura di lista vuota", Consumo.riscrivi("").cambiati == 0 && Consumo.riscrivi(null).lista.isEmpty());
        check("dopo la riscrittura: stessi valori validi",
                Consumo.validi(Consumo.leggiLista(rs.lista)) == Consumo.validi(Consumo.leggiLista("41,1;37,7;abc;12.5;5,2")));
        java.util.Locale prima2 = java.util.Locale.getDefault();
        java.util.Locale.setDefault(java.util.Locale.ITALY);
        check("scrittura col punto anche con la lingua italiana", Consumo.scrivi(41.1f).equals("41.1")
                && Consumo.riscrivi("41,1").lista.equals("41.1"));
        java.util.Locale.setDefault(prima2);
        check("ultimo valore salvato con la virgola: letto",
                eq(Consumo.Memoria.carica("12,40;1766000000000").ultimo, 12.4f));

        if (fails > 0) {
            System.out.println(fails + " prove NON riuscite");
            System.exit(1);
        }
        System.out.println("tutte le prove del consumo riuscite");
    }
}
