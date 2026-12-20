// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

/**
 * 0.2.1: chi decide se la rete è Wi-Fi o dati. Senza classi Android, così si prova da sola (test/prove.sh).
 * <ul>
 *   <li>Con il permesso ACCESS_NETWORK_STATE decide la connettività, come nella 0.2.0.</li>
 *   <li>Senza (succede su una SWI69 R40): ripiego con WifiManager, Wi-Fi acceso, collegato (COMPLETED) e con un IP = Wi-Fi.</li>
 *   <li>Se non si può sapere: «dati», perché nel dubbio si chiede (regola di Ernesto).</li>
 * </ul>
 */
final class ReteScelta {
    static final String CONNETTIVITA = "connettività", WIFI_DIRETTO = "Wi-Fi diretto", NON_SO = "non so";

    final String kind, via;

    private ReteScelta(String kind, String via) {
        this.kind = kind;
        this.via = via;
    }

    /**
     * @param netPerm  ACCESS_NETWORK_STATE concesso
     * @param netKind  risposta della connettività ("wifi", "dati" o "nessuna"); conta solo con netPerm
     * @param wifiPerm ACCESS_WIFI_STATE concesso
     * @param wifiOn   Wi-Fi acceso (WifiManager)
     * @param wifiIp   Wi-Fi collegato a una rete con un indirizzo IP (WifiManager)
     */
    static ReteScelta decidi(boolean netPerm, String netKind, boolean wifiPerm, boolean wifiOn, boolean wifiIp) {
        if (netPerm) return new ReteScelta(netKind, CONNETTIVITA);
        if (!wifiPerm) return new ReteScelta("dati", NON_SO);
        return new ReteScelta(wifiOn && wifiIp ? "wifi" : "dati", WIFI_DIRETTO);
    }
}
