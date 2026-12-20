// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import com.mg4.energia.Backend.Cmd;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * 0.2.2: attesa e secondo invio degli orari della ricarica programmata, senza Android (si prova con test/prove.sh).
 * <p>
 * Log del 16/12 (SWI68 R63, 95274a59): l'auto scrive le ore e i minuti con due scritture separate e a volte risponde
 * dopo 4–6 s, prima con le ore e poi con i minuti. Comandi rileggeva solo per 4 s e dava «NON riuscito» anche quando
 * l'auto aveva accettato. Qui c'è l'attesa della prova automatica (una sola funzione, usata anche da Autodiagnosi) e,
 * solo per gli orari, un secondo invio dopo aver ricontrollato che l'auto sia ancora ferma in P.
 */
final class Orari {
    /** Rilettura dell'auto (dal thread di lavoro). */
    interface Lettore {
        Stato leggi();
    }

    /** Invio del comando: null se inviato, altrimenti il motivo. */
    interface Invio {
        String invia(Cmd cmd, int a, int b);
    }

    /** Ricontrollo dello stato dell'auto prima di un invio: 0 = si può, altrimenti il motivo. */
    interface Controllo {
        int motivo(Stato s);
    }

    /** Il valore riletto è quello chiesto (per gli orari: ore E minuti; le sole ore sono una risposta a metà). */
    interface Atteso {
        boolean ok(Stato s);
    }

    interface Orologio {
        long ms();

        void dormi(long ms);
    }

    /** Esito dell'invio di un orario. */
    static final class Esito {
        boolean ok;
        /** Invii fatti: 1 o 2 (0 se il primo invio non è partito). */
        int invii;
        /** Tempo dall'inizio del primo invio alla fine dell'ultima rilettura. */
        long ms;
        Stato dopo;
        /** Motivo per cui il secondo invio non è partito (0 = nessuno). */
        int fermato;
        /** Errore dell'invio (null = nessuno). */
        String errore;
    }

    private Orari() {
    }

    /**
     * Attesa della prova automatica: rilegge ogni secondo per 5 s e una volta dopo altri 2 s (7 s al massimo). Esce
     * appena il valore è quello atteso. Ore giuste e minuti vecchi non bastano: si continua ad aspettare.
     */
    static Stato attendi(Lettore r, Orologio o, Atteso att) {
        Stato after = r.leggi();
        for (int k = 0; k < 5; k++) {
            o.dormi(1000);
            after = r.leggi();
            if (att.ok(after)) return after;
        }
        o.dormi(2000);
        return r.leggi();
    }

    /**
     * Invio di un orario (SCHEDULE_START o SCHEDULE_STOP): invio, attesa, e se l'auto non risponde ricontrollo dello
     * stato e un secondo invio, uno solo. Il controllo prima del primo invio lo fa chi chiama (Comandi).
     */
    static Esito invia(Cmd cmd, int a, int b, Invio inv, Lettore r, Controllo ctl, Orologio o, Atteso att) {
        Esito e = new Esito();
        long t0 = o.ms();
        e.errore = inv.invia(cmd, a, b);
        if (e.errore != null) {
            e.ms = o.ms() - t0;
            return e;
        }
        e.invii = 1;
        e.dopo = attendi(r, o, att);
        e.ok = att.ok(e.dopo);
        if (!e.ok) {
            e.fermato = ctl.motivo(r.leggi());
            if (e.fermato == 0) {
                e.errore = inv.invia(cmd, a, b);
                if (e.errore == null) {
                    e.invii = 2;
                    e.dopo = attendi(r, o, att);
                    e.ok = att.ok(e.dopo);
                }
            }
        }
        e.ms = o.ms() - t0;
        return e;
    }

    /**
     * Orari scelti mentre un altro comando è in corso: si tiene l'ultima scelta per l'inizio e l'ultima per la fine.
     * {@code chi} è chi aspetta l'esito (in Comandi la risposta per la schermata).
     */
    static final class Coda {
        static final class Voce {
            final Cmd cmd;
            final int a, b;
            final Object chi;

            Voce(Cmd cmd, int a, int b, Object chi) {
                this.cmd = cmd;
                this.a = a;
                this.b = b;
                this.chi = chi;
            }
        }

        private final LinkedHashMap<Cmd, Voce> voci = new LinkedHashMap<>();

        /** Mette in attesa (sostituisce la scelta precedente dello stesso orario). Restituisce quella sostituita. */
        synchronized Voce metti(Cmd cmd, int a, int b, Object chi) {
            return voci.put(cmd, new Voce(cmd, a, b, chi));
        }

        /** La prossima scelta da mandare, tolta dalla coda (null = nessuna). */
        synchronized Voce prendi() {
            if (voci.isEmpty()) return null;
            Cmd k = voci.keySet().iterator().next();
            return voci.remove(k);
        }

        /** Orario in attesa da mostrare sulla schermata ({ore, minuti}), null se non c'è. */
        synchronized int[] mostra(Cmd cmd) {
            Voce v = voci.get(cmd);
            return v == null ? null : new int[]{v.a, v.b};
        }

        /** Annulla tutto (auto partita): restituisce le scelte tolte, per avvisare. */
        synchronized List<Voce> svuota() {
            List<Voce> out = new ArrayList<>(voci.values());
            voci.clear();
            return out;
        }
    }
}
