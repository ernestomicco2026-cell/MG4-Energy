// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 0.2.8 (regola comune «avvio prima dello sblocco»): coda dei lavori rimandati allo sblocco dell'utente. Logica pura,
 * provata da test/prove.sh: un lavoro per chiave (se arriva due volte resta l'ultimo), tutti eseguiti una volta sola
 * allo sblocco; dopo lo sblocco i lavori partono subito.
 */
final class AvvioCoda {
    private final Map<String, Runnable> coda = new LinkedHashMap<>();
    private final List<String> punti = new ArrayList<>();
    private boolean sbloccato;
    private int rimandati, violazioni, eseguiti;

    /** Lavoro che ha bisogno della memoria cifrata: subito se sbloccato (true), altrimenti in coda (false). */
    synchronized boolean rimanda(String chiave, Runnable lavoro, boolean oraSbloccato) {
        if (oraSbloccato) sbloccato = true;
        if (sbloccato) return true;
        rimandati++;
        if (!punti.contains(chiave)) punti.add(chiave);
        if (lavoro != null) {
            coda.remove(chiave);
            coda.put(chiave, lavoro);
        }
        return false;
    }

    /** Un accesso alla memoria cifrata arrivato prima dello sblocco senza passare dalla coda (non deve succedere). */
    synchronized void violazione(String punto) {
        violazioni++;
        if (!punti.contains("!" + punto)) punti.add("!" + punto);
    }

    /** Sblocco: restituisce i lavori da eseguire (una volta sola; le chiamate successive restituiscono una lista vuota). */
    synchronized List<Runnable> sblocca() {
        if (sbloccato && coda.isEmpty()) return new ArrayList<>();
        sbloccato = true;
        List<Runnable> l = new ArrayList<>(coda.values());
        coda.clear();
        eseguiti += l.size();
        return l;
    }

    synchronized boolean sbloccato() {
        return sbloccato;
    }

    synchronized int rimandati() {
        return rimandati;
    }

    synchronized int violazioni() {
        return violazioni;
    }

    synchronized int eseguiti() {
        return eseguiti;
    }

    synchronized int inCoda() {
        return coda.size();
    }

    synchronized String punti() {
        return punti.isEmpty() ? "nessuno" : String.join(", ", punti);
    }
}
