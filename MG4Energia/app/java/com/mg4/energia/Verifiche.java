// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import android.content.Context;

import com.mg4.energia.Backend.Cmd;

/**
 * 0.1.7, 0.1.8, 0.2.0, 0.2.1, 0.2.2 e 0.2.3: controlli automatici delle novità, con esito ✓ / ✗ / «non disponibile su questa auto»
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
        String[] curves = Utente.sbloccato(c) ? new java.io.File(Ce.files(c, "verifica.curve"), "ricariche").list((d, n) -> n.startsWith("curva-")) : null;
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
        boolean del = c.checkCallingOrSelfPermission("android.permission.DELETE_PACKAGES") == android.content.pm.PackageManager.PERMISSION_GRANTED;
        return (del ? SI : NO) + " rosso E5484D, conferma, ripristino dell'accessibilità prima (servizio " + Guardiano.enabledState(c)
                + ") · PackageInstaller come MG4 Store, DELETE_PACKAGES " + (del ? "concesso" : "NON concesso")
                + " · esito sempre nel log («disinstallazione esito»), se non riesce «Disinstalla da MG4 Store»";
    }

    private static Stato ultima() {
        Auto a = Auto.peek();
        return a == null ? null : a.last();
    }

    /**
     * 0.2.6: ogni valore della scheda Consumi con la sua fonte. Un valore che non si legge mostra «--» e «non
     * disponibile su questa auto» (mai 0); sul CarService la serie di ID usata e i valori dell'altra, per confronto.
     */
    static String statistiche(Context c) {
        Stato s = ultima();
        if (s == null || !s.connected) return "… auto non ancora letta";
        String fonte = s.consumiSerie == 0 ? "servizio SAIC" : "CarService serie " + s.consumiSerie
                + (s.consumiSerie == 2 ? " (come EvCharge MY24, clima + accessori)" : "");
        String v = "totale " + val(s.totStart) + "/" + val(s.totCharge) + " · clima e accessori " + val(s.accStart) + "/" + val(s.accCharge)
                + " · recupero " + val(s.regenStart) + "/" + val(s.regenCharge) + " kWh (dall'accensione/dalla ricarica)";
        int nd = 0;
        for (float x : new float[]{s.totStart, s.totCharge, s.accStart, s.accCharge, s.regenStart, s.regenCharge}) if (Float.isNaN(x)) nd++;
        // ✗ se c'è recupero dall'accensione ma il totale è 0: la serie letta non è quella giusta (SWI132 fino alla 0.2.5)
        boolean bad = !Float.isNaN(s.regenStart) && s.regenStart > 0 && !Float.isNaN(s.totStart) && s.totStart == 0;
        return (bad ? NO : SI) + " " + fonte + " · " + v + (nd > 0 ? " · " + nd + " valori «--» (" + ND + ")" : "")
                + (s.consumiAltra != null ? " · altra serie: " + s.consumiAltra : "");
    }

    private static String val(float x) {
        return Float.isNaN(x) ? "--" : String.format(java.util.Locale.US, "%.0f", x);
    }

    /**
     * 0.2.2: orari della ricarica programmata con l'attesa della prova automatica e il secondo invio. Esito dell'ultimo
     * orario mandato a mano in questa accensione.
     */
    static String orari(Context c) {
        // dalle preferenze, senza il lock di Profilo (vedi prof)
        String sched = prof(c, Profilo.featureOf(Cmd.SCHEDULE_START));
        if (Profilo.MANCA.equals(sched) || Profilo.ASSENTE.equals(sched)) return ND + " (programmazione non leggibile)";
        String last = Comandi.lastOrari();
        return last != null ? last : "non disponibile (nessun orario cambiato in questa accensione)";
    }

    /**
     * 0.2.2: animazione con i 4 cerchi. Controlla che il pacchetto ci sia e che sia quello del colore e del cerchio in
     * uso (dal launcher o scelti a mano). Solo file e preferenze, nessun lock (questa riga si scrive dentro Store).
     */
    static String animazione(Context c) {
        if (!Store.animation(c)) return "non disponibile (animazione spenta nelle impostazioni)";
        String col = Store.color(c), w = Store.wheel(c);
        String src = " (colore " + (Store.launcherColor(c) != null ? "dal launcher" : "a mano") + ", cerchio "
                + (Store.launcherWheel(c) != null ? "dal launcher" : "a mano") + ")";
        String key = ChargePackLogic.packKey(ChargePack.slug(col), w);
        if (!Utente.sbloccato(c)) return "in attesa (utente non ancora sbloccato)";
        if (ChargePack.complete(c, col, w)) return SI + " pacchetto " + key + " presente, uguale al colore e al cerchio in uso" + src;
        boolean aero = !ChargePackLogic.AERO.equals(w) && ChargePack.complete(c, col, ChargePackLogic.AERO);
        // 0.2.6: in attesa dell'ok per la connessione dati non è un errore: «in attesa» (né ✓ né ✗); ✗ solo se il
        // download è fallito o il pacchetto è rovinato (sha256 o dimensione diversi, incompleto)
        String now = ChargePack.waitingData() ? "in attesa · pacchetto " + key + " aspetta l'ok per la connessione dati"
                : ChargePack.busy() ? "… pacchetto " + key + " in controllo o in download"
                : ChargePack.failed() ? NO + " pacchetto " + key + " non scaricato o rovinato"
                : "in attesa · pacchetto " + key + " non ancora scaricato";
        return now + (aero ? " · ripiego aero17" : " · niente animazione per ora") + src + " · " + ChargePack.state();
    }

    /**
     * 0.2.2: icona chiara e scura, come le altre app MG4: scura = android:icon, chiara = meta-data mg4.icona_giorno
     * (la leggono il launcher e lo Store). Si controlla che tutte e due ci siano e quale vale per il tema in uso.
     */
    static String icona(Context c) {
        boolean dark = false, light = false, meta = false;
        try {
            dark = c.getDrawable(R.drawable.ic_energia) != null;
            light = c.getDrawable(R.drawable.ic_energia_giorno) != null;
        } catch (Throwable ignored) {
        }
        try {
            android.content.pm.ApplicationInfo ai = c.getPackageManager().getApplicationInfo(c.getPackageName(),
                    android.content.pm.PackageManager.GET_META_DATA);
            meta = ai.metaData != null && ai.metaData.getInt("mg4.icona_giorno") == R.drawable.ic_energia_giorno;
        } catch (Throwable ignored) {
        }
        Boolean day = Tema.appliedNow();
        return (dark && light && meta ? SI : NO) + " scura " + (dark ? "✓" : "✗") + " · chiara " + (light ? "✓" : "✗")
                + " · meta-data mg4.icona_giorno " + (meta ? "✓" : "✗") + " · tema in uso " + (day == null ? "non ancora calcolato"
                : day ? "giorno (chiara)" : "notte (scura)");
    }

    /**
     * 0.2.3 (issue #2): «Consumo medio». Valori nella lista, numero mostrato e da dove viene, ora dell'ultimo valore
     * valido, letture valide e non valide da quando l'app è partita; su SWI69/SWI132 lo stato dell'avviso di
     * CarService. ✗ solo se la lista ha valori validi ma la schermata mostrerebbe «--». Nessun dato personale.
     */
    static String consumoLine(Stato s, int validi, int nonValidi, String avviso) {
        int n = s.history == null ? 0 : s.history.length, ok = Consumo.validi(s.history);
        String last = Float.isNaN(s.perKmLast) ? "mai"
                : String.format(java.util.Locale.US, "%.1f alle %s", s.perKmLast,
                new java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale.US).format(new java.util.Date(s.perKmLastAt)));
        String shown = s.perKmFrom == Consumo.DA_LISTA ? String.format(java.util.Locale.US, "%.1f (media della lista)", s.perKmShown)
                : s.perKmFrom == Consumo.ULTIMO ? String.format(java.util.Locale.US, "%.1f (ultimo valore valido)", s.perKmShown) : "--";
        String body = "lista " + n + " valori (" + ok + " validi) · mostrato " + shown + " · ultimo valido " + last
                + " · letture valide " + validi + ", non valide " + nonValidi + (avviso == null ? "" : " · avviso CarService " + avviso);
        // ✗ solo se la lista ha valori validi ma la schermata mostrerebbe «--» (stesso testo di EnergiaView.consumoText)
        boolean dash = s.perKmFrom == Consumo.NESSUNO || Float.isNaN(s.perKmShown);
        if (ok > 0 && dash) return NO + " " + body;
        if (s.perKmFrom == Consumo.NESSUNO)
            return "non disponibile" + (s.perKmValid == null ? " (consumo al km non letto) · " : " (nessun valore ancora: serve un po' di strada) · ") + body;
        return SI + " " + body;
    }

    /** 0.2.3: riga dell'ultima lettura (Auto.consumoLog, solo una stringa volatile: niente lock dentro Store). */
    static String consumo() {
        Auto a = Auto.peek();
        String l = a == null ? "" : a.consumoLog();
        return l.isEmpty() ? "non disponibile (nessuna lettura ancora)" : l;
    }

    // ---- 0.2.4: regole comuni (X e ingranaggio, licenza, icone col tema) ---------------------------------------------

    /** verifica.tasti: X grande, X piccole (impostazioni, curva salvata, licenza) e ingranaggio confrontati con la regola. */
    static String tasti() {
        try {
            java.util.List<Tasti.Disegno> small = new java.util.ArrayList<>(EnergiaView.drawnSmallX.values());
            return Tasti.verifica(EnergiaView.drawnBigX, small, Ui.viewport("x"), Ui.viewport("close"), Ui.viewport("gear"),
                    EnergiaView.gearInRail);
        } catch (Throwable e) {
            return NO + " errore " + e.getClass().getSimpleName();
        }
    }

    /** verifica.licenza: il testo completo (assets/LICENSE) si apre ed è la GPL 3, la voce Licenza c'è in Sistema. */
    static String licenza(Context c) {
        java.util.List<String> l = EnergiaView.readLicense(c);
        String all = String.join("\n", l);
        boolean gpl = all.contains("GNU GENERAL PUBLIC LICENSE") && all.contains("Version 3");
        boolean voce = !L.it(R.string.s_license).isEmpty();
        String why = l.isEmpty() ? "testo della licenza non trovato nell'APK" : !gpl ? "il testo nell'APK non è la GNU GPL 3"
                : !voce ? "voce Licenza senza testo" : null;
        String body = "testo " + l.size() + " righe · voce in Sistema " + (EnergiaView.licenseRowShown ? "disegnata" : "presente (Sistema non ancora aperto)")
                + " · GPL-3.0-or-later · sorgente " + EnergiaView.SOURCE_URL;
        return why == null ? SI + " " + body : NO + " " + why + " · " + body;
    }

    /**
     * verifica.icone: tema in uso; MG4 Energia non mostra icone di altre app (0 con la variante giusta, 0 senza
     * meta-data); le icone disegnate dall'app prendono il colore dalla palette del tema; misura delle icone del menu.
     */
    static String icone() {
        Boolean day = Tema.appliedNow();
        int theme = Ui.iconsTheme.get(), fixed = Ui.iconsFixed.get();
        float mn = EnergiaView.railIconMin, mx = EnergiaView.railIconMax;
        String body = "tema in uso " + (day == null ? "non ancora calcolato" : day ? "giorno" : "notte")
                + " · icone di app MG4 mostrate 0 (l'app non mostra icone di altre app), senza meta-data 0"
                + " · icone dell'app col colore del tema " + theme + ", con colore fisso " + fixed
                + (fixed > 0 ? " (" + Ui.iconFixedName + ")" : "")
                + " · menu a schede " + (mn < 0 ? "non ancora disegnato" : "icone da " + Math.round(mn) + (mn == mx ? " tutte uguali" : " a " + Math.round(mx)));
        boolean bad = fixed > 0 || (mn >= 0 && mn != mx);
        return (bad ? NO : SI) + " " + body;
    }

    /** 0.2.4: riga consumo.grezzo dell'ultima lettura, scritta nel log insieme alla verifica. */
    static String grezzo() {
        Auto a = Auto.peek();
        String l = a == null ? "" : a.grezzoLog();
        return l.isEmpty() ? "consumo.grezzo: nessuna lettura ancora" : l;
    }

    /** 0.2.7: studio.consumi (sul CarService): quali proprietà cambiano e cosa mostra la schermata. */
    static String consumi(Context c) {
        if (Model.saic(c)) return SI + " SAIC: valori con i decimali dell'auto, studio non necessario";
        Viaggi.Viaggio v = ViaggiStore.current();
        return SI + " CarService: 0 dell'auto mostrato «--» (meno di 1 kWh), valori interi senza decimali · dall'accensione "
                + (v == null ? "dall'auto (nessun viaggio in corso)" : "calcolato dall'app") + " · " + StudioConsumi.cambi();
    }

    /** 0.2.7: «Salta questa versione» di MG4 Store. */
    static String salta(Context c) {
        String s = Updater.get(c).saltata();
        return SI + " chiave " + Salta.CHIAVE + " " + (s == null || s.trim().isEmpty() ? "vuota" : "= " + s.trim()) + " · "
                + Updater.get(c).autoState();
    }

    /** Riga unica per il log. */
    static String line(Context c) {
        return "verifica 0.2.8 · verifica.unita: " + Unita.verifica(Store.consumoUnita(c)) + " · verifica.avvioBloccato: "
                + AvvioBloccato.verifica() + " · verifica.viaggi: " + ViaggiStore.verify() + " · verifica.consumi: " + consumi(c)
                + " · verifica.tema: " + Tema.verify(c) + " · verifica.salta: " + salta(c) + " · verifica.abrp: " + AbrpInvio.get(c).verifica() + " · verifica.ricariche: " + Ricariche.verifyGaps()
                + " · verifica.statistiche: " + statistiche(c) + " · verifica.officina: " + OfficinaStato.verifica(c)
                + " · verifica.sblocco: " + Sblocco.verifica(ultima()) + " · verifica.novita: " + Novita.verifica(c)
                + " · verifica.consumo: " + consumo() + " · verifica.tasti: " + tasti() + " · verifica.licenza: "
                + licenza(c) + " · verifica.icone: " + icone() + " · verifica.rete: " + Rete.verify(c) + " · verifica.orari: " + orari(c) + " · verifica.animazione: " + animazione(c) + " · verifica.icona: " + icona(c) + " · disinstalla: " + disinstalla(c) + " · curva.dc: " + curva(c) + " · statistiche: " + Ricariche.verify()
                + " · limite.diretto: " + limite(c) + " · chiusura.x: " + chiusura(c);
    }
}
