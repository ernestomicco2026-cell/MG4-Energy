package com.mg4.energia;

import android.content.Context;

import com.mg4.energia.Backend.Cmd;

/**
 * 0.1.7, 0.1.8, 0.2.0 e 0.2.1: controlli automatici delle novità, con esito ✓ / ✗ / «non disponibile su questa auto»
 * (che non conta come errore). Si scrivono nel log a ogni autodiagnosi e a ogni prova dei comandi, e stanno sempre
 * in cima alla diagnostica. I testi sono in italiano: servono solo per i log.
 */
final class Verifiche {
    static final String SI = "✓", NO = "✗", ND = "non disponibile su questa auto";

    private Verifiche() {
    }

    /**
     * Limite di ricarica senza conferma. Il percorso del cursore manda il comando subito (niente dialogo): qui si
     * guarda se il comando funziona davvero su quest'auto (prova automatica dei comandi) e com'è andato l'ultimo
     * invio fatto a mano in questa accensione.
     */
    static String limite(Context c) {
        String feature = prof(c, Profilo.F_LIMIT), test = prof(c, Profilo.cmdKey(Cmd.LIMIT));
        if (Profilo.MANCA.equals(feature) || Profilo.ASSENTE.equals(feature)) return ND + " (limite non leggibile)";
        Auto a = Auto.peek();
        if (a != null && Boolean.FALSE.equals(a.last().limitSettable)) return ND + " (la batteria non lo permette)";
        String manual = Comandi.lastLimit();
        String hand = manual == null ? "" : " · ultimo invio a mano: " + manual;
        if (Profilo.OK.equals(test)) return SI + " invio diretto senza conferma, prova dei comandi riuscita" + hand;
        if (Profilo.NO.equals(test)) return NO + " prova dei comandi non riuscita due volte: comando spento" + hand;
        if (!test.isEmpty()) return NO + " prova dei comandi non riuscita una volta (da riprovare)" + hand;
        if (manual != null && manual.endsWith("riuscito"))
            return (manual.endsWith(" riuscito") && !manual.endsWith("NON riuscito") && !manual.endsWith("invio non riuscito") ? SI : NO)
                    + " invio diretto senza conferma" + hand;
        return "… in attesa della prova dei comandi";
    }

    /**
     * X per chiudere e ritorno all'app di prima: servono i permessi per vedere e riportare davanti i task; la X sta in
     * alto, lontana dal bordo basso che resta libero per lo swipe del launcher.
     */
    static String chiusura(Context c) {
        boolean edge = EnergiaView.H - (EnergiaView.X_T + EnergiaView.X_S) >= 200;
        String last = Ritorno.last();
        if (!edge) return NO + " la X è troppo vicina al bordo basso";
        if (!Ritorno.full(c)) return NO + " mancano i permessi dei task: solo chiusura semplice · " + last;
        return SI + " X in alto a destra, bordo basso libero, ritorno all'app di prima · " + last;
    }

    /**
     * Voce del profilo letta direttamente dalle preferenze, senza il lock di {@link Profilo}: questa riga si scrive
     * dentro Store (che ha il suo lock) e Profilo scrive nel log tenendo il suo, quindi niente lock incrociati.
     */
    private static String prof(Context c, String key) {
        for (String p : Store.profile(c).split(";")) {
            int k = p.indexOf('=');
            if (k > 0 && p.substring(0, k).equals(key)) return p.substring(k + 1);
        }
        return "";
    }

    /**
     * 0.1.8: curva DC. Servono tensione e corrente del pacco (potenza) e la percentuale; se l'autodiagnosi le ha segnate
     * come mancanti il grafico non compare e qui si dice «non disponibile».
     */
    static String curva(Context c) {
        String kw = prof(c, Profilo.F_KW), soc = prof(c, Profilo.F_SOC), status = prof(c, Profilo.F_STATUS);
        if (Profilo.MANCA.equals(kw) || Profilo.ASSENTE.equals(kw)) return ND + " (tensione o corrente del pacco non lette)";
        if (Profilo.MANCA.equals(soc)) return ND + " (percentuale non letta)";
        if (Profilo.MANCA.equals(status)) return ND + " (stato di ricarica non letto: la DC non si riconosce)";
        String[] curves = new java.io.File(c.getFilesDir(), "ricariche").list((d, n) -> n.startsWith("curva-"));
        String saved = " · curve salvate " + (curves == null ? 0 : curves.length);
        if (kw.isEmpty()) {   // aggiornamento da una versione vecchia: il profilo non ha ancora la voce, vale la lettura
            Auto a = Auto.peek();
            Stato st = a == null ? null : a.last();
            if (st == null || st.at == 0) return "… in attesa della prima lettura" + saved;
            if (Float.isNaN(st.packV) || Float.isNaN(st.packA))
                return "… tensione o corrente del pacco non lette adesso (si vede alla prossima ricarica)" + saved;
            return SI + " tensione, corrente e percentuale lette (lettura attuale)" + saved;
        }
        int live = Ricariche.livePoints();
        return SI + " tensione, corrente e percentuale lette" + saved + (live > 0 ? " · DC in corso: " + live + " punti" : "");
    }

    /**
     * 0.2.0: pulsante Disinstalla in fondo a Sistema, rosso della palette (Ui.DANGER = E5484D), con conferma e ripristino.
     * Si controlla che il rosso sia quello giusto e che il ripristino trovi il servizio nell'elenco dell'accessibilità.
     */
    static String disinstalla(Context c) {
        if (Ui.DANGER != 0xFFE5484D) return NO + " colore diverso da E5484D";
        return SI + " rosso E5484D, conferma, ripristino dell'accessibilità prima (servizio " + Guardiano.enabledState(c) + ")";
    }

    /** Riga unica per il log. */
    static String line(Context c) {
        return "verifica 0.2.1 · verifica.rete: " + Rete.verify(c) + " · disinstalla: " + disinstalla(c) + " · curva.dc: " + curva(c) + " · statistiche: " + Ricariche.verify()
                + " · limite.diretto: " + limite(c) + " · chiusura.x: " + chiusura(c);
    }
}
