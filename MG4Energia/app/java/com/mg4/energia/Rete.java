// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.wifi.SupplicantState;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.Looper;

import java.util.Locale;

/**
 * 0.2.0 (regola di Ernesto del 06/12, uguale in tutte le app MG4): aggiornamenti e pacchetti delle animazioni si
 * scaricano da soli in Wi-Fi; con la connessione dati dell'auto, che ha pochi MB, prima si chiede l'ok (anche per gli
 * aggiornamenti obbligatori). Il controllo della versione (pochi kB) si fa sempre.
 * <ul>
 *   <li>Wi-Fi = rete NOT_METERED o TRANSPORT_WIFI; tutto il resto è «dati», anche quando non si capisce. Dalla 0.2.1,
 *       senza il permesso ACCESS_NETWORK_STATE, Wi-Fi = WifiManager acceso e collegato con un IP ({@link ReteScelta}).</li>
 *   <li>La domanda la mostra la schermata (finestra nello stile dell'app, «Più tardi» di serie). Se la schermata è
 *       chiusa la domanda aspetta la prossima apertura: senza ok non si scarica niente.</li>
 *   <li>«Più tardi» rimanda la domanda per quella cosa di 6 ore.</li>
 *   <li>Se a metà scaricamento la rete passa ai dati, lo scaricamento si mette in pausa (la parte già scaricata resta)
 *       e si chiede; se torna il Wi-Fi riprende da dove era ({@link ReteJob}, lavoro pianificato con
 *       NETWORK_TYPE_UNMETERED).</li>
 * </ul>
 */
final class Rete {
    static final String WIFI = "wifi", DATI = "dati", NESSUNA = "nessuna";
    private static final long LATER_MS = 6 * 3600_000L;
    private static final int JOB_ID = 4801;

    /** Scaricamento fermato perché la rete è passata ai dati senza ok: la parte scaricata resta per la ripresa. */
    static final class Paused extends java.io.IOException {
        private static final long serialVersionUID = 1L;

        Paused() {
            super("in pausa: rete dati");
        }
    }

    /** Una domanda in attesa: cosa (per il log), titolo e peso per la finestra, cosa fare con «Scarica». */
    static final class Ask {
        final String key, what;
        final long bytes;
        final Runnable go;
        final boolean app;

        Ask(String key, String what, long bytes, boolean app, Runnable go) {
            this.key = key;
            this.what = what;
            this.bytes = bytes;
            this.app = app;
            this.go = go;
        }
    }

    private static volatile Ask pending;
    /** La schermata, per ridisegnarsi quando arriva una domanda (null se chiusa). */
    static volatile Runnable onAsk;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private Rete() {
    }

    /** "wifi", "dati" o "nessuna". In caso di dubbio "dati". */
    static String kind(Context c) {
        return scelta(c).kind;
    }

    static final String P_NET = "android.permission.ACCESS_NETWORK_STATE", P_WIFI = "android.permission.ACCESS_WIFI_STATE";

    /**
     * 0.2.1: la connettività se c'è il permesso ACCESS_NETWORK_STATE, altrimenti WifiManager (Wi-Fi acceso e collegato
     * con un IP); la regola sta in {@link ReteScelta}.
     */
    static ReteScelta scelta(Context c) {
        boolean netPerm = granted(c, P_NET);
        if (netPerm) return ReteScelta.decidi(true, connettivita(c), false, false, false);
        boolean wifiPerm = granted(c, P_WIFI);
        boolean[] w = wifiPerm ? wifi(c) : new boolean[2];
        return ReteScelta.decidi(false, DATI, wifiPerm, w[0], w[1]);
    }

    /**
     * WifiManager: {acceso, collegato con IP}. Collegato = stato COMPLETED e indirizzo IPv4 diverso da 0 (il networkId
     * non si usa: alcuni firmware lo nascondono alle app). Limite noto: un Wi-Fi collegato ma senza internet conta come
     * Wi-Fi, anche se il sistema manda il traffico sui dati. Se qualcosa non risponde: {false, false}, quindi «dati».
     */
    private static boolean[] wifi(Context c) {
        try {
            WifiManager wm = (WifiManager) c.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (!wm.isWifiEnabled()) return new boolean[]{false, false};
            WifiInfo wi = wm.getConnectionInfo();
            boolean ip = wi != null && wi.getSupplicantState() == SupplicantState.COMPLETED && wi.getIpAddress() != 0;
            return new boolean[]{true, ip};
        } catch (Throwable e) {
            return new boolean[]{false, false};
        }
    }

    private static boolean granted(Context c, String perm) {
        return c.checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED;
    }

    private static String connettivita(Context c) {
        try {
            ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            Network n = cm.getActiveNetwork();
            if (n == null) return NESSUNA;
            NetworkCapabilities nc = cm.getNetworkCapabilities(n);
            if (nc == null) return DATI;
            if (nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) || nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI))
                return WIFI;
            return DATI;
        } catch (Throwable e) {
            return DATI;
        }
    }

    /**
     * 0.2.1, nell'autodiagnosi: scrive nel log come il sistema vede i permessi della rete (per capire perché su una SWI69
     * ACCESS_NETWORK_STATE risulta non concesso) e, se manca, prova una volta per installazione a concederselo con la
     * chiave di piattaforma (GRANT_RUNTIME_PERMISSIONS). Nessun dato personale: solo nomi di permessi e pacchetti.
     */
    static void diagnose(Context c, String installKey) {
        StringBuilder b = new StringBuilder("rete.permessi:");
        try {
            PackageManager pm = c.getPackageManager();
            PackageInfo pi = pm.getPackageInfo(c.getPackageName(), PackageManager.GET_PERMISSIONS);
            for (String perm : new String[]{P_NET, P_WIFI, "android.permission.INTERNET"}) {
                int i = indexOf(pi.requestedPermissions, perm);
                int flags = i < 0 || pi.requestedPermissionsFlags == null ? -1 : pi.requestedPermissionsFlags[i];
                b.append(' ').append(perm.substring(perm.lastIndexOf('.') + 1))
                        .append(" richiesto ").append(i < 0 ? "no" : "sì")
                        .append(" flag ").append(flags)
                        .append(" concesso ").append(granted(c, perm) ? "sì" : "no")
                        .append(" livello ").append(level(pm, perm)).append(" ·");
            }
            int f = pi.applicationInfo.flags;
            b.append(" app ").append((f & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0 ? "aggiornamento di un'app di sistema"
                    : (f & ApplicationInfo.FLAG_SYSTEM) != 0 ? "di sistema" : "normale");
            if (!granted(c, P_NET) && granted(c, P_WIFI)) {
                boolean[] w = wifi(c);
                b.append(" · Wi-Fi diretto: acceso ").append(w[0] ? "sì" : "no").append(" collegato con IP ").append(w[1] ? "sì" : "no");
            }
            String inst = pm.getInstallerPackageName(c.getPackageName());
            b.append(" · installata da ").append(inst == null ? "nessuno (adb o file)" : inst);
        } catch (Throwable e) {
            b.append(" non letti (").append(e.getClass().getSimpleName()).append(')');
        }
        Store.event(c, b.toString());
        if (granted(c, P_NET) || installKey.equals(Store.netGrantTried(c))) return;
        Store.setNetGrantTried(c, installKey);
        String how;
        try {
            PackageManager pm = c.getPackageManager();
            pm.getClass().getMethod("grantRuntimePermission", String.class, String.class, android.os.UserHandle.class)
                    .invoke(pm, c.getPackageName(), P_NET, android.os.Process.myUserHandle());
            how = granted(c, P_NET) ? "concesso" : "non concesso (nessun errore)";
        } catch (java.lang.reflect.InvocationTargetException e) {
            how = "non concesso (" + brief(e.getCause()) + ")";
        } catch (Throwable e) {
            how = "non concesso (" + brief(e) + ")";
        }
        Store.event(c, "rete.permessi: provo a concedermi ACCESS_NETWORK_STATE (una volta per installazione) · " + how);
    }

    private static int indexOf(String[] a, String v) {
        if (a != null) for (int i = 0; i < a.length; i++) if (v.equals(a[i])) return i;
        return -1;
    }

    /** Livello di protezione del permesso su questo firmware (0 = normale, 1 = pericoloso, 2 = firma...), -1 se assente. */
    @SuppressWarnings("deprecation")   // protectionLevel: il valore intero dice anche le varianti (es. 0x12)
    private static int level(PackageManager pm, String perm) {
        try {
            return pm.getPermissionInfo(perm, 0).protectionLevel;
        } catch (Throwable e) {
            return -1;
        }
    }

    private static String brief(Throwable e) {
        if (e == null) return "errore sconosciuto";
        String m = e.getMessage();
        if (m == null) return e.getClass().getSimpleName();
        return e.getClass().getSimpleName() + ": " + (m.length() > 120 ? m.substring(0, 120) + "…" : m);
    }

    /**
     * Bisogna chiedere prima di scaricare? (rete dati, o rete che non si capisce, e voce «chiedi prima» accesa). Senza
     * nessuna rete non si chiede niente: lo scaricamento non riesce e si riprova come sempre.
     */
    static boolean mustAsk(Context c) {
        return Store.askOnData(c) && DATI.equals(kind(c));
    }

    static String mb(long bytes) {
        return String.format(Locale.US, "%.1f", Math.max(0.1, bytes / 1048576.0));
    }

    /** Riga di log aggiornamento.rete (sempre in italiano, solo conteggi). */
    static void log(Context c, String what, long bytes, String how) {
        Store.event(c, "aggiornamento.rete: " + kind(c) + " · " + what + " · " + mb(bytes) + " MB · " + how);
    }

    /**
     * Chiede l'ok per scaricare con i dati. Se per questa cosa si è già risposto «Più tardi» da meno di 6 ore, non
     * chiede e non scarica. Thread qualsiasi.
     */
    static void request(Context c, String key, String what, long bytes, boolean app, Runnable go) {
        long later = Store.askLater(c, key);
        if (later > 0 && System.currentTimeMillis() - later < LATER_MS) return;
        Ask cur = pending;
        if (cur != null && cur.key.equals(key)) return;   // già in attesa
        pending = new Ask(key, what, bytes, app, go);
        log(c, what, bytes, "chiesto");
        Runnable r = onAsk;
        if (r != null) MAIN.post(r);
    }

    /** Domanda da mostrare adesso, se c'è (thread principale). */
    static Ask pending() {
        return pending;
    }

    /** Risposta dalla finestra (thread principale). */
    static void answer(Context c, Ask a, boolean download) {
        if (pending == a) pending = null;
        if (download) {
            log(c, a.what, a.bytes, "accettato");
            a.go.run();
        } else {
            log(c, a.what, a.bytes, "rifiutato (Più tardi: nessuno scaricamento, si richiede tra 6 ore)");
            Store.setAskLater(c, a.key, System.currentTimeMillis());
        }
    }

    /** Toglie la domanda (per esempio è tornato il Wi-Fi e lo scaricamento è ripartito da solo). */
    static void clear(String key) {
        Ask a = pending;
        if (a != null && a.key.equals(key)) pending = null;
        Runnable r = onAsk;
        if (r != null) MAIN.post(r);
    }

    /** Riprende gli scaricamenti in pausa appena c'è una rete senza limiti (Wi-Fi). */
    static void scheduleWifi(Context c) {
        try {
            JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            js.schedule(new JobInfo.Builder(JOB_ID, new ComponentName(c, ReteJob.class))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_UNMETERED).build());
        } catch (Throwable e) {
            Store.event(c, "aggiornamento.rete: ripresa in Wi-Fi non pianificata (" + e.getClass().getSimpleName() + ")");
        }
    }

    /** Per la verifica: c'è un lavoro di ripresa in attesa del Wi-Fi? */
    static boolean wifiJobPending(Context c) {
        try {
            JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            return js.getPendingJob(JOB_ID) != null;
        } catch (Throwable e) {
            return false;
        }
    }

    /** verifica.rete (senza lock: la chiama Store mentre scrive il log). Dice anche quale strada ha riconosciuto la rete. */
    static String verify(Context c) {
        ReteScelta s = scelta(c);
        Ask a = pending;
        String tail = " · chiedi prima con i dati: " + (Store.askOnData(c) ? "sì" : "no")
                + " · in attesa dell'ok: " + (a == null ? "niente" : a.what + " " + mb(a.bytes) + " MB")
                + " · ripresa in Wi-Fi pianificata: " + (wifiJobPending(c) ? "sì" : "no");
        if (ReteScelta.NON_SO.equals(s.via))
            return Verifiche.NO + " permessi ACCESS_NETWORK_STATE e ACCESS_WIFI_STATE mancanti: tutto trattato come dati" + tail;
        String via = " (strada: " + s.via + (ReteScelta.CONNETTIVITA.equals(s.via) ? "" : ", ACCESS_NETWORK_STATE non concesso") + ")";
        if (NESSUNA.equals(s.kind)) return Verifiche.ND + " (nessuna rete adesso)" + via + tail;
        return Verifiche.SI + " rete riconosciuta: " + s.kind + via + tail;
    }
}
