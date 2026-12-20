// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import com.mg4.energia.Backend.Cmd;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Autodiagnosi di MG4 Energia, come la prima verifica di MG4 Clima. Parte da sola al primo avvio di ogni installazione
 * (e dalle impostazioni) e fa tre cose:
 * <ol>
 *   <li><b>sistema</b>: software riconosciuto, permesso di sistema, servizio di accessibilità e permessi dell'auto
 *       (quelli che mancano li attiva da sola quando può), app Energia originale, animazione di ricarica (la scarica se
 *       manca), invio dei log;</li>
 *   <li><b>dati dell'auto</b>, in sola lettura: trova la fonte che risponde (prima quella del modello, poi l'altra),
 *       legge ogni dato tre volte e segna cosa c'è, cosa manca e cosa l'auto non ha. Se le letture principali riescono
 *       la versione dell'app Energia originale è "verificata" e MG4 Energia può aprirsi al suo posto;</li>
 *   <li><b>prova dei comandi</b>, solo dopo la conferma e ad auto ferma in P: cambia un valore alla volta, controlla che
 *       l'auto lo rilegga e lo rimette subito com'era. Avvio e arresto di ricarica e V2L non si provano.</li>
 * </ol>
 * Tutto finisce nel {@link Profilo} (usato da schermata e comandi), nella diagnostica e nei log.
 */
final class Autodiagnosi {
    static final int WAIT = 0, OK = 1, FIXED = 2, MISSING = 3, ABSENT = 4, WARN = 5, SKIPPED = 6, FAILED = 7;
    static final int G_SYSTEM = 0, G_DATA = 1, G_TEST = 2;

    /** Una riga della schermata: gruppo, nome (risorsa), dettaglio e esito. */
    static final class Passo {
        final int group, name;
        volatile String detail = "", detailLog = "";
        volatile int esito = WAIT;

        Passo(int group, int name) {
            this.group = group;
            this.name = name;
        }
    }

    interface Listener {
        /** Sul thread principale. */
        void changed();
    }

    private static final Handler main = new Handler(Looper.getMainLooper());
    private static volatile List<Passo> diag = Collections.emptyList(), test = Collections.emptyList();
    private static volatile boolean running, testing, diagDone, passed;
    private static volatile String testSummary;
    static volatile Listener listener;

    private Autodiagnosi() {
    }

    static boolean busy() {
        return running || testing;
    }

    static boolean running() {
        return running;
    }

    static boolean testing() {
        return testing;
    }

    static List<Passo> diagSteps() {
        return diag;
    }

    /** Prima di una nuova prova automatica: niente righe vecchie nella finestra. */
    static void clearTest() {
        if (!testing) {
            test = Collections.emptyList();
            testSummary = null;
        }
    }

    static List<Passo> testSteps() {
        return test;
    }

    static boolean diagDone() {
        return diagDone;
    }

    static boolean passed() {
        return passed;
    }

    static String testSummary() {
        return testSummary;
    }

    private static void changed() {
        main.post(() -> {
            Listener l = listener;
            if (l != null) l.changed();
        });
    }

    /** Chiave dell'installazione: cambia a ogni installazione o aggiornamento (anche con lo stesso numero di versione). */
    @SuppressWarnings("deprecation")   // versionCode: API 28, longVersionCode non serve (codici piccoli)
    static String installKey(Context c) {
        try {
            PackageInfo p = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            return p.versionCode + "|" + p.lastUpdateTime;
        } catch (Throwable e) {
            return BuildInfo.version(c);
        }
    }

    /** Primo avvio di questa installazione: l'autodiagnosi non è ancora stata fatta. */
    static boolean firstRun(Context c) {
        return !installKey(c).equals(Store.diagDone(c));
    }

    // =================================================================================================================
    // 1 + 2: sistema e dati dell'auto (sola lettura)
    // =================================================================================================================

    static synchronized void run(Context c, String why) {
        if (busy()) return;
        Context ctx = c.getApplicationContext();
        running = true;
        diagDone = false;
        List<Passo> s = new ArrayList<>();
        Passo model = add(s, G_SYSTEM, R.string.dg_model), secure = add(s, G_SYSTEM, R.string.dg_secure),
                access = add(s, G_SYSTEM, R.string.dg_access), perms = add(s, G_SYSTEM, R.string.dg_car_perm),
                original = add(s, G_SYSTEM, R.string.dg_original), anim = add(s, G_SYSTEM, R.string.dg_anim),
                close = add(s, G_SYSTEM, R.string.dg_close), log = add(s, G_SYSTEM, R.string.dg_log);
        Passo source = add(s, G_DATA, R.string.dg_source), status = add(s, G_DATA, R.string.k_status),
                soc = add(s, G_DATA, R.string.k_soc), limit = add(s, G_DATA, R.string.k_limit),
                current = add(s, G_DATA, R.string.k_current), kw = add(s, G_DATA, R.string.dg_kw),
                ctrl = add(s, G_DATA, R.string.k_charge),
                sched = add(s, G_DATA, R.string.k_schedule), pile = add(s, G_DATA, R.string.p_piles),
                heat = add(s, G_DATA, R.string.k_heat), v2l = add(s, G_DATA, R.string.k_v2l),
                cons = add(s, G_DATA, R.string.k_consumption), hist = add(s, G_DATA, R.string.dg_history),
                out = add(s, G_DATA, R.string.dg_outside), speed = add(s, G_DATA, R.string.dg_speed),
                gear = add(s, G_DATA, R.string.dg_gear), power = add(s, G_DATA, R.string.dg_power);
        diag = s;
        changed();
        Store.event(ctx, "autodiagnosi avviata (" + why + ")");
        Auto auto = Auto.get(ctx);
        auto.start();
        auto.work().post(() -> {
            StringBuilder lg = new StringBuilder("autodiagnosi (" + why + ") · ");
            try {
                // ---- sistema
                String m = Model.get(ctx);
                String sw = Model.software();
                set(model, OK, () -> Model.label(m) + (sw.isEmpty() ? "" : " · " + sw));
                if ("non riconosciuto".equals(Model.how(ctx))) set(model, WARN, () -> Model.label(m) + " · " + L.s(R.string.dg_d_guess));

                boolean sec = ctx.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS") == PackageManager.PERMISSION_GRANTED;
                set(secure, sec ? OK : MISSING, () -> sec ? "" : L.s(R.string.dg_d_not_system));

                boolean fixed = Guardiano.ensureEnabled(ctx);
                boolean on = "attiva".equals(Guardiano.enabledState(ctx));
                set(access, on ? (fixed ? FIXED : OK) : MISSING, () -> on ? "" : L.s(R.string.dg_d_not_system));

                carPermissions(ctx, perms);
                Rete.diagnose(ctx, installKey(ctx));   // 0.2.1: permessi della rete nel log

                boolean has = Guardiano.hasOriginal(ctx);
                set(original, has ? WAIT : ABSENT, () -> has ? Guardiano.originalVersion(ctx) : "");

                if (!Store.animation(ctx)) set(anim, SKIPPED, () -> L.s(R.string.dg_d_off));
                else {
                    String col = Store.color(ctx), wh = Store.wheel(ctx);
                    String from = L.f(Store.launcherColor(ctx) != null ? R.string.dg_d_color_launcher : R.string.dg_d_color_manual, col);
                    if (ChargePack.complete(ctx, col, wh)) set(anim, OK, () -> from);
                    else {
                        ChargePack.ensure(ctx, col, wh, false);
                        set(anim, FIXED, () -> L.f(R.string.dg_d_downloading, col));
                    }
                }
                // 0.1.7: X per chiudere, ritorno all'app di prima (permessi dei task)
                boolean full = Ritorno.full(ctx);
                set(close, full ? OK : WARN, () -> L.s(full ? R.string.dg_d_close_full : R.string.dg_d_close_basic));
                if (!LogSend.configured()) set(log, WARN, () -> L.s(R.string.dg_d_not_configured));
                for (Passo p : s) if (p.group == G_SYSTEM && p.esito != WAIT) lg.append(line(p)).append(" · ");

                // ---- fonte dei dati: prima quella prevista, poi l'altra
                String first = auto.kind(), other = Auto.SAIC.equals(first) ? Auto.CAR : Auto.SAIC;
                set(source, WAIT, () -> name(first));
                Stato st = waitConnected(auto, 12);
                if (!st.connected) {
                    Store.event(ctx, "autodiagnosi: " + auto.backendName() + " non risponde, provo " + name(other));
                    auto.use(other);
                    set(source, WAIT, () -> name(other));
                    st = waitConnected(auto, 12);
                    if (!st.connected) {
                        auto.use(first);
                        st = auto.readNow();
                    }
                }
                Map<String, String> prof = new LinkedHashMap<>();
                if (!st.connected) {
                    set(source, MISSING, () -> L.s(R.string.dg_d_no_source));
                    for (Passo p : s) if (p.group == G_DATA && p.esito == WAIT) set(p, MISSING, () -> "");
                    lg.append("fonte NESSUNA (").append(st.errors).append(") · ");
                } else {
                    Store.setSource(ctx, auto.kind());
                    set(source, auto.kind().equals(Auto.modelKind(ctx)) ? OK : FIXED, () -> name(auto.kind()));
                    // tre letture a un secondo l'una dall'altra: vale la migliore di ogni dato
                    Stato[] r = new Stato[3];
                    r[0] = st;
                    for (int k = 1; k < 3; k++) {
                        SystemClock.sleep(1000);
                        r[k] = auto.readNow();
                    }
                    data(ctx, r, prof, status, soc, limit, current, kw, ctrl, sched, pile, heat, v2l, cons, hist, out, speed, gear, power);
                }
                for (Passo p : s) if (p.group == G_DATA) lg.append(line(p)).append(" · ");

                // ---- verifica: letture indispensabili per aprire MG4 Energia al posto dell'originale
                passed = st.connected && status.esito == OK && soc.esito == OK && limit.esito == OK && current.esito == OK
                        && ctrl.esito == OK && (gear.esito == OK || speed.esito == OK);
                String orig = Guardiano.originalVersion(ctx);
                if (passed && has) Store.addVerified(ctx, orig);
                if (has) set(original, passed ? OK : WARN, () -> orig + " · " + L.s(passed ? R.string.dg_d_verified : R.string.dg_d_not_verified));
                String when = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(new Date());
                Store.setVerifyResult(ctx, (passed ? "riuscita" : "non riuscita") + " il " + when + " · originale " + orig);
                lg.append("originale ").append(orig).append(" · verifica ").append(passed ? "RIUSCITA" : "non riuscita")
                        .append(" · ").append(auto.backendName());
                Profilo.putAll(ctx, prof);
                Store.setDiagDone(ctx, installKey(ctx));
                Store.setDiagAt(ctx, System.currentTimeMillis());
            } catch (Throwable e) {
                lg.append("errore ").append(e);
            }
            Store.event(ctx, lg.toString());
            Store.event(ctx, Verifiche.line(ctx));   // 0.1.7: controlli delle novità
            Store.event(ctx, Verifiche.grezzo());   // 0.2.4: numeri grezzi del consumo
            running = false;
            diagDone = true;
            changed();
            // per ultimo l'invio dei log: dice anche se il ponte risponde
            if (LogSend.configured()) {
                set(log, WAIT, () -> "");
                LogSend.send(ctx, "autodiagnosi", res -> {
                    set(log, "ok".equals(res) ? OK : WARN, () -> "ok".equals(res) ? "" : res);
                    Store.event(ctx, "autodiagnosi · log " + res);
                });
            }
        });
    }

    private static Passo add(List<Passo> l, int g, int name) {
        Passo p = new Passo(g, name);
        l.add(p);
        return p;
    }

    /**
     * Esito di una riga. Il dettaglio si scrive due volte: nella lingua dello schermo e in italiano per il log
     * (i log sono sempre in italiano, qualunque sia la lingua dell'auto).
     */
    private static void set(Passo p, int esito, L.Txt detail) {
        String[] t = L.both(detail);
        p.detail = t[0];
        p.detailLog = t[1];
        p.esito = esito;
        changed();
    }

    private static String name(String kind) {
        return Auto.SAIC.equals(kind) ? "servizio SAIC" : "CarService";
    }

    private static String line(Passo p) {
        String[] e = {"…", "ok", "sistemato", "MANCA", "assente", "da guardare", "saltato", "NON riuscito"};
        return L.it(p.name) + " " + e[p.esito] + (p.detailLog.isEmpty() ? "" : " (" + p.detailLog + ")");
    }

    private static Stato waitConnected(Auto auto, int seconds) {
        Stato s = auto.readNow();
        for (int k = 0; k < seconds && !s.connected; k++) {
            SystemClock.sleep(1000);
            s = auto.readNow();
        }
        return s;
    }

    /** Permessi dell'auto: quelli che mancano si concedono da soli con la chiave di piattaforma, quando si può. */
    private static void carPermissions(Context ctx, Passo p) {
        int missing = 0, granted = 0;
        try {
            PackageManager pm = ctx.getPackageManager();
            String[] req = pm.getPackageInfo(ctx.getPackageName(), PackageManager.GET_PERMISSIONS).requestedPermissions;
            if (req != null) for (String perm : req) {
                if (!perm.startsWith("android.car.permission.")) continue;
                if (ctx.checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED) continue;
                try {
                    pm.getPermissionInfo(perm, 0);
                } catch (PackageManager.NameNotFoundException notOnThisCar) {
                    continue;   // permesso che questo firmware non ha: non serve
                }
                try {
                    pm.getClass().getMethod("grantRuntimePermission", String.class, String.class, android.os.UserHandle.class)
                            .invoke(pm, ctx.getPackageName(), perm, android.os.Process.myUserHandle());
                } catch (Throwable ignored) {
                }
                if (ctx.checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED) granted++;
                else {
                    missing++;
                    Store.event(ctx, "autodiagnosi: permesso " + perm + " non concesso");
                }
            }
        } catch (Throwable e) {
            set(p, WARN, () -> e.getClass().getSimpleName());
            return;
        }
        // con il servizio SAIC (SWI68/SWI133) i permessi del CarService non servono per i dati: solo un'annotazione
        final int miss = missing;
        if (missing > 0 && Auto.SAIC.equals(Auto.modelKind(ctx))) set(p, OK, () -> L.f(R.string.dg_d_perm_not_needed, miss));
        else if (missing > 0) set(p, WARN, () -> L.f(R.string.dg_d_perm_missing, miss));
        else set(p, granted > 0 ? FIXED : OK, () -> "");
    }

    /** Valuta i dati letti (vale il migliore delle tre letture) e prepara il profilo. */
    private static void data(Context ctx, Stato[] r, Map<String, String> prof, Passo status, Passo soc, Passo limit,
                             Passo current, Passo kw, Passo ctrl, Passo sched, Passo pile, Passo heat, Passo v2l, Passo cons,
                             Passo hist, Passo out, Passo speed, Passo gear, Passo power) {
        Stato b = r[r.length - 1];
        Stato st = best(r, x -> x.status >= 0 && x.status <= 16);
        read(prof, Profilo.F_STATUS, status, st != null, () -> st == null ? "" : EnergiaView.statusText(st.status));
        Stato so = best(r, x -> !Float.isNaN(x.soc));
        read(prof, Profilo.F_SOC, soc, so != null, () -> so == null ? "" : String.format(L.locale(), "%.0f %%", so.soc));
        Stato li = best(r, x -> x.limitCode >= 1 && x.limitCode <= 7);
        read(prof, Profilo.F_LIMIT, limit, li != null, () -> li == null ? "" : Stato.limitPercent(li.limitCode) + " %"
                + (Boolean.FALSE.equals(li.limitSettable) ? " · " + L.s(R.string.dg_d_read_only) : ""));
        Stato cu = best(r, x -> x.currentCode >= 0 && x.currentCode <= 4);
        read(prof, Profilo.F_CURRENT, current, cu != null, () -> cu == null ? ""
                : new String[]{"0", "6 A", "8 A", "16 A", L.s(R.string.r_current_max)}[cu.currentCode]);
        // 0.1.8: tensione e corrente del pacco (potenza, curva DC e kWh delle statistiche)
        Stato pw = best(r, x -> !Float.isNaN(x.packV) && !Float.isNaN(x.packA));
        read(prof, Profilo.F_KW, kw, pw != null, () -> pw == null ? "" : String.format(L.locale(), "%.0f V · %.1f A", pw.packV, pw.packA));
        Stato ct = best(r, x -> x.ctrl >= 0);
        read(prof, Profilo.F_CTRL, ctrl, ct != null, () -> "");
        Stato sc = best(r, x -> x.resCtrl >= 0 && x.resStH >= 0 && x.resStM >= 0 && x.resSpH >= 0 && x.resSpM >= 0);
        read(prof, Profilo.F_SCHED, sched, sc != null, () -> sc == null ? "" : L.s(sc.resCtrl == 1 || sc.resCtrl == 3 ? R.string.h_on : R.string.h_off)
                + String.format(Locale.ROOT, " · %02d:%02d-%02d:%02d", sc.resStH, sc.resStM, sc.resSpH, sc.resSpM));
        Stato pi = best(r, x -> x.resPile == 1 || x.resPile == 2);
        read(prof, Profilo.F_PILE, pile, pi != null, () -> pi == null ? "" : L.s(pi.resPile == 2 ? R.string.p_mg : R.string.p_all)
                + " · " + L.s(R.string.dg_d_read_only));
        Stato he = best(r, x -> x.heat == 0 || x.heat == 1);
        read(prof, Profilo.F_HEAT, heat, he != null, () -> he == null ? "" : L.s(he.heat == 0 ? R.string.h_on : R.string.h_off));
        // V2L: la configurazione dell'auto (SWI69/SWI132) dice se c'è; altrimenti vale la lettura
        boolean noV2l = false;
        for (Stato x : r) if (Boolean.FALSE.equals(x.v2lPresent)) noV2l = true;
        Stato vv = best(r, x -> x.v2x >= 0 && x.v2xLimitCode >= 1 && x.v2xLimitCode <= 7);
        if (noV2l) {
            set(v2l, ABSENT, () -> "");
            prof.put(Profilo.F_V2L, Profilo.ASSENTE);
        } else {
            read(prof, Profilo.F_V2L, v2l, vv != null, () -> vv == null ? "" : L.f(R.string.dg_d_v2l_limit, Stato.v2xPercent(vv.v2xLimitCode)));
        }
        Stato co = best(r, x -> !Float.isNaN(x.totStart) || !Float.isNaN(x.totCharge));
        read(prof, Profilo.F_CONS, cons, co != null, () -> co == null ? "" : String.format(L.locale(), "%.1f kWh",
                Float.isNaN(co.totStart) ? co.totCharge : co.totStart));
        // storico: vuoto non è un errore (si riempie guidando)
        int n = b.history == null ? 0 : b.history.length;
        set(hist, n > 0 ? OK : WARN, () -> n > 0 ? L.f(R.string.dg_d_values, n) : L.s(R.string.dg_d_empty));
        prof.put(Profilo.F_HIST, n > 0 ? Profilo.OK : Profilo.MANCA);
        Stato ou = best(r, x -> !Float.isNaN(x.outside));
        read(prof, Profilo.F_OUT, out, ou != null, () -> ou == null ? "" : String.format(L.locale(), "%.0f °C", ou.outside));
        Stato sp = best(r, x -> !Float.isNaN(x.speedKmh));
        read(prof, Profilo.F_SPEED, speed, sp != null, () -> sp == null ? "" : String.format(L.locale(), "%.0f km/h", sp.speedKmh));
        Stato ge = best(r, x -> x.gearKnown);
        read(prof, Profilo.F_GEAR, gear, ge != null, () -> ge == null ? "" : ge.parked ? "P" : "≠ P");
        Stato po = best(r, x -> x.canCommand != null);
        if (po != null) read(prof, Profilo.F_POWER, power, true, () -> "");
        else {   // nessuna fonte dell'accensione (alcune SWI69): non è un errore e non blocca i comandi
            set(power, ABSENT, () -> L.s(R.string.dg_d_not_available));
            prof.put(Profilo.F_POWER, Profilo.ASSENTE);
        }
        if (!b.errors.isEmpty()) Store.event(ctx, "autodiagnosi: letture non riuscite " + b.errors);
    }

    private interface Test {
        boolean ok(Stato s);
    }

    /** L'ultima lettura in cui il dato è valido (null se in nessuna). */
    private static Stato best(Stato[] r, Test t) {
        for (int k = r.length - 1; k >= 0; k--) if (t.ok(r[k])) return r[k];
        return null;
    }

    private static void read(Map<String, String> prof, String key, Passo p, boolean ok, L.Txt detail) {
        set(p, ok ? OK : MISSING, ok ? detail : () -> "");
        prof.put(key, ok ? Profilo.OK : Profilo.MANCA);
    }

    // =================================================================================================================
    // 3: prova dei comandi (dopo la conferma, auto ferma in P): ogni valore cambiato viene rimesso com'era
    // =================================================================================================================

    static synchronized void test(Context c) {
        if (busy()) return;
        Context ctx = c.getApplicationContext();
        testing = true;
        testSummary = null;
        List<Passo> t = new ArrayList<>();
        Passo limit = add(t, G_TEST, R.string.k_limit), current = add(t, G_TEST, R.string.k_current),
                start = add(t, G_TEST, R.string.dg_t_start), stop = add(t, G_TEST, R.string.dg_t_end),
                sched = add(t, G_TEST, R.string.dg_sched_mode), heat = add(t, G_TEST, R.string.k_heat),
                v2lLimit = add(t, G_TEST, R.string.dg_v2l_limit), charge = add(t, G_TEST, R.string.k_charge),
                v2l = add(t, G_TEST, R.string.dg_v2l_onoff);
        test = t;
        changed();
        Store.event(ctx, "prova dei comandi avviata");
        Auto auto = Auto.get(ctx);
        auto.start();
        auto.work().post(() -> {
            Map<String, String> prof = new LinkedHashMap<>();
            L.Txt stopped = null;
            try {
                set(charge, SKIPPED, () -> L.s(R.string.dg_d_manual));
                set(v2l, SKIPPED, () -> L.s(R.string.dg_d_manual));
                Stato s = auto.readNow();
                int why = Comandi.checkCar(s, Cmd.SCHEDULE, 1, 0);
                if (why != 0) throw new Stop(why);

                // limite di ricarica: un passo su o giù
                s = fresh(auto);
                if (Boolean.FALSE.equals(s.limitSettable)) set(limit, SKIPPED, () -> L.s(R.string.dg_d_read_only));
                else if (s.limitCode < 1 || s.limitCode > 7) set(limit, SKIPPED, () -> L.s(R.string.s_no));
                else {
                    int o = s.limitCode;
                    probe(ctx, auto, limit, prof, Cmd.LIMIT, o < 7 ? o + 1 : o - 1, 0, o, 0);
                }
                // corrente AC
                s = fresh(auto);
                if (s.currentCode < 1 || s.currentCode > 4) set(current, SKIPPED, () -> L.s(R.string.s_no));
                else {
                    int o = s.currentCode;
                    probe(ctx, auto, current, prof, Cmd.CURRENT, o < 4 ? o + 1 : o - 1, 0, o, 0);
                }
                // orari della programmazione: 5 minuti più avanti (o indietro) e poi com'erano. Come nell'app originale
                // gli orari valgono solo con la programmazione accesa: se è spenta si accende per la prova (solo senza
                // cavo, perché con il cavo potrebbe fermare la ricarica) e alla fine si rispegne.
                s = fresh(auto);
                boolean schedOn = s.resCtrl == 1 || s.resCtrl == 3;
                if (s.resStH < 0 || s.resStM < 0 || s.resSpH < 0 || s.resSpM < 0 || s.resCtrl < 0 || s.resCtrl > 3) {
                    set(start, SKIPPED, () -> L.s(R.string.s_no));
                    set(stop, SKIPPED, () -> L.s(R.string.s_no));
                } else if (!schedOn && (s.plugged() || s.discharging())) {
                    set(start, SKIPPED, () -> L.s(R.string.dg_d_plugged));
                    set(stop, SKIPPED, () -> L.s(R.string.dg_d_plugged));
                } else {
                    int before = s.resCtrl == 0 ? 2 : s.resCtrl;
                    boolean turnedOn = false;
                    if (!schedOn) {
                        set(start, WAIT, () -> L.s(R.string.dg_d_sched_on));
                        turnedOn = sendAndCheck(ctx, auto, Cmd.SCHEDULE, 1, 0);
                    }
                    if (!schedOn && !turnedOn) {
                        set(start, FAILED, () -> L.s(R.string.dg_d_sched_failed));
                        set(stop, FAILED, () -> L.s(R.string.dg_d_sched_failed));
                        Profilo.testResult(ctx, prof, Cmd.SCHEDULE_START, false);
                        Profilo.testResult(ctx, prof, Cmd.SCHEDULE_STOP, false);
                    } else {
                        try {
                            s = fresh(auto);
                            int[] ns = shift(s.resStH, s.resStM, s.resSpH, s.resSpM);
                            probe(ctx, auto, start, prof, Cmd.SCHEDULE_START, ns[0], ns[1], s.resStH, s.resStM);
                            s = fresh(auto);
                            int[] ne = shift(s.resSpH, s.resSpM, s.resStH, s.resStM);
                            probe(ctx, auto, stop, prof, Cmd.SCHEDULE_STOP, ne[0], ne[1], s.resSpH, s.resSpM);
                        } finally {
                            // programmazione rimessa com'era (anche se la prova si è fermata, ma mai in movimento)
                            boolean back = !turnedOn;
                            for (int k = 0; k < 3 && !back; k++) {
                                if (Comandi.expected(auto.readNow(), Cmd.SCHEDULE, before, 0)) back = true;
                                else if (!auto.readNow().moving()) back = sendAndCheck(ctx, auto, Cmd.SCHEDULE, before, 0);
                            }
                            if (!back) Store.event(ctx, "ATTENZIONE prova orari: programmazione NON rispenta, "
                                    + Comandi.value(auto.readNow(), Cmd.SCHEDULE));
                        }
                    }
                }
                // programmazione accesa/spenta: solo senza cavo (con il cavo potrebbe fermare o far partire la ricarica)
                s = fresh(auto);
                if (s.plugged() || s.discharging()) set(sched, SKIPPED, () -> L.s(R.string.dg_d_plugged));
                else if (s.resCtrl < 0 || s.resCtrl > 3) set(sched, SKIPPED, () -> L.s(R.string.s_no));
                else {
                    int o = s.resCtrl == 0 ? 2 : s.resCtrl;
                    probe(ctx, auto, sched, prof, Cmd.SCHEDULE, o == 1 ? 2 : 1, 0, o, 0);
                }
                // riscaldamento della batteria: lettura 0 = acceso; scrittura 1 accende, 2 spegne
                s = fresh(auto);
                if (s.heat != 0 && s.heat != 1) set(heat, SKIPPED, () -> L.s(R.string.s_no));
                else {
                    boolean wasOn = s.heat == 0;
                    probe(ctx, auto, heat, prof, Cmd.HEAT, wasOn ? 2 : 1, 0, wasOn ? 1 : 2, 0);
                }
                // soglia V2L
                s = fresh(auto);
                if (Boolean.FALSE.equals(s.v2lPresent) || Profilo.missing(ctx, Profilo.F_V2L)) set(v2lLimit, SKIPPED, () -> L.s(R.string.s_absent));
                else if (s.v2xLimitCode < 1 || s.v2xLimitCode > 7) set(v2lLimit, SKIPPED, () -> L.s(R.string.s_no));
                else {
                    int o = s.v2xLimitCode;
                    probe(ctx, auto, v2lLimit, prof, Cmd.V2L_LIMIT, o < 7 ? o + 1 : o - 1, 0, o, 0);
                }
            } catch (Stop e) {
                stopped = () -> L.s(e.why);
                for (Passo p : t) if (p.esito == WAIT) set(p, SKIPPED, stopped);
            } catch (Throwable e) {
                String err = e.getClass().getSimpleName();
                stopped = () -> err;
                for (Passo p : t) if (p.esito == WAIT) set(p, SKIPPED, stopped);
                Store.event(ctx, "prova dei comandi: errore " + e);
            }
            int ok = 0, bad = 0, skip = 0;
            StringBuilder lg = new StringBuilder("prova dei comandi · ");
            for (Passo p : t) {
                if (p.esito == OK) ok++;
                else if (p.esito == FAILED) bad++;
                else skip++;
                lg.append(line(p)).append(" · ");
            }
            Profilo.putAll(ctx, prof);
            testSummary = stopped != null && ok + bad == 0 ? L.f(R.string.dg_sum_stopped, stopped.get())
                    : L.f(R.string.dg_sum_test, ok, bad, skip);
            lg.append(ok).append(" riusciti, ").append(bad).append(" non riusciti, ").append(skip).append(" saltati");
            Store.event(ctx, lg.toString());
            Store.event(ctx, Verifiche.line(ctx));   // 0.1.7: limite senza conferma
            Store.event(ctx, Verifiche.grezzo());   // 0.2.4: numeri grezzi del consumo
            testing = false;
            auto.refresh();
            changed();
            LogSend.send(ctx, "prova-comandi", res -> Store.event(ctx, "prova dei comandi · log " + res));   // l'esito nel log successivo
        });
    }

    private static final class Stop extends RuntimeException {
        private static final long serialVersionUID = 1L;

        /** Motivo (risorsa): si scrive nella lingua dello schermo e in italiano nel log. */
        final int why;

        Stop(int why) {
            super("stop " + why);
            this.why = why;
        }
    }

    /** Rilettura prima di ogni prova: se l'auto si muove o si spegne ci si ferma. */
    private static Stato fresh(Auto auto) {
        Stato s = auto.readNow();
        int why = Comandi.checkCar(s, Cmd.SCHEDULE, 1, 0);
        if (why != 0) throw new Stop(why);
        return s;
    }

    /** Orario spostato di 5 minuti (indietro se andando avanti coinciderebbe con l'altro orario). */
    private static int[] shift(int h, int m, int otherH, int otherM) {
        int t = (h * 60 + m + 5) % 1440;
        if (t == otherH * 60 + otherM) t = (h * 60 + m + 1435) % 1440;
        return new int[]{t / 60, t % 60};
    }

    /**
     * Manda il valore di prova, controlla la rilettura e rimette quello di prima (fino a 2 tentativi, ognuno con una seconda spedizione). Se nel frattempo
     * l'auto si muove non si manda più niente, nemmeno il ripristino: la riga e il log dicono cosa è rimasto cambiato.
     */
    private static void probe(Context ctx, Auto auto, Passo p, Map<String, String> prof, Cmd cmd, int a, int b, int oa, int ob) {
        set(p, WAIT, () -> "");
        boolean ok = false, back = false;
        try {
            ok = sendAndCheck(ctx, auto, cmd, a, b);
            for (int k = 0; k < 2 && !back; k++) {   // ogni tentativo rilegge 7 s e manda al massimo due volte
                if (Comandi.expected(auto.readNow(), cmd, oa, ob)) {
                    back = true;   // è già com'era (comando non arrivato o già rimesso)
                    break;
                }
                back = sendAndCheck(ctx, auto, cmd, oa, ob);
            }
        } catch (Stop e) {
            boolean same = Comandi.expected(auto.readNow(), cmd, oa, ob);
            set(p, FAILED, () -> L.s(same ? e.why : R.string.dg_d_not_restored));
            Profilo.testResult(ctx, prof, cmd, false);
            if (!same) Store.event(ctx, "ATTENZIONE prova " + cmd + " interrotta: valore di prima NON rimesso, "
                    + Comandi.value(auto.readNow(), cmd));
            throw e;
        }
        if (ok && back) set(p, OK, () -> L.s(R.string.dg_d_restored));
        else if (!back) set(p, FAILED, () -> L.s(R.string.dg_d_not_restored));
        else set(p, FAILED, () -> L.s(R.string.dg_d_no_answer));
        Profilo.testResult(ctx, prof, cmd, ok && back);
        if (!back) Store.event(ctx, "ATTENZIONE prova " + cmd + ": valore di prima (" + oa + (cmd == Cmd.SCHEDULE_START
                || cmd == Cmd.SCHEDULE_STOP ? ":" + ob : "") + ") NON rimesso, " + Comandi.value(auto.readNow(), cmd));
    }

    private static boolean sendAndCheck(Context ctx, Auto auto, Cmd cmd, int a, int b) {
        Stato before = auto.readNow();
        int why = Comandi.checkCar(before, Cmd.SCHEDULE, 1, 0);   // ogni invio: auto ferma in P e accesa
        if (why != 0) throw new Stop(why);
        String err = auto.backend().send(cmd, a, b);
        if (err != null) {
            Store.event(ctx, "prova " + cmd + " " + a + ":" + b + " · invio non riuscito: " + err);
            return false;
        }
        Stato after = waitValue(auto, cmd, a, b);
        boolean ok = Comandi.expected(after, cmd, a, b);
        if (!ok) {
            // a volte l'auto risponde tardi (prova SWI68 del 30/11): si rilegge ancora e si manda una seconda volta
            Store.event(ctx, "prova " + cmd + " " + a + (b != 0 ? ":" + b : "") + " · nessuna risposta in 7 s ("
                    + Comandi.value(after, cmd) + "), la mando una seconda volta");
            why = Comandi.checkCar(auto.readNow(), Cmd.SCHEDULE, 1, 0);
            if (why != 0) throw new Stop(why);
            err = auto.backend().send(cmd, a, b);
            if (err == null) {
                after = waitValue(auto, cmd, a, b);
                ok = Comandi.expected(after, cmd, a, b);
            }
        }
        Store.event(ctx, "prova " + cmd + " " + a + (b != 0 ? ":" + b : "") + " · prima " + Comandi.value(before, cmd)
                + " · riletto " + Comandi.value(after, cmd) + " · " + (ok ? "ok" : "NON riuscito"));
        return ok;
    }

    /** Rilettura fino a 5 s, poi ancora una dopo altri 2 s (0.2.2: la stessa attesa dei comandi a mano, {@link Orari}). */
    private static Stato waitValue(Auto auto, Cmd cmd, int a, int b) {
        return Orari.attendi(auto::readNow, Comandi.OROLOGIO, s -> Comandi.expected(s, cmd, a, b));
    }
}
