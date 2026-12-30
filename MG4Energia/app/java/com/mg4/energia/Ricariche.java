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
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * 0.1.8 (issue MG4-Energy #1): registro delle ricariche AC e DC e curva della ricarica DC.
 * <ul>
 *   <li>Lo alimenta {@link Auto} a ogni lettura, sul suo thread di lavoro, anche con la schermata chiusa (il
 *       Guardiano tiene viva la lettura): ogni 2 s in DC, ogni 10 s in AC, ogni 30 s quando non si carica.</li>
 *   <li>kWh: l'auto non dà l'energia caricata su nessun modello (vedi lo studio), quindi si integra la potenza
 *       (tensione × corrente del pacco) nel tempo. Se tra due letture passano più di 90 s (infotainment spento, app
 *       riavviata) quel tratto non si integra. 0.2.6: i suoi kWh si stimano dalla differenza di percentuale ×
 *       capacità della batteria ({@link StimaRicarica}) e la ricarica è «con stima»; «parziale» solo se manca la
 *       percentuale. Una lettura senza dati (servizio scollegato) non chiude più la ricarica: è solo una lettura
 *       mancante.</li>
 *   <li>Curva DC: un punto (percentuale, kW con un filtro leggero) ogni 1,5 s. Si salvano le curve delle ultime 30
 *       ricariche DC.</li>
 *   <li>Dati solo nell'app (cartella privata ricariche/), tenuti 400 giorni. Nei log mai orari o elenchi: solo
 *       conteggi tecnici nella riga di verifica.</li>
 * </ul>
 */
final class Ricariche {
    /** Una ricarica salvata. */
    static final class Sessione {
        long start, end;
        boolean dc, partial, estimated;   // 0.2.6: estimated = «con stima» (colonna parziale = 2)
        float socFrom = Float.NaN, socTo = Float.NaN, kwh, maxKw;
        int points;

        int minutes() {
            return (int) Math.max(0, (end - start + 30_000) / 60_000);
        }

        String csv() {
            return String.format(Locale.US, "%d,%d,%s,%d,%.3f,%.1f,%.1f,%.1f,%d,%d", start, end, dc ? "DC" : "AC",
                    Math.max(0, (end - start) / 1000), kwh, socFrom, socTo, maxKw, StimaRicarica.colonna(partial, estimated), points);
        }

        static Sessione parse(String line) {
            String[] p = line.split(",");
            if (p.length < 10) return null;
            try {
                Sessione s = new Sessione();
                s.start = Long.parseLong(p[0]);
                s.end = Long.parseLong(p[1]);
                s.dc = "DC".equals(p[2]);
                s.kwh = Float.parseFloat(p[4]);
                s.socFrom = Float.parseFloat(p[5]);
                s.socTo = Float.parseFloat(p[6]);
                s.maxKw = Float.parseFloat(p[7]);
                s.partial = "1".equals(p[8]);
                s.estimated = "2".equals(p[8]);
                s.points = Integer.parseInt(p[9]);
                return s.end >= s.start && s.start > 0 ? s : null;
            } catch (RuntimeException e) {
                return null;
            }
        }
    }

    /** Tratto senza letture oltre il quale non si integra (infotainment spento o app riavviata). */
    static final long GAP_MS = 90_000;
    /** Ricariche più brevi di così e con meno energia non si salvano (un attacco e stacco del cavo). */
    static final long MIN_MS = 60_000;
    static final float MIN_KWH = 0.05f;
    static final long KEEP_MS = 400L * 24 * 3600 * 1000;
    static final int KEEP_CURVES = 30, MAX_POINTS = 4000;
    static final float MAX_KW = 400f;
    private static final long POINT_MS = 1500;
    private static final float FILTER = 0.35f;
    /** Colonna «parziale»: 0 intera, 1 parziale, 2 con stima (0.2.6). */
    static final String CSV_HEADER = "inizio,fine,tipo,durata_s,kwh,percentuale_da,percentuale_a,potenza_max_kw,parziale,punti_curva";

    private static final Object LOCK = new Object();

    // ---- ricarica in corso (thread di lavoro di Auto, sotto LOCK)
    private static Sessione cur;
    private static long lastAt, lastPointAt, lastSave;
    private static float lastKw = Float.NaN, filtKw = Float.NaN;
    // 0.2.6: percentuale all'ultima lettura, letture senza dati, motivo della pausa (una riga di log per ricarica)
    private static float lastSoc = Float.NaN;
    private static int missing;
    private static boolean pauseLogged;
    /** Ora di avvio di questo processo: un buco che la comprende è un riavvio (infotainment spento o app riavviata). */
    private static final long PROCESS_START = System.currentTimeMillis();
    /** Capacità utile ricavata dalle ricariche intere (NaN = non si sa), aggiornata a ogni rilettura dell'elenco. */
    private static volatile float capacity = Float.NaN;
    private static volatile long longestGap;
    private static volatile String longestGapWhy = "";
    private static int notCharging;
    private static boolean resumed;
    private static float[] curSoc = new float[256], curKw = new float[256];
    private static int curN;

    // ---- elenco salvato (copia per la schermata, sempre sostituita intera)
    private static volatile List<Sessione> list;
    private static volatile boolean loading;
    /** Ultimo errore di scrittura (per la verifica), null se tutto bene. */
    private static volatile String writeError;
    private static volatile float liveMax = Float.NaN;
    private static volatile boolean liveDc, recording;
    private static volatile int livePoints;

    private Ricariche() {
    }

    private static File dir(Context c) {
        File d = new File(Ce.files(c, "ricariche"), "ricariche");
        if (!d.isDirectory()) //noinspection ResultOfMethodCallIgnored
            d.mkdirs();
        return d;
    }

    // =================================================================================================================
    // registrazione
    // =================================================================================================================

    /** Ogni quanto leggere con la schermata chiusa. */
    static long pollMs(Stato s) {
        if (s == null || !s.charging()) return 30_000;
        return s.dcCharging() ? 2000 : 10_000;
    }

    /** A ogni lettura dell'auto (thread di lavoro). I log si scrivono fuori dal lock. */
    static void onState(Context c, Stato s) {
        if (!AvvioBloccato.pronto(c, "ricariche.registro", null)) return;   // 0.2.8: prima dello sblocco nessuna lettura salvata
        List<String> logs = new ArrayList<>(2);
        boolean changed;
        synchronized (LOCK) {
            changed = step(c, s, logs);
        }
        for (String l : logs) Store.event(c, l);
        if (changed) reload(c);
    }

    private static boolean step(Context c, Stato s, List<String> logs) {
        long now = s.at > 0 ? s.at : System.currentTimeMillis();
        boolean saved = false;
        // 0.2.6: una lettura senza dati (servizio dell'auto scollegato, stato non letto) non dice niente sulla
        // ricarica: prima contava come «non in carica» e due di fila chiudevano la ricarica dopo pochi minuti
        if (!s.connected || s.status < 0) {
            if (cur != null) missing++;
            return false;
        }
        if (!resumed) {
            resumed = true;
            saved = resume(c, s, now, logs);
        }
        float kw = s.powerKw();
        if (!Float.isNaN(kw) && (kw < 0 || kw > MAX_KW)) kw = Float.NaN;   // fuori scala: non si usa
        float soc = s.soc >= 0 && s.soc <= 100 ? s.soc : Float.NaN;
        if (s.charging()) {
            boolean dc = s.dcCharging();
            if (cur != null && cur.dc != dc) saved |= close(c, logs, "cambio AC/DC");
            if (cur == null) {
                cur = new Sessione();
                cur.start = now;
                cur.dc = dc;
                cur.socFrom = soc;
                lastAt = now;
                lastKw = Float.NaN;
                filtKw = Float.NaN;
                lastSoc = soc;
                missing = 0;
                pauseLogged = false;
                curN = 0;
                livePoints = 0;
                lastPointAt = 0;
                logs.add("ricariche: registrazione avviata (" + (dc ? "DC" : "AC") + ")");
            } else if (now - lastAt > GAP_MS) {
                gap(logs, now, soc, why(now));   // tratto senza letture: 0.2.6 stima dalla percentuale
            } else if (!Float.isNaN(kw) && !Float.isNaN(lastKw) && now > lastAt) {
                cur.kwh += (kw + lastKw) / 2f * (now - lastAt) / 3_600_000f;
            }
            if (Float.isNaN(cur.socFrom)) cur.socFrom = soc;
            if (!Float.isNaN(soc)) cur.socTo = soc;
            if (!Float.isNaN(kw)) {
                if (kw > cur.maxKw) cur.maxKw = kw;
                filtKw = Float.isNaN(filtKw) ? kw : filtKw + FILTER * (kw - filtKw);
                if (dc && !Float.isNaN(soc) && now - lastPointAt >= POINT_MS && curN < MAX_POINTS) {
                    addPoint(soc, filtKw);
                    lastPointAt = now;
                }
            }
            cur.end = now;
            lastAt = now;
            lastKw = kw;
            if (!Float.isNaN(soc)) lastSoc = soc;
            missing = 0;
            notCharging = 0;
            liveMax = cur.maxKw;
            liveDc = dc;
            recording = true;
            if (now - lastSave > 30_000) {
                lastSave = now;
                saveCurrent(c);
            }
        } else if (cur != null) {
            notCharging++;
            if (now - lastAt > GAP_MS) {
                // la ricarica è finita durante il buco: la percentuale di adesso è quella di fine ricarica
                gap(logs, now, soc, why(now));
                saved |= close(c, logs, "fine della ricarica (dopo un buco)");
            } else if (notCharging >= 2) {
                saved |= close(c, logs, "fine della ricarica");
            }
        }
        return saved;
    }

    /** Motivo di un buco nelle letture, per il log. */
    private static String why(long now) {
        if (lastAt < PROCESS_START) return "app riavviata o infotainment spento (auto spenta)";
        if (missing > 0) return "servizio dell'auto senza dati (" + missing + " letture)";
        return "nessuna lettura (auto in sonno o processo fermo)";
    }

    /**
     * 0.2.6: tratto di almeno 90 s senza letture nella ricarica in corso (sotto LOCK). Se ci sono la percentuale di
     * prima e quella di adesso, i kWh si stimano e la ricarica è «con stima»; altrimenti è «parziale». Una riga di log
     * per ricarica, con il motivo e la ripresa.
     */
    private static void gap(List<String> logs, long now, float soc, String why) {
        long len = now - lastAt;
        float cap = capacity;
        boolean presunta = Float.isNaN(cap);
        if (presunta) cap = StimaRicarica.PRESUNTA;
        float kwh = StimaRicarica.kwhBuco(lastSoc, soc, cap);
        if (Float.isNaN(kwh)) {
            cur.partial = true;
        } else {
            cur.kwh += kwh;
            cur.estimated = true;
            if (!Float.isNaN(soc)) cur.socTo = soc;
            float kw = !Float.isNaN(lastKw) ? lastKw : cur.maxKw > 0 ? cur.maxKw : Float.NaN;
            cur.end = StimaRicarica.fineStimata(lastAt, now, kwh, kw);
        }
        if (len > longestGap) {
            longestGap = len;
            longestGapWhy = why;
        }
        if (!pauseLogged) {
            pauseLogged = true;
            logs.add("ricariche: pausa delle letture · " + why + " · riprese · " + StimaRicarica.riga(len, kwh, cap, presunta)
                    + (Float.isNaN(kwh) ? " · parziale" : ""));
        }
        lastSoc = soc;
        lastKw = Float.NaN;
        missing = 0;
    }

    private static void addPoint(float soc, float kw) {
        if (curN == curSoc.length) {
            curSoc = Arrays.copyOf(curSoc, curN * 2);
            curKw = Arrays.copyOf(curKw, curN * 2);
        }
        curSoc[curN] = soc;
        curKw[curN] = kw;
        curN++;
        livePoints = curN;
    }

    /** Chiude la ricarica in corso e la salva (sotto LOCK). true se è stata salvata. */
    private static boolean close(Context c, List<String> logs, String why) {
        Sessione s = cur;
        cur = null;
        lastSoc = Float.NaN;
        missing = 0;
        pauseLogged = false;
        recording = false;
        livePoints = 0;
        liveMax = Float.NaN;
        notCharging = 0;
        //noinspection ResultOfMethodCallIgnored
        new File(dir(c), "in-corso.txt").delete();
        if (s == null) return false;
        s.end = Math.max(s.end, s.start);
        s.points = s.dc ? curN : 0;
        if (s.end - s.start < MIN_MS && s.kwh < MIN_KWH) {
            logs.add("ricariche: troppo breve, non salvata (" + (s.dc ? "DC" : "AC") + ", " + why + ")");
            curN = 0;
            return false;
        }
        boolean ok = append(c, s);
        if (ok && s.dc && curN >= 2) ok = writeCurve(c, s.start, curSoc, curKw, curN);
        curN = 0;
        logs.add(String.format(Locale.US, "ricariche: salvata %s · %d min · %.2f kWh · %s → %s · max %.1f kW · %d punti%s%s",
                s.dc ? "DC" : "AC", s.minutes(), s.kwh, pct(s.socFrom), pct(s.socTo), s.maxKw, s.points,
                s.partial ? " · parziale" : s.estimated ? " · con stima" : "", ok ? "" : " · ERRORE di scrittura: " + writeError));
        return ok;
    }

    static String pct(float v) {
        return Float.isNaN(v) ? "?" : String.format(Locale.US, "%.0f %%", v);
    }

    /** Ricarica in corso salvata ogni 30 s, per non perderla se l'app si riavvia a metà. */
    private static void saveCurrent(Context c) {
        Sessione s = cur;
        if (s == null) return;
        String line = s.csv() + "," + lastAt;
        if (write(new File(dir(c), "in-corso.txt"), line + "\n", false) && s.dc && curN >= 2)
            writeCurve(c, s.start, curSoc, curKw, curN);
    }

    /** All'avvio: riprende la ricarica che era in corso, o la chiude dove si era fermata. */
    private static boolean resume(Context c, Stato s, long now, List<String> logs) {
        File f = new File(dir(c), "in-corso.txt");
        String line = read(f);
        if (line == null) return false;
        String[] p = line.trim().split(",");
        Sessione old = p.length >= 11 ? Sessione.parse(line.trim()) : null;
        if (old == null) {
            //noinspection ResultOfMethodCallIgnored
            f.delete();
            return false;
        }
        long at;
        try {
            at = Long.parseLong(p[10]);
        } catch (NumberFormatException e) {
            at = old.end;
        }
        cur = old;
        lastAt = at;
        lastKw = Float.NaN;
        filtKw = Float.NaN;
        lastSoc = old.socTo;
        missing = 0;
        pauseLogged = false;
        curN = 0;
        if (old.dc) {
            float[][] pts = readCurve(c, old.start);
            if (pts != null) for (int k = 0; k < pts[0].length; k++) addPoint(pts[0][k], pts[1][k]);
        }
        float soc = s.soc >= 0 && s.soc <= 100 ? s.soc : Float.NaN;
        // 0.2.6: anche dopo ore (ricarica ad auto spenta) la stessa ricarica continua se è ancora in corso
        boolean same = s.charging() && s.dcCharging() == old.dc && now - at < 24 * 3_600_000L;
        if (same) {
            if (now - at > GAP_MS) gap(logs, now, soc, "app riavviata o infotainment spento (auto spenta)");
            logs.add("ricariche: ripresa la ricarica in corso (" + (old.dc ? "DC" : "AC") + ")");
            return false;
        }
        // finita mentre l'infotainment era spento: la percentuale di adesso è quella di fine ricarica (entro un giorno,
        // e con l'auto appena accesa: prima di guidare l'infotainment si riaccende per forza)
        if (now - at > GAP_MS) {
            if (now - at < 24 * 3_600_000L) gap(logs, now, soc, "app riavviata o infotainment spento (auto spenta)");
            else old.partial = true;
        }
        return close(c, logs, "ripresa dopo il riavvio");
    }

    // =================================================================================================================
    // file
    // =================================================================================================================

    private static boolean append(Context c, Sessione s) {
        File f = new File(dir(c), "elenco.csv");
        List<String> keep = new ArrayList<>();
        long old = System.currentTimeMillis() - KEEP_MS;
        String all = read(f);
        boolean pruned = false;
        if (all != null) {
            for (String l : all.split("\n")) {
                Sessione x = Sessione.parse(l.trim());
                if (x == null) continue;
                if (x.end < old) pruned = true;
                else keep.add(l.trim());
            }
        }
        keep.add(s.csv());
        StringBuilder b = new StringBuilder();
        for (String l : keep) b.append(l).append('\n');
        boolean ok = pruned ? write(f, b.toString(), false) : write(f, s.csv() + "\n", true);
        pruneCurves(c);
        return ok;
    }

    private static boolean writeCurve(Context c, long start, float[] soc, float[] kw, int n) {
        StringBuilder b = new StringBuilder(n * 14);
        for (int k = 0; k < n; k++) b.append(String.format(Locale.US, "%.1f,%.1f\n", soc[k], kw[k]));
        return write(new File(dir(c), "curva-" + start + ".csv"), b.toString(), false);
    }

    /** {percentuali, kW} della ricarica DC che è iniziata a start, null se la curva non c'è. Thread di lavoro. */
    static float[][] readCurve(Context c, long start) {
        String all = read(new File(dir(c), "curva-" + start + ".csv"));
        if (all == null) return null;
        String[] lines = all.split("\n");
        float[] s = new float[lines.length], k = new float[lines.length];
        int n = 0;
        for (String l : lines) {
            int comma = l.indexOf(',');
            if (comma <= 0) continue;
            try {
                s[n] = Float.parseFloat(l.substring(0, comma));
                k[n] = Float.parseFloat(l.substring(comma + 1).trim());
                n++;
            } catch (NumberFormatException ignored) {
            }
        }
        return n < 2 ? null : new float[][]{Arrays.copyOf(s, n), Arrays.copyOf(k, n)};
    }

    static boolean hasCurve(Context c, long start) {
        return new File(dir(c), "curva-" + start + ".csv").isFile();
    }

    private static void pruneCurves(Context c) {
        File[] f = dir(c).listFiles((d, n) -> n.startsWith("curva-") && n.endsWith(".csv"));
        if (f == null || f.length <= KEEP_CURVES) return;
        Arrays.sort(f, (a, b) -> Long.compare(startOf(a), startOf(b)));
        long open = cur != null ? cur.start : -1;
        for (int k = 0; k < f.length - KEEP_CURVES; k++) if (startOf(f[k]) != open) //noinspection ResultOfMethodCallIgnored
            f[k].delete();
    }

    private static long startOf(File f) {
        try {
            return Long.parseLong(f.getName().substring(6, f.getName().length() - 4));
        } catch (RuntimeException e) {
            return 0;
        }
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

    // =================================================================================================================
    // per la schermata (copie, mai gli oggetti in uso)
    // =================================================================================================================

    /** Elenco salvato, dal più recente; null finché non è caricato (lo carica il thread di lavoro). */
    static List<Sessione> list(Context c) {
        List<Sessione> l = list;
        if (l == null && !loading) {
            loading = true;
            Auto.get(c).work().post(() -> reload(c));
        }
        return l;
    }

    /** Rilegge l'elenco dal file (thread di lavoro). */
    static void reload(Context c) {
        if (!AvvioBloccato.pronto(c, "ricariche.elenco", () -> Auto.get(c).work().post(() -> reload(c)))) return;
        String all = read(new File(dir(c), "elenco.csv"));
        List<Sessione> out = new ArrayList<>();
        if (all != null) for (String l : all.split("\n")) {
            Sessione s = Sessione.parse(l.trim());
            if (s != null) out.add(s);
        }
        Collections.sort(out, (a, b) -> Long.compare(b.start, a.start));
        List<StimaRicarica.Dato> d = new ArrayList<>(out.size());
        for (Sessione x : out) d.add(new StimaRicarica.Dato(x.kwh, x.socFrom, x.socTo, !x.partial && !x.estimated));
        capacity = StimaRicarica.capacita(d);   // 0.2.6: per la stima dei buchi
        list = Collections.unmodifiableList(out);
        loading = false;
    }

    /** Curva della ricarica DC in corso: {percentuali, kW}, null se non ce n'è una. */
    static float[][] liveCurve() {
        synchronized (LOCK) {
            if (cur == null || !cur.dc || curN == 0) return null;
            return new float[][]{Arrays.copyOf(curSoc, curN), Arrays.copyOf(curKw, curN)};
        }
    }

    static int livePoints() {
        return livePoints;
    }

    static float liveMax() {
        return liveMax;
    }

    /** Somma dei kWh per giorno (days giorni, l'ultimo è oggi) o per settimana (lunedì-domenica). [0]=AC, [1]=DC. */
    static float[][] buckets(List<Sessione> l, boolean weeks, int n, long now) {
        float[][] out = new float[2][n];
        if (l == null) return out;
        Calendar cal = Calendar.getInstance();
        cal.setFirstDayOfWeek(Calendar.MONDAY);
        cal.setTimeInMillis(now);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        if (weeks) while (cal.get(Calendar.DAY_OF_WEEK) != Calendar.MONDAY) cal.add(Calendar.DAY_OF_MONTH, -1);
        long[] from = new long[n + 1];
        from[n] = Long.MAX_VALUE;
        for (int k = n - 1; k >= 0; k--) {
            from[k] = cal.getTimeInMillis();
            cal.add(weeks ? Calendar.WEEK_OF_YEAR : Calendar.DAY_OF_MONTH, -1);
        }
        for (Sessione s : l) {
            for (int k = 0; k < n; k++) {
                if (s.start >= from[k] && s.start < from[k + 1]) {
                    out[s.dc ? 1 : 0][k] += s.kwh;
                    break;
                }
            }
        }
        return out;
    }

    /** Inizio di ogni barra (per le etichette): stesso calcolo di {@link #buckets}. */
    static long[] bucketStarts(boolean weeks, int n, long now) {
        Calendar cal = Calendar.getInstance();
        cal.setFirstDayOfWeek(Calendar.MONDAY);
        cal.setTimeInMillis(now);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        if (weeks) while (cal.get(Calendar.DAY_OF_WEEK) != Calendar.MONDAY) cal.add(Calendar.DAY_OF_MONTH, -1);
        long[] out = new long[n];
        for (int k = n - 1; k >= 0; k--) {
            out[k] = cal.getTimeInMillis();
            cal.add(weeks ? Calendar.WEEK_OF_YEAR : Calendar.DAY_OF_MONTH, -1);
        }
        return out;
    }

    // =================================================================================================================
    // impostazioni: esporta e cancella (thread di lavoro)
    // =================================================================================================================

    /** Scrive il CSV in out; restituisce il numero di ricariche, -1 se non riesce. */
    static int export(Context c, File out) {
        reload(c);
        List<Sessione> l = new ArrayList<>(list);
        Collections.reverse(l);
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
        StringBuilder b = new StringBuilder(CSV_HEADER).append('\n');
        for (Sessione s : l) {
            b.append(f.format(new java.util.Date(s.start))).append(',').append(f.format(new java.util.Date(s.end))).append(',')
                    .append(s.dc ? "DC" : "AC").append(',').append(Math.max(0, (s.end - s.start) / 1000)).append(',')
                    .append(String.format(Locale.US, "%.3f,%.1f,%.1f,%.1f", s.kwh, s.socFrom, s.socTo, s.maxKw)).append(',')
                    .append(s.partial ? 1 : 0).append(',').append(s.points).append('\n');
        }
        return write(out, b.toString(), false) ? l.size() : -1;
    }

    /** Cancella tutto il registro e le curve (la ricarica in corso continua da adesso). */
    static int clear(Context c) {
        int n;
        synchronized (LOCK) {
            File[] f = dir(c).listFiles();
            n = 0;
            if (f != null) for (File x : f) {
                if (x.getName().equals("in-corso.txt") || cur != null && x.getName().equals("curva-" + cur.start + ".csv"))
                    continue;
                if (x.delete()) n++;
            }
        }
        reload(c);
        return n;
    }

    // =================================================================================================================
    // verifica (senza lock: la chiama Store mentre scrive il log)
    // =================================================================================================================

    static String verify() {
        List<Sessione> l = list;
        String rec = recording ? "in corso (" + (liveDc ? "DC" : "AC") + ")" : "ferma, nessuna ricarica";
        String err = writeError;
        if (l == null) return "… elenco non ancora caricato · registrazione " + rec;
        int ac = 0, dc = 0, part = 0, est = 0;
        for (Sessione s : l) {
            if (s.dc) dc++;
            else ac++;
            if (s.partial) part++;
            if (s.estimated) est++;
        }
        String last = "";
        if (!l.isEmpty()) {
            Sessione s = l.get(0);
            last = String.format(Locale.US, " · ultima %s %d min %.2f kWh %s → %s max %.1f kW%s", s.dc ? "DC" : "AC", s.minutes(),
                    s.kwh, pct(s.socFrom), pct(s.socTo), s.maxKw, s.partial ? " parziale" : s.estimated ? " con stima" : "");
        }
        return (err != null ? Verifiche.NO + " errore di scrittura " + err : Verifiche.SI) + " " + l.size()
                + " ricariche salvate (AC " + ac + ", DC " + dc + ", parziali " + part + ", con stima " + est
                + ") · kWh integrati dalla potenza · registrazione " + rec + last;
    }

    /** 0.2.6: riga di verifica.ricariche (nessun orario: solo conteggi, durate e motivi). */
    static String verifyGaps() {
        List<Sessione> l = list;
        float cap = capacity;
        String c = Float.isNaN(cap) ? "capacità presunta " + StimaRicarica.nome(StimaRicarica.PRESUNTA) + " (nessuna ricarica intera)"
                : "capacità " + StimaRicarica.nome(cap) + " (dalle ricariche intere)";
        long g = longestGap;
        String buco = g == 0 ? "nessun buco in questa accensione"
                : "buco più lungo " + (g >= 3_600_000L ? g / 3_600_000L + " h " + g % 3_600_000L / 60_000 + " min" : g / 60_000 + " min")
                + " (" + longestGapWhy + ")";
        if (l == null) return "… elenco non ancora caricato · " + c + " · " + buco;
        int part = 0, est = 0;
        for (Sessione s : l) {
            if (s.partial) part++;
            if (s.estimated) est++;
        }
        return Verifiche.SI + " " + l.size() + " ricariche salvate · parziali " + part + " · con stima " + est + " · " + c + " · " + buco;
    }
}
