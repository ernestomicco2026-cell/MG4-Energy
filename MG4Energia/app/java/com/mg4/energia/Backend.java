// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

/** Fonte dei dati e dei comandi di ricarica (servizio SAIC su SWI68/SWI133, CarService su SWI69/SWI132). */
interface Backend {

    /** Comandi possibili (valori come li vuole l'auto, vedi il resoconto dello studio). */
    enum Cmd {
        /** Limite di ricarica: codice 1..7 = 40..100 %. */
        LIMIT,
        /** Corrente di ricarica AC: 1..4 = 6, 8, 16 A, massima. */
        CURRENT,
        /** Ricarica: 1 avvia, 2 ferma. */
        CHARGE,
        /** Ricarica programmata: 1 attiva, 2 spenta, 3 attiva e continua fino al limite. */
        SCHEDULE,
        /** Inizio della ricarica programmata: ore e minuti. */
        SCHEDULE_START,
        /** Fine della ricarica programmata: ore e minuti. */
        SCHEDULE_STOP,
        /** Riscaldamento intelligente della batteria: 1 accende, 2 spegne. */
        HEAT,
        /** Scarica V2L: 1 avvia, 2 ferma. */
        V2L,
        /** Soglia minima della scarica V2L: codice 1..7 = 20..80 %. */
        V2L_LIMIT,
        /**
         * 0.2.6: blocco del connettore di ricarica (ELEC_CLCK_CTRL): 1 blocca, 2 sblocca. Stessi valori in lettura e
         * scrittura, come le app originali (EvCharge SWI69/SWI132 ChargeManageFragment, VehicleSettings SWI68
         * ChargeManagementViewModel, chargesettings SWI133). L'app usa solo 2 (tasto «Sblocca connettore»).
         */
        UNLOCK
    }

    /** Nome per i log (es. "servizio SAIC"). */
    String name();

    /** Avvia i collegamenti (non blocca). */
    void start();

    /** Legge tutto (da un thread di lavoro). */
    Stato read();

    /** Manda un comando (da un thread di lavoro). Restituisce null se inviato, altrimenti il motivo. */
    String send(Cmd cmd, int a, int b);
}
