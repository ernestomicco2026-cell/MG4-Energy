// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

/**
 * Prove della scelta Wi-Fi / dati (0.2.1). Java semplice, senza Android e senza librerie: si lanciano con
 * test/prove.sh. Ogni prova stampa ✓ o ✗; se una fallisce il programma esce con codice 1.
 */
public final class ReteSceltaTest {
    private static int failed;

    public static void main(String[] args) {
        permessoPresenteWifi();
        permessoPresenteDati();
        permessoPresenteNessunaRete();
        permessoAssenteWifiCollegato();
        permessoAssenteNienteWifi();
        permessoAssenteWifiAccesoSenzaIp();
        permessoAssenteENienteWifiState();
        if (failed > 0) {
            System.out.println(failed + " prove NON riuscite");
            System.exit(1);
        }
        System.out.println("tutte le prove riuscite");
    }

    // permesso ACCESS_NETWORK_STATE presente: come la 0.2.0, decide la connettività
    static void permessoPresenteWifi() {
        ReteScelta s = ReteScelta.decidi(true, "wifi", true, false, false);
        check("permesso presente, connettività Wi-Fi → wifi", "wifi", s.kind, ReteScelta.CONNETTIVITA, s.via);
    }

    static void permessoPresenteDati() {
        ReteScelta s = ReteScelta.decidi(true, "dati", true, true, true);
        check("permesso presente, connettività dati → dati (WifiManager non conta)", "dati", s.kind, ReteScelta.CONNETTIVITA, s.via);
    }

    static void permessoPresenteNessunaRete() {
        ReteScelta s = ReteScelta.decidi(true, "nessuna", true, false, false);
        check("permesso presente, nessuna rete → nessuna", "nessuna", s.kind, ReteScelta.CONNETTIVITA, s.via);
    }

    // permesso assente: ripiego con WifiManager
    static void permessoAssenteWifiCollegato() {
        ReteScelta s = ReteScelta.decidi(false, "dati", true, true, true);
        check("permesso assente, Wi-Fi acceso e collegato con IP → wifi", "wifi", s.kind, ReteScelta.WIFI_DIRETTO, s.via);
    }

    static void permessoAssenteNienteWifi() {
        ReteScelta s = ReteScelta.decidi(false, "dati", true, false, false);
        check("permesso assente, Wi-Fi spento → dati", "dati", s.kind, ReteScelta.WIFI_DIRETTO, s.via);
    }

    static void permessoAssenteWifiAccesoSenzaIp() {
        ReteScelta s = ReteScelta.decidi(false, "dati", true, true, false);
        check("permesso assente, Wi-Fi acceso ma senza IP → dati", "dati", s.kind, ReteScelta.WIFI_DIRETTO, s.via);
    }

    static void permessoAssenteENienteWifiState() {
        ReteScelta s = ReteScelta.decidi(false, "dati", false, true, true);
        check("nessuno dei due permessi → dati (non so = come i dati)", "dati", s.kind, ReteScelta.NON_SO, s.via);
    }

    private static void check(String name, String kind, String gotKind, String via, String gotVia) {
        boolean ok = kind.equals(gotKind) && via.equals(gotVia);
        if (!ok) failed++;
        System.out.println((ok ? "✓ " : "✗ ") + name + (ok ? "" : "  (atteso " + kind + "/" + via + ", avuto " + gotKind + "/" + gotVia + ")"));
    }
}
