// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import android.content.Context;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * 0.2.7: viaggi salvati solo nell'app (files/viaggi/, ultimi 400 giorni, grafici degli ultimi 30). Lo alimenta Auto a
 * ogni lettura, anche a schermata chiusa: con l'auto accesa e senza cavo il giro di Auto va a 2 s (pollMs), altrimenti
 * restano le cadenze di sempre. Nei log solo conteggi, mai orari, km dei singoli viaggi o elenchi.
 */
final class ViaggiStore {
    private ViaggiStore() {
    }

    static final long KEEP_MS = 400L * 86_400_000L;
    static final int KEEP_GRAPHS = 30;
    private static final long SAVE_EVERY_MS = 60_000;

    private static final Object LOCK = new Object();
    private static final Viaggi.Tracker T = new Viaggi.Tracker();
    private static volatile List<Viaggi.Viaggio> list;
    private static volatile boolean loading, resumed;
    private static volatile String writeError;
    private static long savedAt;
    private static volatile boolean odoSeen;
    private static volatile int saved;
    private static volatile boolean studioLogged;

    /** Auto accesa (READY), non collegata al cavo e non in ricarica. */
    static boolean on(Stato s) {
        return s != null && s.connected && s.canCommand != Boolean.FALSE && !s.plugged() && !s.charging() && !s.discharging();
    }

    /** Con l'auto accesa una lettura ogni 2 s (un punto del grafico ogni 2 s), altrimenti nessuna richiesta. */
    static long pollMs(Stato s) {
        return on(s) ? Viaggi.PUNTO_MS : Long.MAX_VALUE;
    }

    private static File dir(Context c) {
        File d = new File(Ce.files(c, "viaggi"), "viaggi");
        if (!d.isDirectory()) //noinspection ResultOfMethodCallIgnored
            d.mkdirs();
        return d;
    }

    /** A ogni lettura di Auto (thread di Auto). */
    static void onState(Context c, Stato s) {
        if (!AvvioBloccato.pronto(c, "viaggi.registro", null)) return;   // 0.2.8: i viaggi stanno nella memoria cifrata
        if (s == null || !s.connected) return;   // lettura senza dati: non dice niente sul viaggio
        long now = s.at > 0 ? s.at : System.currentTimeMillis();
        float kw = Float.isNaN(s.packV) || Float.isNaN(s.packA) ? Float.NaN : s.packV * s.packA / 1000f;
        float soc = s.soc >= 0 && s.soc <= 100 ? s.soc : Float.NaN;
        if (!Float.isNaN(s.odoKm)) odoSeen = true;
        Viaggi.Viaggio closed;
        boolean save = false;
        synchronized (LOCK) {
            if (!resumed) {
                resumed = true;
                resume(c);
            }
            closed = T.step(now, on(s), s.speedKmh, kw, soc, s.odoKm);
            if (T.cur != null && now - savedAt >= SAVE_EVERY_MS) {
                savedAt = now;
                save = true;
            }
        }
        if (closed != null) store(c, closed);
        else if (save) saveCurrent(c);
    }

    /** Salva un viaggio chiuso (thread di Auto). */
    private static void store(Context c, Viaggi.Viaggio v) {
        float[] pts;
        synchronized (LOCK) {
            pts = T.points();
        }
        boolean ok = append(c, v);
        if (pts.length > 0) write(new File(dir(c), "punti-" + v.start + ".txt"), Viaggi.puntiCsv(pts), false);
        pruneGraphs(c);
        //noinspection ResultOfMethodCallIgnored
        new File(dir(c), "in-corso.txt").delete();
        //noinspection ResultOfMethodCallIgnored
        new File(dir(c), "in-corso-punti.txt").delete();
        saved++;
        reload(c);
        List<Viaggi.Viaggio> l = list;
        if (!studioLogged && !Model.saic(c)) {   // una volta per accensione, solo dove c'è il CarService
            studioLogged = true;
            Store.event(c, "studio.consumi (fine viaggio): " + StudioConsumi.cambi());
        }
        Store.event(c, "viaggi: salvato un viaggio · " + (l == null ? "?" : l.size()) + " in tutto · km da "
                + (v.kmSource == 1 ? "contachilometri" : "velocità") + " · buchi " + v.gaps + (ok ? "" : " · ERRORE di scrittura: " + writeError));
    }

    /** Il viaggio in corso, ogni minuto, per riprenderlo dopo un riavvio dell'app. */
    private static void saveCurrent(Context c) {
        String line;
        float[] pts;
        synchronized (LOCK) {
            Viaggi.Viaggio v = T.cur;
            if (v == null) return;
            line = String.format(Locale.ROOT, "%s,%d,%s,%s,%.4f", v.csv(), T.lastAt, f(T.odoStart), f(T.odoLast), T.kmSpeed);
            pts = T.points();
        }
        write(new File(dir(c), "in-corso.txt"), line + "\n", false);
        write(new File(dir(c), "in-corso-punti.txt"), Viaggi.puntiCsv(pts), false);
    }

    private static String f(float v) {
        return Float.isNaN(v) ? "" : String.format(Locale.ROOT, "%.1f", v);
    }

    /** Riprende il viaggio salvato prima del riavvio (sotto LOCK, alla prima lettura). */
    private static void resume(Context c) {
        String all = read(new File(dir(c), "in-corso.txt"));
        if (all == null) return;
        String[] p = all.trim().split(",", -1);
        Viaggi.Viaggio v = p.length >= 14 ? Viaggi.Viaggio.parse(all.trim()) : null;
        if (v == null) return;
        try {
            T.cur = v;
            T.lastAt = Long.parseLong(p[10]);
            T.odoStart = p[11].isEmpty() ? Float.NaN : Float.parseFloat(p[11]);
            T.odoLast = p[12].isEmpty() ? Float.NaN : Float.parseFloat(p[12]);
            T.kmSpeed = Double.parseDouble(p[13]);
            T.ptAt = T.lastAt;
            T.pts.clear();
            for (float x : Viaggi.puntiDa(read(new File(dir(c), "in-corso-punti.txt")))) T.pts.add(x);
            Store.event(c, "viaggi: ripreso il viaggio in corso dopo il riavvio dell'app");
        } catch (RuntimeException e) {
            T.cur = null;
        }
    }

    private static boolean append(Context c, Viaggi.Viaggio v) {
        File f = new File(dir(c), "elenco.csv");
        List<String> keep = new ArrayList<>();
        long old = System.currentTimeMillis() - KEEP_MS;
        String all = read(f);
        boolean pruned = false;
        if (all != null) for (String l : all.split("\n")) {
            Viaggi.Viaggio x = Viaggi.Viaggio.parse(l);
            if (x == null) continue;
            if (x.end < old) pruned = true;
            else keep.add(l.trim());
        }
        keep.add(v.csv());
        StringBuilder b = new StringBuilder();
        for (String l : keep) b.append(l).append('\n');
        return pruned ? write(f, b.toString(), false) : write(f, v.csv() + "\n", true);
    }

    private static void pruneGraphs(Context c) {
        File[] f = dir(c).listFiles((d, n) -> n.startsWith("punti-") && n.endsWith(".txt"));
        if (f == null || f.length <= KEEP_GRAPHS) return;
        Arrays.sort(f, (a, b) -> Long.compare(startOf(a), startOf(b)));
        for (int k = 0; k < f.length - KEEP_GRAPHS; k++) //noinspection ResultOfMethodCallIgnored
            f[k].delete();
    }

    private static long startOf(File f) {
        try {
            return Long.parseLong(f.getName().substring(6, f.getName().length() - 4));
        } catch (RuntimeException e) {
            return 0;
        }
    }

    /** Punti del grafico di un viaggio salvato (thread di lavoro); null se non ci sono più. */
    static float[] readGraph(Context c, long start) {
        if (!AvvioBloccato.pronto(c, "viaggi.grafico", null)) return null;
        String s = read(new File(dir(c), "punti-" + start + ".txt"));
        return s == null ? null : Viaggi.puntiDa(s);
    }

    /** Elenco salvato, dal più recente; null finché non è caricato (lo carica il thread di lavoro). */
    static List<Viaggi.Viaggio> list(Context c) {
        List<Viaggi.Viaggio> l = list;
        if (l == null && !loading) {
            loading = true;
            Auto.get(c).work().post(() -> reload(c));
        }
        return l;
    }

    static void reload(Context c) {
        if (!AvvioBloccato.pronto(c, "viaggi.elenco", () -> Auto.get(c).work().post(() -> reload(c)))) return;
        String all = read(new File(dir(c), "elenco.csv"));
        List<Viaggi.Viaggio> out = new ArrayList<>();
        if (all != null) for (String l : all.split("\n")) {
            Viaggi.Viaggio v = Viaggi.Viaggio.parse(l);
            if (v != null) out.add(v);
        }
        Collections.sort(out, (a, b) -> Long.compare(b.start, a.start));
        list = Collections.unmodifiableList(out);
        loading = false;
    }

    /** Viaggio in corso (copia) o null. */
    static Viaggi.Viaggio current() {
        synchronized (LOCK) {
            return T.current();
        }
    }

    /** Punti del viaggio in corso (copia). */
    static float[] currentPoints() {
        synchronized (LOCK) {
            return T.cur == null ? new float[0] : T.points();
        }
    }

    /** Riga di verifica.viaggi: solo conteggi, nessun orario. */
    static String verify() {
        List<Viaggi.Viaggio> l = list;
        Viaggi.Viaggio cur = current();
        String now = cur == null ? "nessun viaggio in corso"
                : String.format(Locale.US, "viaggio in corso: %d punti, buchi %d, km da %s", cur.points, cur.gaps, cur.kmSource == 1 ? "contachilometri" : "velocità");
        String odo = "contachilometri " + (odoSeen ? "letto" : "non letto (km dalla velocità)");
        if (l == null) return "… elenco non ancora caricato · " + now + " · " + odo;
        String last = "";
        if (!l.isEmpty()) {
            Viaggi.Viaggio v = l.get(0);
            float a = v.avg();
            last = String.format(Locale.US, " · ultimo: %d punti, buchi %d, media %s kWh/100 km", v.points, v.gaps, Float.isNaN(a) ? "--" : String.format(Locale.US, "%.1f", a));
        }
        String err = writeError;
        return (err != null ? Verifiche.NO + " errore di scrittura " + err : Verifiche.SI) + " " + l.size() + " viaggi salvati (400 giorni, grafici degli ultimi "
                + KEEP_GRAPHS + ") · in questa accensione salvati " + saved + " · " + now + " · " + odo + last;
    }

    private static String read(File f) {
        if (!f.isFile()) return null;
        try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8))) {
            StringBuilder b = new StringBuilder();
            String l;
            while ((l = r.readLine()) != null) b.append(l).append('\n');
            return b.toString();
        } catch (Throwable e) {
            return null;
        }
    }

    private static boolean write(File f, String text, boolean append) {
        try (Writer w = new OutputStreamWriter(new FileOutputStream(f, append), StandardCharsets.UTF_8)) {
            w.write(text);
            writeError = null;
            return true;
        } catch (Throwable e) {
            writeError = e.getClass().getSimpleName();
            return false;
        }
    }
}
