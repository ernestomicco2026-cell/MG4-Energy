// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import android.content.Context;

import com.mg4.energia.Backend.Cmd;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Quello che l'autodiagnosi ha trovato su quest'auto, salvato nelle impostazioni: per ogni dato se si legge
 * ("ok", "manca", "assente" = funzione che l'auto non ha) e per ogni comando l'esito della prova ("ok", "no").
 * Una voce che non c'è vuol dire "non si sa ancora": la funzione resta disponibile come prima.
 * La schermata e {@link Comandi} lo usano per spegnere solo quello che sull'auto non funziona.
 */
final class Profilo {
    static final String OK = "ok", MANCA = "manca", ASSENTE = "assente", NO = "no";
    /** Prova del comando non riuscita una volta sola: il comando resta acceso (serve un secondo fallimento per spegnerlo). */
    static final String NO_ONCE = "no1";

    // dati letti
    static final String F_STATUS = "stato", F_SOC = "soc", F_LIMIT = "limite", F_CURRENT = "corrente", F_CTRL = "avvio",
            F_SCHED = "programmata", F_PILE = "caricatori", F_HEAT = "riscaldamento", F_V2L = "v2l", F_CONS = "consumi",
            F_HIST = "storico", F_OUT = "esterna", F_SPEED = "velocita", F_GEAR = "marcia", F_POWER = "quadro",
            F_KW = "potenza";   // 0.1.8: tensione × corrente del pacco

    private Profilo() {
    }

    private static String cachedRaw;
    private static Map<String, String> cached = new LinkedHashMap<>();

    /** Copia delle voci salvate (la schermata la chiede a ogni disegno: si rilegge solo se è cambiata). */
    static synchronized Map<String, String> all(Context c) {
        String s = Store.profile(c);
        if (!s.equals(cachedRaw)) {
            Map<String, String> m = new LinkedHashMap<>();
            if (!s.isEmpty()) for (String p : s.split(";")) {
                int k = p.indexOf('=');
                if (k > 0) m.put(p.substring(0, k), p.substring(k + 1));
            }
            cached = m;
            cachedRaw = s;
        }
        return new LinkedHashMap<>(cached);
    }

    static synchronized void putAll(Context c, Map<String, String> values) {
        Map<String, String> m = all(c);
        m.putAll(values);
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, String> e : m.entrySet()) {
            if (b.length() > 0) b.append(';');
            b.append(e.getKey()).append('=').append(e.getValue());
        }
        Store.setProfile(c, b.toString());
    }

    static synchronized String get(Context c, String key) {
        all(c);
        String v = cached.get(key);
        return v == null ? "" : v;
    }

    /** Il dato non si legge su quest'auto (o la funzione non c'è). */
    static boolean missing(Context c, String key) {
        String v = get(c, key);
        return MANCA.equals(v) || ASSENTE.equals(v);
    }

    /**
     * 0.1.6: fino alla 0.1.5 un solo fallimento spegneva il comando ("no"). Una volta sola, dopo l'aggiornamento, i "no"
     * vecchi diventano "no1": il comando torna acceso e si spegne solo se fallisce ancora.
     */
    static synchronized void migrate(Context c) {
        if (Store.profileMigrated(c)) return;
        Map<String, String> m = all(c), ch = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : m.entrySet())
            if (e.getKey().startsWith("prova.") && NO.equals(e.getValue())) ch.put(e.getKey(), NO_ONCE);
        if (!ch.isEmpty()) {
            putAll(c, ch);
            Store.event(c, "profilo: " + ch.size() + " comandi da un solo fallimento riaccesi (" + ch.keySet() + ")");
        }
        Store.setProfileMigrated(c);
    }

    static String cmdKey(Cmd cmd) {
        return "prova." + cmd.name().toLowerCase(java.util.Locale.ROOT);
    }

    /**
     * Esito di una prova nel profilo: riuscita = "ok"; non riuscita = "no1" la prima volta (comando ancora acceso), "no"
     * dalla seconda di fila (comando spento finché una prova non riesce).
     */
    static void testResult(Context c, Map<String, String> prof, Cmd cmd, boolean ok) {
        String k = cmdKey(cmd);
        if (ok) {
            prof.put(k, OK);
            return;
        }
        String before = prof.containsKey(k) ? prof.get(k) : get(c, k);
        prof.put(k, NO.equals(before) || NO_ONCE.equals(before) ? NO : NO_ONCE);
    }

    /** La prova di questo comando non è riuscita due volte di fila: il comando resta spento finché una prova non riesce. */
    static boolean cmdFailed(Context c, Cmd cmd) {
        return NO.equals(get(c, cmdKey(cmd)));
    }

    static boolean cmdOk(Context c, Cmd cmd) {
        return OK.equals(get(c, cmdKey(cmd)));
    }

    /** Dato da cui dipende un comando. */
    static String featureOf(Cmd cmd) {
        switch (cmd) {
            case LIMIT: return F_LIMIT;
            case CURRENT: return F_CURRENT;
            case CHARGE: return F_CTRL;
            case SCHEDULE:
            case SCHEDULE_START:
            case SCHEDULE_STOP: return F_SCHED;
            case HEAT: return F_HEAT;
            case V2L:
            case V2L_LIMIT: return F_V2L;
            default: return "";
        }
    }

    /** Riga per la diagnostica. */
    static String line(Context c) {
        String s = Store.profile(c);
        return s.isEmpty() ? "ancora nessuna autodiagnosi" : s.replace(";", " · ");
    }
}
