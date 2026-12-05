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
 *   <li>si rilegge fino a 4 volte (ogni secondo) e si controlla che il valore sia quello atteso;</li>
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


    static void run(Context c, Cmd cmd, int a, int b, Done done) {
        if (busy || Autodiagnosi.busy()) return;
        busy = true;
        Context ctx = c.getApplicationContext();
        Auto auto = Auto.get(ctx);
        auto.work().post(() -> {
            String msg;
            boolean ok = false;
            String what = cmd + " " + a + (needsB(cmd) ? ":" + b : "");
            try {
                Stato before = auto.readNow();
                int why = check(ctx, before, cmd, a, b);
                if (why != 0) {
                    msg = L.s(why);
                    Store.event(ctx, "comando " + what + " · non inviato: " + L.it(why) + " · " + value(before, cmd));
                    if (cmd == Cmd.LIMIT) limitLog(ctx, "prima " + limitTxt(before.limitCode)
                            + " · scelta " + limitTxt(a) + " · non inviato (stato ricontrollato)");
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
                            after = auto.readNow();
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
            busy = false;
            auto.refresh();
            final boolean fOk = ok;
            final String fMsg = msg;
            main.post(() -> done.done(fOk, fMsg));
        });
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
        }
        return "?";
    }
}
