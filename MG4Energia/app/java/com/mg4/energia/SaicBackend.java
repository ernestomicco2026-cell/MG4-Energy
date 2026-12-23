// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import android.content.Context;
import android.os.IBinder;
import android.os.Parcel;
import android.os.RemoteException;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.Map;

/**
 * SWI68 / SWI133: servizio veicolo SAIC (com.saicmotor.service.vehicle), come l'app Energia originale e il launcher.
 * IHubService.getService(nome) dà i sottoservizi; i codici delle chiamate sono quelli di IVehicleChargingService.Stub
 * (identici su vehiclesettings_eh32_eu_P e chargesettings_my24_P). Il servizio dentro usa il CarBMSManager con gli
 * stessi ID della SWI69/SWI132 e scarta i valori fuori intervallo.
 */
final class SaicBackend implements Backend {
    private static final String PKG = "com.saicmotor.service.vehicle", ACTION = "com.saicmotor.service.vehicle.VehicleService";
    private static final String HUB = "com.saicmotor.sdk.vehiclesettings.IHubService";
    private static final int HUB_GET_SERVICE = 1;
    private static final String CHG = "com.saicmotor.sdk.vehiclesettings.IVehicleChargingService";
    private static final String COND = "com.saicmotor.sdk.vehiclesettings.IVehicleConditionService";
    private static final String AC = "com.saicmotor.sdk.vehiclesettings.IAirConditionService";

    // IVehicleChargingService (letture)
    private static final int SOC = 3, RANGE = 4, REMAIN = 5, RANGE_LIMIT = 6, CURRENT_A = 7, STATUS = 9, STOP = 10,
            CURRENT = 11, LIMIT = 13, LOCK = 15, CTRL = 17, RES = 19, RES_ST_H = 21, RES_ST_M = 23, RES_SP_H = 25,
            RES_SP_M = 27, SOC_V = 29, RANGE_V = 30, REMAIN_V = 31, RANGE_LIMIT_V = 32, CURRENT_A_V = 33,
            DISCH_TIME_V = 35, DISCH_RANGE_V = 36, HEAT = 37, PILE = 39, DISCH_TIME = 41, DISCH_RANGE = 42,
            V2X_LIMIT = 43, V2X = 46, V2X_RESULT = 48, VOLT = 64, VOLT_V = 65, PER_KM = 66, PER_KM_V = 67,
            PER_KM_LIST = 68, ACC_CHARGE = 73, ACC_START = 74, TOT_CHARGE = 75, TOT_START = 76, REGEN_CHARGE = 77,
            REGEN_START = 78, REGEN_KM_CHARGE = 79, REGEN_KM_START = 80, DIST_UNIT = 82, DOOR = 89;
    // IVehicleChargingService (comandi)
    /** 0.2.6: setChargingLockSwitch (stessa proprietà del BMS 0x2140f413 che usano gli originali). */
    private static final int SET_LOCK = 16;
    private static final int SET_CURRENT = 12, SET_LIMIT = 14, SET_CTRL = 18, SET_RES = 20, SET_RES_ST_H = 22,
            SET_RES_ST_M = 24, SET_RES_SP_H = 26, SET_RES_SP_M = 28, SET_HEAT = 38, SET_V2X_LIMIT = 44,
            SET_V2X = 47;
    // IVehicleConditionService
    private static final int COND_SPEED = 3, COND_GEAR = 5, COND_BMS = 56, GEAR_P = 1;
    // IAirConditionService: temperatura esterna (float, -10000 = non disponibile)
    private static final int AC_OUT_TEMP = 88;

    private final ServiceLink hub;
    private final Map<String, IBinder> subs = new HashMap<>();

    SaicBackend(Context c) {
        hub = new ServiceLink(c, "veicolo", ServiceLink.byAction(PKG, ACTION));
    }

    @Override
    public String name() {
        return "servizio SAIC (" + hub.state() + ")";
    }

    @Override
    public void start() {
        hub.start();
    }

    private IBinder sub(String name) throws RemoteException {
        synchronized (subs) {
            IBinder b = subs.get(name);
            if (b != null && b.isBinderAlive()) return b;
        }
        IBinder h = hub.binder();
        if (h == null) return null;
        IBinder b = Rpc.callBinder(h, HUB, HUB_GET_SERVICE, p -> p.writeString(name));
        if (b != null) synchronized (subs) {
            subs.put(name, b);
        }
        return b;
    }

    private void forget() {
        synchronized (subs) {
            subs.clear();
        }
    }

    // ---- letture con nome (per sapere cosa non va) ----------------------------------------------------------------

    private int i(Stato s, IBinder b, String d, int code, String what) {
        try {
            return Rpc.callInt(b, d, code);
        } catch (Throwable e) {
            s.errors.put(what, e.getClass().getSimpleName());
            return -1;
        }
    }

    private float f(Stato s, IBinder b, String d, int code, String what) {
        try {
            return Rpc.callFloat(b, d, code);
        } catch (Throwable e) {
            s.errors.put(what, e.getClass().getSimpleName());
            return Float.NaN;
        }
    }

    /** Validità booleana del servizio SAIC: true = NON valido (come ChargeManagementReposity). */
    private boolean valid(Stato s, IBinder b, int code, String what) {
        try {
            return !Rpc.callBool(b, CHG, code);
        } catch (Throwable e) {
            s.errors.put(what, e.getClass().getSimpleName());
            return false;
        }
    }

    @Override
    public Stato read() {
        Stato s = new Stato();
        s.at = System.currentTimeMillis();
        IBinder c;
        try {
            c = sub("vehiclecharging");
        } catch (Throwable e) {
            c = null;
            s.errors.put("servizio", e.getClass().getSimpleName());
            forget();
        }
        if (c == null) {
            s.errors.put("servizio", "ricarica non disponibile (" + hub.state() + ")");
            return s;
        }
        s.connected = true;
        float soc = f(s, c, CHG, SOC, "percentuale");
        if (valid(s, c, SOC_V, "percentuale.validità")) s.soc = soc;
        int range = i(s, c, CHG, RANGE, "autonomia");
        if (valid(s, c, RANGE_V, "autonomia.validità")) s.range = range;
        int rl = i(s, c, CHG, RANGE_LIMIT, "autonomia al limite");
        if (valid(s, c, RANGE_LIMIT_V, "autonomia al limite.validità")) s.rangeAtLimit = rl;
        int remain = i(s, c, CHG, REMAIN, "tempo che manca");
        if (valid(s, c, REMAIN_V, "tempo che manca.validità")) s.remainMin = remain;
        float amp = f(s, c, CHG, CURRENT_A, "corrente");
        if (valid(s, c, CURRENT_A_V, "corrente.validità")) s.packA = amp;
        float volt = f(s, c, CHG, VOLT, "tensione");
        if (i(s, c, CHG, VOLT_V, "tensione.validità") == 0) s.packV = volt;
        s.status = i(s, c, CHG, STATUS, "stato ricarica");
        s.stopReason = i(s, c, CHG, STOP, "motivo interruzione");
        s.currentCode = i(s, c, CHG, CURRENT, "corrente AC");
        s.limitCode = i(s, c, CHG, LIMIT, "limite di ricarica");
        s.lock = i(s, c, CHG, LOCK, "blocco presa");
        s.ctrl = i(s, c, CHG, CTRL, "avvio ricarica");
        s.door = i(s, c, CHG, DOOR, "sportello");
        s.resCtrl = i(s, c, CHG, RES, "programmata");
        s.resStH = i(s, c, CHG, RES_ST_H, "programmata.inizio");
        s.resStM = i(s, c, CHG, RES_ST_M, "programmata.inizio");
        s.resSpH = i(s, c, CHG, RES_SP_H, "programmata.fine");
        s.resSpM = i(s, c, CHG, RES_SP_M, "programmata.fine");
        s.resPile = i(s, c, CHG, PILE, "programmata.caricatori");
        s.heat = i(s, c, CHG, HEAT, "riscaldamento batteria");
        s.v2x = i(s, c, CHG, V2X, "V2L");
        s.v2xLimitCode = i(s, c, CHG, V2X_LIMIT, "V2L.soglia");
        s.v2xResult = i(s, c, CHG, V2X_RESULT, "V2L.esito");
        int dt = i(s, c, CHG, DISCH_TIME, "V2L.tempo");
        if (i(s, c, CHG, DISCH_TIME_V, "V2L.tempo.validità") == 0) s.dischMin = dt;
        int dr = i(s, c, CHG, DISCH_RANGE, "V2L.autonomia");
        if (i(s, c, CHG, DISCH_RANGE_V, "V2L.autonomia.validità") == 0) s.dischRange = dr;
        s.totStart = f(s, c, CHG, TOT_START, "consumi");
        s.totCharge = f(s, c, CHG, TOT_CHARGE, "consumi");
        s.accStart = f(s, c, CHG, ACC_START, "consumi");
        s.accCharge = f(s, c, CHG, ACC_CHARGE, "consumi");
        s.regenStart = f(s, c, CHG, REGEN_START, "consumi.recupero");
        s.regenCharge = f(s, c, CHG, REGEN_CHARGE, "consumi.recupero");
        s.regenKmStart = f(s, c, CHG, REGEN_KM_START, "consumi.recupero");
        s.regenKmCharge = f(s, c, CHG, REGEN_KM_CHARGE, "consumi.recupero");
        float pk = f(s, c, CHG, PER_KM, "consumo medio");
        int pkv = i(s, c, CHG, PER_KM_V, "consumo medio.validità");
        s.perKmObj = s.errors.containsKey("consumo medio") ? null : (Object) pk;   // 0.2.4: per consumo.grezzo
        s.perKmVObj = s.errors.containsKey("consumo medio.validità") ? null : (Object) pkv;
        s.perKmRaw = pk;
        s.perKmValid = pkv < 0 ? null : pkv == 0;
        if (pkv == 0 && pk > 0) s.perKm = pk;
        s.distUnit = i(s, c, CHG, DIST_UNIT, "unità");
        s.history = list(s, c);
        // la SWI68 mostra sempre la scheda di scarica: la presenza del V2L non si legge da qui
        s.v2lPresent = null;

        try {
            IBinder cnd = sub("vehiclecondition");
            if (cnd != null) {
                s.speedKmh = Math.abs(f(s, cnd, COND, COND_SPEED, "velocità"));
                int g = i(s, cnd, COND, COND_GEAR, "marcia");
                if (g >= 0) {
                    s.gear = g;
                    s.gearKnown = true;
                    s.parked = g == GEAR_P;
                }
                int bms = i(s, cnd, COND, COND_BMS, "BMS disponibile");
                if (bms >= 0) s.canCommand = bms == 1;
            }
        } catch (Throwable e) {
            s.errors.put("condizioni", e.getClass().getSimpleName());
        }
        try {
            IBinder ac = sub("aircondition");
            if (ac != null) {
                float t = f(s, ac, AC, AC_OUT_TEMP, "temperatura esterna");
                if (!Float.isNaN(t) && t > -100 && t < 100) s.outside = t;
            }
        } catch (Throwable e) {
            s.errors.put("clima", e.getClass().getSimpleName());
        }
        return s;
    }

    /** Lista dei consumi salvata dal servizio (JSON di float, al massimo 50). */
    private float[] list(Stato s, IBinder c) {
        try {
            String js = Rpc.call(c, CHG, PER_KM_LIST, Rpc.NONE, Parcel::readString);
            if (js == null || js.trim().isEmpty()) return null;
            JSONArray a = new JSONArray(js);
            float[] out = new float[a.length()];
            Object[] raw = new Object[a.length()];   // 0.2.4: elementi come arrivano (Double, Integer...) per consumo.grezzo
            for (int k = 0; k < a.length(); k++) {
                out[k] = (float) a.optDouble(k, 0);
                Object e = a.opt(k);
                raw[k] = e == JSONObject.NULL ? null : e;
            }
            s.historyRaw = raw;
            return out;
        } catch (Throwable e) {
            s.errors.put("consumi.lista", e.getClass().getSimpleName());
            return null;
        }
    }

    @Override
    public String send(Cmd cmd, int a, int b) {
        try {
            IBinder c = sub("vehiclecharging");
            if (c == null) return "servizio non disponibile";
            switch (cmd) {
                case LIMIT:
                    setInt(c, SET_LIMIT, a);
                    break;
                case CURRENT:
                    setInt(c, SET_CURRENT, a);
                    break;
                case CHARGE:
                    setInt(c, SET_CTRL, a);
                    break;
                case SCHEDULE:
                    setInt(c, SET_RES, a);
                    break;
                case SCHEDULE_START:
                    setInt(c, SET_RES_ST_H, a);
                    setInt(c, SET_RES_ST_M, b);
                    reapplySchedule(c);
                    break;
                case SCHEDULE_STOP:
                    setInt(c, SET_RES_SP_H, a);
                    setInt(c, SET_RES_SP_M, b);
                    reapplySchedule(c);
                    break;
                case HEAT:
                    setInt(c, SET_HEAT, a);
                    break;
                case V2L:
                    setInt(c, SET_V2X, a);
                    break;
                case V2L_LIMIT:
                    setInt(c, SET_V2X_LIMIT, a);
                    break;
                case UNLOCK:
                    setInt(c, SET_LOCK, a);
                    break;
                default:
                    return "comando sconosciuto";
            }
            return null;
        } catch (Throwable e) {
            forget();
            return e.getClass().getSimpleName() + (e.getMessage() == null ? "" : " " + e.getMessage());
        }
    }

    /**
     * Come l'app Energia originale della SWI68 (ChargePointManagementViewModel.updateTime): dopo ore e minuti, 50 ms dopo
     * si rimanda lo stato della programmazione accesa (1, o 3 con «continua fino al limite»). Senza questo passo, e
     * con la programmazione spenta, l'auto tiene gli orari di prima (prova dei comandi del 28/11, SWI68 R69).
     */
    private static void reapplySchedule(IBinder c) throws RemoteException {
        android.os.SystemClock.sleep(50);
        int cur = Rpc.callInt(c, CHG, RES);
        if (cur == 1 || cur == 3) setInt(c, SET_RES, cur);
    }

    private static void setInt(IBinder c, int code, int v) throws RemoteException {
        Rpc.call(c, CHG, code, p -> p.writeInt(v));
    }
}
