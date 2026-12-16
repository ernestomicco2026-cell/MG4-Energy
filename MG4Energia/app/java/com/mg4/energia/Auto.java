package com.mg4.energia;

import android.content.Context;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;

import java.util.Locale;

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
    private float lastPerKm = Float.NaN;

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
            } catch (Throwable e) {
                Store.event(ctx, "lettura: errore " + e);
            }
            // 0.1.8: con la schermata chiusa si legge più spesso solo mentre si carica (registro delle ricariche)
            work.postDelayed(this, listener != null ? 2000 : Ricariche.pollMs(last));
        }
    };

    /** Legge subito (dal thread di lavoro). */
    Stato readNow() {
        Stato s = backend.read();
        if (s.history == null) s.history = ownHistory(s);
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
     * SWI69/SWI132: l'app originale salva il consumo al km nel suo database a ogni nuovo valore; qui si fa lo stesso
     * (al massimo 50 valori, come il servizio SAIC della SWI68).
     */
    private float[] ownHistory(Stato s) {
        String h = Store.history(ctx);
        if (!Float.isNaN(s.perKm) && s.perKm > 0 && (Float.isNaN(lastPerKm) || Math.abs(s.perKm - lastPerKm) > 0.001f)) {
            boolean first = Float.isNaN(lastPerKm);
            lastPerKm = s.perKm;
            String[] old = h.isEmpty() ? new String[0] : h.split(";");
            // al primo valore dopo l'avvio non si aggiunge un doppione dell'ultimo salvato
            boolean dup = first && old.length > 0 && old[old.length - 1].equals(fmt(s.perKm));
            if (!dup) {
                StringBuilder b = new StringBuilder();
                int from = Math.max(0, old.length - 49);
                for (int k = from; k < old.length; k++) b.append(old[k]).append(';');
                b.append(fmt(s.perKm));
                h = b.toString();
                Store.setHistory(ctx, h);
            }
        }
        if (h.isEmpty()) return null;
        String[] p = h.split(";");
        float[] out = new float[p.length];
        for (int k = 0; k < p.length; k++) {
            try {
                out[k] = Float.parseFloat(p[k]);
            } catch (NumberFormatException e) {
                out[k] = 0;
            }
        }
        return out;
    }

    private static String fmt(float v) {
        return String.format(Locale.ROOT, "%.1f", v);
    }
}
