// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import android.content.Context;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 0.2.6: invio dei dati dal vivo ad ABRP (regole in {@link Abrp}). Lo chiama {@link Auto} a ogni lettura, sul suo
 * thread, anche con la schermata chiusa: nessun servizio nuovo e nessuna sveglia in più. La rete gira su un thread suo,
 * così una rete lenta non ferma le letture. Senza rete non si accumula niente: si tiene solo l'ultimo pacchetto.
 * <p>
 * Privacy: token, posizione, velocità e orari mai nei log. Nei log solo invio acceso/spento, posizione accesa/spenta,
 * intervallo, conteggi del giorno e codice dell'ultimo errore; errori uguali una riga al giorno.
 */
final class AbrpInvio {
    private static volatile AbrpInvio instance;

    static AbrpInvio get(Context c) {
        if (instance == null) {
            synchronized (AbrpInvio.class) {
                if (instance == null) instance = new AbrpInvio(c.getApplicationContext());
            }
        }
        return instance;
    }

    /** Chiave dell'app inclusa nell'APK? Senza chiave la voce ABRP resta nascosta. */
    static boolean chiave() {
        try {
            return !AbrpConfig.key().isEmpty();
        } catch (Throwable e) {
            return false;
        }
    }

    private final Context ctx;
    private final ExecutorService rete = Executors.newSingleThreadExecutor(r -> new Thread(r, "mg4-energia-abrp"));
    private final AtomicReference<Object[]> pending = new AtomicReference<>();
    private final AtomicBoolean inVolo = new AtomicBoolean();
    private final Handler main = new Handler(Looper.getMainLooper());

    private volatile long prossimo;          // elapsedRealtime del prossimo invio
    private volatile long intervallo;        // ultimo intervallo usato (ms, 0 = nessun invio)
    private volatile int fallitiDiFila;
    private volatile int ultimoEsito = -1, ultimoCodice;
    private volatile long ultimoOkWall, ultimoErrWall;
    private volatile int okOggi, koOggi, peso;
    private String giorno = "", erroriDelGiorno = "";
    private volatile boolean statoLog, posLog, statoLoggato;
    private volatile long intervalloLog = -1;

    // posizione
    private volatile Location ultima;
    private volatile boolean gpsAcceso;
    private volatile String gpsStato = "spento";
    private final LocationListener ascolto = new LocationListener() {
        @Override
        public void onLocationChanged(Location l) {
            if (l != null) ultima = l;
        }

        @Override
        public void onStatusChanged(String p, int s, Bundle e) {
        }

        @Override
        public void onProviderEnabled(String p) {
        }

        @Override
        public void onProviderDisabled(String p) {
        }
    };

    private AbrpInvio(Context c) {
        ctx = c;
    }

    /** Pronto a inviare: chiave nell'APK, invio acceso, token valido e non rifiutato, nessuna officina. */
    boolean attivo() {
        String t = Store.abrpToken(ctx);
        return chiave() && Store.abrpOn(ctx) && Abrp.tokenValido(t) && !rifiutato(t) && !OfficinaStato.attiva(ctx);
    }

    boolean rifiutato(String token) {
        String r = Store.abrpTokenRifiutato(ctx);
        return !r.isEmpty() && r.equals(impronta(token));
    }

    /** Impronta del token (per ricordare quello rifiutato senza salvarlo due volte): hash, mai il token. */
    static String impronta(String token) {
        return Integer.toHexString(Abrp.normalizza(token).hashCode());
    }

    /** Auto accesa: collegata e con BMS/quadro non dichiarati spenti. */
    static boolean accesa(Stato s) {
        return s != null && s.connected && !Boolean.FALSE.equals(s.canCommand);
    }

    /** Ogni quanto deve leggere Auto per servire ABRP (Long.MAX_VALUE = ABRP non chiede niente). */
    long pollMs(Stato s) {
        if (!attivo()) return Long.MAX_VALUE;
        long iv = Abrp.intervallo(accesa(s), s != null && s.stoppedInPark(), s != null && s.charging());
        return iv == 0 ? Long.MAX_VALUE : iv;
    }

    /** A ogni lettura dell'auto (thread di Auto). */
    void onState(Stato s) {
        logStato();
        if (!attivo()) {
            gps(false);
            return;
        }
        long iv = Abrp.intervallo(accesa(s), s.stoppedInPark(), s.charging());
        if (iv != intervalloLog) {
            intervalloLog = iv;
            Store.event(ctx, "abrp: intervallo " + (iv == 0 ? "nessun invio (auto spenta e non in ricarica)" : iv / 1000 + " s"));
        }
        intervallo = iv;
        if (iv == 0) {
            gps(false);
            return;
        }
        gps(Store.abrpPos(ctx));
        long now = SystemClock.elapsedRealtime();
        if (now < prossimo) return;
        prossimo = now + iv;
        manda(costruisci(s), null);
    }

    /** «Prova invio»: subito, con l'ultima lettura, anche ad auto ferma. Esito sul thread principale. */
    void prova(Stato s, java.util.function.Consumer<Integer> fatto) {
        if (!chiave() || !Abrp.tokenValido(Store.abrpToken(ctx))) {
            main.post(() -> fatto.accept(Abrp.TOKEN_NON_VALIDO));
            return;
        }
        gps(Store.abrpOn(ctx) && Store.abrpPos(ctx));
        manda(costruisci(s), fatto);
    }

    private String costruisci(Stato s) {
        Abrp.Dati d = Abrp.Dati.da(s, System.currentTimeMillis());
        Location l = ultima;
        if (l != null) {
            d.lat = l.getLatitude();
            d.lon = l.getLongitude();
            if (l.hasAltitude()) d.elevation = l.getAltitude();
            if (l.hasBearing()) d.heading = l.getBearing();
            d.posAgeMs = (SystemClock.elapsedRealtimeNanos() - l.getElapsedRealtimeNanos()) / 1_000_000L;
        }
        return Abrp.tlm(d, Store.abrpPos(ctx));
    }

    /**
     * Tiene solo l'ultimo pacchetto: se ne arriva uno nuovo prima dell'invio, il vecchio si butta (ABRP vuole dati dal
     * vivo). Se il pacchetto buttato era di «Prova invio», la richiesta dell'esito passa al nuovo.
     */
    @SuppressWarnings("unchecked")
    private void manda(String tlm, java.util.function.Consumer<Integer> fatto) {
        pending.getAndUpdate(old -> new Object[]{tlm, fatto != null || old == null ? fatto : old[1]});
        avvia();
    }

    private void avvia() {
        if (inVolo.compareAndSet(false, true)) rete.execute(this::svuota);
    }

    @SuppressWarnings("unchecked")
    private void svuota() {
        try {
            Object[] p;
            while ((p = pending.getAndSet(null)) != null) invia((String) p[0], (java.util.function.Consumer<Integer>) p[1]);
        } finally {
            inVolo.set(false);
            if (pending.get() != null) avvia();
        }
    }

    /** Sul thread di rete. */
    private void invia(String tlm, java.util.function.Consumer<Integer> fatto) {
        String token = Store.abrpToken(ctx);
        String corpo = Abrp.corpo(AbrpConfig.key(), token, tlm);
        int http = -1;
        String risposta = null;
        int bytes = corpo.length() + 300;   // richiesta: corpo e intestazioni (circa)
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(Abrp.URL).openConnection();
            c.setConnectTimeout(10_000);
            c.setReadTimeout(10_000);
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=utf-8");
            byte[] b = corpo.getBytes(StandardCharsets.UTF_8);
            c.setFixedLengthStreamingMode(b.length);
            try (OutputStream o = c.getOutputStream()) {
                o.write(b);
            }
            http = c.getResponseCode();
            InputStream in = http >= 400 ? c.getErrorStream() : c.getInputStream();
            risposta = leggi(in);
            bytes += (risposta == null ? 0 : risposta.length()) + 300;
        } catch (Throwable e) {
            http = -1;
        } finally {
            if (c != null) c.disconnect();
        }
        int esito = Abrp.classifica(http, risposta);
        peso = bytes;
        ultimoEsito = esito;
        ultimoCodice = http;
        conta(esito, http, token);
        if (fatto != null) main.post(() -> fatto.accept(esito));
    }

    private static String leggi(InputStream in) {
        if (in == null) return null;
        try (InputStream i = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[512];
            int n;
            while ((n = i.read(buf)) > 0 && out.size() < 4096) out.write(buf, 0, n);
            return out.toString("UTF-8");
        } catch (Throwable e) {
            return null;
        }
    }

    /** Conteggi del giorno, attesa crescente, stop col token non valido; log senza dati personali. */
    private synchronized void conta(int esito, int http, String token) {
        String oggi = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(new java.util.Date());
        if (!oggi.equals(giorno)) {
            if (!giorno.isEmpty() && okOggi + koOggi > 0) Store.event(ctx, "abrp: ieri invii riusciti " + okOggi + ", falliti " + koOggi);
            giorno = oggi;
            okOggi = 0;
            koOggi = 0;
            erroriDelGiorno = "";
        }
        if (esito == Abrp.OK) {
            if (okOggi == 0) Store.event(ctx, "abrp: primo invio riuscito di oggi");
            okOggi++;
            fallitiDiFila = 0;
            ultimoOkWall = System.currentTimeMillis();
            return;
        }
        koOggi++;
        ultimoErrWall = System.currentTimeMillis();
        String chiaveErr = "|" + esito + ":" + http + "|";
        if (!erroriDelGiorno.contains(chiaveErr)) {   // errori uguali: una riga al giorno
            erroriDelGiorno += chiaveErr;
            Store.event(ctx, "abrp: invio non riuscito · " + Abrp.nome(esito) + " (codice " + http + ")");
        }
        if (esito == Abrp.TOKEN_NON_VALIDO) {
            Store.setAbrpTokenRifiutato(ctx, impronta(token));
            Store.event(ctx, "abrp: invii fermati finché il token non cambia (token non valido)");
            return;
        }
        fallitiDiFila++;
        prossimo = Math.max(prossimo, SystemClock.elapsedRealtime() + Abrp.attesa(fallitiDiFila));
    }

    /** Acceso/spento e posizione: una riga quando cambiano. */
    private void logStato() {
        boolean on = Store.abrpOn(ctx), pos = Store.abrpPos(ctx);
        if (statoLoggato && on == statoLog && pos == posLog) return;
        statoLoggato = true;
        statoLog = on;
        posLog = pos;
        Store.event(ctx, "abrp.chiave = " + (chiave() ? "presente" : "mancante") + " · abrp: invio " + (on ? "acceso" : "spento")
                + " · posizione " + (pos ? "accesa" : "spenta"));
    }

    /** GPS acceso solo mentre serve (invio acceso, posizione accesa, auto accesa o in ricarica). */
    private void gps(boolean serve) {
        if (serve == gpsAcceso) return;
        gpsAcceso = serve;
        main.post(() -> {
            LocationManager lm = (LocationManager) ctx.getSystemService(Context.LOCATION_SERVICE);
            if (lm == null) {
                gpsStato = "servizio posizione assente";
                return;
            }
            try {
                if (serve) {
                    permesso(ctx);
                    lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, ascolto, Looper.getMainLooper());
                    gpsStato = "acceso";
                } else {
                    lm.removeUpdates(ascolto);
                    ultima = null;
                    gpsStato = "spento";
                }
            } catch (Throwable e) {
                gpsStato = "non disponibile (" + e.getClass().getSimpleName() + ")";
            }
        });
    }

    /** Come per il tema (ACCESS_COARSE_LOCATION): l'app si concede da sola la posizione precisa (chiave di piattaforma). */
    static void permesso(Context c) {
        String perm = "android.permission.ACCESS_FINE_LOCATION";
        if (c.checkSelfPermission(perm) == android.content.pm.PackageManager.PERMISSION_GRANTED) return;
        try {
            android.content.pm.PackageManager pm = c.getPackageManager();
            pm.getClass().getMethod("grantRuntimePermission", String.class, String.class, android.os.UserHandle.class)
                    .invoke(pm, c.getPackageName(), perm, android.os.Process.myUserHandle());
        } catch (Throwable ignored) {
        }
    }

    // ---- per la schermata e la verifica ------------------------------------------------------------------------------

    int ultimoEsito() {
        return ultimoEsito;
    }

    long ultimoOk() {
        return ultimoOkWall;
    }

    long ultimoErrore() {
        return ultimoErrWall;
    }

    /** Peso misurato dell'ultimo invio (richiesta e risposta, byte); 0 = nessun invio ancora. */
    int peso() {
        return peso;
    }

    /** Riga di verifica.abrp (mai il token, mai la posizione). */
    String verifica() {
        boolean k = chiave(), on = Store.abrpOn(ctx), pos = Store.abrpPos(ctx);
        String t = Store.abrpToken(ctx);
        boolean tok = Abrp.tokenValido(t), rif = tok && rifiutato(t), off = OfficinaStato.attiva(ctx);
        String body = "chiave " + (k ? "sì" : "no") + " · invio " + (on ? "acceso" : "spento") + " · token "
                + (t.isEmpty() ? "no" : tok ? (rif ? "rifiutato" : "sì") : "formato sbagliato") + " · posizione " + (pos ? "sì" : "no")
                + " (GPS " + gpsStato + ") · intervallo " + (intervallo == 0 ? "nessun invio" : intervallo / 1000 + " s")
                + " · oggi riusciti " + okOggi + ", falliti " + koOggi
                + " · ultimo esito " + (ultimoEsito < 0 ? "nessun invio" : Abrp.nome(ultimoEsito) + " (codice " + ultimoCodice + ")")
                + (peso > 0 ? " · peso " + peso + " byte" : "") + (off ? " · in pausa (officina)" : "");
        if (!k) return "non disponibile · " + body;
        if (on && (!tok || rif)) return Verifiche.NO + " " + (rif ? "token non valido" : "token mancante o sbagliato") + " · " + body;
        if (on && ultimoEsito > 0) return Verifiche.NO + " " + Abrp.nome(ultimoEsito) + " · " + body;
        return Verifiche.SI + " " + body;
    }
}
