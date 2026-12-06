package com.mg4.energia;

import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Handler;
import android.os.Looper;

import java.util.Locale;

/**
 * 0.2.0 (regola di Ernesto del 06/12, uguale in tutte le app MG4): aggiornamenti e pacchetti delle animazioni si
 * scaricano da soli in Wi-Fi; con la connessione dati dell'auto, che ha pochi MB, prima si chiede l'ok (anche per gli
 * aggiornamenti obbligatori). Il controllo della versione (pochi kB) si fa sempre.
 * <ul>
 *   <li>Wi-Fi = rete NOT_METERED o TRANSPORT_WIFI; tutto il resto è «dati», anche quando non si capisce.</li>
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

    /** verifica.rete (senza lock: la chiama Store mentre scrive il log). */
    static String verify(Context c) {
        boolean perm = c.checkSelfPermission("android.permission.ACCESS_NETWORK_STATE") == android.content.pm.PackageManager.PERMISSION_GRANTED;
        if (!perm) return Verifiche.NO + " permesso ACCESS_NETWORK_STATE mancante: tutto trattato come dati";
        String k = kind(c);
        Ask a = pending;
        String tail = " · chiedi prima con i dati: " + (Store.askOnData(c) ? "sì" : "no")
                + " · in attesa dell'ok: " + (a == null ? "niente" : a.what + " " + mb(a.bytes) + " MB")
                + " · ripresa in Wi-Fi pianificata: " + (wifiJobPending(c) ? "sì" : "no");
        if (NESSUNA.equals(k)) return Verifiche.ND + " (nessuna rete adesso)" + tail;
        return Verifiche.SI + " rete riconosciuta: " + k + tail;
    }
}
