// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import com.mg4.energia.Backend.Cmd;

/**
 * Prove dell'invio degli orari della ricarica programmata (Orari), senza auto e senza Android: un'auto finta che
 * risponde dopo un certo tempo, un orologio finto che avanza solo quando si «dorme».
 */
public class OrariTest {
    private static int fails;

    /** Orologio finto: il tempo passa solo con dormi(). */
    static final class Tempo implements Orari.Orologio {
        long now;

        @Override
        public long ms() {
            return now;
        }

        @Override
        public void dormi(long ms) {
            now += ms;
        }
    }

    /**
     * Auto finta per l'orario di fine: a ogni invio l'auto accetta le ore dopo oreDopo[invio] ms e i minuti dopo
     * minDopo[invio] ms (-1 = non risponde mai a quell'invio). parteAlle = istante in cui l'auto esce da P (-1 = mai).
     */
    static final class AutoFinta implements Orari.Lettore, Orari.Invio, Orari.Controllo {
        final Tempo t;
        final long[] oreDopo, minDopo;
        int h = 6, m = 0, invii;
        long inviatoAlle;
        int chiestoH, chiestoM;
        long parteAlle = -1;

        AutoFinta(Tempo t, long[] oreDopo, long[] minDopo) {
            this.t = t;
            this.oreDopo = oreDopo;
            this.minDopo = minDopo;
        }

        @Override
        public String invia(Cmd cmd, int a, int b) {
            invii++;
            inviatoAlle = t.ms();
            chiestoH = a;
            chiestoM = b;
            return null;
        }

        @Override
        public Stato leggi() {
            int k = invii - 1;
            if (k >= 0 && k < oreDopo.length) {
                long dt = t.ms() - inviatoAlle;
                if (oreDopo[k] >= 0 && dt >= oreDopo[k]) h = chiestoH;
                if (minDopo[k] >= 0 && dt >= minDopo[k]) m = chiestoM;
            }
            Stato s = new Stato();
            s.resSpH = h;
            s.resSpM = m;
            return s;
        }

        @Override
        public int motivo(Stato s) {
            return parteAlle >= 0 && t.ms() >= parteAlle ? 99 : 0;
        }
    }

    static final Orari.Atteso FINE_23_55 = s -> s.resSpH == 23 && s.resSpM == 55;

    static Orari.Esito prova(AutoFinta a, Tempo t) {
        return Orari.invia(Cmd.SCHEDULE_STOP, 23, 55, a, a, a, t, FINE_23_55);
    }

    static void check(String name, boolean ok) {
        System.out.println((ok ? "✓ " : "✗ ") + name);
        if (!ok) fails++;
    }

    public static void main(String[] args) {
        Tempo t = new Tempo();
        AutoFinta a = new AutoFinta(t, new long[]{0}, new long[]{0});
        Orari.Esito e = prova(a, t);
        check("risposta subito: riuscito al primo invio in 1 s", e.ok && e.invii == 1 && e.ms <= 1000);

        t = new Tempo();
        a = new AutoFinta(t, new long[]{6000}, new long[]{6000});
        e = prova(a, t);
        check("risposta dopo 6 s: riuscito con un solo invio", e.ok && e.invii == 1 && e.ms <= 7000);

        t = new Tempo();
        a = new AutoFinta(t, new long[]{500}, new long[]{4500});
        e = prova(a, t);
        check("ore subito e minuti dopo: si aspetta, riuscito al primo invio", e.ok && e.invii == 1 && e.ms >= 4500);

        t = new Tempo();
        a = new AutoFinta(t, new long[]{-1, 1000}, new long[]{-1, 1000});
        e = prova(a, t);
        check("nessuna risposta al primo invio, risposta al secondo: riuscito con 2 invii", e.ok && e.invii == 2 && a.invii == 2);

        t = new Tempo();
        a = new AutoFinta(t, new long[]{-1, -1}, new long[]{-1, -1});
        e = prova(a, t);
        check("nessuna risposta a entrambi: non riuscito dopo 2 invii, mai un terzo", !e.ok && e.invii == 2 && a.invii == 2);
        check("nessuna risposta a entrambi: al massimo 2 × 7 s", e.ms <= 14000);

        t = new Tempo();
        a = new AutoFinta(t, new long[]{-1, -1}, new long[]{-1, -1});
        a.parteAlle = 3000;
        e = prova(a, t);
        check("auto che esce da P durante l'attesa: niente secondo invio", !e.ok && e.invii == 1 && a.invii == 1 && e.fermato == 99);

        Orari.Coda q = new Orari.Coda();
        q.metti(Cmd.SCHEDULE_START, 19, 0, "primo");
        q.metti(Cmd.SCHEDULE_START, 20, 30, "secondo");
        q.metti(Cmd.SCHEDULE_STOP, 7, 0, "fine");
        Orari.Coda.Voce v1 = q.prendi(), v2 = q.prendi(), v3 = q.prendi();
        check("due modifiche ravvicinate dell'inizio: resta solo l'ultima (20:30)",
                v1 != null && v1.cmd == Cmd.SCHEDULE_START && v1.a == 20 && v1.b == 30 && "secondo".equals(v1.chi));
        check("la fine in attesa non si perde", v2 != null && v2.cmd == Cmd.SCHEDULE_STOP && v2.a == 7 && v3 == null);
        int[] mostrato = null;
        q.metti(Cmd.SCHEDULE_STOP, 8, 0, null);
        mostrato = q.mostra(Cmd.SCHEDULE_STOP);
        check("la schermata vede l'orario in attesa", mostrato != null && mostrato[0] == 8 && mostrato[1] == 0);
        java.util.List<Orari.Coda.Voce> tolte = q.svuota();
        check("auto partita: la scelta in attesa si annulla", tolte.size() == 1 && q.prendi() == null && q.mostra(Cmd.SCHEDULE_STOP) == null);

        if (fails > 0) {
            System.out.println(fails + " prove NON riuscite");
            System.exit(1);
        }
        System.out.println("tutte le prove degli orari riuscite");
    }
}
