// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import android.content.Context;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;


/**
 * Lettura dei dati di ricarica in un thread di lavoro, da una sola fonte: quella trovata dall'autodiagnosi (salvata in
 * Store.source) oppure, finché non c'è, quella del modello (servizio SAIC su SWI68/SWI133, CarService su SWI69/SWI132). Ogni 2 s con la schermata aperta, ogni 30 s altrimenti (per salvare i consumi sulle
 * SWI69/SWI132, dove l'app originale li tiene nel suo database); dalla 0.1.8 con la schermata chiusa ogni 2 s in DC e
 * ogni 10 s in AC, per il registro delle ricariche ({@link Ricariche}).
 */
final class Auto {
    interface Listener {
        /** Sul thread principale. */
        void onState(Stato s);
    }

    private static volatile Auto instance;

    /** 0.1.7: l'istanza se c'è già, senza prendere il lock (per la diagnostica, che si scrive dentro Store). */
    static Auto peek() {
        return instance;
    }

    static synchronized Auto get(Context c) {
        if (instance == null) instance = new Auto(c.getApplicationContext());
        return instance;
    }

    private final Context ctx;
    private volatile Backend backend;
    private volatile String kind;
    private final Handler work, main = new Handler(Looper.getMainLooper());
    private volatile Listener listener;
    private volatile Stato last = new Stato();
    private boolean started;
    /**
     * 0.2.3: ultimo consumo valido (salvato) e contatori delle letture. readNow si chiama anche dall'autodiagnosi:
     * la memoria e la lista si toccano solo sotto consumoLock.
     */
    private final Object consumoLock = new Object();
    private Consumo.Memoria consumo;
    private volatile String consumoLog = "";
    /** 0.2.4: ultime letture diverse di PER_KM/PER_KM_V e riga consumo.grezzo (scritta nel log una volta per avvio). */
    private final ConsumoGrezzo.Letture letture = new ConsumoGrezzo.Letture();
    private volatile String grezzoLog = "";
    private boolean grezzoScritto;
    /** Letture dopo le quali si scrive consumo.grezzo (circa un minuto a schermata chiusa senza ricarica). */
    static final int GREZZO_DOPO = 3;

    private Auto(Context c) {
        ctx = c;
        String f = Store.source(c);
        kind = SAIC.equals(f) || CAR.equals(f) ? f : modelKind(c);
        backend = make(kind);
        HandlerThread t = new HandlerThread("mg4-energia-auto");
        t.start();
        work = new Handler(t.getLooper());
    }

    static final String SAIC = "saic", CAR = "car";

    /** Fonte prevista dal modello. */
    static String modelKind(Context c) {
        return Model.saic(c) ? SAIC : CAR;
    }

    private Backend make(String k) {
        return SAIC.equals(k) ? new SaicBackend(ctx) : new CarBackend(ctx);
    }

    String kind() {
        return kind;
    }

    /** Passa all'altra fonte (dall'autodiagnosi, sul thread di lavoro). */
    synchronized void use(String k) {
        if (k.equals(kind)) return;
        Backend b = make(k);
        b.start();
        backend = b;
        kind = k;
        Store.event(ctx, "fonte dei dati: " + b.name());
    }

    String backendName() {
        return backend.name();
    }

    Backend backend() {
        return backend;
    }

    Handler work() {
        return work;
    }

    Stato last() {
        return last;
    }

    synchronized void start() {
        if (started) return;
        started = true;
        backend.start();
        work.postDelayed(tick, 800);
    }

    void setListener(Listener l) {
        listener = l;
        if (l != null) {
            work.removeCallbacks(tick);
            work.post(tick);
        }
    }

    /** Rilettura immediata (dopo un comando). */
    void refresh() {
        work.removeCallbacks(tick);
        work.post(tick);
    }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            try {
                Stato s = readNow();
                Listener l = listener;
                if (l != null) main.post(() -> l.onState(s));
                extra(s);
            } catch (Throwable e) {
                Store.event(ctx, "lettura: errore " + e);
            }
            // 0.1.8: con la schermata chiusa si legge più spesso solo mentre si carica (registro delle ricariche);
            // 0.2.6: e ogni 10 s in marcia se l'invio ad ABRP è acceso
            work.postDelayed(this, listener != null ? 2000 : Math.min(Math.min(Ricariche.pollMs(last), AbrpInvio.get(ctx).pollMs(last)), ViaggiStore.pollMs(last)));
        }
    };

    /** 0.2.6: dopo ogni lettura periodica: scadenze dell'officina e invio ad ABRP (mai durante i comandi). */
    private void extra(Stato s) {
        try {
            OfficinaStato.controlla(ctx);
        } catch (Throwable e) {
            Store.event(ctx, "officina: errore " + e.getClass().getSimpleName());
        }
        try {
            AbrpInvio.get(ctx).onState(s);
        } catch (Throwable e) {
            Store.event(ctx, "abrp: errore " + e.getClass().getSimpleName());
        }
        try {
            ViaggiStore.onState(ctx, s);   // 0.2.7: storico dei consumi (viaggi)
        } catch (Throwable e) {
            Store.event(ctx, "viaggi: errore " + e.getClass().getSimpleName());
        }
        try {
            Sblocco.studio(ctx, s);
        } catch (Throwable e) {
            Store.event(ctx, "studio.sblocco: errore " + e.getClass().getSimpleName());
        }
    }

    /** Legge subito (dal thread di lavoro). */
    Stato readNow() {
        Stato s = backend.read();
        synchronized (consumoLock) {
            consumo(s);
        }
        last = s;
        Store.diag(ctx, s.line());
        try {
            Ricariche.onState(ctx, s);   // 0.1.8: registro delle ricariche e curva DC
        } catch (Throwable e) {
            Store.event(ctx, "ricariche: errore " + e);
        }
        return s;
    }

    /**
     * 0.2.2: lettura durante l'attesa di un comando (dal thread di lavoro): come readNow, e in più il valore va subito
     * alla schermata, che così non resta ferma mentre il comando aspetta la risposta dell'auto.
     */
    Stato readAndShow() {
        Stato s = readNow();
        Listener l = listener;
        if (l != null) main.post(() -> l.onState(s));
        return s;
    }

    /**
     * 0.2.3 (issue #2): consumo al km. Si conserva l'ultimo valore valido (con l'ora, anche dopo lo spegnimento), i
     * valori nuovi vanno nella lista (SWI69/SWI132) e «Consumo medio» è la media dei valori validi della lista, come
     * nelle app originali; se la lista è vuota, l'ultimo valore valido; se non c'è mai stato, «--».
     */
    private void consumo(Stato s) {
        if (consumo == null) consumo = Consumo.Memoria.carica(Store.lastPerKm(ctx));
        long now = System.currentTimeMillis();
        long before = consumo.alle;
        java.util.List<Float> nuovi = new java.util.ArrayList<>();
        if (s.perKmEvents != null) {
            for (float v : s.perKmEvents) if (consumo.avviso(v, now)) nuovi.add(v);
        }
        if (consumo.leggi(s.perKmRaw, s.perKmValid, now)) nuovi.add(s.perKmRaw);
        if (consumo.alle != before) Store.setLastPerKm(ctx, consumo.salva());
        // lista propria solo su SWI69/SWI132; sulla SWI68/SWI133 la lista è quella del servizio SAIC (se manca, null)
        if (s.history == null && !(backend instanceof SaicBackend)) s.history = ownHistory(nuovi);
        Consumo.Scelta sc = Consumo.scegli(s.history, consumo.ultimo);
        s.perKmShown = sc.valore;
        s.perKmFrom = sc.fonte;
        s.perKmLast = consumo.ultimo;
        s.perKmLastAt = consumo.alle;
        Backend b = backend;
        // 0.2.4: studio dei numeri grezzi (solo log). Su SWI69/SWI132 la lista è quella salvata dall'app (testo).
        boolean saic = b instanceof SaicBackend;
        Object raw = saic ? s.historyRaw : rawOwnHistory();
        letture.aggiungi(s.perKmObj, s.perKmVObj);
        String err = s.errors.get("consumo medio");
        if (err == null) err = s.errors.get("consumo medio.validità");
        grezzoLog = ConsumoGrezzo.riga(Model.label(Model.get(ctx)), saic ? "servizio SAIC (JSON)" : "salvata dall'app (testo)",
                raw, letture, s.distUnit, err);
        consumoLog = Verifiche.consumoLine(s, consumo.validi, consumo.nonValidi,
                b instanceof CarBackend ? ((CarBackend) b).perKmListenState() : null) + " · " + ConsumoGrezzo.breve(raw);
        if (!grezzoScritto && letture.totale() >= GREZZO_DOPO) {   // una volta per avvio (= per accensione)
            grezzoScritto = true;
            Store.event(ctx, grezzoLog);
        }
    }

    /** 0.2.4: riga consumo.grezzo dell'ultima lettura ("" se non c'è ancora stata). */
    String grezzoLog() {
        return grezzoLog;
    }

    /** 0.2.4: lista salvata dall'app così come è scritta (pezzi di testo), null se vuota. */
    private String[] rawOwnHistory() {
        String h = Store.history(ctx);
        return h.isEmpty() ? null : h.split(";");
    }

    /** Riga di verifica.consumo dell'ultima lettura ("" se non c'è ancora stata). */
    String consumoLog() {
        return consumoLog;
    }

    /**
     * SWI69/SWI132: l'app originale salva il consumo al km nel suo database a ogni nuovo valore; qui si fa lo stesso
     * (al massimo 50 valori, come il servizio SAIC della SWI68). 0.2.3: i valori nuovi li decide Consumo.Memoria (un
     * valore uguale all'ultimo, anche dopo un riavvio, non si aggiunge).
     */
    private float[] ownHistory(java.util.List<Float> nuovi) {
        riscriviLista();   // 0.2.5: una volta sola, prima di leggere
        String h = Store.history(ctx);
        if (!nuovi.isEmpty()) {
            java.util.ArrayList<String> all = new java.util.ArrayList<>();
            if (!h.isEmpty()) all.addAll(java.util.Arrays.asList(h.split(";")));
            for (float v : nuovi) {
                // come la 0.2.2: niente doppione dell'ultimo salvato (es. il primo valore dopo l'aggiornamento)
                if (!all.isEmpty() && all.get(all.size() - 1).equals(fmt(v))) continue;
                all.add(fmt(v));
            }
            while (all.size() > 50) all.remove(0);
            h = String.join(";", all);
            Store.setHistory(ctx, h);
        }
        return Consumo.leggiLista(h);   // 0.2.5: punto o virgola
    }

    private static String fmt(float v) {
        return Consumo.scrivi(v);
    }

    /**
     * 0.2.5: una volta per installazione la lista salvata si riscrive col punto (era scritta con la virgola da una
     * versione vecchia). Riga di log una volta sola. Chiamata sotto consumoLock, solo fuori da SAIC.
     */
    private void riscriviLista() {
        if (Store.listaRiscritta(ctx)) return;
        String h = Store.history(ctx);
        Consumo.Riscrittura r = Consumo.riscrivi(h);
        if (r.cambiati > 0) Store.setHistory(ctx, r.lista);
        Store.setListaRiscritta(ctx);
        int tot = h.isEmpty() ? 0 : h.split(";").length;
        Store.event(ctx, r.cambiati > 0 ? "consumo.lista: riscritta " + r.cambiati + " valori (virgola → punto)"
                : "consumo.lista: niente da riscrivere (lista di " + tot + " valori)");
    }
}
