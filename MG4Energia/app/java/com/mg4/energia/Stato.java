// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import java.util.Locale;

/**
 * Fotografia dei dati di ricarica letti dall'auto. Stessi significati su tutti i firmware (ID del CarBMSManager,
 * vedi studio/RESOCONTO-STUDIO.md). -1 / NaN / null = non letto.
 */
final class Stato {
    static final int UNKNOWN = Integer.MIN_VALUE;

    long at;
    boolean connected;

    // ---- batteria e ricarica
    float soc = Float.NaN;            // % mostrata
    int range = -1;                   // km (o miglia, vedi distUnit)
    int rangeAtLimit = -1;            // autonomia prevista al limite
    int status = -1;                  // BMS_CHRG_STS 0..16
    int limitCode = -1;               // CHRG_TRGT_SOC 1..7 = 40..100 %
    int currentCode = -1;             // ALTNG_CHRG_CRNT 1..4 = 6, 8, 16 A, massima
    int ctrl = -1;                    // CHRG_CTRL 1 in carica, 2 ferma, 3 in preparazione
    int lock = -1;                    // ELEC_CLCK_CTRL 1 bloccata, 2 sbloccata
    int door = -1;                    // sportello 0 chiuso, 1 aperto
    int remainMin = -1;               // minuti alla fine della ricarica (-1 = non valido)
    int stopReason = -1;              // BMS_CHRG_SP_RSN
    float packV = Float.NaN, packA = Float.NaN;   // tensione e corrente del pacco (corrente negativa in carica)
    Boolean limitSettable;            // null = non si sa (si prova e si rilegge)

    // ---- ricarica programmata
    int resCtrl = -1;                 // RESER_CTRL lettura: 0 nessuna, 1 attiva, 2 spenta, 3 attiva e continua
    int resStH = -1, resStM = -1, resSpH = -1, resSpM = -1;
    int resPile = -1;                 // lettura: 1 tutti i caricatori, 2 solo MG

    // ---- riscaldamento intelligente della batteria
    int heat = -1;                    // DRVNG_PTC_HEAT lettura: 0 ACCESO, 1 spento (comando: 1 accende, 2 spegne)
    float outside = Float.NaN;        // temperatura esterna °C

    // ---- V2L
    Boolean v2lPresent;               // null = non si sa
    int v2x = -1;                     // V2X lettura 1 attiva, 2 ferma, 3 in preparazione
    int v2xLimitCode = -1;            // V2X_SP_SOC 1..7 = 20..80 %
    int v2xResult = -1;               // BMS_DIS_CHRG_CTRL
    int dischMin = -1, dischRange = -1;

    // ---- consumi (kWh) dall'accensione e dall'ultima carica
    float totStart = Float.NaN, totCharge = Float.NaN;
    float accStart = Float.NaN, accCharge = Float.NaN;
    float regenStart = Float.NaN, regenCharge = Float.NaN;
    float regenKmStart = Float.NaN, regenKmCharge = Float.NaN;
    // 0.2.6: serie di ID dei consumi usata sul CarService (1, 2; 0 = servizio SAIC) e valori dell'altra serie (verifica)
    int consumiSerie;
    String consumiAltra;
    float perKm = Float.NaN;          // kWh/100 km (valido in questo istante)
    // 0.2.3 (issue #2): il valore è valido solo per un attimo; si tengono separati grezzo, validità e valore mostrato
    float perKmRaw = Float.NaN;       // valore letto, anche se non valido
    Boolean perKmValid;               // validità (PER_KM_V = 0), null = non letta
    float[] perKmEvents;              // SWI69/SWI132: valori validi arrivati con l'avviso di CarService
    float perKmShown = Float.NaN;     // valore mostrato in «Consumo medio» (Consumo.scegli)
    int perKmFrom;                    // Consumo.NESSUNO / DA_LISTA / ULTIMO
    float perKmLast = Float.NaN;      // ultimo valore valido conservato
    long perKmLastAt;                 // e la sua ora
    int distUnit = -1;                // 0 km, 1 miglia
    float[] history;                  // ultimi consumi (null = nessuno)
    // 0.2.4: valori grezzi per la riga di studio consumo.grezzo (solo log, la schermata non li usa)
    Object perKmObj;                  // consumo al km così come è arrivato (Float, null...)
    Object perKmVObj;                 // validità così come è arrivata (Integer, null...)
    Object historyRaw;                // lista del servizio così come è arrivata (elementi del JSON), null = nessuna

    // ---- auto
    float speedKmh = Float.NaN;
    /** 0.2.7: contachilometri (km), solo dove il CarService lo dà; NaN = non letto. */
    float odoKm = Float.NaN;
    int gear = UNKNOWN;               // marcia nella numerazione del servizio usato
    boolean parked;                   // marcia P letta
    boolean gearKnown;
    Boolean canCommand;               // BMS disponibile (SAIC) / quadro acceso (CarService); null = non si sa

    // ---- letture fallite (per il controllo funzioni)
    final java.util.Map<String, String> errors = new java.util.LinkedHashMap<>();

    // ---------------------------------------------------------------------------------------------------------

    static int limitPercent(int code) {
        return code >= 1 && code <= 7 ? (code + 3) * 10 : -1;
    }

    static int limitCode(int percent) {
        return percent >= 40 && percent <= 100 ? percent / 10 - 3 : -1;
    }

    static int v2xPercent(int code) {
        return code >= 1 && code <= 7 ? (code + 1) * 10 : -1;
    }

    static int v2xCode(int percent) {
        return percent >= 20 && percent <= 80 ? percent / 10 - 1 : -1;
    }

    /** Cavo di ricarica attaccato (stato del BMS: 1–5, 7–10, 12; 16 wireless). */
    boolean plugged() {
        return status >= 1 && status <= 5 || status >= 7 && status <= 10 || status == 12 || status == 16;
    }

    /** Ricarica in corso (come EvCharge: 1, 3, 10, 12, 16). */
    boolean charging() {
        return status == 1 || status == 3 || status == 10 || status == 12 || status == 16;
    }

    boolean dcCharging() {
        return status == 10;
    }

    boolean done() {
        return status == 2;
    }

    /** Scarica V2L collegata o in corso (11, 13, 14, 15). */
    boolean discharging() {
        return status == 11 || status == 13 || status == 14 || status == 15;
    }

    /** Potenza in kW (positiva), NaN se non calcolabile. */
    float powerKw() {
        if (Float.isNaN(packV) || Float.isNaN(packA)) return Float.NaN;
        return Math.abs(packV * packA) / 1000f;
    }

    /** Auto ferma: velocità letta sotto 1 km/h e, se la marcia si legge, in P. */
    boolean stoppedInPark() {
        boolean slow = !Float.isNaN(speedKmh) && speedKmh < 1f;
        if (gearKnown) return parked && (Float.isNaN(speedKmh) || slow);
        return slow;
    }

    /** Auto in movimento (sopra 3 km/h). */
    boolean moving() {
        return !Float.isNaN(speedKmh) && speedKmh >= 3f;
    }

    /** Riga per la diagnostica (nessun dato personale). */
    String line() {
        return String.format(Locale.ROOT,
                "collegato %s · stato %d · soc %.1f · autonomia %d (al limite %d) · limite %d (%d%%) · corrente %d · avvio %d · "
                        + "blocco %d · sportello %d · fine fra %d min · stop %d · %.1f V %.1f A · programmata %d %02d:%02d-%02d:%02d caricatori %d · "
                        + "riscaldamento %d · esterna %.1f · V2L %s %d soglia %d esito %d tempo %d km %d · consumi tot %.2f/%.2f acc %.2f/%.2f "
                        + "recupero %.2f/%.2f km %.1f/%.1f · medio grezzo %.1f · validità %s · mostrato %s · unità %d · velocità %.1f · marcia %s · comandi %s",
                connected, status, soc, range, rangeAtLimit, limitCode, limitPercent(limitCode), currentCode, ctrl,
                lock, door, remainMin, stopReason, packV, packA, resCtrl, Math.max(resStH, 0), Math.max(resStM, 0), Math.max(resSpH, 0),
                Math.max(resSpM, 0), resPile, heat, outside, v2lPresent == null ? "?" : v2lPresent ? "sì" : "no", v2x, v2xLimitCode,
                v2xResult, dischMin, dischRange, totStart, totCharge, accStart, accCharge, regenStart, regenCharge, regenKmStart,
                regenKmCharge, perKmRaw, perKmValid == null ? "non letta" : perKmValid ? "sì" : "no",
                perKmFrom == Consumo.DA_LISTA ? String.format(Locale.ROOT, "%.1f (media lista)", perKmShown)
                        : perKmFrom == Consumo.ULTIMO ? String.format(Locale.ROOT, "%.1f (ultimo valido)", perKmShown) : "--",
                distUnit, speedKmh, gearKnown ? (parked ? "P" : String.valueOf(gear)) : "non letta",
                canCommand == null ? "?" : canCommand ? "disponibili" : "non disponibili")
                + (errors.isEmpty() ? "" : " · errori " + errors);
    }
}
