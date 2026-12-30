// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import android.content.Context;
import android.media.AudioManager;

/**
 * 0.2.6: finestra delle novità (regola comune delle app MG4, modello Confirm.notice() del launcher). Solo dopo un
 * aggiornamento (mai dopo la prima installazione), una volta per versione, nella lingua dell'app. Mai sopra la
 * telecamera, una chiamata o con l'auto in marcia: si mostra solo ad auto ferma in P, altrimenti si rimanda. In
 * modalità officina non si mostra.
 */
final class Novita {
    private Novita() {
    }

    /** Voci per versione (3–5, brevi). */
    private static int[] ids(String version) {
        if ("0.2.8".equals(version)) return new int[]{R.string.nv_028_1, R.string.nv_028_2};
        if ("0.2.7".equals(version)) return new int[]{R.string.nv_027_1, R.string.nv_027_2, R.string.nv_027_3,
                R.string.nv_027_4};
        if ("0.2.6".equals(version)) return new int[]{R.string.nv_026_1, R.string.nv_026_2, R.string.nv_026_3,
                R.string.nv_026_4, R.string.nv_026_5};
        return null;
    }

    /** Solo per le prove delle schermate (come ChargePack.testJson): elenco da mostrare al posto di quello vero. */
    static volatile String[] testVoci;

    static String[] voci(String version) {
        if (testVoci != null) return testVoci;
        int[] ids = ids(version);
        if (ids == null) return null;
        String[] out = new String[ids.length];
        for (int i = 0; i < ids.length; i++) out[i] = L.s(ids[i]);
        return out;
    }

    private static volatile Boolean aggiornamento;
    private static volatile String rimandata = "";
    private static volatile int rimandi;

    /** Installata con un aggiornamento (prima installazione e ultimo aggiornamento diversi). */
    static boolean aggiornamento(Context c) {
        Boolean a = aggiornamento;
        if (a != null) return a;
        try {
            android.content.pm.PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            a = pi.firstInstallTime != pi.lastUpdateTime;
        } catch (Throwable e) {
            a = false;
        }
        aggiornamento = a;
        return a;
    }

    /** C'è una finestra da mostrare per questa versione (non dice ancora se è il momento). */
    private static String versione(Context c) {
        String v = BuildInfo.version(c);
        return v == null ? "?" : v;
    }

    static boolean inSospeso(Context c) {
        if (testVoci != null) return true;
        String v = versione(c);
        if (v.equals(Store.novitaVista(c))) return false;
        if (!aggiornamento(c) || voci(v) == null) {
            Store.setNovitaVista(c, v);   // prima installazione o versione senza novità: niente finestra
            Store.event(c, "novita: niente finestra per " + v + (aggiornamento(c) ? " (nessuna voce)" : " (prima installazione)"));
            return false;
        }
        return true;
    }

    /** Il momento giusto: ferma in P (niente retromarcia con la telecamera, niente marcia), nessuna chiamata, niente officina. */
    static String motivoAttesa(Context c, Stato s) {
        if (OfficinaStato.attiva(c)) return "modalità officina";
        if (s == null || !s.connected) return "auto non ancora letta";
        if (!s.stoppedInPark()) return "auto non ferma in P (marcia, retromarcia o telecamera)";
        if (chiamata(c)) return "chiamata in corso";
        return null;
    }

    static void rimanda(Context c, String motivo) {
        if (motivo.equals(rimandata)) return;
        rimandata = motivo;
        rimandi++;
        Store.event(c, "novita: rimandata (" + motivo + ")");
    }

    static void vista(Context c, int n) {
        String v = versione(c);
        Store.setNovitaVista(c, v);
        Store.event(c, "novita: mostrata " + v + " (" + n + " voci, lingua " + L.lang() + ")");
    }

    static boolean chiamata(Context c) {
        try {
            AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
            int m = am == null ? AudioManager.MODE_NORMAL : am.getMode();
            return m == AudioManager.MODE_IN_CALL || m == AudioManager.MODE_IN_COMMUNICATION || m == AudioManager.MODE_RINGTONE;
        } catch (Throwable e) {
            return false;
        }
    }

    static String verifica(Context c) {
        String v = versione(c);
        String[] voci = voci(v);
        boolean vista = v.equals(Store.novitaVista(c));
        String body = "versione " + v + " · " + (aggiornamento(c) ? "installata con un aggiornamento" : "prima installazione")
                + " · voci " + (voci == null ? 0 : voci.length) + " · " + (vista ? "già vista o non dovuta" : "da mostrare")
                + (rimandi > 0 ? " · rimandata " + rimandi + " volte (ultima: " + rimandata + ")" : "")
                + " · riquadro 1000, angoli 28, solo OK";
        boolean ok = voci != null && voci.length >= 3 && voci.length <= 5;
        return (ok ? Verifiche.SI : Verifiche.NO) + " " + body;
    }
}
