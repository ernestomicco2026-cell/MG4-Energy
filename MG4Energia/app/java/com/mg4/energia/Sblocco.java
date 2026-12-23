// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import android.content.Context;

/**
 * 0.2.6: tasto «Sblocca connettore». Stessa proprietà del BMS su tutti i modelli (ELEC_CLCK_CTRL 0x2140f413, 1 =
 * bloccato, 2 = sbloccato, uguali in lettura e scrittura): EvCharge SWI69/SWI132, VehicleSettings SWI68 e
 * chargesettings SWI133 la usano allo stesso modo. Il tasto c'è solo con il cavo collegato (stati in cui gli originali
 * attivano il blocco: 1, 2, 3, 4, 6, 7, 8, 9, 10), senza V2L e con il blocco letto «bloccato». L'autodiagnosi non lo
 * prova mai.
 */
final class Sblocco {
    private Sblocco() {
    }

    private static volatile String lastStudy;

    static boolean collegato(int status) {
        return status >= 1 && status <= 4 || status >= 6 && status <= 10;
    }

    static boolean visibile(Stato s) {
        return s != null && s.connected && collegato(s.status) && !s.discharging() && s.lock == 1;
    }

    /** Riga studio.sblocco: solo quando cambia (lettura del blocco, cavo, tasto), nessun orario. */
    static void studio(Context c, Stato s) {
        if (s == null || !s.connected) return;
        String why = s.lock < 0 ? "lettura del blocco non disponibile su questa auto: tasto nascosto"
                : !collegato(s.status) ? "cavo non collegato" : s.discharging() ? "V2L in corso"
                : s.lock == 1 ? "bloccato: tasto visibile" : "blocco " + s.lock + ": tasto nascosto";
        String line = Model.get(c) + " · blocco " + s.lock + " · stato " + s.status + " · " + why;
        if (line.equals(lastStudy)) return;
        lastStudy = line;
        Store.event(c, "studio.sblocco: " + line);
    }

    static String verifica(Stato s) {
        String last = Comandi.lastUnlock();
        String now = s == null || !s.connected ? "auto non letta" : s.lock < 0 ? "blocco non leggibile"
                : "blocco " + s.lock + (visibile(s) ? " · tasto visibile" : " · tasto nascosto");
        return (s != null && s.lock < 0 ? Verifiche.NO + " " : Verifiche.SI + " ") + now
                + " · proprietà 0x2140f413 (1 bloccato, 2 sbloccato) · mai nell'autodiagnosi"
                + (last != null ? " · ultimo sblocco: " + last : " · nessuno sblocco in questa accensione");
    }
}
