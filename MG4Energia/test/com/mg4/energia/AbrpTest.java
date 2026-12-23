// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

/** 0.2.6: dati dal vivo per ABRP, prove senza Android (JSON tlm, intervalli, token, attese, esiti). */
public class AbrpTest {
    private static int fails;

    static void check(String name, boolean ok) {
        System.out.println((ok ? "✓ " : "✗ ") + name);
        if (!ok) fails++;
    }

    static Stato stato(float soc, float v, float a, float speed, int status, boolean parked) {
        Stato s = new Stato();
        s.soc = soc;
        s.packV = v;
        s.packA = a;
        s.speedKmh = speed;
        s.status = status;
        s.gearKnown = true;
        s.parked = parked;
        return s;
    }

    public static void main(String[] args) {
        long now = 1_766_500_000_000L;

        // ---- JSON: campi, unità, segno della potenza
        Abrp.Dati marcia = Abrp.Dati.da(stato(56.4f, 360f, 50f, 87.3f, 0, false), now);
        String j = Abrp.tlm(marcia, true);
        check("utc in secondi", j.startsWith("{\"utc\":1766500000,"));
        check("soc, velocità, tensione e corrente", j.contains("\"soc\":56.4") && j.contains("\"speed\":87.3")
                && j.contains("\"voltage\":360") && j.contains("\"current\":50"));
        check("in marcia la potenza è positiva (consuma)", j.contains("\"power\":18,") || j.contains("\"power\":18}"));
        check("non in carica, non DC, non in P", j.contains("\"is_charging\":0") && j.contains("\"is_dcfc\":0") && j.contains("\"is_parked\":0"));
        Abrp.Dati dc = Abrp.Dati.da(stato(30f, 400f, -200f, 0f, 10, true), now);
        String jd = Abrp.tlm(dc, true);
        check("in ricarica la potenza è negativa", jd.contains("\"power\":-80"));
        check("ricarica DC: is_charging e is_dcfc a 1, in P", jd.contains("\"is_charging\":1") && jd.contains("\"is_dcfc\":1")
                && jd.contains("\"is_parked\":1"));
        Abrp.Dati ac = Abrp.Dati.da(stato(60f, 350f, -16.5f, 0f, 1, true), now);
        check("ricarica AC: is_dcfc a 0", Abrp.tlm(ac, true).contains("\"is_charging\":1,\"is_dcfc\":0"));

        // ---- solo i campi letti, mai inventati
        Stato vuoto = new Stato();
        String jv = Abrp.tlm(Abrp.Dati.da(vuoto, now), true);
        check("niente letto: solo utc", jv.equals("{\"utc\":1766500000}"));
        check("niente batt_temp e soh se non si leggono", !j.contains("batt_temp") && !j.contains("soh"));
        Stato est = stato(50f, 360f, 10f, 0f, 0, true);
        est.outside = 7.5f;
        check("temperatura esterna se letta", Abrp.tlm(Abrp.Dati.da(est, now), true).contains("\"ext_temp\":7.5"));
        check("niente car_model se non si sa", !j.contains("car_model"));

        // ---- posizione
        marcia.lat = 44.801485;
        marcia.lon = 10.327904;
        marcia.elevation = 57.4;
        marcia.heading = 181.6;
        marcia.posAgeMs = 2_000;
        String jp = Abrp.tlm(marcia, true);
        check("posizione recente: lat, lon, elevation, heading", jp.contains("\"lat\":44.801485") && jp.contains("\"lon\":10.327904")
                && jp.contains("\"elevation\":57") && jp.contains("\"heading\":182"));
        String js = Abrp.tlm(marcia, false);
        check("interruttore posizione spento: niente lat, lon, elevation, heading",
                !js.contains("lat") && !js.contains("lon") && !js.contains("elevation") && !js.contains("heading"));
        marcia.posAgeMs = 31_000;
        check("posizione più vecchia di 30 s: non si manda", !Abrp.tlm(marcia, true).contains("lat"));
        marcia.posAgeMs = 30_000;
        check("posizione di 30 s esatti: si manda", Abrp.tlm(marcia, true).contains("lat"));
        marcia.posAgeMs = -1;
        check("nessuna posizione: non si manda", !Abrp.tlm(marcia, true).contains("lat"));

        // ---- intervallo
        check("in marcia: 10 s", Abrp.intervallo(true, false, false) == 10_000);
        check("ferma in P: 60 s", Abrp.intervallo(true, true, false) == 60_000);
        check("in ricarica: 60 s", Abrp.intervallo(true, true, true) == 60_000 && Abrp.intervallo(false, true, true) == 60_000);
        check("spenta e non in ricarica: nessun invio", Abrp.intervallo(false, true, false) == 0 && Abrp.intervallo(false, false, false) == 0);

        // ---- token
        String tok = "  1A2B3C4D-5e6f-7A8B-9c0d-1E2F3A4B5C6D \n";
        check("token: spazi tolti e minuscolo", Abrp.normalizza(tok).equals("1a2b3c4d-5e6f-7a8b-9c0d-1e2f3a4b5c6d"));
        check("token valido con maiuscole e spazi", Abrp.tokenValido(tok));
        check("token valido incollato a pezzi", Abrp.tokenValido("1a2b3c4d-5e6f- 7a8b-9c0d -1e2f3a4b5c6d"));
        check("token sbagliato: troppo corto", !Abrp.tokenValido("1a2b3c4d-5e6f-7a8b-9c0d-1e2f3a4b5c6"));
        check("token sbagliato: senza trattini", !Abrp.tokenValido("1a2b3c4d5e6f7a8b9c0d1e2f3a4b5c6d"));
        check("token sbagliato: lettere non esadecimali", !Abrp.tokenValido("1a2b3c4d-5e6f-7a8b-9c0d-1e2f3a4b5c6z"));
        check("token vuoto o null: non valido", !Abrp.tokenValido("") && !Abrp.tokenValido(null));
        String m = Abrp.mascherato(tok);
        check("token nascosto: solo le ultime 4", m.endsWith("5c6d") && !m.contains("1a2b") && !m.contains("9c0d"));
        check("token assente: niente", Abrp.mascherato(null).isEmpty());

        // ---- attese ed esiti
        check("attesa crescente: 1, 2, 5, 5 minuti", Abrp.attesa(1) == 60_000 && Abrp.attesa(2) == 120_000
                && Abrp.attesa(3) == 300_000 && Abrp.attesa(9) == 300_000 && Abrp.attesa(0) == 0);
        check("risposta ok", Abrp.classifica(200, "{\"status\": \"ok\"}") == Abrp.OK);
        check("401 o 403: token non valido (stop)", Abrp.classifica(401, "") == Abrp.TOKEN_NON_VALIDO
                && Abrp.classifica(403, "forbidden") == Abrp.TOKEN_NON_VALIDO);
        check("risposta che dice token non valido", Abrp.classifica(200, "{\"status\":\"error\",\"errortext\":\"Invalid token\"}") == Abrp.TOKEN_NON_VALIDO);
        check("chiave dell'app rifiutata", Abrp.classifica(401, "{\"status\": \"error\", \"errortext\": \"Unauthorized Key\"}") == Abrp.CHIAVE);
        check("nessuna risposta: rete", Abrp.classifica(-1, null) == Abrp.RETE);
        check("500: errore del server (si riprova)", Abrp.classifica(500, "boom") == Abrp.SERVER
                && Abrp.classifica(200, "{\"status\":\"error\"}") == Abrp.SERVER);

        // ---- corpo e peso
        String corpo = Abrp.corpo("CHIAVE", tok, jp);
        check("corpo: api_key, token normalizzato, tlm codificato", corpo.startsWith("api_key=CHIAVE&token=1a2b3c4d-5e6f-7a8b-9c0d-1e2f3a4b5c6d&tlm=%7B"));
        check("stima MB l'ora: 900 byte ogni 10 s ≈ 0,31 MB", Math.abs(Abrp.mbOra(900) - 0.309f) < 0.01f);
        check("numeri sempre col punto", Abrp.fmt(12.5, 1).equals("12.5") && Abrp.fmt(-0.01, 1).equals("0"));

        if (fails > 0) {
            System.out.println(fails + " prove NON riuscite");
            System.exit(1);
        }
        System.out.println("tutte le prove di ABRP riuscite");
    }
}
