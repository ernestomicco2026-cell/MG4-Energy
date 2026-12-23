// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import com.mg4.energia.Backend.Cmd;

/**
 * Invio dei comandi all'auto (dalla 0.1.9 senza conferma e senza finestra, scelta di Ernesto del 05/12):
 * <ol>
 *   <li>subito prima dell'invio si rilegge lo stato (auto ferma in P, BMS disponibile o quadro acceso, condizioni
 *       del comando: per esempio niente avvio della ricarica durante una scarica V2L);</li>
 *   <li>si invia;</li>
 *   <li>si rilegge fino a 4 volte (ogni secondo) e si controlla che il valore sia quello atteso; 0.2.2: gli orari
 *       della programmata con l'attesa della prova automatica e un secondo invio ({@link Orari});</li>
 *   <li>tutto va nel log: comando, valore prima, valore inviato, valore riletto, esito.</li>
 * </ol>
 */
final class Comandi {
    interface Done {
        /** Sul thread principale. ok = comando riletto come atteso; message = testo per la schermata. */
        void done(boolean ok, String message);
    }

    private static volatile boolean busy;
    /** 0.1.7: esito dell'ultimo limite di ricarica mandato a mano in questa accensione (per {@link Verifiche}). */
    private static volatile String lastLimit;

    static String lastLimit() {
        return lastLimit;
    }
    private static final Handler main = new Handler(Looper.getMainLooper());

    private Comandi() {
    }

    static boolean busy() {
        return busy;
    }


    /** 0.2.2: orari scelti mentre un altro comando era in corso (l'ultima scelta per l'inizio e per la fine). */
    private static final Orari.Coda coda = new Orari.Coda();
    /** 0.2.2: orario in invio adesso (per la schermata), null se nessuno. */
    private static volatile int[] curOrario;
    private static volatile Cmd curOrarioCmd;
    /** 0.2.2: esito dell'ultimo orario mandato a mano in questa accensione (per {@link Verifiche#orari}). */
    private static volatile String lastOrari;
    /** 0.2.6: esito dell'ultimo sblocco del connettore in questa accensione (verifica.sblocco). */
    private static volatile String lastUnlock;

    static String lastUnlock() {
        return lastUnlock;
    }

    /** Orologio vero: System.nanoTime (SystemClock.uptimeMillis non avanza nelle prove Robolectric). */
    static final Orari.Orologio OROLOGIO = new Orari.Orologio() {
        @Override
        public long ms() {
            return System.nanoTime() / 1_000_000L;
        }

        @Override
        public void dormi(long ms) {
            SystemClock.sleep(ms);
        }
    };

    static String lastOrari() {
        return lastOrari;
    }

    static boolean orario(Cmd cmd) {
        return cmd == Cmd.SCHEDULE_START || cmd == Cmd.SCHEDULE_STOP;
    }

    /** 0.2.2: orario scelto da mostrare (in invio o in attesa) come {ore, minuti}; null = si mostra quello letto. */
    static int[] orarioScelto(Cmd cmd) {
        int[] q = coda.mostra(cmd);
        if (q != null) return q;
        int[] cur = curOrario;
        return cur != null && curOrarioCmd == cmd ? cur : null;
    }

    /**
     * Manda il comando. Restituisce false se non è partito (autodiagnosi o un altro comando in corso). 0.2.2: un orario
     * scelto mentre un altro comando è in corso non si perde: resta in attesa (l'ultima scelta) e parte subito dopo.
     */
    static boolean run(Context c, Cmd cmd, int a, int b, Done done) {
        if (Autodiagnosi.busy()) return false;
        synchronized (Comandi.class) {
            if (busy) {
                if (!orario(cmd)) return false;
                Orari.Coda.Voce old = coda.metti(cmd, a, b, done);
                Store.event(c, "comando " + cmd + " " + a + ":" + b + " · in attesa del comando in corso"
                        + (old != null ? " (sostituisce " + old.a + ":" + old.b + ")" : ""));
                return true;
            }
            busy = true;
        }
        Context ctx = c.getApplicationContext();
        Auto auto = Auto.get(ctx);
        auto.work().post(() -> {
            try {
                exec(ctx, auto, cmd, a, b, false, done);
                while (true) {
                    Orari.Coda.Voce v;
                    synchronized (Comandi.class) {
                        v = coda.prendi();
                        if (v == null) {
                            busy = false;
                            break;
                        }
                    }
                    exec(ctx, auto, v.cmd, v.a, v.b, true, (Done) v.chi);
                }
            } finally {
                // un errore imprevisto non deve lasciare i comandi bloccati fino al riavvio
                synchronized (Comandi.class) {
                    if (busy) {
                        for (Orari.Coda.Voce v : coda.svuota()) post((Done) v.chi, false, L.f(R.string.c_err_send, "?"));
                        busy = false;
                    }
                }
                auto.refresh();
            }
        });
        return true;
    }

    /** Un comando: ricontrollo, invio, rilettura, log. Sul thread di lavoro; l'esito va a done sul thread principale. */
    private static void exec(Context ctx, Auto auto, Cmd cmd, int a, int b, boolean waited, Done done) {
        String msg;
        boolean ok = false;
        String what = cmd + " " + a + (needsB(cmd) ? ":" + b : "");
        try {
            Stato before = auto.readNow();
            int why = check(ctx, before, cmd, a, b);   // 0.2.2: anche «inizio e fine uguali» sui valori riletti adesso
            if (why != 0) {
                if (waited && leftPark(why)) {
                    // l'auto è partita mentre l'orario aspettava: si annullano tutte le scelte in attesa, con un avviso
                    msg = L.s(R.string.c_pending_cancelled);
                    Store.event(ctx, "comando " + what + " · in attesa, annullato: " + L.it(why));
                    for (Orari.Coda.Voce v : coda.svuota()) {
                        Store.event(ctx, "comando " + v.cmd + " " + v.a + ":" + v.b + " · in attesa, annullato: " + L.it(why));
                        post((Done) v.chi, false, msg);
                    }
                } else {
                    msg = L.s(why);
                    Store.event(ctx, "comando " + what + " · non inviato: " + L.it(why) + " · " + value(before, cmd)
                            + (waited ? " · era in attesa" : ""));
                }
                if (cmd == Cmd.LIMIT) limitLog(ctx, "prima " + limitTxt(before.limitCode)
                        + " · scelta " + limitTxt(a) + " · non inviato (stato ricontrollato)");
            } else if (orario(cmd) && waited && !(before.resCtrl == 1 || before.resCtrl == 3)) {
                // la programmata è stata spenta mentre l'orario aspettava: come nella schermata, gli orari valgono a programmata accesa
                msg = L.s(R.string.p_need_on);
                Store.event(ctx, "comando " + what + " · in attesa, non inviato: programmata spenta (" + value(before, Cmd.SCHEDULE) + ")");
            } else if (orario(cmd)) {
                Orari.Esito e = sendTime(ctx, auto, before, cmd, a, b, waited);
                ok = e.ok;
                msg = ok ? L.s(R.string.c_ok) : e.invii == 0 && e.errore != null ? L.f(R.string.c_err_send, e.errore)
                        : L.s(R.string.c_fail_readback);
            } else {
                String err = auto.backend().send(cmd, a, b);
                if (err != null) {
                    msg = L.f(R.string.c_err_send, err);
                    if (cmd == Cmd.LIMIT) limitLog(ctx, "prima " + limitTxt(before.limitCode)
                            + " · scelta " + limitTxt(a) + " · invio non riuscito");
                    Store.event(ctx, "comando " + what + " · prima " + value(before, cmd) + " · invio non riuscito: " + err);
                } else {
                    Stato after = null;
                    for (int k = 0; k < 4 && !ok; k++) {
                        SystemClock.sleep(1000);
                        after = auto.readAndShow();
                        ok = expected(after, cmd, a, b);
                    }
                    msg = !ok ? L.s(R.string.c_fail_readback)
                            : cmd == Cmd.LIMIT ? L.f(R.string.c_limit_ok, Stato.limitPercent(a)) : L.s(R.string.c_ok);
                    Store.event(ctx, "comando " + what + " · prima " + value(before, cmd) + " · inviato " + what
                            + " · riletto " + (after == null ? "?" : value(after, cmd)) + " · " + (ok ? "riuscito" : "NON riuscito"));
                    if (cmd == Cmd.LIMIT) limitLog(ctx, "prima " + limitTxt(before.limitCode)
                            + " · scelta " + limitTxt(a) + " · dopo "
                            + (after == null ? "?" : limitTxt(after.limitCode)) + " · " + (ok ? "riuscito" : "NON riuscito"));
                    if (!ok) LogSend.send(ctx, "comando-non-riuscito", null);
                }
            }
        } catch (Throwable e) {
            msg = L.f(R.string.c_err_send, e.getClass().getSimpleName());
            Store.event(ctx, "comando " + what + " · errore " + e);
        }
        if (cmd == Cmd.UNLOCK) lastUnlock = (ok ? Verifiche.SI + " sbloccato (riletto 2)" : Verifiche.NO + " non riuscito");
        post(done, ok, msg);
    }

    /**
     * 0.2.2: un orario con l'attesa della prova automatica (fino a 7 s) e, se l'auto non risponde, un secondo invio
     * dopo aver ricontrollato lo stato. Durante l'attesa le letture continuano e arrivano alla schermata.
     */
    private static Orari.Esito sendTime(Context ctx, Auto auto, Stato before, Cmd cmd, int a, int b, boolean waited) {
        String what = cmd + " " + a + ":" + b;
        curOrarioCmd = cmd;
        curOrario = new int[]{a, b};
        Orari.Esito e;
        try {
            e = Orari.invia(cmd, a, b, auto.backend()::send, auto::readAndShow,
                    s -> checkCar(s, Cmd.SCHEDULE, 1, 0), OROLOGIO, s -> expected(s, cmd, a, b));
        } finally {
            curOrario = null;
            curOrarioCmd = null;
        }
        String sec = String.format(java.util.Locale.US, "%.1f s", e.ms / 1000.0);
        String tail = " · " + sec + " · invii " + e.invii + " · in attesa " + (waited ? "sì" : "no");
        if (e.errore != null && e.invii == 0) {
            Store.event(ctx, "comando " + what + " · prima " + value(before, cmd) + " · invio non riuscito: " + e.errore + tail);
            lastOrari = Verifiche.NO + " invio non riuscito: " + e.errore;
            return e;
        }
        String extra = e.fermato != 0 ? " · secondo invio non fatto: " + L.it(e.fermato)
                : e.errore != null ? " · secondo invio non riuscito: " + e.errore : "";
        Store.event(ctx, "comando " + what + " · prima " + value(before, cmd) + " · inviato " + what + " · riletto "
                + (e.dopo == null ? "?" : value(e.dopo, cmd)) + " · " + (e.ok ? "riuscito" : "NON riuscito") + tail + extra);
        if (e.ok) {
            lastOrari = Verifiche.SI + " ultimo orario accettato (" + sec + ", " + (e.invii == 1 ? "1 invio" : "2 invii") + ")";
        } else if (e.invii == 2 || e.errore != null) {
            // secondo invio fatto e non accettato, oppure secondo invio non riuscito: il secondo tentativo è fallito
            lastOrari = Verifiche.NO + " non accettato dopo 2 invii (" + sec + ")" + extra;
            LogSend.send(ctx, "comando-non-riuscito", null);   // solo dopo il secondo invio fallito
        } else {
            lastOrari = Verifiche.NO + " non accettato dopo 1 invio" + extra;
        }
        return e;
    }

    /** L'auto non è più ferma in P (o non si sa): una scelta in attesa si annulla. */
    private static boolean leftPark(int why) {
        return why == R.string.c_err_moving || why == R.string.c_err_not_park || why == R.string.c_err_unknown_state;
    }

    private static void post(Done done, boolean ok, String msg) {
        if (done != null) main.post(() -> done.done(ok, msg));
    }

    static void limitLog(Context c, String line) {
        lastLimit = line;
        Store.event(c, "comandi.limite: " + line);
    }

    /** Limite di ricarica per il log comandi.limite: «80 %», oppure «?» se non letto. */
    static String limitTxt(int code) {
        int p = Stato.limitPercent(code);
        return p < 0 ? "? (" + code + ")" : p + " %";
    }

    private static boolean needsB(Cmd cmd) {
        return cmd == Cmd.SCHEDULE_START || cmd == Cmd.SCHEDULE_STOP;
    }

    /**
     * 0 se il comando si può mandare, altrimenti il testo del motivo. Oltre allo stato dell'auto guarda l'autodiagnosi:
     * un comando il cui dato non si legge su quest'auto, o la cui prova non è riuscita, resta spento.
     */
    static int check(Context c, Stato s, Cmd cmd, int a, int b) {
        int why = checkCar(s, cmd, a, b);
        if (why != 0) return why;
        if (Profilo.missing(c, Profilo.featureOf(cmd))) return R.string.c_err_not_available;
        if (Profilo.cmdFailed(c, cmd)) return R.string.c_err_test_failed;
        return 0;
    }

    /** Solo lo stato dell'auto (usato anche dalla prova dei comandi, che non guarda l'esito delle prove precedenti). */
    static int checkCar(Stato s, Cmd cmd, int a, int b) {
        if (!s.connected) return R.string.c_err_service;
        if (s.moving()) return R.string.c_err_moving;
        if (Float.isNaN(s.speedKmh) && !s.gearKnown) return R.string.c_err_unknown_state;
        if (!s.stoppedInPark()) return R.string.c_err_not_park;
        if (Boolean.FALSE.equals(s.canCommand)) return R.string.c_err_power;
        switch (cmd) {
            case LIMIT:
                if (a < 1 || a > 7) return R.string.c_err_value;
                if (Boolean.FALSE.equals(s.limitSettable)) return R.string.c_err_limit_battery;
                break;
            case CURRENT:
                if (a < 1 || a > 4) return R.string.c_err_value;
                break;
            case CHARGE:
                if (a == 1) {
                    if (s.discharging()) return R.string.c_err_discharging;
                    if (!s.plugged()) return R.string.c_err_not_plugged;
                } else if (a != 2) return R.string.c_err_value;
                break;
            case SCHEDULE:
                if (a < 1 || a > 3) return R.string.c_err_value;
                break;
            case SCHEDULE_START:
            case SCHEDULE_STOP:
                if (a < 0 || a > 23 || b < 0 || b > 59) return R.string.c_err_value;
                // inizio e fine non possono coincidere (l'app originale chiede una fascia entro 24 ore)
                if (cmd == Cmd.SCHEDULE_START ? a == s.resSpH && b == s.resSpM : a == s.resStH && b == s.resStM)
                    return R.string.c_err_same_time;
                break;
            case HEAT:
                if (a != 1 && a != 2) return R.string.c_err_value;
                break;
            case V2L:
                if (a == 1) {
                    if (s.charging()) return R.string.c_err_charging;
                    if (s.status != 11) return R.string.c_err_no_v2l_plug;
                    int lim = Stato.v2xPercent(s.v2xLimitCode);
                    if (lim > 0 && !Float.isNaN(s.soc) && s.soc <= lim) return R.string.c_err_v2l_soc;
                } else if (a != 2) return R.string.c_err_value;
                break;
            case V2L_LIMIT:
                if (a < 1 || a > 7) return R.string.c_err_value;
                break;
            case UNLOCK:
                // come gli originali: cavo collegato (non in connessione), niente V2L, blocco letto «bloccato»
                if (a != 2) return R.string.c_err_value;
                if (s.discharging()) return R.string.c_err_discharging;
                if (!s.plugged() || s.status == 5) return R.string.c_err_not_plugged;
                if (s.lock != 1) return R.string.c_err_not_locked;
                break;
        }
        return 0;
    }

    /** Il valore riletto corrisponde al comando (lettura e scrittura non sempre usano gli stessi numeri). */
    static boolean expected(Stato s, Cmd cmd, int a, int b) {
        switch (cmd) {
            case LIMIT:
                return s.limitCode == a;
            case CURRENT:
                return s.currentCode == a;
            case CHARGE:
                return a == 1 ? s.ctrl == 1 || s.ctrl == 3 || s.charging() : s.ctrl == 2 || !s.charging();
            case SCHEDULE:
                return a == 2 ? s.resCtrl == 2 || s.resCtrl == 0 : s.resCtrl == a;
            case SCHEDULE_START:
                return s.resStH == a && s.resStM == b;
            case SCHEDULE_STOP:
                return s.resSpH == a && s.resSpM == b;
            case HEAT:
                return s.heat == (a == 1 ? 0 : 1);      // scrittura 1 accende, lettura 0 = acceso
            case V2L:
                return a == 1 ? s.v2x == 1 || s.v2x == 3 || s.status == 13 : s.v2x == 2 || s.v2x == 0 || s.status != 13;
            case V2L_LIMIT:
                return s.v2xLimitCode == a;
            case UNLOCK:
                return s.lock == a;   // 2 = sbloccato (stessi valori in lettura e scrittura)
        }
        return false;
    }

    /** Valore attuale della funzione toccata dal comando (per il log). */
    static String value(Stato s, Cmd cmd) {
        switch (cmd) {
            case LIMIT:
                return "limite " + s.limitCode;
            case CURRENT:
                return "corrente " + s.currentCode;
            case CHARGE:
                return "avvio " + s.ctrl + " stato " + s.status;
            case SCHEDULE:
                return "programmata " + s.resCtrl;
            case SCHEDULE_START:
                return "inizio " + s.resStH + ":" + s.resStM;
            case SCHEDULE_STOP:
                return "fine " + s.resSpH + ":" + s.resSpM;
            case HEAT:
                return "riscaldamento " + s.heat;
            case V2L:
                return "V2L " + s.v2x + " stato " + s.status;
            case V2L_LIMIT:
                return "soglia V2L " + s.v2xLimitCode;
            case UNLOCK:
                return "blocco " + s.lock + " stato " + s.status;
        }
        return "?";
    }
}
