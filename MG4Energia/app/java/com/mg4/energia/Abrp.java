// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 0.2.6: dati dal vivo per ABRP (A Better Routeplanner) con la Telemetry API di Iternio, parte senza Android (prove
 * in test/prove.sh). L'invio vero è in {@link AbrpInvio}. Solo lettura dei dati dell'auto: nessun comando.
 * <ul>
 * <li>POST a {@link #URL} con api_key (chiave dell'app, dentro l'APK come la chiave dei log), token (token generico
 * dell'utente, da ABRP → Auto → Connessione personalizzata) e tlm (JSON).</li>
 * <li>Nel tlm solo i campi letti davvero, mai valori inventati. power in kW positiva quando l'auto consuma, negativa in
 * ricarica (come vuole ABRP): è tensione × corrente del pacco, perché la corrente letta è negativa in ricarica su
 * tutti i modelli (log del 20/12).</li>
 * <li>Ogni 10 s in marcia, ogni 60 s ferma in P o in ricarica, niente con l'auto spenta e non in ricarica.</li>
 * <li>Errori di rete o del server: si riprova dopo 1, 2, 5 minuti, poi ogni 5. Token non valido: stop.</li>
 * </ul>
 * Privacy: token, posizione, velocità e orari non vanno mai nei log (li scrive solo {@link AbrpInvio}, con conteggi).
 */
final class Abrp {
    static final String URL = "https://api.iternio.com/1/tlm/send";
    static final long MARCIA_MS = 10_000, FERMA_MS = 60_000;
    /** Posizione più vecchia di così: non si manda (mai una posizione vecchia spacciata per nuova). */
    static final long POS_MAX_MS = 30_000;
    /** Token generico di ABRP: 36 caratteri, 8-4-4-4-12 cifre esadecimali. */
    private static final Pattern TOKEN = Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");

    private Abrp() {
    }

    // ---- token ------------------------------------------------------------------------------------------------------

    /** Token come si salva: senza spazi (anche in mezzo, se incollato a pezzi), minuscolo. null → "". */
    static String normalizza(String t) {
        if (t == null) return "";
        StringBuilder b = new StringBuilder(t.length());
        for (int k = 0; k < t.length(); k++) {
            char c = t.charAt(k);
            if (!Character.isWhitespace(c) && c != '\u00A0') b.append(c);
        }
        return b.toString().toLowerCase(Locale.ROOT);
    }

    /** true se il token (già normalizzato o no) ha il formato giusto. */
    static boolean tokenValido(String t) {
        return TOKEN.matcher(normalizza(t)).matches();
    }

    /** Token da mostrare: nascosto, con visibili solo le ultime 4 cifre. "" se non c'è. */
    static String mascherato(String t) {
        String n = normalizza(t);
        if (n.isEmpty()) return "";
        if (n.length() <= 4) return "••••";
        return "••••••••-••••-••••-••••-••••••••" + n.substring(n.length() - 4);
    }

    // ---- quando --------------------------------------------------------------------------------------------------

    /**
     * Ogni quanto inviare (ms): 60 s in ricarica, 10 s ad auto accesa e non ferma in P, 60 s ad auto accesa ferma in P,
     * 0 = nessun invio (auto spenta e non in ricarica).
     */
    static long intervallo(boolean accesa, boolean fermaInP, boolean ricarica) {
        if (ricarica) return FERMA_MS;
        if (!accesa) return 0;
        return fermaInP ? FERMA_MS : MARCIA_MS;
    }

    /** Attesa dopo n errori di rete o del server di fila: 1, 2, 5 minuti, poi ogni 5. */
    static long attesa(int fallitiDiFila) {
        if (fallitiDiFila <= 0) return 0;
        if (fallitiDiFila == 1) return 60_000;
        if (fallitiDiFila == 2) return 120_000;
        return 300_000;
    }

    // ---- esito ------------------------------------------------------------------------------------------------------

    static final int OK = 0, TOKEN_NON_VALIDO = 1, RETE = 2, SERVER = 3, CHIAVE = 4;

    /**
     * Esito di un invio. http = codice HTTP (-1 = nessuna risposta, cioè rete), body = risposta del server.
     * 401/403 o una risposta che parla di token = token non valido (stop); «Unauthorized Key» = chiave dell'app.
     */
    static int classifica(int http, String body) {
        String b = body == null ? "" : body.toLowerCase(Locale.ROOT);
        if (http < 0) return RETE;
        if (b.contains("unauthorized key") || b.contains("api_key") && b.contains("invalid")) return CHIAVE;
        if (http == 401 || http == 403 || b.contains("token") && (b.contains("invalid") || b.contains("unknown")
                || b.contains("not found") || b.contains("unauthorized") || b.contains("non valido"))) return TOKEN_NON_VALIDO;
        if (http >= 200 && http < 300 && (b.isEmpty() || b.contains("\"ok\""))) return OK;
        return SERVER;
    }

    /** Nome breve dell'esito per i log e la verifica. */
    static String nome(int esito) {
        switch (esito) {
            case OK: return "riuscito";
            case TOKEN_NON_VALIDO: return "token non valido";
            case RETE: return "nessuna rete";
            case CHIAVE: return "chiave dell'app rifiutata";
            default: return "errore del server";
        }
    }

    // ---- dati ---------------------------------------------------------------------------------------------------------

    /** Quello che si manda; NaN / null = non letto, quindi non si manda. */
    static final class Dati {
        long utcMs;
        float soc = Float.NaN, powerKw = Float.NaN, speedKmh = Float.NaN, voltage = Float.NaN, current = Float.NaN;
        float battTemp = Float.NaN, extTemp = Float.NaN, soh = Float.NaN;
        Boolean charging, dcfc, parked;
        double lat = Double.NaN, lon = Double.NaN, elevation = Double.NaN, heading = Double.NaN;
        /** Età della posizione in ms (-1 = nessuna posizione). */
        long posAgeMs = -1;
        String carModel;

        /** Dalla lettura dell'auto. Potenza = V × A / 1000, col segno della corrente (negativa in ricarica). */
        static Dati da(Stato s, long nowMs) {
            Dati d = new Dati();
            d.utcMs = nowMs;
            if (s == null) return d;
            if (s.soc >= 0 && s.soc <= 100) d.soc = s.soc;
            if (!Float.isNaN(s.packV) && !Float.isNaN(s.packA) && s.packV > 0 && s.packV < 1000 && Math.abs(s.packA) < 1000) {
                d.voltage = s.packV;
                d.current = s.packA;
                d.powerKw = s.packV * s.packA / 1000f;
            }
            if (!Float.isNaN(s.speedKmh) && s.speedKmh >= 0 && s.speedKmh < 300) d.speedKmh = s.speedKmh;
            if (s.status >= 0) {
                d.charging = s.charging();
                d.dcfc = s.dcCharging();
            }
            if (s.gearKnown) d.parked = s.parked;
            if (!Float.isNaN(s.outside) && s.outside > -60 && s.outside < 70) d.extTemp = s.outside;
            return d;
        }
    }

    /**
     * JSON del tlm. posizione = interruttore «Invia anche la posizione»: spento = niente lat, lon, elevation, heading.
     * La posizione si manda solo se c'è ed è più giovane di {@link #POS_MAX_MS}.
     */
    static String tlm(Dati d, boolean posizione) {
        StringBuilder b = new StringBuilder(160).append('{');
        b.append("\"utc\":").append(d.utcMs / 1000);
        num(b, "soc", d.soc, 1);
        num(b, "power", d.powerKw, 2);
        num(b, "speed", d.speedKmh, 1);
        if (posizione && d.posAgeMs >= 0 && d.posAgeMs <= POS_MAX_MS && !Double.isNaN(d.lat) && !Double.isNaN(d.lon)) {
            dbl(b, "lat", d.lat, 6);
            dbl(b, "lon", d.lon, 6);
            if (!Double.isNaN(d.elevation)) dbl(b, "elevation", d.elevation, 0);
            if (!Double.isNaN(d.heading)) dbl(b, "heading", d.heading, 0);
        }
        bool(b, "is_charging", d.charging);
        bool(b, "is_dcfc", d.dcfc);
        bool(b, "is_parked", d.parked);
        num(b, "voltage", d.voltage, 1);
        num(b, "current", d.current, 1);
        num(b, "batt_temp", d.battTemp, 1);
        num(b, "ext_temp", d.extTemp, 1);
        num(b, "soh", d.soh, 1);
        if (d.carModel != null && !d.carModel.isEmpty()) b.append(",\"car_model\":\"").append(d.carModel.replace("\"", "")).append('"');
        return b.append('}').toString();
    }

    private static void num(StringBuilder b, String k, float v, int dec) {
        if (Float.isNaN(v) || Float.isInfinite(v)) return;
        b.append(",\"").append(k).append("\":").append(fmt(v, dec));
    }

    private static void dbl(StringBuilder b, String k, double v, int dec) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return;
        b.append(",\"").append(k).append("\":").append(fmt(v, dec));
    }

    private static void bool(StringBuilder b, String k, Boolean v) {
        if (v == null) return;
        b.append(",\"").append(k).append("\":").append(v ? 1 : 0);
    }

    /** Numero col punto (Locale.US), senza zeri inutili. */
    static String fmt(double v, int dec) {
        String t = String.format(Locale.US, "%." + dec + "f", v);
        if (dec > 0) {
            t = t.replaceAll("0+$", "");
            if (t.endsWith(".")) t = t.substring(0, t.length() - 1);
        }
        return "-0".equals(t) ? "0" : t;
    }

    /** Corpo della richiesta POST (application/x-www-form-urlencoded). */
    static String corpo(String apiKey, String token, String tlm) {
        return "api_key=" + enc(apiKey) + "&token=" + enc(normalizza(token)) + "&tlm=" + enc(tlm);
    }

    private static String enc(String s) {
        try {
            return java.net.URLEncoder.encode(s == null ? "" : s, "UTF-8");
        } catch (java.io.UnsupportedEncodingException e) {
            return "";
        }
    }

    /** Stima dei MB l'ora in marcia: un invio ogni 10 s di «byte» byte (richiesta e risposta). */
    static float mbOra(int byteInvio) {
        return byteInvio * (3600f / (MARCIA_MS / 1000f)) / (1024f * 1024f);
    }
}
