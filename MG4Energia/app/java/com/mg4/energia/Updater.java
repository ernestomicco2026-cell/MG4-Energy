// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Aggiornamento di MG4 Energia dalle impostazioni, come MG4 Launcher: legge releases/latest.json del repository GitHub
 * (voce "MG4Energia", un solo APK per tutti i modelli), scarica l'APK, controlla dimensione, impronta SHA-256 (se c'è),
 * pacchetto e versione, e lo installa con PackageInstaller (firma di piattaforma: nessuna conferma).
 */
final class Updater {
    private static final String REPO = "ernestomicco2026-cell/MG4-Energy";
    private static final String API = "https://api.github.com/repos/" + REPO + "/contents/";
    private static final String RAW = "https://raw.githubusercontent.com/" + REPO + "/main/";
    private static final String ACTION_RESULT = "com.mg4.energia.UPDATE_RESULT";

    static final class Release {
        /** minima (1.4.2): versione più vecchia ammessa; sotto si aggiorna da soli ad auto ferma (vedi Remote). */
        String version = "", notes = "", apk = "", sha256 = "", minima = "";
        long size;
        boolean newer;
    }

    interface Listener {
        /** Sul thread principale. busy = operazione in corso. */
        void status(String text, Release r, boolean busy);
    }

    private static Updater instance;
    private final Context ctx;
    private final Handler bg, main = new Handler(Looper.getMainLooper());
    private Listener listener;
    private volatile boolean busy;
    private String lastText = "";
    private Release last;

    static synchronized Updater get(Context c) {
        if (instance == null) instance = new Updater(c.getApplicationContext());
        return instance;
    }

    private Updater(Context c) {
        ctx = c;
        HandlerThread t = new HandlerThread("mg4-energia-update");
        t.start();
        bg = new Handler(t.getLooper());
    }

    void setListener(Listener l) {
        listener = l;
    }

    boolean busy() {
        return busy;
    }

    String lastText() {
        return lastText;
    }

    Release last() {
        return last;
    }

    private void status(String s, Release r, boolean b) {
        busy = b;
        lastText = s;
        main.post(() -> {
            if (listener != null) listener.status(s, r, b);
        });
    }

    // ---- controllo automatico (come MG4 Clima e i launcher) ------------------------------------------------------------
    // Dal servizio di accessibilità (sempre attivo): primo controllo 2 minuti dopo, poi ogni 6 ore; anche all'apertura
    // della schermata se l'ultimo controllo è più vecchio di 6 ore. Una versione nuova si propone all'apertura con un
    // avviso (Aggiorna / Più tardi). Se latest.json ha "minima" più nuova di quella installata si installa da sola, solo
    // ad auto ferma (velocità letta e uguale a 0), con la schermata chiusa e al massimo 3 tentativi per versione.

    private static final long FIRST_MS = 2 * 60_000L, EVERY_MS = 6 * 3600_000L, RETRY_MS = 5 * 60_000L;
    private boolean autoStarted;
    private volatile long autoAt;
    private volatile String autoState = "non ancora controllato";
    /** La schermata è in primo piano (niente installazione forzata sotto gli occhi). */
    static volatile boolean screenOpen;
    /** Chiamato sul thread principale quando il controllo automatico trova una versione nuova. */
    Runnable onNewer;

    synchronized void startAuto() {
        if (autoStarted) return;
        autoStarted = true;
        bg.postDelayed(new Runnable() {
            @Override
            public void run() {
                autoCheck();
                bg.postDelayed(this, EVERY_MS);
            }
        }, FIRST_MS);
    }

    /** All'apertura della schermata: controllo subito se l'ultimo è più vecchio di 6 ore. */
    void checkIfOld() {
        if (System.currentTimeMillis() - autoAt > EVERY_MS) bg.post(this::autoCheck);
    }

    String autoState() {
        return autoState;
    }

    /** Sul thread di sfondo. */
    private void autoCheck() {
        autoAt = System.currentTimeMillis();
        if (OfficinaStato.attiva(ctx)) {   // 0.2.6: in officina niente aggiornamenti automatici (a mano sì)
            autoState = "sospeso: modalità officina fino a " + Officina.ora(OfficinaStato.fine(ctx));
            return;
        }
        String when = new java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale.US).format(new java.util.Date(autoAt));
        try {
            Release r = latest();
            String mine = BuildInfo.version(ctx);
            String base = "controllato alle " + when + " · installata " + mine + " · ultima " + (r.version.isEmpty() ? "-" : r.version)
                    + (r.minima.isEmpty() ? "" : " · minima " + r.minima);
            if (!r.newer || r.apk.isEmpty()) {
                autoState = base + " · aggiornata";
                return;
            }
            // 0.2.7: versione saltata da MG4 Store: niente avviso né installazione automatica (gli obbligatori no)
            boolean obbl = !r.minima.isEmpty() && compare(mine, r.minima) < 0;
            String saltata = saltata();
            if (Salta.salta(saltata, r.version, obbl)) {
                autoState = base + " · versione " + r.version + " saltata in MG4 Store (non proposta)";
                if (!r.version.equals(saltataLog)) {
                    saltataLog = r.version;
                    Store.event(ctx, "aggiornamenti: versione " + r.version + " saltata in MG4 Store, non proposta");
                }
                return;
            }
            if (!busy) last = r;
            autoState = base + " · nuova versione (avviso all'apertura)";
            main.post(() -> {
                if (onNewer != null) onNewer.run();
            });
            if (!r.minima.isEmpty() && compare(mine, r.minima) < 0) forced(r, base);
        } catch (Exception e) {
            autoState = "controllo alle " + when + " non riuscito: " + msg(e);
            // nel registro degli eventi al massimo una riga al giorno (rete assente o 404 si ripetono a ogni giro)
            String day = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(new java.util.Date(autoAt));
            if (!day.equals(Store.updateErrorDay(ctx))) {
                Store.setUpdateErrorDay(ctx, day);
                Store.event(ctx, "aggiornamenti: " + autoState + " (prossima riga domani, lo stato aggiornato è in testa al log)");
            }
        }
    }

    private String saltataLog;

    /** 0.2.7: versione saltata in MG4 Store (Settings.Global «mg4_salta_com.mg4.energia»), null se nessuna. */
    String saltata() {
        try {
            return android.provider.Settings.Global.getString(ctx.getContentResolver(), Salta.CHIAVE);
        } catch (Throwable e) {
            return null;
        }
    }

    /** Aggiornamento obbligatorio ("minima"): solo ad auto ferma, file verificato, al massimo 3 tentativi per versione. */
    private void forced(Release r, String base) {
        int tries = Store.forcedTries(ctx, r.version);
        if (tries >= 3) {
            autoState = base + " · obbligatoria: ferma dopo 3 tentativi (resta l'avviso)";
            return;
        }
        if (r.size <= 0 || r.sha256.isEmpty()) {
            autoState = base + " · obbligatoria: size o sha256 mancanti, resta l'avviso";
            return;
        }
        Stato s = Auto.get(ctx).last();
        if (Float.isNaN(s.speedKmh) || s.speedKmh > 0.5f || screenOpen || busy || Autodiagnosi.busy() || Comandi.busy()) {
            autoState = base + " · obbligatoria: in attesa (" + (Float.isNaN(s.speedKmh) ? "velocità non letta"
                    : s.speedKmh > 0.5f ? "auto in movimento" : "MG4 Energia aperta o occupata") + "), riprovo tra 5 minuti";
            bg.postDelayed(this::autoCheck, RETRY_MS);
            return;
        }
        // 0.2.0: con la connessione dati anche l'aggiornamento obbligatorio aspetta l'ok (alla prossima apertura)
        if (Rete.mustAsk(ctx)) {
            autoState = base + " · obbligatoria: rete dati, in attesa dell'ok o del Wi-Fi (" + Rete.mb(r.size) + " MB)";
            main.post(() -> install(r, false));   // chiede l'ok e pianifica la ripresa in Wi-Fi
            return;
        }
        Store.setForcedTries(ctx, r.version, tries + 1);
        autoState = base + " · obbligatoria: tentativo " + (tries + 1) + "/3 ad auto ferma";
        Store.event(ctx, "aggiornamento obbligatorio alla " + r.version + " (minima " + r.minima + "): tentativo " + (tries + 1) + "/3");
        main.post(() -> install(r, false));
    }

    /** Controlla se c'è una versione nuova. */
    void check() {
        if (busy) return;
        status(L.s(R.string.u_checking), null, true);
        bg.post(() -> {
            try {
                Release r = latest();
                last = r;
                autoAt = System.currentTimeMillis();
                if (r.apk.isEmpty()) status(L.s(R.string.u_none), r, false);
                else if (r.newer) status(L.f(R.string.u_available, r.version), r, false);
                else status(L.f(R.string.u_latest, BuildInfo.version(ctx)), r, false);
                Store.event(ctx, "aggiornamenti: ultima " + (r.version.isEmpty() ? "nessuna" : r.version) + (r.newer ? " (nuova)" : ""));
            } catch (Exception e) {
                status(L.f(R.string.u_check_failed, msg(e)), null, false);
                Store.event(ctx, "aggiornamenti: controllo non riuscito " + e);
            }
        });
    }

    /** Versione in pausa perché la rete è passata ai dati (si riprende in Wi-Fi o con l'ok). */
    private volatile Release paused;

    private static String key(Release r) {
        return "app-" + r.version;
    }

    private static String what(Release r) {
        return "app " + r.version;
    }

    /** 0.2.0: dalla schermata (pulsante o avviso). Con la connessione dati prima si chiede l'ok. */
    void install(Release r) {
        install(r, false);
    }

    /**
     * Scarica e installa la versione trovata. dataOk = l'utente ha già detto «Scarica» con i dati; senza, sulla rete
     * dati si chiede prima (Rete) e se la rete passa ai dati a metà lo scaricamento va in pausa e si chiede.
     */
    void install(Release r, boolean dataOk) {
        if (busy || r == null || r.apk.isEmpty()) return;
        // 0.2.8: lo scaricamento va nella cache (memoria cifrata): prima dello sblocco si rimanda, una volta sola
        if (!AvvioBloccato.pronto(ctx, "aggiornamento.scarica", () -> main.post(() -> install(r, dataOk)))) return;
        File f = new File(Ce.cache(ctx, "aggiornamento"), "aggiornamento-" + r.version + ".apk");
        long have = f.isFile() ? f.length() : 0;
        if (!dataOk && Rete.mustAsk(ctx)) {
            status(L.f(R.string.u_wait_data, Rete.mb(r.size)), r, false);
            paused = r;   // se torna il Wi-Fi parte da sola
            Rete.scheduleWifi(ctx);
            Rete.request(ctx, key(r), what(r), Math.max(0, r.size - have), true, () -> install(r, true));
            return;
        }
        Rete.clear(key(r));
        paused = null;
        Rete.log(ctx, what(r), Math.max(0, r.size - have), (dataOk ? "scarico con l'ok" : "scarico da solo")
                + (have > 0 ? " (riprendo da " + Rete.mb(have) + " MB)" : ""));
        status(L.s(R.string.u_downloading), r, true);
        bg.post(() -> {
            try {
                cleanOld(f);
                try {
                    download(RAW + r.apk, "application/octet-stream", f, r, dataOk);
                    if (!good(f, r)) throw new Exception("file diverso");
                } catch (Rete.Paused p) {
                    throw p;
                } catch (Exception first) {
                    Store.event(ctx, "aggiornamenti: download diretto non riuscito (" + first.getMessage() + "), provo l'API");
                    //noinspection ResultOfMethodCallIgnored
                    f.delete();
                    download(API + r.apk, "application/vnd.github.raw", f, r, dataOk);
                }
                if (!good(f, r)) throw new Exception(L.s(R.string.u_bad_file));
                PackageInfo pi = ctx.getPackageManager().getPackageArchiveInfo(f.getPath(), 0);
                if (pi == null || !ctx.getPackageName().equals(pi.packageName)) throw new Exception(L.s(R.string.u_not_app));
                if (!sameSignature(f)) throw new Exception(L.s(R.string.u_bad_sign));   // 1.4.2
                status(L.f(R.string.u_installing, pi.versionName), r, true);
                Store.event(ctx, "aggiornamenti: installo " + pi.versionName);
                installApk(f);
            } catch (Rete.Paused p) {
                // 0.2.0: la rete è passata ai dati a metà: la parte scaricata resta, si chiede e si riprende in Wi-Fi
                paused = r;
                long got = f.length();
                status(L.f(R.string.u_paused_data, Rete.mb(got), Rete.mb(r.size)), r, false);
                Store.event(ctx, "aggiornamento.rete: passata ai dati a metà · " + what(r) + " · in pausa ("
                        + Rete.mb(got) + " di " + Rete.mb(r.size) + " MB)");
                Rete.scheduleWifi(ctx);
                Rete.request(ctx, key(r), what(r), Math.max(0, r.size - got), true, () -> install(r, true));
            } catch (Exception e) {
                status(L.f(R.string.u_failed, msg(e)), r, false);
                Store.event(ctx, "aggiornamenti: non riuscito " + e);
                //noinspection ResultOfMethodCallIgnored
                f.delete();
            }
        });
    }

    /** Riprende lo scaricamento in pausa (dal lavoro pianificato quando torna il Wi-Fi). */
    void resumePaused() {
        Release r = paused;
        if (r == null) return;
        // 0.2.7: in officina non si scarica nulla (riprende alla fine); una versione saltata in MG4 Store non riprende
        if (OfficinaStato.attiva(ctx)) {
            autoState = "download in pausa: modalità officina (riprende alla fine)";
            return;
        }
        if (Salta.salta(saltata(), r.version, !r.minima.isEmpty() && compare(BuildInfo.version(ctx), r.minima) < 0)) return;
        main.post(() -> install(r, false));
    }

    /** Toglie gli APK scaricati per altre versioni (resta solo la parte di quella in corso). */
    private void cleanOld(File keep) {
        File[] l = Ce.cache(ctx, "aggiornamento.pulizia").listFiles((d, n) -> n.startsWith("aggiornamento") && n.endsWith(".apk"));
        if (l != null) for (File x : l) if (!x.equals(keep)) //noinspection ResultOfMethodCallIgnored
            x.delete();
    }

    private static boolean good(File f, Release r) {
        if (f.length() < 1024) return false;
        if (r.size > 0 && f.length() != r.size) return false;
        return r.sha256.isEmpty() || r.sha256.equalsIgnoreCase(sha256(f));
    }

    static String sha256(File f) {
        try (InputStream in = new FileInputStream(f)) {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            StringBuilder sb = new StringBuilder();
            for (byte x : md.digest()) sb.append(String.format(java.util.Locale.ROOT, "%02x", x));
            return sb.toString();
        } catch (Throwable e) {
            return "";
        }
    }

    private static String msg(Exception e) {
        return e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
    }

    private Release latest() throws Exception {
        String json;
        try {
            json = text(API + "releases/latest.json", "application/vnd.github.raw");
        } catch (Exception e) {
            json = text(RAW + "releases/latest.json", "application/json");
        }
        // latest.json come i launcher: campi alla radice (version, apk, size, sha256, notes)
        JSONObject o = new JSONObject(json);
        return parse(ctx, o);
    }

    /** Campi di latest.json. Campi in più sono ignorati dalle versioni vecchie. */
    static Release parse(Context ctx, JSONObject o) {
        Release r = new Release();
        r.version = o.optString("version", "");
        r.notes = o.optString("notes", "");
        r.apk = o.optString("apk", "");
        r.sha256 = o.optString("sha256", "");
        r.minima = o.optString("minima", "");
        r.size = o.optLong("size", 0);
        r.newer = !r.apk.isEmpty() && compare(r.version, BuildInfo.version(ctx)) > 0;
        return r;
    }

    /** 1.4.2: il file scaricato è firmato con la stessa chiave dell'app installata. */
    @SuppressWarnings("deprecation")
    private boolean sameSignature(File f) {
        try {
            android.content.pm.PackageManager pm = ctx.getPackageManager();
            PackageInfo a = pm.getPackageArchiveInfo(f.getPath(), android.content.pm.PackageManager.GET_SIGNATURES);
            PackageInfo b = pm.getPackageInfo(ctx.getPackageName(), android.content.pm.PackageManager.GET_SIGNATURES);
            if (a == null || b == null || a.signatures == null || b.signatures == null || a.signatures.length == 0) return false;
            return java.util.Arrays.equals(a.signatures, b.signatures);
        } catch (Throwable t) {
            return false;
        }
    }

    private static HttpURLConnection open(String url, String accept) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty("Accept", accept);
        c.setRequestProperty("User-Agent", "MG4Energia");
        return c;
    }

    private static String text(String url, String accept) throws Exception {
        HttpURLConnection c = open(url, accept);
        int code = c.getResponseCode();
        if (code != 200) {
            c.disconnect();
            throw new Exception("HTTP " + code);
        }
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            int n;
            while ((n = in.read(b)) > 0) bo.write(b, 0, n);
            return bo.toString("UTF-8");
        } finally {
            c.disconnect();
        }
    }

    /**
     * Scaricamento con ripresa (Range) nel file out. Senza dataOk, ogni secondo si guarda la rete: se è passata ai dati
     * (e la voce «chiedi prima» è accesa) si ferma con {@link Rete.Paused} e la parte scaricata resta.
     */
    private void download(String url, String accept, File out, Release r, boolean dataOk) throws Exception {
        long have = out.isFile() ? out.length() : 0;
        if (r.size > 0 && have > r.size) {
            //noinspection ResultOfMethodCallIgnored
            out.delete();
            have = 0;
        }
        if (r.size > 0 && have == r.size) return;
        HttpURLConnection c = open(url, accept);
        if (have > 0) c.setRequestProperty("Range", "bytes=" + have + "-");
        int code = c.getResponseCode();
        if (code == 416) {
            c.disconnect();
            return;   // già tutto: decide good()
        }
        if (code != 200 && code != 206) {
            c.disconnect();
            throw new Exception(code == 404 ? L.s(R.string.u_apk_missing) : "HTTP " + code);
        }
        boolean append = code == 206;
        long done = append ? have : 0;
        long total = r.size > 0 ? r.size : c.getContentLengthLong() + done;
        long nextNet = 0;
        try (InputStream in = c.getInputStream(); OutputStream os = new FileOutputStream(out, append)) {
            byte[] buf = new byte[65536];
            int last = -1, n;
            while ((n = in.read(buf)) > 0) {
                os.write(buf, 0, n);
                done += n;
                long now = System.nanoTime() / 1_000_000L;
                if (!dataOk && now >= nextNet) {
                    nextNet = now + 1000;
                    if (Rete.mustAsk(ctx)) throw new Rete.Paused();
                }
                if (total > 0) {
                    int pct = (int) Math.min(100, done * 100 / total);
                    if (pct / 10 != last / 10) {
                        last = pct;
                        status(L.f(R.string.u_download_pct, pct), r, true);
                    }
                }
            }
        } finally {
            c.disconnect();
        }
    }

    private void installApk(File f) throws Exception {
        PackageInstaller pi = ctx.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        p.setAppPackageName(ctx.getPackageName());
        p.setSize(f.length());
        // memoria interna: il firmware MG blocca le app sull'archivio "automatico" (come adb install -r -f)
        p.setInstallLocation(PackageInfo.INSTALL_LOCATION_INTERNAL_ONLY);
        try {
            java.lang.reflect.Field fl = PackageInstaller.SessionParams.class.getField("installFlags");
            fl.setInt(p, fl.getInt(p) | 0x2 | 0x10);
        } catch (Throwable ignored) {
        }
        int id = pi.createSession(p);
        try (PackageInstaller.Session s = pi.openSession(id)) {
            try (InputStream in = new FileInputStream(f); OutputStream os = s.openWrite("base.apk", 0, f.length())) {
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
                s.fsync(os);
            }
            ctx.registerReceiver(new BroadcastReceiver() {
                @Override
                public void onReceive(Context c, Intent i) {
                    int st = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
                    if (st == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                        Intent confirm = i.getParcelableExtra(Intent.EXTRA_INTENT);
                        if (confirm != null) ctx.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                        return;
                    }
                    try {
                        ctx.unregisterReceiver(this);
                    } catch (Throwable ignored) {
                    }
                    String m = i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
                    if (st == PackageInstaller.STATUS_SUCCESS) status(L.s(R.string.u_updated), null, false);
                    else status(L.f(R.string.u_install_failed, m == null ? "status " + st : m), null, false);
                    Store.event(ctx, "aggiornamenti: installazione " + (st == PackageInstaller.STATUS_SUCCESS ? "ok" : "stato " + st + " " + m));
                }
            }, new IntentFilter(ACTION_RESULT));
            PendingIntent cb = PendingIntent.getBroadcast(ctx, id, new Intent(ACTION_RESULT).setPackage(ctx.getPackageName()),
                    PendingIntent.FLAG_UPDATE_CURRENT);
            s.commit(cb.getIntentSender());
        } catch (Exception e) {
            try {
                pi.abandonSession(id);
            } catch (Exception ignored) {
            }
            throw e;
        }
    }

    /** Confronta versioni tipo "1.0.0" e "0.4.3-beta" numero per numero. */
    static int compare(String a, String b) {
        int[] x = nums(a), y = nums(b);
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int p = i < x.length ? x[i] : 0, q = i < y.length ? y[i] : 0;
            if (p != q) return p < q ? -1 : 1;
        }
        return 0;
    }

    private static int[] nums(String v) {
        String core = v == null ? "" : v.split("-")[0];
        String[] parts = core.replaceAll("[^0-9.]", "").split("\\.");
        int[] out = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            try {
                out[i] = Integer.parseInt(parts[i]);
            } catch (NumberFormatException e) {
                out[i] = 0;
            }
        }
        return out;
    }
}
