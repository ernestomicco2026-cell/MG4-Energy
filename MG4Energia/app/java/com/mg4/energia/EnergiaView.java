package com.mg4.energia;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.widget.FrameLayout;

import com.mg4.energia.Backend.Cmd;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * Schermata di MG4 Energia (1920×720): barra laterale con le schede Ricarica, Programma, Consumi, V2L, Impostazioni,
 * come le bozze approvate. Disegnata a mano su Canvas (come il launcher); i tocchi passano da "zone" registrate durante
 * il disegno. Ogni comando: controllo dello stato, conferma, invio con ricontrollo e rilettura ({@link Comandi}).
 */
final class EnergiaView extends FrameLayout {
    interface Host {
        void openOriginal();
    }

    static final int W = 1920, H = 720;
    private static final float CL = 252, CR = 1896, CT = 24, CB = 696;
    static final int TAB_CHARGE = 0, TAB_SCHEDULE = 1, TAB_CONSUMPTION = 2, TAB_V2L = 3, TAB_SETTINGS = 4;
    private static final String[] ICONS = {"bolt", "clock", "chart", "plug", "gear"};
    private static final int[] TAB_NAMES = {R.string.tab_charge, R.string.tab_schedule, R.string.tab_consumption, R.string.tab_v2l, R.string.tab_settings};

    // zone toccabili
    private static final int Z_TAB = 1, Z_LIMIT = 2, Z_CURRENT = 3, Z_CHARGE = 4, Z_SCHED = 5, Z_START_T = 6, Z_STOP_T = 7,
            Z_CONTINUE = 8,  Z_HEAT = 10, Z_SINCE = 11, Z_V2L = 12, Z_V2L_LIMIT = 13, Z_THEME = 14, Z_REPLACE = 15,
            Z_ANIM = 16, Z_COLOR = 17, Z_LANG = 18, Z_ORIGINAL = 19, Z_CHECK = 20, Z_LOG = 21, Z_UPDATE = 22,
            Z_DLG_OK = 30, Z_DLG_CANCEL = 31, Z_T_UP_H = 32, Z_T_DN_H = 33, Z_T_UP_M = 34, Z_T_DN_M = 35, Z_BLOCK = 36,
            Z_DIAG_TEST = 40, Z_DIAG_CLOSE = 41;

    private static final class Zone {
        final RectF r;
        final int id, arg;
        final float min, max, lo, hi;   // per le barre: pixel e valori

        Zone(float l, float t, float rt, float b, int id, int arg) {
            this(l, t, rt, b, id, arg, 0, 0, 0, 0);
        }

        Zone(float l, float t, float rt, float b, int id, int arg, float lo, float hi, float min, float max) {
            r = new RectF(l, t, rt, b);
            this.id = id;
            this.arg = arg;
            this.lo = lo;
            this.hi = hi;
            this.min = min;
            this.max = max;
        }
    }

    private final Context ctx;
    private final Host host;
    private Ui ui;
    private Stato st = new Stato();
    private int tab = TAB_CHARGE;
    private final List<Zone> zones = new ArrayList<>();
    private float scale = 1, offX, offY;
    final ChargeAnimView anim;
    private Bitmap still;
    private String stillKey = "";

    // dialogo di conferma
    private String dlgTitle;
    private String dlgText;
    private Runnable dlgOk;
    // editor dell'orario (0 = chiuso, 1 = inizio, 2 = fine)
    private int timeEdit, editH, editM;
    // messaggio in basso
    private String banner;
    private long bannerUntil;
    // barra trascinata
    private Zone drag;
    private int dragValue = -1;
    private Zone down;
    private boolean sinceStart = true;
    // finestra dell'autodiagnosi (0 = diagnosi, 1 = prova dei comandi)
    private boolean diagOpen;
    private int diagView;
    private boolean dlgTall;
    private String updText;
    private Updater.Release updRelease;

    EnergiaView(Context c, Host host) {
        super(c);
        ctx = c;
        this.host = host;
        setWillNotDraw(false);
        anim = new ChargeAnimView(c);
        addView(anim);
        anim.onEdge = this::invalidate;   // il riquadro sotto prende il colore del bordo delle clip
        Ui.res = c.getApplicationContext();
        ui = new Ui(Tema.isDay(c));
        Updater.get(c).setListener((text, r, busy) -> {
            updText = text;
            if (r != null) updRelease = r;
            invalidate();
        });
    }

    /**
     * Versione nuova trovata dal controllo automatico: avviso con Aggiorna / Annulla, una volta per versione e non sopra
     * l'autodiagnosi, un dialogo o un comando in corso.
     */
    void offerUpdate() {
        Updater u = Updater.get(ctx);
        Updater.Release r = u.last();
        if (r == null || !r.newer || r.apk.isEmpty() || u.busy()) return;
        updRelease = r;
        invalidate();
        if (r.version.equals(Store.updateOffered(ctx)) || diagOpen || dlgTitle != null || timeEdit != 0
                || Comandi.busy() || Autodiagnosi.busy()) return;
        Store.setUpdateOffered(ctx, r.version);
        Store.event(ctx, "aggiornamenti: proposta la " + r.version);
        confirm(L.f(R.string.u_q_title, r.version), L.s(R.string.u_q_text), () -> {
            if (st.moving()) showBanner(L.s(R.string.c_err_moving));
            else u.install(r);
        });
    }

    /** Apre la finestra dell'autodiagnosi (primo avvio o dalle impostazioni). */
    void openDiag() {
        diagOpen = true;
        diagView = 0;
        invalidate();
    }

    /** Back: chiude prima il dialogo, poi la finestra dell'autodiagnosi. True se ha chiuso qualcosa. */
    boolean closeOverlay() {
        if (dlgTitle != null || timeEdit != 0) {
            dlgTitle = null;
            dlgOk = null;
            timeEdit = 0;
            invalidate();
            return true;
        }
        if (diagOpen) {
            diagOpen = false;
            invalidate();
            return true;
        }
        return false;
    }

    void setTab(int t) {
        if (t >= TAB_CHARGE && t <= TAB_SETTINGS) tab = t;
        requestLayout();
        invalidate();
    }

    int tab() {
        return tab;
    }

    void setDay(boolean day) {
        if (ui.day != day) {
            ui = new Ui(day);
            stillKey = "";
            invalidate();
        }
    }

    boolean day() {
        return ui.day;
    }

    void onState(Stato s) {
        st = s;
        if (tab == TAB_V2L && !v2lTab()) tab = TAB_CHARGE;
        updateAnim();
        invalidate();
    }

    private String shownColor;
    private int stillEdge;

    /** Il colore dell'auto è cambiato (nel launcher): scarica il pacchetto e ridisegna. */
    void checkColor() {
        String c = Store.color(ctx);
        if (c.equals(shownColor)) return;
        if (shownColor != null) Store.event(ctx, "colore dell'auto: " + c + (Store.launcherColor(ctx) != null ? " (dal launcher)" : ""));
        shownColor = c;
        ChargePack.ensure(ctx, c, false);
        stillKey = "";
        updateAnim();
        invalidate();
    }

    /** Animazione solo nella scheda Ricarica, con il pacchetto pronto e l'auto ferma. */
    void updateAnim() {
        String color = Store.color(ctx);
        ChargeAnimView.Source src = (d, ph) -> ChargePack.clip(ctx, color, d, ph);
        String why = "";
        if (!Store.animation(ctx)) why = "spenta nelle impostazioni";
        else if (tab != TAB_CHARGE) why = "scheda chiusa";
        else if (!ChargePack.complete(ctx, color)) why = "pacchetto assente";
        else if (st.moving()) why = "in movimento";
        anim.update(src, ui.day, st.plugged(), st.done(), why);
    }

    void pauseAnim() {
        anim.pause();
    }

    // ---- misure ------------------------------------------------------------------------------------------------------

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int w = r - l, h = b - t;
        scale = Math.min(w / (float) W, h / (float) H);
        offX = (w - W * scale) / 2;
        offY = (h - H * scale) / 2;
        // animazione nel pannello alto della scheda Ricarica
        int al = Math.round(offX + 556 * scale), at = Math.round(offY + 32 * scale);
        int ar = Math.round(offX + 1880 * scale), ab = Math.round(offY + 444 * scale);
        anim.layout(al, at, ar, ab);
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        super.onMeasure(wSpec, hSpec);
        int aw = Math.round(1324 * scaleFor(MeasureSpec.getSize(wSpec), MeasureSpec.getSize(hSpec)));
        int ah = Math.round(412 * scaleFor(MeasureSpec.getSize(wSpec), MeasureSpec.getSize(hSpec)));
        anim.measure(MeasureSpec.makeMeasureSpec(aw, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(ah, MeasureSpec.EXACTLY));
    }

    private static float scaleFor(int w, int h) {
        return w <= 0 || h <= 0 ? 1 : Math.min(w / (float) W, h / (float) H);
    }

    // ---- disegno -----------------------------------------------------------------------------------------------------

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.drawColor(ui.bg);
        canvas.save();
        canvas.translate(offX, offY);
        canvas.scale(scale, scale);
        ui.c = canvas;
        zones.clear();
        rail();
        switch (tab) {
            case TAB_CHARGE: charge(); break;
            case TAB_SCHEDULE: schedule(); break;
            case TAB_CONSUMPTION: consumption(); break;
            case TAB_V2L: v2l(); break;
            default: settings(); break;
        }
        canvas.restore();
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        canvas.save();
        canvas.translate(offX, offY);
        canvas.scale(scale, scale);
        ui.c = canvas;
        overlays();
        canvas.restore();
    }

    /** Scheda V2L: si nasconde se l'auto non ha il V2L o se l'autodiagnosi non è riuscita a leggerlo. */
    private boolean v2lTab() {
        return !Boolean.FALSE.equals(st.v2lPresent) && !Profilo.missing(ctx, Profilo.F_V2L);
    }

    private void rail() {
        ui.panel(24, 24, 228, 696);
        int n = 0;
        for (int i = 0; i < TAB_NAMES.length; i++) {
            if (i == TAB_V2L && !v2lTab()) continue;
            float top = 44 + n * 128;
            boolean on = i == tab;
            // come le sezioni delle impostazioni del launcher: icona in un quadrato arrotondato, scelta = riquadro chiaro
            if (on) {
                ui.rect(36, top, 216, top + 116, 22, ui.chip);
                ui.rect(32, top + 30, 36, top + 86, 2, ui.text);
            }
            ui.rect(100, top + 14, 152, top + 66, 14, on ? ui.text : ui.chip);
            ui.icon(ICONS[i], 126, top + 40, 30, on ? ui.panel : ui.text);
            String name = L.s(TAB_NAMES[i]);
            float size = 22;
            while (size > 16 && ui.width(name, size, Ui.REG) > 176) size -= 1;
            ui.textC(name, 126, top + 100, size, on ? ui.text : ui.sub, Ui.REG);
            zones.add(new Zone(36, top, 216, top + 116, Z_TAB, i));
            n++;
        }
    }

    /** Motivo generico per cui i comandi non si possono dare adesso (0 = si può): solo lo stato dell'auto. */
    private int blocked() {
        return Comandi.checkCar(st, Cmd.SCHEDULE, 1, 0);
    }

    /** Motivo per cui l'autodiagnosi spegne un comando su quest'auto (0 = nessuno). */
    private int prof(Cmd cmd) {
        if (Profilo.missing(ctx, Profilo.featureOf(cmd))) return R.string.c_err_not_available;
        if (Profilo.cmdFailed(ctx, cmd)) return R.string.c_err_test_failed;
        return 0;
    }

    // ---- 1. RICARICA -------------------------------------------------------------------------------------------------

    private void charge() {
        boolean animShown = anim.getVisibility() == VISIBLE && anim.getAlpha() > 0.99f;
        Bitmap stillB = Store.animation(ctx) && !animShown ? stillBitmap() : null;
        // riquadro dello stesso colore del bordo dei fotogrammi (sull'auto il video decodificato cambia di qualche tono)
        int edge = anim.getVisibility() == VISIBLE && anim.edgeColor() != 0 ? anim.edgeColor() : stillB != null ? stillEdge : 0;
        ui.panel(CL, CT, CR, 452, edge != 0 ? edge : ui.panel);
        if (Store.animation(ctx) && !animShown) {
            Bitmap b = stillB;
            if (b != null) {
                float k = Math.min(1324f / b.getWidth(), 412f / b.getHeight());
                float bw = b.getWidth() * k, bh = b.getHeight() * k;
                ui.bitmap(b, 1880 - bw, 32 + (412 - bh) / 2, bw, bh);
            } else if (ChargePack.busy()) {
                ui.textR(L.s(R.string.r_anim_loading), 1860, 420, 22, ui.sub, Ui.REG);
            }
        }
        // percentuale
        String soc = Float.isNaN(st.soc) ? "--" : String.valueOf(Math.round(st.soc));
        ui.text(soc, 292, 168, 132, ui.text, Ui.BOLD);
        ui.text("%", 292 + ui.width(soc, 132, Ui.BOLD) + 8, 168, 56, ui.text, Ui.BOLD);
        // stato
        String status = statusText(st.status);
        float sw = Math.max(210, ui.width(status, 26, Ui.BOLD) + 48);
        boolean active = st.charging();
        ui.rect(292, 196, 292 + sw, 240, 22, active ? ui.battery : ui.chip);
        ui.textC(status, 292 + sw / 2, 227, 26, active ? 0xFFFFFFFF : ui.text, Ui.BOLD);
        // riga 2: potenza in carica, altrimenti autonomia
        float kw = st.powerKw();
        if (active && !Float.isNaN(kw)) {
            ui.text(String.format(L.locale(), "%.1f kW", kw), 292, 312, 52, ui.text, Ui.BOLD);
            ui.text(L.s(R.string.r_power), 292, 348, 24, ui.sub, Ui.REG);
        } else {
            ui.text(st.range >= 0 ? st.range + " " + unit() : "--", 292, 312, 52, ui.text, Ui.BOLD);
            ui.text(L.s(R.string.r_range), 292, 348, 24, ui.sub, Ui.REG);
        }
        // riga 3: fine prevista / programmata / motivo di interruzione
        if (active && st.remainMin > 0) {
            Calendar c = Calendar.getInstance();
            c.add(Calendar.MINUTE, st.remainMin);
            String hm = String.format(Locale.ROOT, "%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE));
            float w = ui.text(hm, 292, 410, 40, ui.text, Ui.BOLD);
            ui.textFit(L.f(R.string.r_end, duration(st.remainMin)), 292 + w + 18, 410, 24, 520 - w, ui.sub, Ui.REG);
        } else if (st.status == 9 && st.resStH >= 0) {
            ui.textFit(L.f(R.string.p_next, hm(st.resStH, st.resStM)), 292, 410, 26, 560, ui.sub, Ui.REG);
        } else if ((st.status == 8 || st.status == 4) && st.stopReason > 0) {
            ui.textFit(reasonText(st.stopReason), 292, 410, 26, 560, ui.warm, Ui.MED);
        } else if (!st.plugged() && !st.discharging()) {
            ui.textFit(L.s(R.string.r_no_cable), 292, 410, 26, 560, ui.sub, Ui.REG);
        }

        int block = blocked();
        boolean can = block == 0;
        // limite di ricarica
        ui.panel(CL, 476, 1150, CB);
        ui.text(L.s(R.string.r_limit_title), 284, 524, 30, ui.text, Ui.BOLD);
        int limit = drag != null && drag.id == Z_LIMIT ? dragValue : Stato.limitPercent(st.limitCode);
        String sub = (st.range >= 0 ? st.range + " " + unit() : "--") + " · "
                + (st.rangeAtLimit >= 0 ? L.f(R.string.r_at_limit, st.rangeAtLimit + " " + unit()) : "");
        ui.textFit(limit > 0 ? sub : L.s(R.string.r_limit_unknown), 284, 560, 24, 830, ui.sub, Ui.REG);
        int limitWhy = block != 0 ? block : Boolean.FALSE.equals(st.limitSettable) ? R.string.c_err_limit_battery : prof(Cmd.LIMIT);
        boolean limitOk = limitWhy == 0;
        ui.slider(300, 612, 1100, 40, 100, st.soc, limit, ui.battery, 10, limit + " %", limitOk);
        zones.add(new Zone(276, 560, 1124, 680, Z_LIMIT, limitWhy, 300, 1100, 40, 100));

        // corrente AC e avvio/stop
        ui.panel(1174, 476, CR, CB);
        ui.text(L.s(R.string.r_current_title), 1206, 524, 30, ui.text, Ui.BOLD);
        String[] cur = {"6 A", "8 A", "16 A", L.s(R.string.r_current_max)};
        for (int i = 0; i < 4; i++) {
            ui.chip(cur[i], 1206 + i * 166, 548, 150, 56, st.currentCode == i + 1, can && prof(Cmd.CURRENT) == 0);
            zones.add(new Zone(1206 + i * 166, 548, 1356 + i * 166, 604, Z_CURRENT, i + 1));
        }
        boolean stop = st.charging() || st.ctrl == 1;
        boolean btn = can && prof(Cmd.CHARGE) == 0 && (stop || st.plugged() && !st.discharging());
        ui.button(L.s(stop ? R.string.r_stop : R.string.r_start), 1206, 624, 660, 56, true, btn);
        zones.add(new Zone(1206, 624, 1866, 680, Z_CHARGE, stop ? 2 : 1));
    }

    private Bitmap stillBitmap() {
        String color = Store.color(ctx);
        String key = color + (ui.day ? "g" : "n") + ChargePack.generation;
        if (!key.equals(stillKey)) {
            stillKey = key;
            still = ChargeAnimView.still((d, ph) -> ChargePack.clip(ctx, color, d, ph), ui.day);
            stillEdge = still == null ? 0 : ChargeAnimView.edgeOf(still);
        }
        return still;
    }

    // ---- 2. PROGRAMMA ------------------------------------------------------------------------------------------------

    private void schedule() {
        boolean can = blocked() == 0;
        boolean on = st.resCtrl == 1 || st.resCtrl == 3;
        boolean cont = st.resCtrl == 3;
        ui.panel(CL, CT, 1180, CB);
        ui.textFit(L.s(R.string.p_title), 284, 84, 34, 740, ui.text, Ui.BOLD);
        ui.textFit(L.s(R.string.p_sub), 284, 122, 24, 740, ui.sub, Ui.REG);
        ui.toggle(1060, 54, on, can && st.resCtrl >= 0 && prof(Cmd.SCHEDULE) == 0);
        zones.add(new Zone(1040, 40, 1164, 116, Z_SCHED, on ? 2 : 1));

        timeBox(284, 160, L.s(R.string.p_start), hm(st.resStH, st.resStM), on);
        zones.add(new Zone(284, 160, 664, 356, Z_START_T, 0));
        ui.textC("→", 716, 270, 56, ui.sub, Ui.REG);
        timeBox(776, 160, L.s(R.string.p_end), cont ? L.s(R.string.p_until_limit) : hm(st.resSpH, st.resSpM), on && !cont);
        zones.add(new Zone(776, 160, 1156, 356, Z_STOP_T, 0));

        ui.textFit(L.s(R.string.p_continue), 284, 410, 28, 740, on ? ui.text : ui.sub, Ui.MED);
        ui.textFit(L.s(R.string.p_continue_sub), 284, 446, 22, 740, ui.sub, Ui.REG);
        ui.toggle(1060, 394, cont, can && on && prof(Cmd.SCHEDULE) == 0);
        zones.add(new Zone(1040, 380, 1164, 456, Z_CONTINUE, cont ? 1 : 3));

        // caricatori: solo in lettura nella 0.1.0 (l'app Energia della SWI68 non lo cambia mai; il servizio accetta 1 e 2)
        ui.text(L.s(R.string.p_piles), 284, 528, 28, on ? ui.text : ui.sub, Ui.MED);
        ui.textFit(st.resPile == 2 ? L.s(R.string.p_mg) : st.resPile == 1 ? L.s(R.string.p_all) : "--", 284, 576, 28, 840, ui.sub, Ui.REG);
        if (st.status == 9 && st.resStH >= 0) ui.textFit(L.f(R.string.p_next, hm(st.resStH, st.resStM)), 284, 664, 22, 860, ui.sub, Ui.REG);

        // riscaldamento intelligente della batteria
        boolean heatOn = st.heat == 0;   // lettura: 0 = acceso
        ui.panel(1204, CT, CR, CB);
        ui.rect(1236, 56, 1864, 330, 24, ui.warmBg);
        ui.icon("heat", 1290, 124, ui.warm);
        ui.wrap(L.s(R.string.h_title), 1340, 112, 30, 380, 36, ui.text, Ui.BOLD);
        ui.toggle(1748, 96, heatOn, can && st.heat >= 0 && prof(Cmd.HEAT) == 0);
        zones.add(new Zone(1728, 80, 1852, 160, Z_HEAT, heatOn ? 2 : 1));
        ui.wrap(L.s(R.string.h_desc), 1268, 222, 23, 570, 32, ui.sub, Ui.REG);
        ui.text(L.s(R.string.h_outside), 1268, 392, 24, ui.sub, Ui.REG);
        ui.text(Float.isNaN(st.outside) ? "--" : String.format(L.locale(), "%.0f °C", st.outside), 1268, 446, 48, ui.text, Ui.BOLD);
        ui.text(L.s(R.string.h_state), 1560, 392, 24, ui.sub, Ui.REG);
        ui.text(st.heat < 0 ? "--" : L.s(heatOn ? R.string.h_on : R.string.h_off), 1560, 446, 48, heatOn ? ui.warm : ui.text, Ui.BOLD);
        ui.wrap(L.s(R.string.note_commands), 1268, 600, 22, 580, 32, ui.sub, Ui.REG);
    }

    private void timeBox(float l, float tp, String label, String time, boolean enabled) {
        ui.rect(l, tp, l + 380, tp + 196, 24, ui.chip);
        ui.text(label, l + 32, tp + 48, 24, ui.sub, Ui.REG);
        float size = time.length() > 5 ? 44 : 96;
        ui.textFit(time, l + 32, tp + 158, size, 320, enabled ? ui.text : ui.sub, Ui.BOLD);
    }

    // ---- 3. CONSUMI --------------------------------------------------------------------------------------------------

    private void consumption() {
        ui.panel(CL, CT, CR, 300);
        ui.chip(L.s(R.string.c_since_start), 284, 52, 300, 56, sinceStart, true);
        ui.chip(L.s(R.string.c_since_charge), 596, 52, 320, 56, !sinceStart, true);
        zones.add(new Zone(284, 52, 584, 108, Z_SINCE, 1));
        zones.add(new Zone(596, 52, 916, 108, Z_SINCE, 0));
        float tot = sinceStart ? st.totStart : st.totCharge;
        float acc = sinceStart ? st.accStart : st.accCharge;
        float regen = sinceStart ? st.regenStart : st.regenCharge;
        float regenKm = sinceStart ? st.regenKmStart : st.regenKmCharge;
        stat(284, L.s(R.string.c_avg), num(st.perKm), L.s(R.string.c_unit_per100));
        stat(680, L.s(R.string.c_total), num(tot), "kWh");
        stat(1060, L.s(R.string.c_acc), num(acc), "kWh");
        stat(1440, L.s(R.string.c_regen), num(regen), "kWh" + (Float.isNaN(regenKm) || regenKm <= 0 ? "" : " · +" + Math.round(regenKm) + " " + unit()));

        ui.panel(CL, 324, CR, CB);
        ui.text(L.s(R.string.c_trend), 284, 372, 30, ui.text, Ui.BOLD);
        ui.textR(L.s(R.string.c_unit_per100), 1852, 372, 22, ui.sub, Ui.REG);
        float[] v = st.history;
        if (v == null || v.length < 2) {
            ui.textC(L.s(R.string.c_none), (CL + CR) / 2, 530, 26, ui.sub, Ui.REG);
            return;
        }
        float gl = 300, gr = 1850, gt = 410, gb = 650;
        float mn = Float.MAX_VALUE, mx = 0, sum = 0;
        for (float x : v) {
            mn = Math.min(mn, x);
            mx = Math.max(mx, x);
            sum += x;
        }
        float lo = (float) Math.floor(Math.max(0, mn - 2) / 2) * 2, hi = (float) Math.ceil((mx + 2) / 2) * 2;
        if (hi - lo < 4) hi = lo + 4;
        for (int g = 0; g <= 3; g++) {
            float val = lo + (hi - lo) * g / 3f;
            float yy = gb - (gb - gt) * g / 3f;
            ui.line(gl, yy, gr, ui.track);
            ui.textR(String.format(L.locale(), "%.0f", val), gl - 12, yy + 8, 20, ui.sub, Ui.REG);
        }
        float[] xs = new float[v.length], ys = new float[v.length];
        for (int i = 0; i < v.length; i++) {
            xs[i] = gl + (gr - gl) * i / (v.length - 1);
            ys[i] = gb - (gb - gt) * (v[i] - lo) / (hi - lo);
        }
        ui.polyline(xs, ys, ui.text, 5);
        float avg = sum / v.length;
        float ya = gb - (gb - gt) * (avg - lo) / (hi - lo);
        ui.dashed(gl, ya, gr, ya, ui.battery);
        ui.textR(L.f(R.string.c_avg_line, String.format(L.locale(), "%.1f", avg)), gr, ya + 34, 22, ui.battery, Ui.BOLD);
        ui.text(L.s(R.string.c_old), gl - 40, 684, 20, ui.sub, Ui.REG);
        ui.textR(L.s(R.string.c_new), gr + 14, 684, 20, ui.sub, Ui.REG);
    }

    private void stat(float l, String label, String value, String unit) {
        ui.textFit(label, l, 162, 24, 360, ui.sub, Ui.REG);
        float w = ui.text(value, l, 228, 60, ui.text, Ui.BOLD);
        ui.textFit(unit, l + w + 10, 228, 24, 340 - w, ui.sub, Ui.REG);
    }

    // ---- 4. V2L ------------------------------------------------------------------------------------------------------

    private void v2l() {
        boolean can = blocked() == 0;
        ui.panel(CL, CT, 1040, CB);
        String status = st.discharging() ? statusText(st.status) : L.s(R.string.st_v2l_unplugged);
        float sw = Math.max(290, ui.width(status, 26, Ui.BOLD) + 48);
        boolean active = st.status == 13;
        ui.rect(284, 56, 284 + sw, 100, 22, active ? ui.battery : ui.chip);
        ui.textC(status, 284 + sw / 2, 87, 26, active ? 0xFFFFFFFF : ui.text, Ui.BOLD);
        String soc = Float.isNaN(st.soc) ? "--" : String.valueOf(Math.round(st.soc));
        ui.text(soc, 284, 270, 150, ui.text, Ui.BOLD);
        ui.text("%", 284 + ui.width(soc, 150, Ui.BOLD) + 8, 270, 60, ui.text, Ui.BOLD);
        ui.text(L.s(R.string.v_battery), 284, 316, 26, ui.sub, Ui.REG);
        ui.text(st.dischMin > 0 ? duration(st.dischMin) : "--", 284, 430, 48, ui.text, Ui.BOLD);
        ui.textFit(L.s(R.string.v_time), 284, 466, 24, 380, ui.sub, Ui.REG);
        ui.text(st.dischRange > 0 ? st.dischRange + " " + unit() : "--", 680, 430, 48, ui.text, Ui.BOLD);
        ui.textFit(L.s(R.string.v_range), 680, 466, 24, 340, ui.sub, Ui.REG);
        boolean stop = st.v2x == 1 || st.status == 13;
        boolean btn = can && prof(Cmd.V2L) == 0 && (stop || st.status == 11);
        ui.button(L.s(stop ? R.string.v_stop : R.string.v_start), 284, 584, 724, 72, true, btn);
        zones.add(new Zone(284, 584, 1008, 656, Z_V2L, stop ? 2 : 1));

        ui.panel(1064, CT, CR, CB);
        ui.textFit(L.s(R.string.v_title), 1096, 84, 30, 760, ui.text, Ui.BOLD);
        ui.textFit(L.s(R.string.v_sub), 1096, 122, 23, 760, ui.sub, Ui.REG);
        int lim = drag != null && drag.id == Z_V2L_LIMIT ? dragValue : Stato.v2xPercent(st.v2xLimitCode);
        int limWhy = can ? prof(Cmd.V2L_LIMIT) : blocked();
        ui.slider(1120, 260, 1840, 20, 80, st.soc, lim, ui.battery, 10, lim + " %", limWhy == 0);
        zones.add(new Zone(1096, 200, 1864, 330, Z_V2L_LIMIT, limWhy, 1120, 1840, 20, 80));
        ui.rect(1096, 380, 1864, 664, 24, ui.chip);
        ui.text(L.s(R.string.v_how), 1128, 428, 26, ui.text, Ui.BOLD);
        ui.textFit(L.s(R.string.v_how1), 1128, 476, 23, 710, ui.sub, Ui.REG);
        ui.textFit(L.s(R.string.v_how2), 1128, 516, 23, 710, ui.sub, Ui.REG);
        ui.textFit(L.s(R.string.v_how3), 1128, 556, 23, 710, ui.sub, Ui.REG);
        ui.textFit(L.s(R.string.note_commands), 1128, 620, 22, 710, ui.sub, Ui.REG);
    }

    // ---- 5. IMPOSTAZIONI ---------------------------------------------------------------------------------------------

    private void settings() {
        ui.panel(CL, CT, 1060, CB);
        ui.text(L.s(R.string.s_theme), 284, 84, 30, ui.text, Ui.BOLD);
        int tm = Store.themeMode(ctx);
        int[] names = {R.string.s_auto, R.string.s_light, R.string.s_dark};
        float[] w = {230, 180, 180};
        float x = 284;
        for (int i = 0; i < 3; i++) {
            ui.chip(L.s(names[i]), x, 108, w[i], 56, tm == i, true);
            zones.add(new Zone(x, 108, x + w[i], 164, Z_THEME, i));
            x += w[i] + 12;
        }
        boolean ver = Guardiano.verified(ctx);
        row(214, L.s(R.string.s_replace), ver ? L.f(R.string.s_replace_ok, Guardiano.originalVersion(ctx)) : L.s(R.string.s_replace_no),
                Store.replace(ctx));
        zones.add(new Zone(284, 184, 1028, 284, Z_REPLACE, 0));
        boolean fromLauncher = Store.launcherColor(ctx) != null;
        ui.line(284, 314 - 28, 1028, ui.track);
        ui.textFit(L.s(R.string.s_anim), 284, 314 + 12, 27, 620, ui.text, Ui.MED);
        ui.toggle(940, 314 - 4, Store.animation(ctx), true);
        zones.add(new Zone(920, 284, 1028, 384, Z_ANIM, 0));
        // colore dell'auto: i pallini del launcher (stessi colori); spenti se il colore arriva dal launcher
        String col = Store.color(ctx);
        for (int i = 0; i < Store.CAR_COLORS.length; i++) {
            float cx = 304 + i * 50, cy = 358;
            boolean sel = Store.CAR_COLORS[i].equals(col);
            ui.circle(cx, cy, sel ? 21 : 19.5f, sel ? ui.text : ui.track);   // anello: si vede anche il bianco sul bianco
            ui.circle(cx, cy, sel ? 17 : 18, fromLauncher && !sel ? (Store.CAR_COLOR_VALUES[i] & 0x00FFFFFF) | 0x59000000
                    : Store.CAR_COLOR_VALUES[i]);
            zones.add(new Zone(cx - 25, 334, cx + 25, 384, Z_COLOR, i));
        }
        ui.textFit(fromLauncher ? L.f(R.string.s_anim_sub_launcher, col) : col, 704, 366, 21, 320, ui.sub, Ui.REG);
        String lang = Store.language(ctx);
        row(414, L.s(R.string.s_lang), L.AUTO.equals(lang) ? L.s(R.string.s_lang_auto) : L.nameOf(lang), null);
        zones.add(new Zone(284, 384, 1028, 484, Z_LANG, 0));
        ui.button(L.s(R.string.s_open_orig), 284, 520, 744, 64, false, Guardiano.hasOriginal(ctx));
        zones.add(new Zone(284, 520, 1028, 584, Z_ORIGINAL, 0));
        String upd = updRelease != null && updRelease.newer ? L.f(R.string.s_install, updRelease.version)
                : updText != null && Updater.get(ctx).busy() ? updText : L.s(R.string.s_update);
        ui.button(upd, 284, 604, 744, 64, false, !Updater.get(ctx).busy());
        zones.add(new Zone(284, 604, 1028, 668, Z_UPDATE, 0));

        ui.panel(1084, CT, CR, CB);
        ui.text(L.s(R.string.dg_title), 1116, 84, 30, ui.text, Ui.BOLD);
        long at = Store.diagAt(ctx);
        String when = at == 0 ? L.s(R.string.dg_never) : L.f(R.string.dg_last,
                new java.text.SimpleDateFormat("dd/MM HH:mm", Locale.ROOT).format(new java.util.Date(at)))
                + " · " + L.s(ver ? R.string.dg_d_verified : R.string.dg_d_not_verified);
        ui.textFit(when, 1116, 120, 23, 740, ui.sub, Ui.REG);
        java.util.Map<String, String> pr = Profilo.all(ctx);
        String[] keys = {Profilo.F_STATUS, Profilo.F_SOC, Profilo.F_LIMIT, Profilo.F_CURRENT, Profilo.F_CTRL, Profilo.F_SCHED,
                Profilo.F_HEAT, Profilo.F_V2L, Profilo.F_CONS, Profilo.F_GEAR};
        int[] rowNames = {R.string.k_status, R.string.k_soc, R.string.k_limit, R.string.k_current, R.string.k_charge,
                R.string.k_schedule, R.string.k_heat, R.string.k_v2l, R.string.k_consumption, R.string.dg_gear};
        Cmd[] cmds = {null, null, Cmd.LIMIT, Cmd.CURRENT, null, Cmd.SCHEDULE_START, Cmd.HEAT, Cmd.V2L_LIMIT, null, null};
        for (int i = 0; i < keys.length; i++) {
            float y = 168 + i * 38;
            ui.textFit(L.s(rowNames[i]), 1116, y, 24, 380, ui.text, Ui.REG);
            String v = pr.get(keys[i]);
            String t = cmds[i] == null ? null : pr.get(Profilo.cmdKey(cmds[i]));
            boolean bad = Profilo.MANCA.equals(v) || Profilo.NO.equals(t);
            String val = v == null ? L.s(R.string.dg_e_unknown) : Profilo.OK.equals(v) ? L.s(R.string.s_ok)
                    : Profilo.ASSENTE.equals(v) ? L.s(R.string.s_absent) : L.s(R.string.dg_e_missing);
            if (Profilo.OK.equals(t)) val += " · " + L.s(R.string.dg_e_tested);
            else if (Profilo.NO.equals(t)) val += " · " + L.s(R.string.dg_e_failed);
            ui.textR(val, 1864, y, 24, bad ? ui.warm : Profilo.OK.equals(v) ? ui.battery : ui.sub, Ui.BOLD);
        }
        boolean busy = Autodiagnosi.busy();
        ui.button(L.s(Autodiagnosi.running() ? R.string.dg_running : R.string.dg_b_rerun), 1116, 556, 240, 56, false, !busy);
        zones.add(new Zone(1116, 556, 1356, 612, Z_CHECK, 0));
        ui.button(L.s(R.string.dg_b_test), 1370, 556, 240, 56, false, !busy);
        zones.add(new Zone(1370, 556, 1610, 612, Z_DIAG_TEST, 0));
        ui.button(L.s(R.string.s_send_log), 1624, 556, 240, 56, false, true);
        zones.add(new Zone(1624, 556, 1864, 612, Z_LOG, 0));
        ui.textFit(L.f(R.string.s_model, Model.label(Model.get(ctx))) + " · " + L.f(R.string.s_version, BuildInfo.version(ctx)),
                1116, 664, 22, 748, ui.sub, Ui.REG);
    }

    /** Riga delle impostazioni: titolo, sottotitolo e interruttore (null = nessun interruttore). */
    private void row(float y, String title, String sub, Boolean on) {
        ui.line(284, y - 28, 1028, ui.track);
        ui.textFit(title, 284, y + 12, 27, on == null ? 740 : 620, ui.text, Ui.MED);
        ui.textFit(sub, 284, y + 48, 22, on == null ? 740 : 620, ui.sub, Ui.REG);
        if (on != null) ui.toggle(940, y - 4, on, true);
    }

    // ---- dialoghi e messaggi -----------------------------------------------------------------------------------------

    private void overlays() {
        boolean modal = diagOpen || dlgTitle != null || timeEdit != 0 || Comandi.busy();
        if (modal) dim();
        if (diagOpen) diagnosis();
        if (Comandi.busy()) {
            card(L.s(R.string.d_sending), null);
        } else if (timeEdit != 0) {
            timeEditor();
        } else if (dlgTitle != null) {
            if (diagOpen) dim();
            if (dlgTall) {
                ui.panel(470, 110, 1450, 620);
                float y = ui.wrap(dlgTitle, 520, 180, 34, 880, 44, ui.text, Ui.BOLD);
                if (dlgText != null) ui.wrap(dlgText, 520, y + 10, 24, 880, 34, ui.sub, Ui.REG);
            } else {
                card(dlgTitle, dlgText);
            }
            float by = dlgTall ? 516 : 420;
            ui.button(L.s(R.string.d_cancel), 560, by, 380, 72, false, true);
            ui.button(L.s(R.string.d_confirm), 980, by, 380, 72, true, true);
            zones.add(new Zone(560, by, 940, by + 72, Z_DLG_CANCEL, 0));
            zones.add(new Zone(980, by, 1360, by + 72, Z_DLG_OK, 0));
        }
        if (banner != null && SystemClock.uptimeMillis() < bannerUntil) {
            float bw = Math.min(1500, ui.width(banner, 26, Ui.MED) + 80);
            ui.rect((W - bw) / 2, 612, (W + bw) / 2, 680, 34, ui.text);
            ui.textC(banner, W / 2f, 655, 26, ui.panel, Ui.MED);
        } else {
            banner = null;
        }
    }

    private void dim() {
        zones.clear();
        ui.rect(0, 0, W, H, 0, ui.overlay);
        zones.add(new Zone(0, 0, W, H, Z_BLOCK, 0));
    }

    /** Finestra dell'autodiagnosi: righe in due colonne con l'esito di ogni controllo, poi i pulsanti. */
    private void diagnosis() {
        ui.panel(24, 24, 1896, 696);
        boolean test = diagView == 1;
        ui.text(L.s(test ? R.string.dg_group_test : R.string.dg_title), 64, 92, 36, ui.text, Ui.BOLD);
        String sub;
        if (test) sub = Autodiagnosi.testing() ? L.s(R.string.dg_sub_testing)
                : Autodiagnosi.testSummary() != null ? Autodiagnosi.testSummary() : "";
        else sub = Autodiagnosi.running() || !Autodiagnosi.diagDone() ? L.s(R.string.dg_sub_running)
                : L.s(Autodiagnosi.passed() ? R.string.s_check_passed : R.string.s_check_failed);
        ui.textFit(sub, 64, 132, 24, 1790, ui.sub, Ui.REG);

        List<Autodiagnosi.Passo> steps = test ? Autodiagnosi.testSteps() : Autodiagnosi.diagSteps();
        // righe: intestazione del gruppo quando cambia, poi i controlli; 12 righe per colonna
        List<Object> lines = new ArrayList<>();
        int g = -1;
        for (Autodiagnosi.Passo p : steps) {
            if (p.group != g && !test) {
                g = p.group;
                lines.add(g == Autodiagnosi.G_SYSTEM ? R.string.dg_group_system : g == Autodiagnosi.G_DATA ? R.string.dg_group_data
                        : R.string.dg_group_test);
            }
            lines.add(p);
        }
        int perCol = test ? lines.size() : (lines.size() + 1) / 2;
        for (int i = 0; i < lines.size(); i++) {
            float x = i < perCol ? 64 : 992, y = 190 + (i % perCol) * 34;
            Object o = lines.get(i);
            if (o instanceof Integer) {
                ui.text(L.s((Integer) o), x, y, 22, ui.sub, Ui.BOLD);
                continue;
            }
            Autodiagnosi.Passo p = (Autodiagnosi.Passo) o;
            ui.textFit(L.s(p.name), x, y, 23, 330, ui.text, Ui.REG);
            ui.textFit(p.detail, x + 344, y, 20, 330, ui.sub, Ui.REG);
            int[] txt = {R.string.dg_e_wait, R.string.s_ok, R.string.dg_e_fixed, R.string.dg_e_missing, R.string.s_absent,
                    R.string.dg_e_warn, R.string.dg_e_skipped, R.string.dg_e_failed};
            int col = p.esito == Autodiagnosi.OK || p.esito == Autodiagnosi.FIXED ? ui.battery
                    : p.esito == Autodiagnosi.MISSING || p.esito == Autodiagnosi.FAILED ? ui.warm : ui.sub;
            ui.textR(L.s(txt[p.esito]), x + 860, y, 22, col, Ui.BOLD);
        }
        if (test) ui.wrap(L.s(R.string.dg_q_test_text), 992, 190, 23, 860, 34, ui.sub, Ui.REG);

        boolean busy = Autodiagnosi.busy();
        if (busy) {
            ui.button(L.s(test ? R.string.dg_sub_testing : R.string.dg_running), 64, 616, 900, 64, false, false);
        } else {
            if (!test) {
                ui.button(L.s(R.string.dg_b_test), 64, 616, 440, 64, false, Autodiagnosi.passed());
                zones.add(new Zone(64, 616, 504, 680, Z_DIAG_TEST, 0));
            }
            ui.button(L.s(R.string.s_send_log), test ? 64 : 524, 616, 440, 64, false, true);
            zones.add(new Zone(test ? 64 : 524, 616, test ? 504 : 964, 680, Z_LOG, 0));
        }
        ui.button(L.s(busy ? R.string.dg_b_hide : R.string.dg_b_done), 1416, 616, 440, 64, true, true);
        zones.add(new Zone(1416, 616, 1856, 680, Z_DIAG_CLOSE, 0));
    }

    private void card(String title, String text) {
        ui.panel(520, 200, 1400, 530);
        float y = ui.wrap(title, 560, 270, 34, 800, 44, ui.text, Ui.BOLD);
        if (text != null) ui.wrap(text, 560, y + 10, 24, 800, 34, ui.sub, Ui.REG);
    }

    private void timeEditor() {
        ui.panel(520, 110, 1400, 610);
        ui.textFit(L.s(timeEdit == 1 ? R.string.t_start : R.string.t_end), 560, 170, 32, 800, ui.text, Ui.BOLD);
        float hx = 760, mx = 1160;
        ui.textC(String.format(Locale.ROOT, "%02d", editH), hx, 380, 120, ui.text, Ui.BOLD);
        ui.textC(":", 960, 370, 100, ui.sub, Ui.BOLD);
        ui.textC(String.format(Locale.ROOT, "%02d", editM), mx, 380, 120, ui.text, Ui.BOLD);
        ui.button("+", hx - 90, 200, 180, 64, false, true);
        ui.button("−", hx - 90, 410, 180, 64, false, true);
        ui.button("+", mx - 90, 200, 180, 64, false, true);
        ui.button("−", mx - 90, 410, 180, 64, false, true);
        zones.add(new Zone(hx - 90, 200, hx + 90, 264, Z_T_UP_H, 0));
        zones.add(new Zone(hx - 90, 410, hx + 90, 474, Z_T_DN_H, 0));
        zones.add(new Zone(mx - 90, 200, mx + 90, 264, Z_T_UP_M, 0));
        zones.add(new Zone(mx - 90, 410, mx + 90, 474, Z_T_DN_M, 0));
        ui.button(L.s(R.string.d_cancel), 560, 510, 380, 72, false, true);
        ui.button(L.s(R.string.d_save), 980, 510, 380, 72, true, true);
        zones.add(new Zone(560, 510, 940, 582, Z_DLG_CANCEL, 0));
        zones.add(new Zone(980, 510, 1360, 582, Z_DLG_OK, 0));
    }

    void showBanner(String text) {
        banner = text;
        bannerUntil = SystemClock.uptimeMillis() + 4500;
        invalidate();
        postDelayed(this::invalidate, 4600);
    }

    private void confirm(String title, String text, Runnable ok) {
        dlgTall = false;
        dlgTitle = title;
        dlgText = text;
        dlgOk = ok;
        invalidate();
    }

    /** Chiede conferma e manda il comando (prima controlla lo stato attuale per un messaggio immediato). */
    private void ask(String question, Cmd cmd, int a, int b) {
        if (Autodiagnosi.busy()) {
            showBanner(L.s(R.string.dg_busy));
            return;
        }
        int why = Comandi.check(ctx, st, cmd, a, b);
        if (why != 0) {
            showBanner(L.s(why));
            return;
        }
        confirm(question, null, () -> send(cmd, a, b));
    }

    private void send(Cmd cmd, int a, int b) {
        Comandi.run(ctx, cmd, a, b, (ok, msg) -> {
            showBanner(msg);
            invalidate();
        });
        invalidate();
    }

    // ---- tocchi ------------------------------------------------------------------------------------------------------

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = (e.getX() - offX) / scale, y = (e.getY() - offY) / scale;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                down = find(x, y);
                if (down != null && (down.id == Z_LIMIT || down.id == Z_V2L_LIMIT)) {
                    if (down.arg != 0) {
                        showBanner(L.s(down.arg));
                        down = null;
                        return true;
                    }
                    drag = down;
                    dragValue = sliderValue(drag, x);
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_MOVE:
                if (drag != null) {
                    int v = sliderValue(drag, x);
                    if (v != dragValue) {
                        dragValue = v;
                        invalidate();
                    }
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (drag != null) {
                    Zone z = drag;
                    int v = dragValue;
                    drag = null;
                    sliderDone(z, v);
                    invalidate();
                } else {
                    Zone z = find(x, y);
                    if (z != null && down != null && z.id == down.id && z.arg == down.arg) click(z);
                }
                down = null;
                return true;
            case MotionEvent.ACTION_CANCEL:
                drag = null;
                down = null;
                invalidate();
                return true;
        }
        return true;
    }

    private Zone find(float x, float y) {
        for (int i = zones.size() - 1; i >= 0; i--) if (zones.get(i).r.contains(x, y)) return zones.get(i);
        return null;
    }

    private static int sliderValue(Zone z, float x) {
        float f = Math.max(0, Math.min(1, (x - z.lo) / (z.hi - z.lo)));
        float v = z.min + f * (z.max - z.min);
        return Math.round(v / 10f) * 10;
    }

    private void sliderDone(Zone z, int v) {
        if (z.id == Z_LIMIT) {
            int code = Stato.limitCode(v);
            if (code > 0 && code != st.limitCode) ask(L.f(R.string.q_limit, v), Cmd.LIMIT, code, 0);
        } else if (z.id == Z_V2L_LIMIT) {
            int code = Stato.v2xCode(v);
            if (code > 0 && code != st.v2xLimitCode) ask(L.f(R.string.q_v2l_limit, v), Cmd.V2L_LIMIT, code, 0);
        }
    }

    private void click(Zone z) {
        switch (z.id) {
            case Z_TAB:
                tab = z.arg;
                updateAnim();
                invalidate();
                break;
            case Z_CURRENT:
                if (z.arg != st.currentCode) {
                    String[] cur = {"6 A", "8 A", "16 A", L.s(R.string.r_current_max)};
                    ask(L.f(R.string.q_current, cur[z.arg - 1]), Cmd.CURRENT, z.arg, 0);
                }
                break;
            case Z_CHARGE:
                ask(L.s(z.arg == 1 ? R.string.q_start : st.dcCharging() ? R.string.q_stop_dc : R.string.q_stop), Cmd.CHARGE, z.arg, 0);
                break;
            case Z_SCHED:
                ask(L.s(z.arg == 2 ? R.string.q_sched_off : R.string.q_sched_on), Cmd.SCHEDULE, z.arg, 0);
                break;
            case Z_CONTINUE:
                if (st.resCtrl == 1 || st.resCtrl == 3) ask(L.s(z.arg == 3 ? R.string.q_continue_on : R.string.q_continue_off), Cmd.SCHEDULE, z.arg, 0);
                break;
            case Z_START_T:
            case Z_STOP_T:
                if (!(st.resCtrl == 1 || st.resCtrl == 3)) {   // come l'app originale: gli orari valgono a programmazione accesa
                    showBanner(L.s(R.string.p_need_on));
                    break;
                }
                if (z.id == Z_STOP_T && st.resCtrl == 3) break;
                int why = Comandi.check(ctx, st, Cmd.SCHEDULE_START, 0, 0);
                if (why != 0) {
                    showBanner(L.s(why));
                    break;
                }
                timeEdit = z.id == Z_START_T ? 1 : 2;
                editH = Math.max(0, timeEdit == 1 ? st.resStH : st.resSpH);
                editM = Math.max(0, timeEdit == 1 ? st.resStM : st.resSpM);
                invalidate();
                break;
            case Z_HEAT:
                if (st.heat >= 0) ask(L.s(z.arg == 1 ? R.string.q_heat_on : R.string.q_heat_off), Cmd.HEAT, z.arg, 0);
                break;
            case Z_SINCE:
                sinceStart = z.arg == 1;
                invalidate();
                break;
            case Z_V2L:
                ask(L.s(z.arg == 1 ? R.string.q_v2l_start : R.string.q_v2l_stop), Cmd.V2L, z.arg, 0);
                break;
            case Z_THEME:
                Store.setThemeMode(ctx, z.arg);
                Tema.evaluate(ctx, true);
                setDay(Tema.isDay(ctx));
                updateAnim();
                break;
            case Z_REPLACE:
                Store.setReplace(ctx, !Store.replace(ctx));
                Store.event(ctx, "sostituzione " + (Store.replace(ctx) ? "attivata" : "spenta") + " dalle impostazioni");
                invalidate();
                break;
            case Z_ANIM:
                Store.setAnimation(ctx, !Store.animation(ctx));
                updateAnim();
                invalidate();
                break;
            case Z_COLOR:
                if (Store.launcherColor(ctx) != null) {   // il colore lo decide il launcher
                    showBanner(L.s(R.string.s_color_launcher));
                    break;
                }
                Store.setColorIndex(ctx, Math.max(0, Math.min(Store.CAR_COLORS.length - 1, z.arg)));
                ChargePack.ensure(ctx, Store.color(ctx), true);
                stillKey = "";
                updateAnim();
                invalidate();
                break;
            case Z_LANG:
                String cur = Store.language(ctx);
                String next = L.AUTO;
                if (L.AUTO.equals(cur)) next = L.CODES[0];
                else for (int i = 0; i < L.CODES.length; i++) if (L.CODES[i].equals(cur)) next = i + 1 < L.CODES.length ? L.CODES[i + 1] : L.AUTO;
                Store.setLanguage(ctx, next);
                L.init(ctx, next);
                invalidate();
                break;
            case Z_ORIGINAL:
                if (host != null) host.openOriginal();
                break;
            case Z_CHECK:
                if (Autodiagnosi.busy()) break;
                openDiag();
                Autodiagnosi.run(ctx, "a mano");
                break;
            case Z_DIAG_TEST: {
                if (Autodiagnosi.busy()) break;
                int w = blocked();
                if (w != 0) {
                    showBanner(L.s(w));
                    break;
                }
                confirm(L.s(R.string.dg_q_test), L.s(R.string.dg_q_test_text), () -> {
                    diagOpen = true;
                    diagView = 1;
                    Autodiagnosi.test(ctx);
                });
                dlgTall = true;
                break;
            }
            case Z_DIAG_CLOSE:
                diagOpen = false;
                invalidate();
                break;
            case Z_LOG:
                LogSend.send(ctx, "a-mano", r -> post(() -> showBanner("ok".equals(r) ? L.s(R.string.s_log_sent) : L.f(R.string.s_log_failed, r))));
                break;
            case Z_UPDATE:
                Updater u = Updater.get(ctx);
                if (u.busy()) break;
                if (updRelease == null && u.last() != null && u.last().newer) updRelease = u.last();
                if (updRelease != null && updRelease.newer) {
                    Stato s = st;
                    if (s.moving()) {
                        showBanner(L.s(R.string.c_err_moving));
                        break;
                    }
                    u.install(updRelease);
                } else {
                    u.check();
                }
                break;
            case Z_DLG_CANCEL:
                dlgTitle = null;
                dlgOk = null;
                timeEdit = 0;
                invalidate();
                break;
            case Z_DLG_OK:
                if (timeEdit != 0) {
                    int which = timeEdit;
                    timeEdit = 0;
                    send(which == 1 ? Cmd.SCHEDULE_START : Cmd.SCHEDULE_STOP, editH, editM);
                } else {
                    Runnable r = dlgOk;
                    dlgTitle = null;
                    dlgOk = null;
                    if (r != null) r.run();
                }
                invalidate();
                break;
            case Z_T_UP_H:
                editH = (editH + 1) % 24;
                invalidate();
                break;
            case Z_T_DN_H:
                editH = (editH + 23) % 24;
                invalidate();
                break;
            case Z_T_UP_M:
                editM = (editM / 5 * 5 + 5) % 60;
                invalidate();
                break;
            case Z_T_DN_M:
                editM = ((editM + 4) / 5 * 5 + 55) % 60;
                invalidate();
                break;
            default:
                break;
        }
    }

    // ---- testi -------------------------------------------------------------------------------------------------------

    private String unit() {
        return st.distUnit == 1 ? "mi" : "km";
    }

    private static String hm(int h, int m) {
        if (h < 0 || h > 23) return "--:--";
        return String.format(Locale.ROOT, "%02d:%02d", h, Math.max(0, Math.min(59, m)));
    }

    static String duration(int min) {
        return min >= 60 ? L.f(R.string.dur_hm, min / 60, min % 60) : L.f(R.string.dur_m, min);
    }

    private static String num(float v) {
        return Float.isNaN(v) ? "--" : String.format(L.locale(), "%.1f", v);
    }

    private static final int[] STATUS = {R.string.st_0, R.string.st_1, R.string.st_2, R.string.st_3, R.string.st_4, R.string.st_5,
            R.string.st_6, R.string.st_7, R.string.st_8, R.string.st_9, R.string.st_10, R.string.st_11, R.string.st_12,
            R.string.st_13, R.string.st_14, R.string.st_15, R.string.st_16};

    static String statusText(int s) {
        return s >= 0 && s < STATUS.length ? L.s(STATUS[s]) : L.s(R.string.st_unknown);
    }

    static String reasonText(int r) {
        switch (r) {
            case 1: return L.s(R.string.reason_1);
            case 2: return L.s(R.string.reason_2);
            case 3: return L.s(R.string.reason_3);
            case 4: return L.s(R.string.reason_4);
            case 9: return L.s(R.string.reason_9);
            default: return L.f(R.string.reason_other, r);
        }
    }
}
