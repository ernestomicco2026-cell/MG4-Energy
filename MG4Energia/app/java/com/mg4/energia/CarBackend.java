// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import android.content.ComponentName;
import android.content.Context;
import android.content.ServiceConnection;
import android.os.IBinder;

import java.lang.reflect.Method;

/**
 * SWI69 / SWI132: CarService di Android (libreria android.car di sistema), come l'app EvCharge originale
 * (com.saicmotor.saicev) e il launcher SWI69 (svc/CarBms.java). Tutto per riflessione: la libreria non è nell'APK.
 * Manager usati: "bms" (CarBMSManager), "advanced_assisted_driving" (consumi), "info" (configurazione V2L e batteria),
 * "hvac" (temperatura esterna), "sensor" (quadro acceso), "property" (velocità). Marcia dal servizio stato auto SAIC
 * (caradapter, ICarStateService.getGearState, 1 = P), come il launcher SWI69.
 */
final class CarBackend implements Backend {
    // CarBMSManager (ID del firmware SWI69 R45 / SWI132 R43: identici)
    static final int CHRG_STS = 0x2140f409, PACK_SOC = 0x2160f404, PACK_SOC_V = 0x2120f422, VEH_RNG = 0x2140f41c,
            VEH_RNG_V = 0x2120f427, ESTD_RNG = 0x2140f416, ESTD_RNG_V = 0x2120f425, RMNNG = 0x2140f417,
            RMNNG_V = 0x2120f426, PACK_VOL = 0x2160f406, PACK_VOL_V = 0x2140f433, PACK_CRNT = 0x2160f407,
            PACK_CRNT_V = 0x2120f423, SP_RSN = 0x2140f415, CRNT = 0x2140f40b, TRGT_SOC = 0x2140f40c, CTRL = 0x2140f412,
            LOCK = 0x2140f413, DOOR = 0x2140f43b, RES = 0x2140f40d, RES_ST_H = 0x2140f40e, RES_ST_M = 0x2140f40f,
            RES_SP_H = 0x2140f410, RES_SP_M = 0x2140f411, PILE = 0x2140f42a, HEAT = 0x2140f429, V2X = 0x2140f430,
            V2X_SP_SOC = 0x2140f42f, V2X_RESULT = 0x2140f431, DIS_TIME = 0x2140f42b, DIS_TIME_V = 0x2140f42c,
            DIS_RNG = 0x2140f42d, DIS_RNG_V = 0x2140f42e, PER_KM = 0x2160f41d, PER_KM_V = 0x2140f440, DIST_UNIT = 0x2140f439;
    // CarAdvancedAssistedDrivingManager: consumi (kWh). Varianti usate da EvCharge per alcune configurazioni.
    static final int TOT_START = 0x2160a19a, TOT_CHARGE = 0x2160a199, ACC_START = 0x2160a198, ACC_CHARGE = 0x2160a197,
            REGEN_START = 0x2160a1a1, REGEN_CHARGE = 0x2160a1a2, REGEN_KM_START = 0x2160a1a3, REGEN_KM_CHARGE = 0x2160a1a4,
            TOT_START_2 = 0x2160a1bc, TOT_CHARGE_2 = 0x2160a1bb, ACC_START_2 = 0x2160a1c2, ACC_CHARGE_2 = 0x2160a1c1,
            REGEN_START_2 = 0x2160a1c0, REGEN_CHARGE_2 = 0x2160a1bf,
            // 0.2.6: accessori a parte nella seconda serie (EvCharge MY24: ENERGY_CONSUMPTION_ACCRY_AFT_ST/CHRG)
            ACCRY_START_2 = 0x2160a1be, ACCRY_CHARGE_2 = 0x2160a1bd;
    // CarInfoManager: byte di configurazione
    static final int INFO_BATTERY = 0x21704244, INFO_CHARGER = 0x21704261;
    // CarHvacManager: temperatura esterna (EvCharge, °C)
    static final int HVAC_OUTSIDE = 0x15602511;
    // CarSensorManager: accensione (2 = quadro acceso, come EvCharge)
    static final int SENSOR_IGNITION = 289412477;
    // proprietà standard: velocità in m/s
    static final int PERF_VEHICLE_SPEED = 291504647;
    // servizio stato auto SAIC (caradapter)
    private static final String ADAPTER_PKG = "com.saicmotor.caradapter", ADAPTER_ACTION = "com.saicmotor.caradapter.CarAdapterService";
    private static final String ADAPTER_HUB = "com.saicmotor.carapi.ICarAdapterService", STATE = "com.saicmotor.carapi.carstate.ICarStateService";
    private static final int HUB_QUERY_CLIENT = 1, BIND_STATE = 11, ST_READY = 3, ST_GEAR = 5, ST_IS_READY = 8, GEAR_P = 1;

    private final Context ctx;
    private volatile Object car, bms, aad, info, hvac, sensor, prop;
    private volatile String state = "non collegato";
    private final ServiceLink adapter;
    private volatile IBinder carState;
    private volatile long lastTry;
    /** 0.2.6: scollegamenti del CarService in questa accensione (per i log e la verifica). */
    private volatile int disconnects;
    private volatile String altra;
    private volatile long altraAt;
    private final java.util.Set<Integer> unsupported = java.util.Collections.synchronizedSet(new java.util.HashSet<>());

    CarBackend(Context c) {
        ctx = c.getApplicationContext();
        adapter = new ServiceLink(ctx, "caradapter", ServiceLink.byAction(ADAPTER_PKG, ADAPTER_ACTION));
    }

    @Override
    public String name() {
        return "CarService (" + state + ") · caradapter " + adapter.state();
    }

    @Override
    public void start() {
        // CAR_SPEED sull'auto è un permesso "a richiesta": l'app se lo concede da sola (chiave di piattaforma), come il launcher
        try {
            String perm = "android.car.permission.CAR_SPEED";
            if (ctx.checkSelfPermission(perm) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                android.content.pm.PackageManager pm = ctx.getPackageManager();
                pm.getClass().getMethod("grantRuntimePermission", String.class, String.class, android.os.UserHandle.class)
                        .invoke(pm, ctx.getPackageName(), perm, android.os.Process.myUserHandle());
            }
        } catch (Throwable ignored) {
        }
        adapter.start();
        new android.os.Handler(android.os.Looper.getMainLooper()).post(this::connect);
    }

    private void connect() {
        if (car != null) return;
        try {
            Class<?> carCls = Class.forName("android.car.Car");
            car = carCls.getMethod("createCar", Context.class, ServiceConnection.class).invoke(null, ctx, new ServiceConnection() {
                @Override
                public void onServiceConnected(ComponentName n, IBinder b) {
                    unsupported.clear();
                    ignitionSource = IGN_UNKNOWN;   // dopo un nuovo collegamento si riprova da capo
                    ignitionMisses = 0;
                    bms = manager("bms");
                    aad = manager("advanced_assisted_driving");
                    info = manager("info");
                    hvac = manager("hvac");
                    sensor = manager("sensor");
                    prop = manager("property");
                    state = bms != null ? "collegato" : "manager bms assente";
                    if (disconnects > 0) Store.event(ctx, "CarService ricollegato (" + state + ")");
                    listenPerKm();
                }

                @Override
                public void onServiceDisconnected(ComponentName n) {
                    bms = aad = info = hvac = sensor = prop = null;
                    perKmListen = "scollegato";
                    state = "scollegato";
                    disconnects++;
                    // 0.2.6: prima car restava e read() non si ricollegava più (ricollega solo con car == null).
                    // Si chiude il vecchio collegamento e read() ne apre uno nuovo entro 15 s.
                    Object old = car;
                    car = null;
                    lastTry = 0;
                    try {
                        if (old != null) old.getClass().getMethod("disconnect").invoke(old);
                    } catch (Throwable ignored) {
                    }
                    Store.event(ctx, "CarService scollegato · ricollegamento automatico");
                }
            });
            carCls.getMethod("connect").invoke(car);
            state = "connessione…";
        } catch (Throwable e) {
            car = null;
            state = "android.car non disponibile (" + e.getClass().getSimpleName() + ")";
        }
    }

    // ---- 0.2.3 (issue #2): consumo al km con l'avviso di CarService ---------------------------------------------------
    // Il valore è valido solo un attimo, quando l'auto ne calcola uno nuovo: con una lettura ogni 2 s (o meno spesso) si
    // può perdere. Come EvCharge, che riceve ogni cambio (CarBMSManager.registerCallback) e in quel momento guarda la
    // validità, qui ci si iscrive ai soli due cambi che servono (CarPropertyManager.registerListener, rate 0 = a ogni
    // cambio). Solo lettura: nessun comando.

    /** Valori validi arrivati con l'avviso, in attesa della prossima lettura (al massimo 10). */
    private final java.util.ArrayDeque<Float> perKmQueue = new java.util.ArrayDeque<>();
    private volatile String perKmListen = "non provato";
    /** Ultimi consumo e validità noti (dagli avvisi e dalle letture): nel listener niente chiamate al servizio. */
    private volatile float evPerKm = Float.NaN;
    private volatile int evPerKmV = -1;
    private final java.util.concurrent.atomic.AtomicInteger evCount = new java.util.concurrent.atomic.AtomicInteger(),
            evQueued = new java.util.concurrent.atomic.AtomicInteger();

    /** Stato dell'avviso per i log (verifica.consumo): iscrizione e quanti avvisi sono arrivati. */
    String perKmListenState() {
        return perKmListen + " · avvisi " + evCount.get() + ", valori validi " + evQueued.get();
    }

    private void listenPerKm() {
        Object pm = prop;
        if (pm == null) {
            perKmListen = "non disponibile (manager property assente)";
            Store.event(ctx, "consumo: avviso di CarService " + perKmListen);
            return;
        }
        Object l;
        Method reg;
        try {
            Class<?> li = Class.forName("android.car.hardware.property.CarPropertyManager$CarPropertyEventListener");
            l = java.lang.reflect.Proxy.newProxyInstance(li.getClassLoader(), new Class<?>[]{li}, (p, m, a) -> {
                switch (m.getName()) {
                    case "onChangeEvent":
                        if (a != null && a.length == 1) onPerKmEvent(a[0]);
                        return null;
                    case "hashCode":
                        return System.identityHashCode(p);
                    case "equals":
                        return a != null && a.length == 1 && p == a[0];
                    case "toString":
                        return "mg4energia.consumo";
                    default:
                        // un metodo in più del firmware: valore neutro del tipo giusto (mai null per un primitivo)
                        Class<?> r = m.getReturnType();
                        if (r == boolean.class) return false;
                        if (r == int.class || r == long.class || r == float.class || r == double.class
                                || r == short.class || r == byte.class || r == char.class) return 0;
                        return null;
                }
            });
            reg = pm.getClass().getMethod("registerListener", li, int.class, float.class);
        } catch (Throwable e) {
            Throwable c = e.getCause() != null ? e.getCause() : e;
            perKmListen = "non disponibile (" + c.getClass().getSimpleName() + ")";
            Store.event(ctx, "consumo: avviso di CarService " + perKmListen);
            return;
        }
        perKmListen = "consumo " + register(reg, pm, l, PER_KM) + ", validità " + register(reg, pm, l, PER_KM_V);
        Store.event(ctx, "consumo: avviso di CarService " + perKmListen);
    }

    /** Iscrizione a una proprietà (rate 0 = a ogni cambio): «sì», «no» o il motivo dell'errore. */
    private static String register(Method reg, Object pm, Object l, int id) {
        try {
            Object r = reg.invoke(pm, l, id, 0f);
            return Boolean.FALSE.equals(r) ? "no" : "sì";
        } catch (Throwable e) {
            Throwable c = e.getCause() != null ? e.getCause() : e;
            return "errore " + c.getClass().getSimpleName();
        }
    }

    /**
     * Un cambio del consumo o della sua validità (sul thread di CarService: niente chiamate al servizio qui). Si usa il
     * valore portato dall'avviso: se in quel momento consumo e validità sono buoni, il consumo va in coda (come EvCharge).
     */
    private void onPerKmEvent(Object value) {
        try {
            int id = (Integer) value.getClass().getMethod("getPropertyId").invoke(value);
            if (id != PER_KM && id != PER_KM_V) return;
            Object v = value.getClass().getMethod("getValue").invoke(value);
            evCount.incrementAndGet();
            if (id == PER_KM && v instanceof Float) evPerKm = (Float) v;
            else if (id == PER_KM_V && v instanceof Integer) evPerKmV = (Integer) v;
            else return;
            float pk = evPerKm;
            if (evPerKmV != 0 || !Consumo.buono(pk)) return;
            evQueued.incrementAndGet();
            synchronized (perKmQueue) {
                if (perKmQueue.size() >= 10) perKmQueue.pollFirst();
                perKmQueue.addLast(pk);
            }
        } catch (Throwable ignored) {
            // un avviso non leggibile si perde: resta la lettura normale
        }
    }

    private float[] drainPerKm() {
        synchronized (perKmQueue) {
            if (perKmQueue.isEmpty()) return null;
            float[] out = new float[perKmQueue.size()];
            int k = 0;
            for (Float x : perKmQueue) out[k++] = x;
            perKmQueue.clear();
            return out;
        }
    }

    private Object manager(String name) {
        try {
            return car.getClass().getMethod("getCarManager", String.class).invoke(car, name);
        } catch (Throwable e) {
            return null;
        }
    }

    // ---- letture ---------------------------------------------------------------------------------------------------

    /** Proprietà di un manager SAIC (bms, aad): getProperty(Class, id, 0), oppure getGlobalProperty(Class, id). */
    private Object get(Stato s, Object m, Class<?> type, int id, String what) {
        if (m == null || unsupported.contains(id)) return null;
        try {
            Object v;
            try {
                Method g = m.getClass().getMethod("getProperty", Class.class, int.class, int.class);
                v = g.invoke(m, type, id, 0);
            } catch (NoSuchMethodException e) {
                v = m.getClass().getMethod("getGlobalProperty", Class.class, int.class).invoke(m, type, id);
            }
            if (v == null) unsupported.add(id);
            return v;
        } catch (Throwable e) {
            Throwable c = e.getCause() != null ? e.getCause() : e;
            if (c instanceof NullPointerException || c instanceof IllegalArgumentException) unsupported.add(id);
            if (s != null) s.errors.put(what, c.getClass().getSimpleName());
            return null;
        }
    }

    private int i(Stato s, Object m, int id, String what) {
        Object v = get(s, m, Integer.class, id, what);
        return v instanceof Integer ? (Integer) v : -1;
    }

    private float f(Stato s, Object m, int id, String what) {
        Object v = get(s, m, Float.class, id, what);
        return v instanceof Float ? (Float) v : Float.NaN;
    }

    /** Validità booleana (famiglia 0x2120f4xx): true = NON valido, come EvCharge. */
    private boolean validB(Stato s, int id, String what) {
        Object v = get(s, bms, Boolean.class, id, what);
        return v instanceof Boolean && !(Boolean) v;
    }

    /** Validità intera: 0 = valido. */
    private boolean validI(Stato s, int id, String what) {
        return i(s, bms, id, what) == 0;
    }

    private int infoByte(int id) {
        Object m = info;
        if (m == null) return -1;
        try {
            byte[] b = (byte[]) m.getClass().getMethod("getByteProperty", int.class).invoke(m, id);
            return b == null || b.length == 0 ? -1 : b[b.length - 1];   // come EvCharge: l'ultimo byte
        } catch (Throwable e) {
            return -1;
        }
    }

    @Override
    public Stato read() {
        Stato s = new Stato();
        s.at = System.currentTimeMillis();
        if (bms == null) {
            s.errors.put("servizio", "CarService " + state);
            long now = android.os.SystemClock.elapsedRealtime();
            if (car == null && now - lastTry > 15_000) {
                lastTry = now;
                new android.os.Handler(android.os.Looper.getMainLooper()).post(this::connect);
            }
            return s;
        }
        s.connected = true;
        float soc = f(s, bms, PACK_SOC, "percentuale");
        if (validB(s, PACK_SOC_V, "percentuale.validità")) s.soc = soc;
        int r = i(s, bms, VEH_RNG, "autonomia");
        if (validB(s, VEH_RNG_V, "autonomia.validità")) s.range = r;
        int rl = i(s, bms, ESTD_RNG, "autonomia al limite");
        if (validB(s, ESTD_RNG_V, "autonomia al limite.validità")) s.rangeAtLimit = rl;
        int rm = i(s, bms, RMNNG, "tempo che manca");
        if (validB(s, RMNNG_V, "tempo che manca.validità")) s.remainMin = rm;
        float v = f(s, bms, PACK_VOL, "tensione");
        if (validI(s, PACK_VOL_V, "tensione.validità")) s.packV = v;
        float a = f(s, bms, PACK_CRNT, "corrente");
        if (validB(s, PACK_CRNT_V, "corrente.validità")) s.packA = a;
        s.status = i(s, bms, CHRG_STS, "stato ricarica");
        s.stopReason = i(s, bms, SP_RSN, "motivo interruzione");
        s.currentCode = i(s, bms, CRNT, "corrente AC");
        s.limitCode = i(s, bms, TRGT_SOC, "limite di ricarica");
        s.ctrl = i(s, bms, CTRL, "avvio ricarica");
        s.lock = i(s, bms, LOCK, "blocco presa");
        s.door = i(s, bms, DOOR, "sportello");
        s.resCtrl = i(s, bms, RES, "programmata");
        s.resStH = i(s, bms, RES_ST_H, "programmata.inizio");
        s.resStM = i(s, bms, RES_ST_M, "programmata.inizio");
        s.resSpH = i(s, bms, RES_SP_H, "programmata.fine");
        s.resSpM = i(s, bms, RES_SP_M, "programmata.fine");
        s.resPile = i(s, bms, PILE, "programmata.caricatori");
        s.heat = i(s, bms, HEAT, "riscaldamento batteria");
        s.v2x = i(s, bms, V2X, "V2L");
        s.v2xLimitCode = i(s, bms, V2X_SP_SOC, "V2L.soglia");
        s.v2xResult = i(s, bms, V2X_RESULT, "V2L.esito");
        int dt = i(s, bms, DIS_TIME, "V2L.tempo");
        if (validI(s, DIS_TIME_V, "V2L.tempo.validità")) s.dischMin = dt;
        int dr = i(s, bms, DIS_RNG, "V2L.autonomia");
        if (validI(s, DIS_RNG_V, "V2L.autonomia.validità")) s.dischRange = dr;
        // 0.2.4: si tengono anche gli oggetti come arrivano (tipo compreso) per consumo.grezzo; il resto è come prima
        Object pkO = get(s, bms, Float.class, PER_KM, "consumo medio");
        Object pkvO = get(s, bms, Integer.class, PER_KM_V, "consumo medio.validità");
        float pk = pkO instanceof Float ? (Float) pkO : Float.NaN;
        int pkv = pkvO instanceof Integer ? (Integer) pkvO : -1;
        s.perKmObj = pkO;
        s.perKmVObj = pkvO;
        s.perKmRaw = pk;
        s.perKmValid = pkv < 0 ? null : pkv == 0;
        if (pkv == 0 && pk > 0) s.perKm = pk;
        s.perKmEvents = drainPerKm();
        if (!Float.isNaN(pk)) evPerKm = pk;      // punto di partenza per gli avvisi
        if (pkv >= 0) evPerKmV = pkv;
        s.distUnit = i(s, bms, DIST_UNIT, "unità");

        // 0.2.6 (segnalazione SWI132 R25): come EvCharge (e0.k(): auto MY24 = SWI132) si legge la seconda serie di ID; la
        // prima risponde lo stesso (0 o numeri vecchi), quindi «la prima se non è NaN» sceglieva sempre quella sbagliata.
        boolean second = Model.SWI132.equals(Model.get(ctx));
        s.consumiSerie = second ? 2 : 1;
        s.totStart = pick(s, TOT_START, TOT_START_2, second);
        s.totCharge = pick(s, TOT_CHARGE, TOT_CHARGE_2, second);
        s.accStart = pick(s, ACC_START, ACC_START_2, second);
        s.accCharge = pick(s, ACC_CHARGE, ACC_CHARGE_2, second);
        if (second) {   // MY24: clima (ATC) e accessori (ACCRY) sono due voci; qui «Clima e accessori» è la somma
            s.accStart = plus(s.accStart, f(s, aad, ACCRY_START_2, "consumi"));
            s.accCharge = plus(s.accCharge, f(s, aad, ACCRY_CHARGE_2, "consumi"));
        }
        s.regenStart = pick(s, REGEN_START, REGEN_START_2, second);
        s.regenCharge = pick(s, REGEN_CHARGE, REGEN_CHARGE_2, second);
        // per verifica.statistiche: i valori dell'altra serie, per confronto (al massimo una volta al minuto)
        long nowA = android.os.SystemClock.elapsedRealtime();
        if (altra != null && nowA - altraAt < 60_000) s.consumiAltra = altra;
        else altraAt = nowA;
        if (s.consumiAltra == null) altra = s.consumiAltra = String.format(java.util.Locale.US, "tot %s/%s · clima %s/%s · recupero %s/%s",
                v(f(s, aad, second ? TOT_START : TOT_START_2, "consumi.altra")), v(f(s, aad, second ? TOT_CHARGE : TOT_CHARGE_2, "consumi.altra")),
                v(f(s, aad, second ? ACC_START : ACC_START_2, "consumi.altra")), v(f(s, aad, second ? ACC_CHARGE : ACC_CHARGE_2, "consumi.altra")),
                v(f(s, aad, second ? REGEN_START : REGEN_START_2, "consumi.altra")), v(f(s, aad, second ? REGEN_CHARGE : REGEN_CHARGE_2, "consumi.altra")));
        s.regenKmStart = f(s, aad, REGEN_KM_START, "consumi.recupero");
        s.regenKmCharge = f(s, aad, REGEN_KM_CHARGE, "consumi.recupero");

        // V2L presente: byte del caricatore = 0 (come EvCharge w0); limite modificabile: batteria 7 o 9 (E0)
        int charger = infoByte(INFO_CHARGER);
        s.v2lPresent = charger < 0 ? null : charger == 0;
        int battery = infoByte(INFO_BATTERY);
        s.limitSettable = battery < 0 ? null : battery == 7 || battery == 9;

        readOutside(s);
        readIgnition(s);
        readSpeed(s);
        readOdo(s);
        readGear(s);
        studio(s);
        return s;
    }

    // ---- 0.2.7: contachilometri per i viaggi e studio delle proprietà di consumo (sola lettura) --------------------

    /** Contachilometri standard di Android (PERF_ODOMETER, km), dallo stesso manager della velocità. */
    static final int PERF_ODOMETER = 291504644;
    private volatile boolean odoFailed;

    private void readOdo(Stato s) {
        Object m = prop;
        if (m == null || odoFailed) return;
        try {
            Object v = m.getClass().getMethod("getFloatProperty", int.class, int.class).invoke(m, PERF_ODOMETER, 0);
            if (v instanceof Float && (Float) v > 0) s.odoKm = (Float) v;
        } catch (Throwable e) {
            odoFailed = true;   // un tentativo per accensione: niente errori a ogni lettura
            Store.event(ctx, "contachilometri: non disponibile (" + cause(e) + ") · km dei viaggi dalla velocità");
        }
    }

    private int studioReads;

    /** Intero per lo studio: NaN se non si legge (i() darebbe −1, che si confonde con un valore). */
    private float iv(Object m, int id) {
        Object v = get(null, m, Integer.class, id, "studio");
        return v instanceof Integer ? (float) (Integer) v : Float.NaN;
    }

    /**
     * Proprietà del CarService che l'app Energia originale e il quadro usano per i consumi, lette in sola lettura alla
     * terza lettura e poi ogni 300 letture (circa 10 minuti in marcia): valore, tipo e se cambia (StudioConsumi).
     */
    private void studio(Stato s) {
        studioReads++;
        if (studioReads != 3 && studioReads % 300 != 0) return;
        StudioConsumi.prova("CRNT_AVG_ELEC_CSUMP", f(null, bms, 560002075, "studio"));
        StudioConsumi.prova("BAT_ELEC_ENRG_AVG_RATE", f(null, bms, 560002081, "studio"));
        StudioConsumi.prova("VEH_ACTU_ELEC_CSUMP", f(null, bms, 560002127, "studio"));
        StudioConsumi.prova("VEH_ACTU_ELEC_CSUMP_V", iv(bms, 557904976));
        StudioConsumi.prova("VEH_CLTC_ELEC_CSUMP", f(null, bms, 560002125, "studio"));
        StudioConsumi.prova("VEH_CLTC_ELEC_CSUMP_V", iv(bms, 557904974));
        StudioConsumi.prova("BMS_ODO_FCT", iv(bms, 557904967));
        StudioConsumi.prova("BMS_ODO_FCTV", iv(bms, 557904968));
        StudioConsumi.prova("VEHICLE_SPEED_AVG", iv(aad, 557883870));
        StudioConsumi.prova("VEHICLE_SPEED_AVG_V", iv(aad, 557883869));
        StudioConsumi.prova("TOTAL_MILEAGE", iv(sensor, 557847910));
        StudioConsumi.prova("DISTANCE_ROLLING_COUNT_AVERAGE_DRIVEN", f(null, sensor, 559945126, "studio"));
        StudioConsumi.prova("PERF_ODOMETER", s.odoKm);
        StudioConsumi.prova("TOTAL_AFT_ST (serie 1/2)", s.totStart);
        StudioConsumi.prova("ACC_AFT_ST (serie 1/2)", s.accStart);
        StudioConsumi.prova("RGEN_AFT_ST (serie 1/2)", s.regenStart);
        if (studioReads == 3) Store.event(ctx, "studio.consumi: " + StudioConsumi.riga(Model.get(ctx)));
    }

    /** ID della serie scelta (second = seconda serie, come EvCharge sulle MY24); l'altra solo se questa non si legge. */
    private float pick(Stato s, int id, int alt, boolean second) {
        float v = f(s, aad, second ? alt : id, "consumi");
        if (Float.isNaN(v)) v = f(s, aad, second ? id : alt, "consumi");
        return v;
    }

    private static float plus(float a, float b) {
        return Float.isNaN(a) ? b : Float.isNaN(b) ? a : a + b;
    }

    private static String v(float x) {
        return Float.isNaN(x) ? "--" : String.format(java.util.Locale.US, "%.0f", x);
    }

    int disconnects() {
        return disconnects;
    }

    private void readOutside(Stato s) {
        Object m = hvac;
        if (m == null) return;
        try {
            Object v = m.getClass().getMethod("getFloatProperty", int.class, int.class).invoke(m, HVAC_OUTSIDE, 0);
            if (v instanceof Float && (Float) v > -100 && (Float) v < 100) s.outside = (Float) v;
        } catch (Throwable ignored) {
        }
    }

    /**
     * Stato di accensione (2 = quadro acceso, come EvCharge). Sulle SWI69 il sensore 289412477 a volte lancia
     * un'eccezione (log del 30/11: InvocationTargetException): si prova allora la stessa proprietà dal CarPropertyManager,
     * poi READY del caradapter (che dice solo "acceso", mai "spento"). Se nessuna fonte risponde l'accensione resta
     * "non disponibile" (canCommand null): non è un errore e non blocca i comandi. La causa si scrive una volta nel log.
     */
    private void readIgnition(Stato s) {
        if (ignitionSource == IGN_NONE) return;
        String why = null;
        Object m = sensor;
        if (m != null && (ignitionSource == IGN_UNKNOWN || ignitionSource == IGN_SENSOR)) {
            try {
                Object ev = m.getClass().getMethod("getLatestSensorEvent", int.class).invoke(m, SENSOR_IGNITION);
                if (ev != null) {
                    int[] iv = (int[]) ev.getClass().getField("intValues").get(ev);
                    if (iv != null && iv.length > 0) {
                        s.canCommand = iv[0] == 2;
                        ignitionFound(IGN_SENSOR, "sensore " + SENSOR_IGNITION);
                        return;
                    }
                }
            } catch (Throwable e) {
                why = "sensore: " + cause(e);
            }
        }
        Object p = prop;
        if (p != null && (ignitionSource == IGN_UNKNOWN || ignitionSource == IGN_PROPERTY)) {
            try {
                Object v = p.getClass().getMethod("getIntProperty", int.class, int.class).invoke(p, SENSOR_IGNITION, 0);
                if (v instanceof Integer) {
                    s.canCommand = (Integer) v == 2;
                    ignitionFound(IGN_PROPERTY, "proprietà " + SENSOR_IGNITION);
                    return;
                }
            } catch (Throwable e) {
                why = (why == null ? "" : why + " · ") + "proprietà: " + cause(e);
            }
        }
        if (ignitionSource == IGN_UNKNOWN || ignitionSource == IGN_READY) {
            try {
                IBinder st = carState;
                if (st != null && st.isBinderAlive()) {
                    Boolean ready = Rpc.call(st, STATE, ST_IS_READY, Rpc.NONE, q -> q.readInt() != 0);
                    if (ready != null) {
                        if (ready) s.canCommand = true;   // READY = acceso; non READY non vuol dire spento
                        ignitionFound(IGN_READY, "READY del caradapter");
                        return;
                    }
                }
            } catch (Throwable e) {
                why = (why == null ? "" : why + " · ") + "READY: " + cause(e);
            }
        }
        if (ignitionSource == IGN_UNKNOWN && ++ignitionMisses >= 3) {   // tre giri senza nessuna fonte
            ignitionSource = IGN_NONE;
            Store.event(ctx, "accensione: non disponibile su questo software (" + (why == null ? "nessuna risposta" : why) + ")");
        }
    }

    private static final int IGN_UNKNOWN = 0, IGN_SENSOR = 1, IGN_PROPERTY = 2, IGN_READY = 3, IGN_NONE = 4;
    private volatile int ignitionSource = IGN_UNKNOWN;
    private volatile int ignitionMisses;

    private void ignitionFound(int src, String what) {
        if (ignitionSource == src) return;
        ignitionSource = src;
        Store.event(ctx, "accensione: letta da " + what);
    }

    private static String cause(Throwable e) {
        Throwable c = e.getCause() != null ? e.getCause() : e;
        return c.getClass().getSimpleName() + (c.getMessage() == null ? "" : " " + c.getMessage());
    }

    private void readSpeed(Stato s) {
        Object m = prop;
        if (m == null) return;
        try {
            Object v = m.getClass().getMethod("getFloatProperty", int.class, int.class).invoke(m, PERF_VEHICLE_SPEED, 0);
            if (v instanceof Float) s.speedKmh = Math.abs((Float) v) * 3.6f;
        } catch (Throwable e) {
            s.errors.put("velocità", (e.getCause() != null ? e.getCause() : e).getClass().getSimpleName());
        }
    }

    private void readGear(Stato s) {
        try {
            IBinder st = carState;
            if (st == null || !st.isBinderAlive()) {
                IBinder h = adapter.binder();
                if (h == null) return;
                st = Rpc.callBinder(h, ADAPTER_HUB, HUB_QUERY_CLIENT, p -> p.writeInt(BIND_STATE));
                carState = st;
            }
            if (st == null) return;
            Boolean ok = Rpc.call(st, STATE, ST_READY, Rpc.NONE, p -> p.readInt() != 0);
            if (ok == null || !ok) return;
            int g = Rpc.callInt(st, STATE, ST_GEAR);
            if (g >= 0 && g <= 11) {
                s.gear = g;
                s.gearKnown = true;
                s.parked = g == GEAR_P;
            }
        } catch (Throwable e) {
            carState = null;
            s.errors.put("marcia", e.getClass().getSimpleName());
        }
    }

    // ---- comandi ----------------------------------------------------------------------------------------------------

    @Override
    public String send(Cmd cmd, int a, int b) {
        Object m = bms;
        if (m == null) return "CarService " + state;
        try {
            switch (cmd) {
                case LIMIT:
                    set(m, TRGT_SOC, a);
                    break;
                case CURRENT:
                    set(m, CRNT, a);
                    break;
                case CHARGE:
                    set(m, CTRL, a);
                    break;
                case SCHEDULE:
                    set(m, RES, a);
                    break;
                case SCHEDULE_START:
                    set(m, RES_ST_H, a);
                    set(m, RES_ST_M, b);
                    reapplySchedule(m);
                    break;
                case SCHEDULE_STOP:
                    set(m, RES_SP_H, a);
                    set(m, RES_SP_M, b);
                    reapplySchedule(m);
                    break;
                case HEAT:
                    set(m, HEAT, a);
                    break;
                case V2L:
                    set(m, V2X, a);
                    break;
                case V2L_LIMIT:
                    set(m, V2X_SP_SOC, a);
                    break;
                case UNLOCK:
                    set(m, LOCK, a);   // 0.2.6: ELEC_CLCK_CTRL, come EvCharge j1()
                    break;
                default:
                    return "comando sconosciuto";
            }
            return null;
        } catch (Throwable e) {
            Throwable c = e.getCause() != null ? e.getCause() : e;
            return c.getClass().getSimpleName() + (c.getMessage() == null ? "" : " " + c.getMessage());
        }
    }

    /** Come EvCharge (ChargeManager a1/b1): 50 ms dopo gli orari si rimanda lo stato della programmazione letto. */
    private void reapplySchedule(Object m) throws Exception {
        android.os.SystemClock.sleep(50);
        int cur = i(null, m, RES, "programmata");
        if (cur >= 1 && cur <= 3) set(m, RES, cur);
    }

    private static void set(Object m, int id, int v) throws Exception {
        try {
            m.getClass().getMethod("setProperty", Class.class, int.class, int.class, Object.class).invoke(m, Integer.class, id, 0, v);
        } catch (NoSuchMethodException e) {
            m.getClass().getMethod("setGlobalProperty", Class.class, int.class, Object.class).invoke(m, Integer.class, id, v);
        }
    }

    /** Per il controllo funzioni: uno stato del collegamento leggibile. */
    String carState() {
        return state;
    }
}
