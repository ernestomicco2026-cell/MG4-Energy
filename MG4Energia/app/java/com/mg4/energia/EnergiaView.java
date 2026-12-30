// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import android.content.Context;
import android.content.Intent;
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
import java.util.Map;

/**
 * Schermata di MG4 Energia (1920×720): barra laterale con le schede Ricarica, Programma, Consumi, V2L, Impostazioni,
 * come le bozze approvate. Disegnata a mano su Canvas (come il launcher); i tocchi passano da "zone" registrate durante
 * il disegno. Ogni comando: controllo dello stato, conferma, invio con ricontrollo e rilettura ({@link Comandi}).
 */
final class EnergiaView extends FrameLayout {
    interface Host {
        void openOriginal();

        /** 0.1.7: chiude e torna all'app di prima. */
        void close(String how);
    }

    static final int W = 1920, H = 720;
    private static final float CL = 252, CR = 1896, CT = 24, CB = 696;
    static final int TAB_CHARGE = 0, TAB_SCHEDULE = 1, TAB_CONSUMPTION = 2, TAB_V2L = 3, TAB_STATS = 4, TAB_SETTINGS = 5;
    private static final String[] ICONS = {"bolt", "clock", "chart", "plug", "bars", "gear"};
    private static final int[] TAB_NAMES = {R.string.tab_charge, R.string.tab_schedule, R.string.tab_consumption, R.string.tab_v2l, R.string.tab_stats, R.string.tab_settings};

    // zone toccabili
    private static final int Z_TAB = 1, Z_LIMIT = 2, Z_CURRENT = 3, Z_CHARGE = 4, Z_SCHED = 5, Z_START_T = 6, Z_STOP_T = 7,
            Z_CONTINUE = 8,  Z_HEAT = 10, Z_SINCE = 11, Z_V2L = 12, Z_V2L_LIMIT = 13, Z_THEME = 14, Z_REPLACE = 15,
            Z_ANIM = 16, Z_COLOR = 17, Z_LANG = 18, Z_ORIGINAL = 19, Z_CHECK = 20, Z_LOG = 21, Z_UPDATE = 22,
            Z_DLG_OK = 30, Z_DLG_CANCEL = 31, Z_T_UP_H = 32, Z_T_DN_H = 33, Z_T_UP_M = 34, Z_T_DN_M = 35, Z_BLOCK = 36,
            Z_DIAG_TEST = 40, Z_DIAG_CLOSE = 41, Z_SEC = 42, Z_SET_CLOSE = 43, Z_AUTOTEST = 44, Z_UNINSTALL = 45,
            Z_AT_CANCEL = 46, Z_AT_NOW = 47, Z_CLOSE = 48, Z_UNLOCK = 90, Z_ABRP_ON = 91, Z_ABRP_TOKEN = 92, Z_ABRP_CLEAR = 93,
            Z_ABRP_POS = 94, Z_ABRP_TEST = 95, Z_OFF_DAYS = 96, Z_OFF_END = 97, Z_NOVITA_OK = 98, Z_NOV_TEXT = 99,
            Z_TRIPS = 100, Z_TR_MODE = 101, Z_TR_PAGE = 102, Z_TR_GRAPH = 103, Z_TR_CLOSE = 104, Z_OFF_START = 105, Z_OFF_STORE = 106, Z_UNIT = 107, Z_TR_TOUCH = 108,
            Z_ST_MODE = 49, Z_ST_PAGE = 50, Z_ST_CURVE = 51, Z_CURVE_CLOSE = 52, Z_ST_EXPORT = 53, Z_ST_CLEAR = 54, Z_ASK_DATA = 55, Z_WHEEL = 56,
            Z_LICENSE = 57, Z_LIC_CLOSE = 58, Z_LIC_TEXT = 59;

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
    /** 0.2.0: azione di «Più tardi»/Annulla, etichette dei due pulsanti, stile (0 normale, 1 «Più tardi» di serie, 2 rosso). */
    private Runnable dlgNo;
    private String dlgNoLabel, dlgYesLabel;
    private int dlgStyle;
    /** 0.2.0: domanda della rete dati mostrata adesso. */
    private Rete.Ask dlgAsk;
    // editor dell'orario (0 = chiuso, 1 = inizio, 2 = fine)
    private int timeEdit, editH, editM;
    // messaggio in basso
    private String banner;
    private long bannerUntil;
    /** 0.1.9: avviso piccolo in alto (esito del limite di ricarica) invece della fascia in basso. */
    private boolean bannerTop;
    /** 0.1.9: comando in invio e valore scelto, mostrato sul controllo finché l'auto non risponde. */
    private Cmd pendCmd;
    private int pendA;
    // barra trascinata
    private Zone drag;
    private int dragValue = -1;
    private Zone down;
    private boolean sinceStart = true;
    // 0.1.8: statistiche (giorni o settimane, pagina dell'elenco) e curva di una ricarica DC salvata
    private boolean statsWeeks;
    private int statsPage;
    // 0.2.7: viaggi nella scheda Statistiche
    private boolean statsTrips;
    private int tripMode = Viaggi.MODO_GIORNI, tripPage;
    private Viaggi.Viaggio tripOf;
    private boolean tripLive, tripLoading;
    private float[] tripPts;
    /** 0.2.8: punto toccato nel grafico del viaggio (x sullo schermo, -1 = nessuno) e x dell'ultimo tocco. */
    private float tripTouchX = -1, tapX;
    private final List<Viaggi.Viaggio> tripShown = new ArrayList<>();
    private Ricariche.Sessione curveOf;
    private float[][] curveData;
    private boolean curveLoading;
    private final List<Ricariche.Sessione> shown = new ArrayList<>();
    static final int DAYS = 14, WEEKS = 12, ROWS = 4;
    // finestra dell'autodiagnosi (0 = diagnosi, 1 = prova dei comandi)
    private boolean diagOpen;
    private int diagView;
    private boolean dlgTall;
    // impostazioni: sezione scelta e scheda a cui torna la X
    private int setSec, lastTab = TAB_CHARGE;
    // prova automatica dei comandi: fine del conto alla rovescia (0 = nessuna)
    private long autoTestAt;
    private String updText;
    private Updater.Release updRelease;
    // 0.2.4: licenza (0 = chiusa, 1 = riquadro con le informazioni, 2 = testo completo scorrevole)
    private int licView;
    private List<String> licLines;
    private float licScroll, licDragY, licDragFrom = -1;
    // 0.2.4: tasti disegnati davvero, per verifica.tasti e verifica.icone
    static volatile Tasti.Disegno drawnBigX;
    static final java.util.Map<String, Tasti.Disegno> drawnSmallX = new java.util.concurrent.ConcurrentHashMap<>();
    static volatile boolean gearInRail;
    /** 0.2.4: la voce Licenza è stata disegnata in Sistema (verifica.licenza). */
    static volatile boolean licenseRowShown;
    /** Indirizzo del codice sorgente, solo come testo. */
    static final String SOURCE_URL = "github.com/ernestomicco2026-cell/MG4-Energy";
    static volatile float railIconMin = -1, railIconMax = -1;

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
        if (Rete.mustAsk(ctx)) {   // 0.2.0: con la connessione dati una sola finestra, con il peso
            Store.event(ctx, "aggiornamento.rete: dati · app " + r.version + " · " + Rete.mb(r.size) + " MB · chiesto (proposta)");
            dialog(L.f(R.string.n_title_app, r.version), L.f(R.string.n_text, String.format(L.locale(), "%.1f", Math.max(0.1, r.size / 1048576.0))),
                    L.s(R.string.n_later), L.s(R.string.n_download), 1, () -> {
                        Store.event(ctx, "aggiornamento.rete: dati · app " + r.version + " · accettato");
                        if (st.moving()) showBanner(L.s(R.string.c_err_moving));
                        else u.install(r, true);
                    }, () -> Store.event(ctx, "aggiornamento.rete: dati · app " + r.version + " · rifiutato (Più tardi)"));
            return;
        }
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
        if (licView != 0 && dlgTitle == null && timeEdit == 0 && !diagOpen) {   // 0.2.4: dal testo completo si torna al riquadro
            licView = licView == 2 ? 1 : 0;
            licDragFrom = -1;
            invalidate();
            return true;
        }
        if (curveOf != null && dlgTitle == null && timeEdit == 0 && !diagOpen) {
            curveOf = null;
            curveData = null;
            invalidate();
            return true;
        }
        if (tripOf != null && dlgTitle == null && timeEdit == 0 && !diagOpen) {
            tripOf = null;
            tripPts = null;
            invalidate();
            return true;
        }
        if (dlgTitle != null || timeEdit != 0) {
            Runnable no = dlgNo;
            closeDialog();
            timeEdit = 0;
            if (no != null) no.run();
            invalidate();
            return true;
        }
        if (diagOpen) {
            if (autoTestAt != 0) {   // indietro durante il conto alla rovescia = annullare la prova automatica
                autoTestAt = 0;
                Store.setAutoTestDone(ctx, Autodiagnosi.installKey(ctx));
            }
            diagOpen = false;
            invalidate();
            return true;
        }
        if (tab == TAB_SETTINGS) {   // come la X delle impostazioni
            tab = lastTab == TAB_SETTINGS ? TAB_CHARGE : lastTab;
            updateAnim();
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
        maybeAutoTest();
        updateAnim();
        invalidate();
    }

    // ---- prova automatica dei comandi ---------------------------------------------------------------------------------
    // Una volta per installazione, dopo l'autodiagnosi riuscita, con la schermata aperta: auto accesa, ferma in P e senza
    // cavo. Prima un conto alla rovescia di 5 secondi con «Annulla» (e la finestra della prova davanti), poi la prova:
    // ogni valore viene rimesso com'era (Autodiagnosi.test). Si spegne nelle impostazioni (Controlli).

    private static final long AUTOTEST_WAIT_MS = 5000;

    /** Condizioni per la prova automatica (oltre all'auto: niente dialoghi aperti e niente in corso). */
    private boolean autoTestReady() {
        return Store.autoTest(ctx) && !OfficinaStato.attiva(ctx) && Guardiano.verified(ctx) && !Autodiagnosi.busy() && !Comandi.busy()
                && dlgTitle == null && timeEdit == 0 && blocked() == 0 && !st.plugged() && !st.discharging()
                && Autodiagnosi.installKey(ctx).equals(Store.diagDone(ctx))
                && !Autodiagnosi.installKey(ctx).equals(Store.autoTestDone(ctx));
    }

    private void maybeAutoTest() {
        if (autoTestAt != 0) {
            if (!autoTestReady()) {   // l'auto si è mossa, è arrivato il cavo...: si riprova alla prossima occasione
                autoTestAt = 0;
                Store.event(ctx, "prova automatica dei comandi rimandata (condizioni cambiate)");
                invalidate();
            }
            return;
        }
        if (!autoTestReady()) return;
        autoTestAt = SystemClock.uptimeMillis() + AUTOTEST_WAIT_MS;
        diagOpen = true;
        diagView = 1;
        Store.event(ctx, "prova automatica dei comandi tra 5 secondi");
        Autodiagnosi.clearTest();
        post(autoTestTick);
    }

    private final Runnable autoTestTick = new Runnable() {
        @Override
        public void run() {
            if (autoTestAt == 0) return;
            if (SystemClock.uptimeMillis() >= autoTestAt) startAutoTest();
            else {
                invalidate();
                postDelayed(this, 250);
            }
        }
    };

    private void startAutoTest() {
        boolean ok = autoTestAt != 0 && autoTestReady();
        autoTestAt = 0;
        if (!ok) {
            invalidate();
            return;
        }
        Store.setAutoTestDone(ctx, Autodiagnosi.installKey(ctx));
        diagOpen = true;
        diagView = 1;
        Autodiagnosi.test(ctx);
        invalidate();
    }

    private String shownColor;
    private int stillEdge;

    /** Il colore o il cerchio dell'auto sono cambiati (nel launcher o a mano): scarica il pacchetto e ridisegna. */
    void checkColor() {
        String c = Store.color(ctx), w = Store.wheel(ctx), cw = c + "|" + w;
        if (cw.equals(shownColor)) return;
        boolean wheelChanged = shownColor != null && !shownColor.endsWith("|" + w);
        boolean changed = shownColor != null;
        if (shownColor != null && !shownColor.startsWith(c + "|"))
            Store.event(ctx, "colore dell'auto: " + c + (Store.launcherColor(ctx) != null ? " (dal launcher)" : ""));
        if (wheelChanged) Store.event(ctx, "cerchio dell'auto: " + w + (Store.launcherWheel(ctx) != null ? " (dal launcher)" : " (scelto a mano)"));
        shownColor = cw;
        // un cambio vero si controlla subito (anche un pacchetto cancellato da poco, che altrimenti aspetterebbe 12 ore)
        ChargePack.ensure(ctx, c, w, changed);
        stillKey = "";
        updateAnim();
        invalidate();
    }

    /** Animazione solo nella scheda Ricarica, con il pacchetto pronto e l'auto ferma. */
    void updateAnim() {
        String color = Store.color(ctx);
        String used = usedWheel(color);   // 0.2.2: il cerchio scelto, o il ripiego Aero 17"
        ChargeAnimView.Source src = (d, ph) -> used == null ? null : ChargePack.clip(ctx, color, used, d, ph);
        String why = "";
        if (!Store.animation(ctx)) why = "spenta nelle impostazioni";
        else if (tab != TAB_CHARGE) why = "scheda chiusa";
        else if (dcGraph()) why = "curva DC";
        else if (used == null) why = "pacchetto assente";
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
        if (tab != TAB_SETTINGS) rail();   // le impostazioni occupano tutto lo schermo, come nel launcher
        switch (tab) {
            case TAB_CHARGE: charge(); break;
            case TAB_SCHEDULE: schedule(); break;
            case TAB_CONSUMPTION: consumption(); break;
            case TAB_V2L: v2l(); break;
            case TAB_STATS: stats(); break;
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
        int n = 0, count = v2lTab() ? TAB_NAMES.length : TAB_NAMES.length - 1;
        float step = Math.min(128, 640f / count), box = step - 12;   // 0.1.8: sei schede con Statistiche
        for (int i = 0; i < TAB_NAMES.length; i++) {
            if (i == TAB_V2L && !v2lTab()) continue;
            float top = 44 + n * step;
            boolean on = i == tab;
            // come le sezioni delle impostazioni del launcher: icona in un quadrato arrotondato, scelta = riquadro chiaro
            if (on) {
                ui.rect(36, top, 216, top + box, 22, ui.chip);
                ui.rect(32, top + box / 2 - 28, 36, top + box / 2 + 28, 2, ui.text);
            }
            float ic = box >= 110 ? 14 : 8;
            ui.rect(100, top + ic, 152, top + ic + 52, 14, on ? ui.text : ui.chip);
            ui.icon(ICONS[i], 126, top + ic + 26, RAIL_ICON, on ? ui.panel : ui.text);
            String name = L.s(TAB_NAMES[i]);
            float size = 22;
            while (size > 16 && ui.width(name, size, Ui.REG) > 176) size -= 1;
            ui.textC(name, 126, top + box - 16, size, on ? ui.text : ui.sub, Ui.REG);
            zones.add(new Zone(36, top, 216, top + box, Z_TAB, i));
            if (i == TAB_SETTINGS) gearInRail = true;   // 0.2.4: l'ingranaggio resta nel menu a schede (scelta di Ernesto)
            n++;
        }
        railIconMin = RAIL_ICON;   // stessa misura per tutte le icone del menu a schede (verifica.icone)
        railIconMax = RAIL_ICON;
    }

    /** Lato delle icone del menu a schede. */
    static final float RAIL_ICON = 30;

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
        boolean graph = dcGraph();   // 0.1.8: in DC la curva prende il posto dell'auto
        boolean animShown = anim.getVisibility() == VISIBLE && anim.getAlpha() > 0.99f;
        Bitmap stillB = Store.animation(ctx) && !animShown && !graph ? stillBitmap() : null;
        // riquadro dello stesso colore del bordo dei fotogrammi (sull'auto il video decodificato cambia di qualche tono)
        int edge = anim.getVisibility() == VISIBLE && anim.edgeColor() != 0 ? anim.edgeColor() : stillB != null ? stillEdge : 0;
        ui.panel(CL, CT, CR, 452, edge != 0 && !graph ? edge : ui.panel);
        if (graph) liveCurve();
        else if (Store.animation(ctx) && !animShown) {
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
        int limit = drag != null && drag.id == Z_LIMIT ? dragValue
                : Stato.limitPercent(shown(Cmd.LIMIT, st.limitCode));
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
            ui.chip(cur[i], 1206 + i * 166, 548, 150, 56, shown(Cmd.CURRENT, st.currentCode) == i + 1, can && prof(Cmd.CURRENT) == 0);
            zones.add(new Zone(1206 + i * 166, 548, 1356 + i * 166, 604, Z_CURRENT, i + 1));
        }
        boolean stop = st.charging() || st.ctrl == 1;
        boolean btn = can && prof(Cmd.CHARGE) == 0 && (stop || st.plugged() && !st.discharging());
        // 0.2.6: «Sblocca connettore» solo con il cavo collegato e il blocco letto «bloccato»; divide la riga con Avvia/Ferma
        boolean unlock = Sblocco.visibile(st);
        float bw = unlock ? 320 : 660;
        ui.button(L.s(stop ? R.string.r_stop : R.string.r_start), 1206, 624, bw, 56, true, btn);
        zones.add(new Zone(1206, 624, 1206 + bw, 680, Z_CHARGE, stop ? 2 : 1));
        if (unlock) {
            ui.button(L.s(R.string.r_unlock), 1546, 624, 320, 56, false, can);
            zones.add(new Zone(1546, 624, 1866, 680, Z_UNLOCK, block));
        }
    }

    // ---- 0.1.8: curva della ricarica DC ------------------------------------------------------------------------------

    /**
     * Curva DC in tempo reale: solo in DC e solo se l'auto dà davvero tensione, corrente e percentuale (altrimenti resta
     * la schermata di sempre, senza valori inventati). In AC non serve.
     */
    private boolean dcGraph() {
        return st.dcCharging() && !Float.isNaN(st.powerKw()) && st.soc >= 0 && st.soc <= 100
                && !Profilo.missing(ctx, Profilo.F_KW);
    }

    private void liveCurve() {
        ui.text(L.s(R.string.r_dc_curve), 780, 88, 28, ui.text, Ui.BOLD);
        float[][] c = Ricariche.liveCurve();
        float now = st.powerKw(), max = Ricariche.liveMax();   // adesso: la stessa lettura della colonna a sinistra
        if (!Float.isNaN(now) && (Float.isNaN(max) || now > max)) max = now;
        curveChart(c, 840, 130, 1470, 390, Float.isNaN(max) ? now : max, L.s(R.string.r_curve_wait));
        sideValue(1530, 170, L.s(R.string.r_now), now);
        sideValue(1530, 300, L.s(R.string.r_max), max);
    }

    private void sideValue(float l, float y, String label, float kw) {
        ui.text(label, l, y, 24, ui.sub, Ui.REG);
        ui.text(Float.isNaN(kw) ? "--" : String.format(L.locale(), "%.1f kW", kw), l, y + 62, 52, ui.text, Ui.BOLD);
    }

    /**
     * Grafico potenza (kW, verticale) e percentuale della batteria (orizzontale, 0–100 %): la curva classica. Assi
     * leggeri, linea nel verde della ricarica (palette MG4), pallino sull'ultimo punto.
     */
    private void curveChart(float[][] c, float gl, float gt, float gr, float gb, float maxKw, String empty) {
        float top = Float.isNaN(maxKw) || maxKw < 20 ? 25 : maxKw * 1.1f;
        float stepKw = top <= 50 ? 10 : top <= 125 ? 25 : 50;
        top = (float) Math.ceil(top / stepKw) * stepKw;
        for (float v = 0; v <= top + 0.1f; v += stepKw) {
            float y = gb - (gb - gt) * v / top;
            ui.line(gl, y, gr, ui.track);
            ui.textR(String.format(L.locale(), "%.0f", v), gl - 12, y + 7, 18, ui.sub, Ui.REG);
        }
        for (int p = 0; p <= 100; p += 20) {
            float x = gl + (gr - gl) * p / 100f;
            ui.textC(p + " %", x, gb + 30, 18, ui.sub, Ui.REG);
        }
        ui.textR("kW", gl - 12, gt - 18, 18, ui.sub, Ui.REG);
        if (c == null || c[0].length < 2) {
            ui.textC(empty, (gl + gr) / 2, (gt + gb) / 2, 22, ui.sub, Ui.REG);
            return;
        }
        int n = c[0].length;
        float[] xs = new float[n], ys = new float[n];
        for (int k = 0; k < n; k++) {
            xs[k] = gl + (gr - gl) * Math.max(0, Math.min(100, c[0][k])) / 100f;
            ys[k] = gb - (gb - gt) * Math.max(0, Math.min(top, c[1][k])) / top;
        }
        ui.polyline(xs, ys, ui.battery, 4);
        ui.circle(xs[n - 1], ys[n - 1], 8, ui.battery);
    }

    private String usedKey, usedValue;

    /**
     * 0.2.2: cerchio del pacchetto da usare (ChargePack.use), ricalcolato solo quando cambiano colore, cerchio o
     * pacchetti (generation): onDraw non guarda i file a ogni disegno.
     */
    private String usedWheel(String color) {
        String wheel = Store.wheel(ctx), k = color + "|" + wheel + "|" + ChargePack.generation + "|" + ChargePack.busy();
        if (!k.equals(usedKey)) {
            usedKey = k;
            usedValue = ChargePack.use(ctx, color, wheel);
        }
        return usedValue;
    }

    private Bitmap stillBitmap() {
        String color = Store.color(ctx);
        String used = usedWheel(color);
        String key = color + "|" + used + (ui.day ? "g" : "n") + ChargePack.generation;
        if (!key.equals(stillKey)) {
            stillKey = key;
            still = used == null ? null : ChargeAnimView.still((d, ph) -> ChargePack.clip(ctx, color, used, d, ph), ui.day);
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

        // 0.2.2: durante l'invio (o l'attesa) si vede l'orario scelto; se non riesce si torna a quello letto
        int[] sSt = Comandi.orarioScelto(Cmd.SCHEDULE_START), sSp = Comandi.orarioScelto(Cmd.SCHEDULE_STOP);
        timeBox(284, 160, L.s(R.string.p_start), sSt != null ? hm(sSt[0], sSt[1]) : hm(st.resStH, st.resStM), on);
        zones.add(new Zone(284, 160, 664, 356, Z_START_T, 0));
        ui.textC("→", 716, 270, 56, ui.sub, Ui.REG);
        timeBox(776, 160, L.s(R.string.p_end), cont ? L.s(R.string.p_until_limit)
                : sSp != null ? hm(sSp[0], sSp[1]) : hm(st.resSpH, st.resSpM), on && !cont);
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
        // 0.1.7: il riquadro parte sotto la X di chiusura (in alto a destra)
        ui.rect(1236, 128, 1864, 360, 24, ui.warmBg);
        ui.icon("heat", 1290, 188, ui.warm);
        ui.wrap(L.s(R.string.h_title), 1340, 176, 30, 380, 36, ui.text, Ui.BOLD);
        ui.toggle(1748, 160, heatOn, can && st.heat >= 0 && prof(Cmd.HEAT) == 0);
        zones.add(new Zone(1728, 144, 1852, 224, Z_HEAT, heatOn ? 2 : 1));
        ui.wrap(L.s(R.string.h_desc), 1268, 270, 23, 570, 30, ui.sub, Ui.REG);
        ui.text(L.s(R.string.h_outside), 1268, 420, 24, ui.sub, Ui.REG);
        ui.text(Float.isNaN(st.outside) ? "--" : String.format(L.locale(), "%.0f °C", st.outside), 1268, 474, 48, ui.text, Ui.BOLD);
        ui.text(L.s(R.string.h_state), 1560, 420, 24, ui.sub, Ui.REG);
        ui.text(st.heat < 0 ? "--" : L.s(heatOn ? R.string.h_on : R.string.h_off), 1560, 474, 48, heatOn ? ui.warm : ui.text, Ui.BOLD);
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
        // 0.2.3 (issue #2): media della lista come le app originali, poi l'ultimo valore valido (con la sua ora, non
        // come se fosse di adesso), poi «--» con «Serve un po' di strada»: il numero non sparisce più a ogni lettura
        stat(284, L.s(R.string.c_avg), consumoText(), cUnit());
        String note = st.perKmFrom == Consumo.ULTIMO ? L.f(R.string.c_avg_last, java.text.DateFormat.getDateTimeInstance(
                java.text.DateFormat.SHORT, java.text.DateFormat.SHORT, L.locale()).format(new java.util.Date(st.perKmLastAt)))
                : st.perKmFrom == Consumo.NESSUNO ? L.s(R.string.c_avg_need) : null;
        if (note != null) ui.textFit(note, 284, 272, 20, 360, ui.sub, Ui.REG);
        // 0.2.6: un valore che su quest'auto non si legge mostra «--» e «non disponibile su questa auto», mai 0.
        // 0.2.7 (issue #2): sul CarService (SWI69/SWI132) l'auto dà solo kWh interi: «Dall'accensione» usa i kWh
        // calcolati dall'app nel viaggio in corso (tensione × corrente del pacco), e uno 0 dell'auto diventa «--» con
        // «meno di 1 kWh» invece di uno 0 che sembra un errore.
        boolean carInt = !Model.saic(ctx);
        Viaggi.Viaggio trip = carInt && sinceStart ? ViaggiStore.current() : null;
        boolean calc = trip != null && (trip.used >= 0.05f || trip.km >= Viaggi.MIN_KM);
        consStat(680, L.s(R.string.c_total), calc ? trip.used : tot, "kWh", carInt, calc);
        consStat(1060, L.s(R.string.c_acc), acc, "kWh", carInt, false);
        consStat(1440, L.s(R.string.c_regen), calc ? trip.regen : regen, "kWh" + (Float.isNaN(regenKm) || regenKm <= 0 ? "" : " · +" + Math.round(regenKm) + " " + unit()), carInt, calc);

        ui.panel(CL, 324, CR, CB);
        ui.text(L.s(R.string.c_trend), 284, 372, 30, ui.text, Ui.BOLD);
        ui.textR(cAxis(), 1852, 372, 22, ui.sub, Ui.REG);
        float[] v = st.history;
        if (v == null || v.length < 2) {
            ui.textC(L.s(R.string.c_none), (CL + CR) / 2, 530, 26, ui.sub, Ui.REG);
            return;
        }
        float gl = 300, gr = 1850, gt = 410, gb = 650;
        float mn = Float.MAX_VALUE, mx = 0;
        for (float x : v) {
            mn = Math.min(mn, x);
            mx = Math.max(mx, x);
        }
        float lo = (float) Math.floor(Math.max(0, mn - 2) / 2) * 2, hi = (float) Math.ceil((mx + 2) / 2) * 2;
        if (hi - lo < 4) hi = lo + 4;
        for (int g = 0; g <= 3; g++) {
            float val = lo + (hi - lo) * g / 3f;
            float yy = gb - (gb - gt) * g / 3f;
            ui.line(gl, yy, gr, ui.track);
            ui.textR(cTick(val), gl - 12, yy + 8, 20, ui.sub, Ui.REG);
        }
        float[] xs = new float[v.length], ys = new float[v.length];
        for (int i = 0; i < v.length; i++) {
            xs[i] = gl + (gr - gl) * i / (v.length - 1);
            ys[i] = gb - (gb - gt) * (v[i] - lo) / (hi - lo);
        }
        ui.polyline(xs, ys, ui.text, 5);
        // 0.2.3: la stessa media di «Consumo medio» (solo i valori validi, Consumo.media)
        float avg = Consumo.media(v);
        if (!Float.isNaN(avg)) {
            float ya = gb - (gb - gt) * (avg - lo) / (hi - lo);
            ui.dashed(gl, ya, gr, ya, ui.battery);
            ui.textR(L.f(R.string.c_avg_line, cTxt(avg)), gr, ya + 34, 22, ui.battery, Ui.BOLD);
        }
        ui.text(L.s(R.string.c_old), gl - 40, 684, 20, ui.sub, Ui.REG);
        ui.textR(L.s(R.string.c_new), gr + 14, 684, 20, ui.sub, Ui.REG);
    }

    /**
     * 0.2.7: valore dei consumi. calc = calcolato dall'app (con un decimale e la nota); carInt = l'auto dà kWh interi:
     * 0 diventa «--» con «meno di 1 kWh» e i valori si mostrano senza decimali finti.
     */
    private void consStat(float l, String label, float v, String unit, boolean carInt, boolean calc) {
        if (calc) {
            stat(l, label, num(v), unit);
            ui.textFit(L.s(R.string.c_calc_app), l, 272, 20, 360, ui.sub, Ui.REG);
        } else if (carInt && !Float.isNaN(v) && v < 0.5f) {
            stat(l, label, "--", "");
            ui.textFit(L.s(R.string.c_below_one), l, 272, 20, 360, ui.sub, Ui.REG);
        } else if (carInt && !Float.isNaN(v)) {
            stat(l, label, String.format(L.locale(), "%.0f", v), unit);
        } else {
            statOr(l, label, v, unit);
        }
    }

    private void statOr(float l, String label, float v, String unit) {
        if (Float.isNaN(v)) {
            stat(l, label, "--", "");
            ui.textFit(L.s(R.string.c_not_here), l, 272, 20, 360, ui.sub, Ui.REG);
        } else {
            stat(l, label, num(v), unit);
        }
    }

    private void stat(float l, String label, String value, String unit) {
        ui.textFit(label, l, 162, 24, 360, ui.sub, Ui.REG);
        float w = ui.text(value, l, 228, 60, ui.text, Ui.BOLD);
        ui.textFit(unit, l + w + 10, 228, 24, 340 - w, ui.sub, Ui.REG);
    }

    // ---- 5. STATISTICHE (0.1.8, issue #1) -------------------------------------------------------------------------

    /** 0.2.7: scelta «Ricariche | Viaggi» in alto a sinistra della scheda Statistiche. */
    private void statsSwitch() {
        float w1 = Math.max(184, ui.width(L.s(R.string.st_charges), 24, Ui.REG) + 56);
        float w2 = Math.max(160, ui.width(L.s(R.string.st_trips), 24, Ui.REG) + 56);
        ui.chip(L.s(R.string.st_charges), 284, 44, w1, 56, !statsTrips, true);
        ui.chip(L.s(R.string.st_trips), 284 + w1 + 12, 44, w2, 56, statsTrips, true);
        zones.add(new Zone(284, 44, 284 + w1, 100, Z_TRIPS, 0));
        zones.add(new Zone(284 + w1 + 12, 44, 284 + w1 + 12 + w2, 100, Z_TRIPS, 1));
        statsTitleX = 284 + w1 + 12 + w2 + 36;
    }

    private float statsTitleX = 700;

    private void stats() {
        if (statsTrips) {
            trips();
            return;
        }
        List<Ricariche.Sessione> all = Ricariche.list(ctx);
        long now = System.currentTimeMillis();
        int n = statsWeeks ? WEEKS : DAYS;
        float[][] b = Ricariche.buckets(all, statsWeeks, n, now);
        long[] starts = Ricariche.bucketStarts(statsWeeks, n, now);
        // ---- barre: kWh AC (verde) e DC (arancio) per giorno o settimana
        ui.panel(CL, CT, CR, 360);
        statsSwitch();
        float lx = statsTitleX + ui.textFit(L.s(R.string.t_energy), statsTitleX, 82, 30, 1300 - statsTitleX, ui.text, Ui.BOLD) + 40;
        ui.rect(lx, 64, lx + 20, 84, 6, ui.battery);
        ui.text("AC", lx + 30, 82, 20, ui.sub, Ui.REG);
        ui.rect(lx + 86, 64, lx + 106, 84, 6, ui.warm);
        ui.text("DC", lx + 116, 82, 20, ui.sub, Ui.REG);
        ui.chip(L.s(R.string.t_days), 1336, 44, 200, 56, !statsWeeks, true);
        ui.chip(L.s(R.string.t_weeks), 1548, 44, 232, 56, statsWeeks, true);
        zones.add(new Zone(1336, 44, 1536, 100, Z_ST_MODE, 0));
        zones.add(new Zone(1548, 44, 1780, 100, Z_ST_MODE, 1));
        float gl = 340, gr = 1860, gt = 140, gb = 290;
        float mx = 0, ac = 0, dc = 0;
        for (int k = 0; k < n; k++) {
            mx = Math.max(mx, b[0][k] + b[1][k]);
            ac += b[0][k];
            dc += b[1][k];
        }
        float top = mx < 10 ? 10 : (float) Math.ceil(mx * 1.1f / 10f) * 10f;
        for (int g = 0; g <= 2; g++) {
            float y = gb - (gb - gt) * g / 2f;
            ui.line(gl, y, gr, ui.track);
            ui.textR(String.format(L.locale(), "%.0f", top * g / 2f), gl - 12, y + 7, 18, ui.sub, Ui.REG);
        }
        ui.textR("kWh", gl - 12, gt - 16, 18, ui.sub, Ui.REG);
        float slot = (gr - gl) / n, bw = Math.min(56, slot * 0.6f);
        java.text.SimpleDateFormat lab = new java.text.SimpleDateFormat(statsWeeks ? "dd/MM" : "d", L.locale());
        for (int k = 0; k < n; k++) {
            float cx = gl + slot * (k + 0.5f);
            float hAc = (gb - gt) * b[0][k] / top, hDc = (gb - gt) * b[1][k] / top;
            if (hAc > 0.5f) ui.rect(cx - bw / 2, gb - hAc, cx + bw / 2, gb, 6, ui.battery);
            if (hDc > 0.5f) ui.rect(cx - bw / 2, gb - hAc - hDc, cx + bw / 2, gb - hAc, 6, ui.warm);
            ui.textC(lab.format(new java.util.Date(starts[k])), cx, gb + 28, 18, k == n - 1 ? ui.text : ui.sub, Ui.REG);
        }
        String per = statsWeeks ? L.f(R.string.t_period_weeks, WEEKS) : L.f(R.string.t_period_days, DAYS);
        ui.textFit(L.f(R.string.t_totals, kwh(ac), kwh(dc), kwh(ac + dc)) + " · " + per, 284, 346, 22, 1560, ui.text, Ui.MED);

        // ---- elenco delle ultime ricariche
        ui.panel(CL, 384, CR, CB);
        ui.text(L.s(R.string.t_last), 284, 432, 28, ui.text, Ui.BOLD);
        shown.clear();
        if (all == null) {
            ui.textC(L.s(R.string.t_loading), (CL + CR) / 2, 560, 24, ui.sub, Ui.REG);
            return;
        }
        if (all.isEmpty()) {
            ui.wrap(L.s(R.string.t_none), 284, 520, 24, 1500, 34, ui.sub, Ui.REG);
            return;
        }
        int pages = (all.size() + ROWS - 1) / ROWS;
        statsPage = Math.max(0, Math.min(statsPage, pages - 1));
        if (pages > 1) {
            ui.textR((statsPage + 1) + " / " + pages, 1700, 432, 22, ui.sub, Ui.REG);
            ui.chip("‹", 1716, 396, 64, 52, false, statsPage > 0);
            ui.chip("›", 1792, 396, 64, 52, false, statsPage < pages - 1);
            zones.add(new Zone(1716, 392, 1780, 452, Z_ST_PAGE, -1));
            zones.add(new Zone(1792, 392, 1856, 452, Z_ST_PAGE, 1));
        }
        java.text.SimpleDateFormat when = new java.text.SimpleDateFormat("dd/MM HH:mm", L.locale());
        for (int i = 0; i < ROWS; i++) {
            int k = statsPage * ROWS + i;
            if (k >= all.size()) break;
            Ricariche.Sessione x = all.get(k);
            shown.add(x);
            float y = 452 + i * 60;
            if (i > 0) ui.rect(284, y - 1, 1864, y + 1, 0, ui.bg);
            float base = y + 40;
            ui.text(when.format(new java.util.Date(x.start)), 284, base, 22, ui.sub, Ui.REG);
            ui.rect(470, y + 14, 540, y + 48, 17, x.dc ? ui.warm : ui.battery);
            ui.textC(x.dc ? "DC" : "AC", 505, y + 39, 20, 0xFFFFFFFF, Ui.BOLD);
            ui.text(duration(x.minutes()), 570, base, 22, ui.text, Ui.REG);
            ui.text(kwh(x.kwh) + " kWh", 760, base, 22, ui.text, Ui.MED);
            ui.text(Ricariche.pct(x.socFrom).replace(" %", "") + " → " + Ricariche.pct(x.socTo), 960, base, 22, ui.text, Ui.REG);
            ui.text(L.f(R.string.t_max_kw, String.format(L.locale(), "%.1f", x.maxKw)), 1180, base, 22, ui.sub, Ui.REG);
            if (x.partial) ui.text(L.s(R.string.t_partial), 1420, base, 22, ui.warm, Ui.REG);
            else if (x.estimated) ui.text(L.s(R.string.t_estimated), 1420, base, 22, ui.sub, Ui.REG);   // 0.2.6
            if (x.dc && x.points >= 2) {
                ui.chip(L.s(R.string.t_curve_btn), 1700, y + 6, 156, 48, false, true);
                zones.add(new Zone(1700, y, 1856, y + 60, Z_ST_CURVE, i));
            }
        }
    }

    // ---- 0.2.7: VIAGGI (storico dei consumi) -----------------------------------------------------------------------

    private void trips() {
        List<Viaggi.Viaggio> all = ViaggiStore.list(ctx);
        Viaggi.Viaggio live = ViaggiStore.current();
        long now = System.currentTimeMillis();
        int n = tripMode == Viaggi.MODO_MESI ? Viaggi.MESI : tripMode == Viaggi.MODO_SETTIMANE ? Viaggi.SETTIMANE : Viaggi.GIORNI;
        java.util.TimeZone tz = java.util.TimeZone.getDefault();
        float[][] m = Viaggi.medie(all, tripMode, n, now, tz);
        long[] starts = Viaggi.periodi(tripMode, n, now, tz);
        ui.panel(CL, CT, CR, 360);
        statsSwitch();
        float tw = ui.textFit(L.s(R.string.tr_title), statsTitleX, 82, 30, 1150 - statsTitleX, ui.text, Ui.BOLD);
        ui.textFit(cAxis(), statsTitleX + tw + 16, 82, 20, 1150 - statsTitleX - tw, ui.sub, Ui.REG);
        int[] labels = {R.string.t_days, R.string.t_weeks, R.string.tr_months};
        float x = 1780;
        float[] cw = new float[3];
        for (int i = 2; i >= 0; i--) {
            cw[i] = Math.max(170, ui.width(L.s(labels[i]), 24, Ui.REG) + 52);
            x -= cw[i];
            ui.chip(L.s(labels[i]), x, 44, cw[i], 56, tripMode == i, true);
            zones.add(new Zone(x, 44, x + cw[i], 100, Z_TR_MODE, i));
            x -= 12;
        }
        float gl = 340, gr = 1860, gt = 140, gb = 290;
        float mx = 0, km = 0, kwh = 0;
        for (int k = 0; k < n; k++) {
            if (!Float.isNaN(m[2][k])) mx = Math.max(mx, m[2][k]);
            km += m[0][k];
            kwh += m[1][k];
        }
        float top = mx < 20 ? 20 : (float) Math.ceil(mx * 1.1f / 5f) * 5f;
        for (int g = 0; g <= 2; g++) {
            float y = gb - (gb - gt) * g / 2f;
            ui.line(gl, y, gr, ui.track);
            ui.textR(cTick(top * g / 2f), gl - 12, y + 7, 18, ui.sub, Ui.REG);
        }
        float slot = (gr - gl) / n, bw = Math.min(56, slot * 0.6f);
        java.text.SimpleDateFormat lab = new java.text.SimpleDateFormat(tripMode == Viaggi.MODO_MESI ? "MMM" : tripMode == Viaggi.MODO_SETTIMANE ? "dd/MM" : "d", L.locale());
        for (int k = 0; k < n; k++) {
            float cx = gl + slot * (k + 0.5f);
            float v = m[2][k];
            if (!Float.isNaN(v) && v > 0) {
                float h = (gb - gt) * Math.min(v, top) / top;
                ui.rect(cx - bw / 2, gb - h, cx + bw / 2, gb, 6, ui.text);
                if (slot >= 70) ui.textC(cTxt(v), cx, gb - h - 8, 16, ui.sub, Ui.REG);
            }
            ui.textC(lab.format(new java.util.Date(starts[k])), cx, gb + 28, 18, k == n - 1 ? ui.text : ui.sub, Ui.REG);
        }
        String per = tripMode == Viaggi.MODO_MESI ? L.f(R.string.tr_period_months, n)
                : tripMode == Viaggi.MODO_SETTIMANE ? L.f(R.string.t_period_weeks, n) : L.f(R.string.t_period_days, n);
        String avg = km >= 1 ? cTxt(kwh / km * 100f) : "--";   // energia / distanza, convertita solo alla fine
        ui.textFit(L.f(R.string.tr_totals, String.format(L.locale(), "%.0f", km), kwh(Math.max(0, kwh)), avg, cUnit()) + " · " + per, 284, 346, 22, 1560, ui.text, Ui.MED);

        // ---- elenco: il viaggio in corso in cima, poi gli ultimi salvati
        ui.panel(CL, 384, CR, CB);
        ui.text(L.s(R.string.tr_last), 284, 432, 28, ui.text, Ui.BOLD);
        tripShown.clear();
        List<Viaggi.Viaggio> rows = new ArrayList<>();
        if (live != null) rows.add(live);
        if (all != null) rows.addAll(all);
        if (all == null && live == null) {
            ui.textC(L.s(R.string.t_loading), (CL + CR) / 2, 560, 24, ui.sub, Ui.REG);
            return;
        }
        if (rows.isEmpty()) {
            ui.wrap(L.s(R.string.tr_none), 284, 520, 24, 1500, 34, ui.sub, Ui.REG);
            return;
        }
        int pages = (rows.size() + ROWS - 1) / ROWS;
        tripPage = Math.max(0, Math.min(tripPage, pages - 1));
        if (pages > 1) {
            ui.textR((tripPage + 1) + " / " + pages, 1700, 432, 22, ui.sub, Ui.REG);
            ui.chip("‹", 1716, 396, 64, 52, false, tripPage > 0);
            ui.chip("›", 1792, 396, 64, 52, false, tripPage < pages - 1);
            zones.add(new Zone(1716, 392, 1780, 452, Z_TR_PAGE, -1));
            zones.add(new Zone(1792, 392, 1856, 452, Z_TR_PAGE, 1));
        }
        java.text.SimpleDateFormat when = new java.text.SimpleDateFormat("dd/MM HH:mm", L.locale());
        for (int i = 0; i < ROWS; i++) {
            int k = tripPage * ROWS + i;
            if (k >= rows.size()) break;
            Viaggi.Viaggio v = rows.get(k);
            boolean isLive = v == live;
            tripShown.add(v);
            float y = 452 + i * 60;
            if (i > 0) ui.rect(284, y - 1, 1864, y + 1, 0, ui.bg);
            float base = y + 40;
            if (isLive) {
                ui.rect(284, y + 14, 284 + 150, y + 48, 17, ui.chip);
                ui.textC(L.s(R.string.tr_live), 284 + 75, y + 39, 20, ui.text, Ui.BOLD);
            } else {
                ui.text(when.format(new java.util.Date(v.start)), 284, base, 22, ui.sub, Ui.REG);
            }
            ui.text(duration((int) v.minutes()), 470, base, 22, ui.text, Ui.REG);
            ui.text(String.format(L.locale(), "%.1f km", v.km), 640, base, 22, ui.text, Ui.MED);
            ui.text(kwh(v.used) + " kWh", 820, base, 22, ui.text, Ui.REG);
            ui.text("+" + kwh(v.regen) + " kWh", 1000, base, 22, ui.battery, Ui.REG);
            float a = v.avg();
            ui.text(cTxt(a) + " " + cUnit(), 1190, base, 22, ui.text, Ui.MED);
            float su = v.socUsed();
            if (!Float.isNaN(su)) ui.text(String.format(L.locale(), "%.0f %%", su), 1520, base, 22, ui.sub, Ui.REG);
            if (v.points >= 2) {
                ui.chip(L.s(R.string.tr_graph_btn), 1700, y + 6, 156, 48, false, true);
                zones.add(new Zone(1700, y, 1856, y + 60, Z_TR_GRAPH, i));
            }
        }
    }

    /** Apre il grafico di un viaggio (quello in corso dal vivo, gli altri letti dal thread di lavoro). */
    private void openTrip(Viaggi.Viaggio v) {
        tripOf = v;
        tripTouchX = -1;
        tripLive = v.start == (ViaggiStore.current() == null ? -1 : ViaggiStore.current().start);
        tripPts = null;
        tripLoading = !tripLive;
        if (!tripLive) {
            Auto.get(ctx).work().post(() -> {
                float[] d = ViaggiStore.readGraph(ctx, v.start);
                post(() -> {
                    if (tripOf == v) {
                        tripPts = d;
                        tripLoading = false;
                        invalidate();
                    }
                });
            });
        }
        invalidate();
    }

    /** Grafico del viaggio sopra la schermata, con la X piccola dei pannelli. */
    private void tripGraph() {
        Viaggi.Viaggio v = tripOf;
        if (tripLive) {
            Viaggi.Viaggio c = ViaggiStore.current();
            if (c != null) v = c;
            tripPts = ViaggiStore.currentPoints();
        }
        ui.panel(140, 60, 1780, 660);
        zones.add(new Zone(140, 60, 1780, 660, Z_BLOCK, 0));
        java.text.SimpleDateFormat when = new java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", L.locale());
        ui.text(L.s(R.string.tr_graph_title), 196, 124, 30, ui.text, Ui.BOLD);
        ui.text((tripLive ? L.s(R.string.tr_live) : when.format(new java.util.Date(v.start))) + " · " + duration((int) v.minutes())
                + " · " + String.format(L.locale(), "%.1f km", v.km), 196, 164, 22, ui.sub, Ui.REG);
        zones.add(new Zone(270, 220, 1360, 600, Z_TR_TOUCH, 0));   // 0.2.8: valore sotto il dito
        if (cu() == Unita.MIKWH) ui.textR(cAxis(), 1360, 164, 20, ui.sub, Ui.REG);   // l'asse resta in kWh/100 km
        smallClose("grafico del viaggio", 1780, 60, Z_TR_CLOSE);
        tripChart(tripLoading ? null : tripPts, 270, 220, 1360, 600, L.s(tripLoading ? R.string.t_loading : R.string.tr_graph_missing));
        float a = v.avg(), su = v.socUsed();
        ui.text(L.s(R.string.tr_avg), 1430, 236, 24, ui.sub, Ui.REG);
        float w = ui.text(cTxt(a), 1430, 296, 52, ui.text, Ui.BOLD);
        ui.text(cUnit(), 1430 + w + 10, 296, 22, ui.sub, Ui.REG);
        ui.text(L.s(R.string.tr_used), 1430, 356, 24, ui.sub, Ui.REG);
        ui.text(kwh(v.used) + " kWh", 1430, 404, 40, ui.text, Ui.BOLD);
        ui.text(L.s(R.string.tr_regen), 1430, 458, 24, ui.sub, Ui.REG);
        ui.text(kwh(v.regen) + " kWh", 1430, 506, 40, ui.battery, Ui.BOLD);
        ui.text(L.s(R.string.tr_battery), 1430, 560, 24, ui.sub, Ui.REG);
        ui.text(Float.isNaN(su) ? "--" : String.format(L.locale(), "%.0f %%", su), 1430, 608, 40, ui.text, Ui.BOLD);
    }

    /**
     * Consumo del viaggio in kWh/100 km, scala fissa da −10 a 30 come il launcher: barre sopra lo zero col colore del
     * testo, recupero sotto lo zero in verde (Ui.battery). Un punto ogni 2 s, ridotto alla larghezza del grafico.
     */
    private void tripChart(float[] pts, float gl, float gt, float gr, float gb, String empty) {
        for (int g = (int) Viaggi.SCALA_MIN; g <= (int) Viaggi.SCALA_MAX; g += 10) {
            float y = gb - (gb - gt) * Viaggi.scala(g);
            if (g == 0) ui.rect(gl, y - 1.5f, gr, y + 1.5f, 0, ui.sub);
            else ui.line(gl, y, gr, ui.track);
            ui.textR(cTick(g), gl - 12, y + 7, 18, ui.sub, Ui.REG);
        }
        if (pts == null || pts.length < 2) {
            ui.textC(empty, (gl + gr) / 2, (gt + gb) / 2, 24, ui.sub, Ui.REG);
            return;
        }
        float[] r = Viaggi.riduci(pts, (int) ((gr - gl) / 4));
        float zero = gb - (gb - gt) * Viaggi.scala(0), cw = (gr - gl) / r.length;
        for (int i = 0; i < r.length; i++) {
            if (Float.isNaN(r[i])) continue;
            float y = gb - (gb - gt) * Viaggi.scala(r[i]);
            float l = gl + i * cw, rr = l + Math.max(1.5f, cw - 1);
            if (r[i] >= 0) ui.rect(l, Math.min(y, zero - 1), rr, zero, 0, ui.text);
            else ui.rect(l, zero, rr, Math.max(y, zero + 1), 0, ui.battery);
        }
        if (tripTouchX >= gl && tripTouchX < gr) {   // 0.2.8: valore sotto il dito, nell'unità scelta
            int k = Math.min(r.length - 1, (int) ((tripTouchX - gl) / cw));
            ui.rect(tripTouchX - 1.5f, gt, tripTouchX + 1.5f, gb, 0, ui.sub);
            String t = cTxt(r[k]) + " " + cUnit();
            float tw = ui.width(t, 22, Ui.BOLD) + 32;
            float bx = Math.max(gl, Math.min(gr - tw, tripTouchX - tw / 2));
            ui.rect(bx, gt - 50, bx + tw, gt - 10, 20, ui.chip);
            ui.textC(t, bx + tw / 2, gt - 22, 22, ui.text, Ui.BOLD);
        }
    }

    /**
     * Esporta le statistiche in CSV nella cartella Download (permesso di scrittura concesso da sola, con la firma di
     * sistema); se non si può, nella cartella dell'app su /sdcard/Android/data. Thread di lavoro.
     */
    private void exportStats() {
        Auto.get(ctx).work().post(() -> {
            String name = "MG4Energia-statistiche-" + new java.text.SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(new java.util.Date()) + ".csv";
            java.io.File dir = null;
            try {
                String perm = "android.permission.WRITE_EXTERNAL_STORAGE";
                if (ctx.checkSelfPermission(perm) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    android.content.pm.PackageManager pm = ctx.getPackageManager();
                    pm.getClass().getMethod("grantRuntimePermission", String.class, String.class, android.os.UserHandle.class)
                            .invoke(pm, ctx.getPackageName(), perm, android.os.Process.myUserHandle());
                }
                if (ctx.checkSelfPermission(perm) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    dir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS);
                    if (!dir.isDirectory() && !dir.mkdirs()) dir = null;
                }
            } catch (Throwable ignored) {
                dir = null;
            }
            if (dir == null) dir = ctx.getExternalFilesDir(null);
            int n = dir == null ? -1 : Ricariche.export(ctx, new java.io.File(dir, name));
            String where = dir == null ? "-" : dir.getAbsolutePath();
            Store.event(ctx, n >= 0 ? "statistiche: esportate " + n + " ricariche in " + where : "statistiche: esportazione non riuscita (" + where + ")");
            String msg = n >= 0 ? L.f(R.string.u_exported, where + "/" + name) : L.s(R.string.u_export_failed);
            post(() -> showBanner(msg));
        });
    }

    private static String kwh(float v) {
        return String.format(L.locale(), v >= 100 ? "%.0f" : "%.1f", v);
    }

    /** Apre la curva di una ricarica DC salvata (la legge il thread di lavoro). */
    private void openCurve(Ricariche.Sessione x) {
        curveOf = x;
        curveData = null;
        curveLoading = true;
        Auto.get(ctx).work().post(() -> {
            float[][] d = Ricariche.readCurve(ctx, x.start);
            post(() -> {
                if (curveOf == x) {
                    curveData = d;
                    curveLoading = false;
                    invalidate();
                }
            });
        });
        invalidate();
    }

    /** Curva salvata, sopra la schermata, con la X piccola dei pannelli (0.2.4; prima il riquadro 72). */
    private void savedCurve() {
        Ricariche.Sessione x = curveOf;
        ui.panel(140, 60, 1780, 660);
        java.text.SimpleDateFormat when = new java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", L.locale());
        ui.text(L.s(R.string.r_dc_curve), 196, 124, 30, ui.text, Ui.BOLD);
        ui.text(when.format(new java.util.Date(x.start)) + " · " + Ricariche.pct(x.socFrom).replace(" %", "") + " → "
                + Ricariche.pct(x.socTo) + (x.partial ? " · " + L.s(R.string.t_partial) : x.estimated ? " · " + L.s(R.string.t_estimated) : ""),
                196, 164, 22, ui.sub, Ui.REG);
        zones.add(new Zone(140, 60, 1780, 660, Z_BLOCK, 0));
        smallClose("curva salvata", 1780, 60, Z_CURVE_CLOSE);   // 0.2.4: X piccola tonda, regola X e ingranaggio
        String empty = L.s(curveLoading ? R.string.t_loading : R.string.t_curve_missing);
        curveChart(curveLoading ? null : curveData, 260, 220, 1360, 570, x.maxKw, empty);
        sideValue(1430, 260, L.s(R.string.r_max), x.maxKw);
        ui.text(L.s(R.string.t_energy_short), 1430, 390, 24, ui.sub, Ui.REG);
        ui.text(kwh(x.kwh) + " kWh", 1430, 452, 52, ui.text, Ui.BOLD);
        ui.text(L.s(R.string.t_duration), 1430, 520, 24, ui.sub, Ui.REG);
        ui.text(duration(x.minutes()), 1430, 582, 52, ui.text, Ui.BOLD);
    }

    // ---- 0.2.4: licenza (regola comune GPL-3.0 o successive) ----------------------------------------------------------

    /** Riquadro della licenza (licView 1) o testo completo scorrevole (licView 2), con la X piccola. */
    private void license() {
        if (licView == 2) {
            licenseText();
            return;
        }
        ui.panel(260, 70, 1660, 650);
        zones.add(new Zone(260, 70, 1660, 650, Z_BLOCK, 0));
        ui.text(L.s(R.string.s_license), 310, 146, 34, ui.text, Ui.BOLD);
        smallClose("licenza", 1660, 70, Z_LIC_CLOSE);
        float y = ui.wrap(L.f(R.string.lic_copy, L.s(R.string.app_name)), 310, 214, 26, 1300, 36, ui.text, Ui.REG);
        y = ui.wrap(L.s(R.string.lic_free), 310, y + 12, 23, 1300, 32, ui.sub, Ui.REG);
        y = ui.wrap(L.s(R.string.lic_warranty), 310, y + 4, 23, 1300, 32, ui.sub, Ui.REG);
        y = ui.wrap(L.f(R.string.lic_source, SOURCE_URL), 310, y + 4, 23, 1300, 32, ui.sub, Ui.REG);
        y = ui.wrap(L.s(R.string.lic_third_title).toUpperCase(L.locale()), 310, y + 22, 19, 1300, 28, ui.sub, Ui.MED);
        ui.wrap(L.s(R.string.lic_third), 310, y + 2, 23, 1300, 32, ui.sub, Ui.REG);
        String btn = L.s(R.string.lic_read_btn);
        float w = Math.max(360, ui.width(btn, 26, Ui.BOLD) + 80);
        ui.button(btn, 1660 - 50 - w, 556, w, 64, false, true);
        zones.add(new Zone(1660 - 50 - w, 548, 1660 - 50, 628, Z_LICENSE, 2));
    }

    /** Area del testo completo (coordinate della schermata 1920×720). */
    private static final float LT_L = 100, LT_T = 150, LT_R = 1820, LT_B = 670, LT_LINE = 30, LT_SIZE = 21;

    private void licenseText() {
        ui.panel(60, 30, 1860, 690);
        zones.add(new Zone(60, 30, 1860, 690, Z_BLOCK, 0));
        ui.textFit(L.s(R.string.lic_full_title), 100, 106, 30, 1560, ui.text, Ui.BOLD);
        smallClose("testo della licenza", 1860, 30, Z_LIC_CLOSE);
        List<String> lines = licenseLines();
        if (lines.isEmpty()) {
            ui.text(L.s(R.string.lic_missing), LT_L, LT_T + 40, 24, ui.sub, Ui.REG);
            return;
        }
        licScroll = clampLic(licScroll);
        ui.c.save();
        ui.c.clipRect(LT_L, LT_T, LT_R, LT_B);
        int first = Math.max(0, (int) (licScroll / LT_LINE));
        for (int k = first; k < lines.size(); k++) {
            float base = LT_T + 24 + k * LT_LINE - licScroll;
            if (base - LT_LINE > LT_B) break;
            ui.text(lines.get(k), LT_L, base, LT_SIZE, ui.sub, Ui.REG);
        }
        ui.c.restore();
        // barra di scorrimento sottile, colori della palette
        float total = lines.size() * LT_LINE + 24, view = LT_B - LT_T;
        if (total > view) {
            float bh = Math.max(40, view * view / total), by = LT_T + (view - bh) * licScroll / (total - view);
            ui.rect(LT_R + 12, LT_T, LT_R + 18, LT_B, 3, ui.track);
            ui.rect(LT_R + 12, by, LT_R + 18, by + bh, 3, ui.sub);
        }
        zones.add(new Zone(LT_L, LT_T, LT_R + 30, LT_B, Z_LIC_TEXT, 0));
    }

    private float clampLic(float v) {
        float total = licenseLines().size() * LT_LINE + 24, view = LT_B - LT_T;
        return Math.max(0, Math.min(v, Math.max(0, total - view)));
    }

    /** Righe del file LICENSE dentro l'APK (assets), lette una volta; vuoto se manca. */
    private List<String> licenseLines() {
        if (licLines == null) licLines = readLicense(ctx);
        return licLines;
    }

    static List<String> readLicense(Context c) {
        List<String> out = new ArrayList<>();
        try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(
                c.getAssets().open("LICENSE"), java.nio.charset.StandardCharsets.UTF_8))) {
            String l;
            while ((l = r.readLine()) != null) out.add(l.replace("\t", "    "));
        } catch (Throwable ignored) {
            out.clear();
        }
        return out;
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
        ui.textFit(L.s(R.string.v_title), 1096, 84, 30, 680, ui.text, Ui.BOLD);   // 0.1.7: spazio per la X
        ui.textFit(L.s(R.string.v_sub), 1096, 122, 23, 680, ui.sub, Ui.REG);
        int lim = drag != null && drag.id == Z_V2L_LIMIT ? dragValue : Stato.v2xPercent(shown(Cmd.V2L_LIMIT, st.v2xLimitCode));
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

    // ---- 5. IMPOSTAZIONI (modello del launcher MG4) ------------------------------------------------------------------
    // Menu a sinistra con le sezioni (nome + una riga) e lo stato della versione in fondo; a destra voci raggruppate in
    // riquadri, interruttori a destra, scelte come bottoni affiancati, X per chiudere. "Aspetto e lingua" e "Sistema"
    // come in tutte le app MG4; Disinstalla in fondo a Sistema.

    // 0.2.6: «Collegamenti» (ABRP) prima di «Aspetto e lingua». I numeri restano quelli di prima (5 = Collegamenti), cambia
    // solo l'ordine in cui si vedono; senza la chiave ABRP nell'APK la sezione non c'è. Voci alte 74 a passo 80 (6 voci).
    private static final int SEC_CHARGE = 0, SEC_ORIG = 1, SEC_CHECKS = 2, SEC_LOOK = 3, SEC_SYSTEM = 4, SEC_LINKS = 5;
    private static final String[] SEC_ICONS = {"bolt", "swap", "check", "palette", "gear", "link"};
    private static final int[] SEC_NAMES = {R.string.sec_charge, R.string.sec_orig, R.string.sec_checks, R.string.sec_look,
            R.string.sec_system, R.string.sec_links};
    private static final int[] SEC_SUBS = {R.string.sec_charge_sub, R.string.sec_orig_sub, R.string.sec_checks_sub,
            R.string.sec_look_sub, R.string.sec_system_sub, R.string.sec_links_sub};
    private static final int[] SEC_ORDER = {SEC_CHARGE, SEC_ORIG, SEC_CHECKS, SEC_LINKS, SEC_LOOK, SEC_SYSTEM};
    private static final float SEC_STEP = 80, SEC_H = 74;

    private static boolean secShown(int sec) {
        return sec != SEC_LINKS || AbrpInvio.chiave();
    }
    private static final float RL = 505, RR = 1856;   // colonna di destra

    private void settings() {
        ui.panel(20, 20, 1900, 700);
        ui.rect(460, 20, 462, 700, 0, ui.track);
        ui.text(L.s(R.string.set_title), 56, 86, 34, ui.text, Ui.REG);
        if (!secShown(setSec)) setSec = SEC_CHARGE;
        int row = 0;
        for (int i : SEC_ORDER) {
            if (!secShown(i)) continue;
            float top = 116 + row++ * SEC_STEP;
            boolean on = i == setSec;
            if (on) {
                ui.rect(44, top, 436, top + SEC_H, 20, ui.chip);
                ui.rect(40, top + 17, 44, top + SEC_H - 17, 2, ui.text);
            }
            ui.rect(64, top + 11, 116, top + 63, 14, on ? ui.text : ui.chip);
            ui.icon(SEC_ICONS[i], 90, top + 37, 30, on ? ui.panel : ui.text);
            ui.textFit(L.s(SEC_NAMES[i]), 134, top + 34, 26, 290, ui.text, Ui.REG);
            ui.textFit(L.s(SEC_SUBS[i]), 134, top + 60, 18, 290, ui.sub, Ui.REG);
            zones.add(new Zone(44, top, 436, top + SEC_H, Z_SEC, i));
        }
        // versione in fondo al menu
        ui.rect(44, 606, 436, 676, 20, ui.chip);
        boolean newer = updRelease != null && updRelease.newer || Updater.get(ctx).last() != null && Updater.get(ctx).last().newer;
        boolean known = Updater.get(ctx).last() != null;
        ui.icon(newer || !known ? "info" : "check", 74, 641, 28, newer ? ui.warm : known ? ui.battery : ui.sub);
        ui.textFit(L.f(R.string.s_version, BuildInfo.version(ctx)), 102, 636, 22, 320, ui.text, Ui.REG);
        ui.textFit(updateState(), 102, 662, 18, 320, ui.sub, Ui.REG);
        zones.add(new Zone(44, 606, 436, 676, Z_SEC, SEC_SYSTEM));

        ui.text(L.s(SEC_NAMES[setSec]), RL, 100, 38, ui.text, Ui.REG);
        smallClose("impostazioni", 1900, 20, Z_SET_CLOSE);
        switch (setSec) {
            case SEC_CHARGE: secCharge(); break;
            case SEC_ORIG: secOriginal(); break;
            case SEC_CHECKS: secChecks(); break;
            case SEC_LOOK: secLook(); break;
            case SEC_LINKS: secLinks(); break;
            default: secSystem(); break;
        }
    }

    /** Stato della versione (menu e Sistema). */
    private String updateState() {
        Updater u = Updater.get(ctx);
        if (u.busy() && updText != null) return updText;
        if (updRelease != null && updRelease.newer) return L.f(R.string.u_available, updRelease.version);
        Updater.Release r = u.last();
        if (r != null) return r.newer ? L.f(R.string.u_available, r.version) : L.s(R.string.s_up_to_date);
        return L.s(R.string.s_never_checked);
    }

    /** Intestazione del gruppo (maiuscolo, piccolo) e riquadro di n righe alte h; restituisce la y della prima riga. */
    private float group(float y, int title, int rows, float h) {
        ui.text(L.s(title).toUpperCase(L.locale()), RL, y + 22, 19, ui.sub, Ui.MED);
        float top = y + 40;
        ui.rect(RL, top, RR, top + rows * h, 22, ui.chip);
        for (int i = 1; i < rows; i++) ui.rect(RL + 28, top + i * h - 1, RR - 28, top + i * h + 1, 0, ui.bg);
        return top;
    }

    /** Riga: titolo e sottotitolo a sinistra (spazio fino a maxW), il comando lo disegna chi chiama a destra. */
    private void line2(float top, float h, String title, String sub, float maxW) {
        boolean two = sub != null && !sub.isEmpty();
        ui.textFit(title, RL + 28, top + (two ? h / 2 - 4 : h / 2 + 9), 26, maxW, ui.text, Ui.REG);
        if (two) ui.textFit(sub, RL + 28, top + h / 2 + 26, 20, maxW, ui.sub, Ui.REG);
    }

    private void toggleRow(float top, float h, String title, String sub, boolean on, int zone, int arg, boolean enabled) {
        line2(top, h, title, sub, 1150);
        ui.toggle(RR - 28 - 88, top + h / 2 - 24, on, enabled);
        zones.add(new Zone(RR - 260, top, RR, top + h, zone, arg));
    }

    /** Bottone a destra della riga. */
    private void rowButton(float top, float h, String label, int zone, int arg, boolean enabled, boolean danger) {
        float w = Math.max(170, ui.width(label, 24, Ui.REG) + 56);
        ui.choice(label, RR - 28 - w, top + (h - 60) / 2, w, 60, false, enabled, danger);
        zones.add(new Zone(RR - 28 - w, top, RR, top + h, zone, arg));
    }

    private void secCharge() {
        float top = group(130, R.string.g_anim, 2, 96);
        toggleRow(top, 96, L.s(R.string.s_anim), L.s(R.string.s_anim_sub2), Store.animation(ctx), Z_ANIM, 0, true);
        // colore dell'auto: i pallini del launcher; spenti se il colore arriva dal launcher
        boolean fromLauncher = Store.launcherColor(ctx) != null;
        String col = Store.color(ctx);
        line2(top + 96, 96, L.s(R.string.s_color), fromLauncher ? L.f(R.string.dg_d_color_launcher, col)
                : L.f(R.string.dg_d_color_manual, col), 820);
        for (int i = 0; i < Store.CAR_COLORS.length; i++) {
            float cx = RR - 28 - 20 - (Store.CAR_COLORS.length - 1 - i) * 54, cy = top + 96 + 48;
            boolean sel = Store.CAR_COLORS[i].equals(col);
            ui.circle(cx, cy, sel ? 22 : 20, sel ? ui.text : ui.track);   // anello: si vede anche il bianco sul bianco
            ui.circle(cx, cy, sel ? 17 : 18.5f, fromLauncher && !sel ? (Store.CAR_COLOR_VALUES[i] & 0x00FFFFFF) | 0x59000000
                    : Store.CAR_COLOR_VALUES[i]);
            zones.add(new Zone(cx - 27, top + 96, cx + 27, top + 192, Z_COLOR, i));
        }
    }

    private void secOriginal() {
        boolean ver = Guardiano.verified(ctx), has = Guardiano.hasOriginal(ctx);
        float top = group(130, R.string.g_orig, 2, 96);
        toggleRow(top, 96, L.s(R.string.s_replace), ver ? L.f(R.string.s_replace_ok, Guardiano.originalVersion(ctx))
                : L.s(R.string.s_replace_no), Store.replace(ctx), Z_REPLACE, 0, true);
        line2(top + 96, 96, L.s(R.string.s_orig_app), has ? Guardiano.originalVersion(ctx) : L.s(R.string.s_absent), 1100);
        rowButton(top + 96, 96, L.s(R.string.s_open), Z_ORIGINAL, 0, has, false);
    }

    private void secChecks() {
        boolean busy = Autodiagnosi.busy();
        float top = group(122, R.string.g_checks, 3, 84);
        long at = Store.diagAt(ctx);
        String when = at == 0 ? L.s(R.string.dg_never) : L.f(R.string.dg_last,
                new java.text.SimpleDateFormat("dd/MM HH:mm", Locale.ROOT).format(new java.util.Date(at)))
                + " · " + L.s(Guardiano.verified(ctx) ? R.string.dg_d_verified : R.string.dg_d_not_verified);
        line2(top, 84, L.s(R.string.dg_title), when, 1000);
        rowButton(top, 84, L.s(Autodiagnosi.running() ? R.string.dg_running : R.string.dg_b_rerun), Z_CHECK, 0, !busy, false);
        toggleRow(top + 84, 84, L.s(R.string.s_autotest), L.s(R.string.s_autotest_sub), Store.autoTest(ctx), Z_AUTOTEST, 0, true);
        java.util.Map<String, String> pr = Profilo.all(ctx);
        int ok = 0, no = 0;
        for (Map.Entry<String, String> e : pr.entrySet())
            if (e.getKey().startsWith("prova.")) {
                if (Profilo.OK.equals(e.getValue())) ok++;
                else if (Profilo.NO.equals(e.getValue()) || Profilo.NO_ONCE.equals(e.getValue())) no++;
            }
        line2(top + 168, 84, L.s(R.string.dg_group_test), ok + no == 0 ? L.s(R.string.s_test_never)
                : L.f(R.string.s_test_result, ok, no), 1000);
        rowButton(top + 168, 84, L.s(R.string.dg_b_test), Z_DIAG_TEST, 0, !busy, false);

        // risultato su quest'auto: due colonne
        float t2 = group(top + 252 + 14, R.string.g_result, 5, 40);
        String[] keys = {Profilo.F_STATUS, Profilo.F_SOC, Profilo.F_LIMIT, Profilo.F_CURRENT, Profilo.F_CTRL, Profilo.F_SCHED,
                Profilo.F_HEAT, Profilo.F_V2L, Profilo.F_CONS, Profilo.F_GEAR};
        int[] rowNames = {R.string.k_status, R.string.k_soc, R.string.k_limit, R.string.k_current, R.string.k_charge,
                R.string.k_schedule, R.string.k_heat, R.string.k_v2l, R.string.k_consumption, R.string.dg_gear};
        Cmd[] cmds = {null, null, Cmd.LIMIT, Cmd.CURRENT, null, Cmd.SCHEDULE_START, Cmd.HEAT, Cmd.V2L_LIMIT, null, null};
        float colW = (RR - RL) / 2;
        for (int i = 0; i < keys.length; i++) {
            float x = RL + (i < 5 ? 0 : colW), y = t2 + (i % 5) * 40 + 28;
            ui.textFit(L.s(rowNames[i]), x + 28, y, 21, colW - 300, ui.text, Ui.REG);
            String v = pr.get(keys[i]);
            String t = cmds[i] == null ? null : pr.get(Profilo.cmdKey(cmds[i]));
            boolean bad = Profilo.MANCA.equals(v) || Profilo.NO.equals(t);
            String val = v == null ? L.s(R.string.dg_e_unknown) : Profilo.OK.equals(v) ? L.s(R.string.s_ok)
                    : Profilo.ASSENTE.equals(v) ? L.s(R.string.s_absent) : L.s(R.string.dg_e_missing);
            if (Profilo.OK.equals(t)) val += " · " + L.s(R.string.dg_e_tested);
            else if (Profilo.NO.equals(t)) val += " · " + L.s(R.string.dg_e_failed);
            else if (Profilo.NO_ONCE.equals(t)) val += " · " + L.s(R.string.dg_e_retry);   // un fallimento: resta acceso
            ui.textR(val, x + colW - 28, y, 21, bad ? ui.warm : Profilo.OK.equals(v) ? ui.battery : ui.sub, Ui.MED);
        }
    }

    private void secLook() {
        float top = group(130, R.string.g_theme, 1, 96);
        if (Tema.followsLauncher(ctx)) {
            // 0.2.7 (regola comune): il launcher scrive mg4_tema: la scelta si nasconde (resta salvata) e c'è la riga
            line2(top, 96, L.s(R.string.s_theme), L.s(R.string.s_theme_launcher), 1500);
        } else {
            line2(top, 96, L.s(R.string.s_theme), L.s(R.string.s_theme_sub), 700);
            int tm = Store.themeMode(ctx);
            int[] names = {R.string.s_auto, R.string.s_light, R.string.s_dark};
            for (int i = 0; i < 3; i++) {
                float x = RR - 28 - (3 - i) * 182 + 12;
                ui.choice(L.s(names[i]), x, top + 18, 170, 60, tm == i, true, false);
                zones.add(new Zone(x, top, x + 170, top + 96, Z_THEME, i));
            }
        }
        float t2 = group(top + 96 + 20, R.string.g_lang_units, 2, 96);
        String lang = Store.language(ctx);
        line2(t2, 96, L.s(R.string.s_lang), L.AUTO.equals(lang) ? L.s(R.string.s_lang_auto) : L.nameOf(lang), 360);
        int n = L.CODES.length + 1;
        float w = 96, gap = 10, x0 = RR - 28 - n * w - (n - 1) * gap;
        for (int i = 0; i < n; i++) {
            String code = i == 0 ? L.AUTO : L.CODES[i - 1];
            String label = i == 0 ? L.s(R.string.s_auto) : code.toUpperCase(Locale.ROOT);
            float x = x0 + i * (w + gap);
            ui.choice(label, x, t2 + 18, w, 60, code.equals(lang), true, false);
            zones.add(new Zone(x, t2, x + w, t2 + 96, Z_LANG, i));
        }
        // 0.2.8 (issue #4): unità del consumo; separata dai km/miglia, che restano quelli dell'auto
        float tu = t2 + 96;
        line2(tu, 96, L.s(R.string.s_cons_unit), L.s(R.string.s_cons_unit_sub), 900);
        int cu = cu();
        int[] un = {R.string.c_unit_per100, R.string.c_unit_mikwh};
        for (int i = 0; i < un.length; i++) {
            float x = RR - 28 - (un.length - i) * 222 + 12;
            ui.choice(L.s(un[i]), x, tu + 18, 210, 60, cu == i, true, false);
            zones.add(new Zone(x, tu, x + 210, tu + 96, Z_UNIT, i));
        }
        // 0.2.2: cerchi dell'animazione; se il launcher scrive mg4_car_wheel si vede il suo con «scelto nel launcher»
        float t3 = group(tu + 96 + 20, R.string.g_anim, 1, 96);
        boolean fromLauncher = Store.launcherWheel(ctx) != null;
        String wheel = Store.wheel(ctx);
        line2(t3, 96, L.s(R.string.s_wheels), L.s(fromLauncher ? R.string.s_wheels_launcher : R.string.s_wheels_sub), 560);
        int[] wn = {R.string.w_nero16, R.string.w_aero17, R.string.w_luxury18, R.string.w_xpower18};
        for (int i = 0; i < wn.length; i++) {
            float x = RR - 28 - (wn.length - i) * 182 + 12;
            boolean sel = ChargePackLogic.WHEELS[i].equals(wheel);
            ui.choice(L.s(wn[i]), x, t3 + 18, 170, 60, sel, !fromLauncher || sel, false);
            zones.add(new Zone(x, t3, x + 170, t3 + 96, Z_WHEEL, i));
        }
    }

    private void secSystem() {
        Updater u = Updater.get(ctx);
        // 0.1.8: aggiornamenti e log in un riquadro solo; 0.2.0: righe da 84 per la voce della rete dati; 0.2.4: righe da
        // 70 per la voce Licenza sopra Disinstalla; 0.2.6: righe da 66, statistiche nel primo riquadro e modalità officina
        // sopra Licenza e Disinstalla (tutto resta dentro lo schermo, senza scorrere)
        final float h = 66;
        float top = group(122, R.string.g_upd_log, 4, h);
        line2(top, h, L.f(R.string.s_version, BuildInfo.version(ctx)), updateState(), 1000);
        boolean newer = updRelease != null && updRelease.newer || u.last() != null && u.last().newer;
        rowButton(top, h, L.s(newer ? R.string.s_install_btn : R.string.s_check_btn), Z_UPDATE, 0, !u.busy(), false);
        toggleRow(top + h, h, L.s(R.string.n_setting), L.s(R.string.n_setting_sub), Store.askOnData(ctx), Z_ASK_DATA, 0, true);
        float t2 = top + 2 * h;
        line2(t2, h, L.s(R.string.s_log_row), L.f(R.string.s_model, Model.label(Model.get(ctx)))
                + (Model.software().isEmpty() ? "" : " · " + Model.software()), 1000);
        rowButton(t2, h, L.s(R.string.s_send_short), Z_LOG, 0, true, false);
        float ts = top + 3 * h;
        List<Ricariche.Sessione> l = Ricariche.list(ctx);
        line2(ts, h, L.f(R.string.s_stats_row, l == null ? 0 : l.size()), L.s(R.string.s_stats_sub), 820);
        float wc = Math.max(170, ui.width(L.s(R.string.s_clear_btn), 24, Ui.REG) + 56);
        float we = Math.max(170, ui.width(L.s(R.string.s_export_btn), 24, Ui.REG) + 56);
        boolean any = l != null && !l.isEmpty();
        float by = ts + (h - 60) / 2;
        ui.choice(L.s(R.string.s_clear_btn), RR - 28 - wc, by, wc, 60, false, any, true);
        ui.choice(L.s(R.string.s_export_btn), RR - 28 - wc - 16 - we, by, we, 60, false, any, false);
        if (any) {
            zones.add(new Zone(RR - 28 - wc, ts, RR, ts + h, Z_ST_CLEAR, 0));
            zones.add(new Zone(RR - 28 - wc - 16 - we, ts, RR - 28 - wc - 8, ts + h, Z_ST_EXPORT, 0));
        }
        // 0.2.6: modalità officina; 0.2.4: Licenza sopra Disinstalla; Disinstalla in fondo, rosso della palette (0.2.0)
        float t3 = group(ts + h + 14, R.string.g_app_end, 3, h);
        officinaRow(t3, h);
        line2(t3 + h, h, L.s(R.string.s_license), L.s(R.string.s_license_sub), 1000);
        rowButton(t3 + h, h, L.s(R.string.s_license_btn), Z_LICENSE, 1, true, false);
        licenseRowShown = true;
        line2(t3 + 2 * h, h, L.s(R.string.s_uninstall), L.s(R.string.s_uninstall_sub), 1000);
        rowButton(t3 + 2 * h, h, L.s(R.string.s_uninstall_btn), Z_UNINSTALL, 0, true, true);
    }

    /** 0.2.7: giorni scelti per l'officina comune prima di «Attiva». */
    private int offGiorni = 1;

    /**
     * 0.2.7 (regola comune, allegato 1): «Modalità officina (tutte le app MG4)». Spenta: riga, bottoni 1/3/7 giorni e
     * «Attiva» con la finestra di conferma; attiva: «Attiva fino al … alle …» e «Termina» (scrive «0»). Senza permesso di
     * scrittura solo lo stato e «Apri MG4 Store», mai un errore in rosso.
     */
    private void officinaRow(float top, float h) {
        long fine = OfficinaStato.fine(ctx);
        boolean on = fine > 0, puo = OfficinaStato.puoScrivere(ctx);
        String sub = on ? L.f(R.string.o_until, java.text.DateFormat.getDateInstance(java.text.DateFormat.SHORT, L.locale()).format(new java.util.Date(fine)),
                java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT, L.locale()).format(new java.util.Date(fine)))
                : L.s(R.string.o_sub);
        if (!puo) {
            line2(top, h, L.s(R.string.o_title), sub, 1000);
            rowButton(top, h, L.s(R.string.o_open_store), Z_OFF_STORE, 0, true, false);
            return;
        }
        if (on) {
            line2(top, h, L.s(R.string.o_title), sub, 1000);
            rowButton(top, h, L.s(R.string.o_end), Z_OFF_END, 0, true, false);
            return;
        }
        float wa = Math.max(170, ui.width(L.s(R.string.o_start), 24, Ui.REG) + 56);
        int[] g = Officina.GIORNI;
        float w = 120, gap = 12, right = RR - 28 - wa - 24;
        line2(top, h, L.s(R.string.o_title), sub, right - g.length * (w + gap) - 330);
        for (int i = 0; i < g.length; i++) {
            float x = right - (g.length - i) * w - (g.length - 1 - i) * gap;
            ui.choice(L.f(R.string.o_days, g[i]), x, top + (h - 60) / 2, w, 60, offGiorni == g[i], true, false);
            zones.add(new Zone(x, top, x + w, top + h, Z_OFF_DAYS, g[i]));
        }
        rowButton(top, h, L.s(R.string.o_start), Z_OFF_START, 0, true, false);
    }

    // ---- 0.2.6: COLLEGAMENTI (ABRP) ----------------------------------------------------------------------------------

    /** Esito dell'ultima «Prova invio» (-1 = nessuna) e prova in corso. */
    private int abrpTest = -1;
    private boolean abrpTesting;

    private void secLinks() {
        AbrpInvio a = AbrpInvio.get(ctx);
        String tok = Store.abrpToken(ctx);
        boolean valid = Abrp.tokenValido(tok), rejected = valid && a.rifiutato(tok), on = Store.abrpOn(ctx);
        final float h = 84;
        float top = group(122, R.string.ab_group, 4, h);
        // 1. invio + riga di stato
        String state;
        int stateColor = ui.sub;
        if (rejected) {
            state = L.s(R.string.ab_st_rejected);
            stateColor = Ui.DANGER;
        } else if (OfficinaStato.attiva(ctx)) state = L.s(R.string.ab_st_workshop);
        else if (!on) state = L.s(R.string.ab_st_off);
        else if (!valid) state = L.s(R.string.ab_st_no_token);
        else if (a.ultimoErrore() > a.ultimoOk()) {
            state = L.f(R.string.ab_st_error, hhmm(a.ultimoErrore()), esito(a.ultimoEsito()));
            stateColor = ui.warm;
        } else if (a.ultimoOk() > 0) state = L.f(R.string.ab_st_ok, hhmm(a.ultimoOk()));
        else state = L.s(R.string.ab_st_waiting);
        ui.textFit(L.s(R.string.ab_send), RL + 28, top + h / 2 - 4, 26, 1150, ui.text, Ui.REG);
        ui.textFit(state, RL + 28, top + h / 2 + 26, 20, 1150, stateColor, Ui.REG);
        ui.toggle(RR - 28 - 88, top + h / 2 - 24, on, valid || on);
        zones.add(new Zone(RR - 260, top, RR, top + h, Z_ABRP_ON, 0));
        // 2. token: nascosto con le ultime 4 cifre; errore sotto il nome
        float t2 = top + h;
        String tsub = tok.isEmpty() ? L.s(R.string.ab_token_none) : valid ? Abrp.mascherato(tok) : L.s(R.string.ab_token_wrong);
        ui.textFit(L.s(R.string.ab_token), RL + 28, t2 + h / 2 - 4, 26, 800, ui.text, Ui.REG);
        ui.textFit(tsub, RL + 28, t2 + h / 2 + 26, 20, 800, valid && !rejected ? ui.sub : Ui.DANGER, Ui.REG);
        String edit = L.s(tok.isEmpty() ? R.string.ab_token_add : R.string.ab_token_change);
        float we = Math.max(170, ui.width(edit, 24, Ui.REG) + 56);
        float wc = Math.max(170, ui.width(L.s(R.string.ab_token_clear), 24, Ui.REG) + 56);
        float by = t2 + (h - 60) / 2;
        ui.choice(L.s(R.string.ab_token_clear), RR - 28 - wc, by, wc, 60, false, !tok.isEmpty(), true);
        ui.choice(edit, RR - 28 - wc - 16 - we, by, we, 60, false, true, false);
        if (!tok.isEmpty()) zones.add(new Zone(RR - 28 - wc, t2, RR, t2 + h, Z_ABRP_CLEAR, 0));
        zones.add(new Zone(RR - 28 - wc - 16 - we, t2, RR - 28 - wc - 8, t2 + h, Z_ABRP_TOKEN, 0));
        // 3. posizione
        toggleRow(t2 + h, h, L.s(R.string.ab_pos), L.s(R.string.ab_pos_sub), Store.abrpPos(ctx), Z_ABRP_POS, 0, true);
        // 4. prova invio
        float t4 = t2 + 2 * h;
        String test = abrpTesting ? L.s(R.string.ab_test_running) : abrpTest < 0 ? L.s(R.string.ab_test_sub) : esito(abrpTest);
        line2(t4, h, L.s(R.string.ab_test), test, 1000);
        rowButton(t4, h, L.s(R.string.ab_test_btn), Z_ABRP_TEST, 0, valid && !rejected && !abrpTesting, false);
        // consumo dati e da dove vengono i dati
        // peso misurato (corpo e risposta) + circa 600 byte di intestazioni HTTP e cifratura; prima del primo invio 1200
        float mb = Abrp.mbOra(a.peso() > 0 ? a.peso() + 600 : 1200);
        float t5 = t4 + h + 34;
        ui.textFit(L.f(R.string.ab_data, String.format(L.locale(), "%.1f", Math.max(0.1f, mb))), RL + 4, t5, 21, RR - RL, ui.sub, Ui.REG);
        ui.wrap(L.s(R.string.ab_help), RL + 4, t5 + 34, 19, RR - RL - 8, 26, ui.sub, Ui.REG);
    }

    private static String hhmm(long at) {
        return java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT, L.locale()).format(new java.util.Date(at));
    }

    private static String esito(int e) {
        switch (e) {
            case Abrp.OK: return L.s(R.string.ab_e_ok);
            case Abrp.TOKEN_NON_VALIDO: return L.s(R.string.ab_e_token);
            case Abrp.RETE: return L.s(R.string.ab_e_net);
            case Abrp.CHIAVE: return L.s(R.string.ab_e_key);
            default: return L.s(R.string.ab_e_server);
        }
    }

    // ---- dialoghi e messaggi -----------------------------------------------------------------------------------------

    /**
     * 0.1.7 (issue SWI132 #5): X per chiudere, come in MG4 Clima (stessa misura, posizione e palette): riquadro 72×72
     * nell'angolo in alto a destra, lontano dal bordo basso che resta libero per lo swipe del launcher. Si disegna sopra
     * l'animazione di ricarica; nelle impostazioni c'è la loro X, che torna alle schede.
     */
    static final float X_L = W - 40 - 72, X_T = 40, X_S = 72;

    private void closeButton() {
        float iw = Tasti.X_W, ih = Tasti.X_H, il = X_L + (X_S - iw) / 2, it = X_T + (X_S - ih) / 2;
        ui.rect(X_L, X_T, X_L + X_S, X_T + X_S, Tasti.GRANDE_ANGOLI, ui.chip);
        ui.iconBox("x", il, it, iw, ih, ui.sub);
        zones.add(new Zone(X_L, X_T, X_L + X_S, X_T + X_S, Z_CLOSE, 0));
        if (drawnBigX == null) drawnBigX = new Tasti.Disegno("schermata", X_L, X_T, X_S, X_S, Tasti.GRANDE_ANGOLI, "x", iw, ih,
                ui.name(ui.chip), ui.name(ui.sub), W, 0);
    }

    /**
     * 0.2.4: TASTO PICCOLO della regola comune (la X di SettingsView del launcher SWI68): cerchio 64 «chip», ic_close da
     * 30 in «text», nell'intestazione del pannello a destra del titolo (centro a 76 dal bordo destro e a 66 da quello
     * in alto, come le impostazioni). Zona di tocco: il cerchio più 8 per lato.
     */
    private void smallClose(String where, float panelRight, float panelTop, int zone) {
        float r = Tasti.PICCOLO_R, cx = panelRight - Tasti.PICCOLO_DA_DESTRA, cy = panelTop + Tasti.PICCOLO_DA_SOPRA;
        ui.circle(cx, cy, r, ui.chip);
        ui.icon("close", cx, cy, Tasti.PICCOLO_ICONA, ui.text);
        float m = r + Tasti.TOCCO;
        zones.add(new Zone(cx - m, cy - m, cx + m, cy + m, zone, 0));
        if (!drawnSmallX.containsKey(where)) drawnSmallX.put(where, new Tasti.Disegno(where, cx - r, cy - r, 2 * r, 2 * r, r, "close", Tasti.PICCOLO_ICONA,
                Tasti.PICCOLO_ICONA, ui.name(ui.chip), ui.name(ui.text), panelRight, panelTop));
    }

    private void overlays() {
        if (tab != TAB_SETTINGS) closeButton();
        if (tab != TAB_STATS) {
            curveOf = null;
            tripOf = null;
        }
        Rete.Ask ask = Rete.pending();   // 0.2.0: domanda della rete dati in attesa
        if (tab != TAB_SETTINGS) licView = 0;
        if (ask != null && dlgTitle == null && timeEdit == 0 && !diagOpen && curveOf == null && tripOf == null && licView == 0) askData(ask);
        else if (ask == null && dlgAsk != null) closeDialog();   // risolta da sola (tornato il Wi-Fi)
        // 0.1.9: i comandi si inviano in silenzio (niente finestra «Invio»), l'esito arriva come avviso in alto
        boolean modal = diagOpen || dlgTitle != null || timeEdit != 0 || curveOf != null || tripOf != null || licView != 0;
        // 0.2.6: finestra delle novità, solo quando non c'è altro sopra e l'auto è ferma in P
        if (!modal && ask == null && Novita.inSospeso(ctx)) {
            String why = Novita.motivoAttesa(ctx, st);
            if (why == null) {
                novita(Novita.voci(BuildInfo.version(ctx)), null);
                return;
            }
            Novita.rimanda(ctx, why);
        }
        if (modal) dim();
        if (curveOf != null && !diagOpen) savedCurve();   // 0.1.8: curva di una ricarica DC salvata
        if (tripOf != null && !diagOpen) tripGraph();     // 0.2.7: grafico di un viaggio
        if (licView != 0 && !diagOpen) license();         // 0.2.4: licenza (da Sistema)
        if (diagOpen) diagnosis();
        if (timeEdit != 0) {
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
            String no = dlgNoLabel != null ? dlgNoLabel : L.s(R.string.d_cancel), yes = dlgYesLabel != null ? dlgYesLabel : L.s(R.string.d_confirm);
            ui.button(no, 560, by, 380, 72, dlgStyle == 1, true);   // «Più tardi» è la scelta di serie
            if (dlgStyle == 2) ui.dangerButton(yes, 980, by, 380, 72);
            else ui.button(yes, 980, by, 380, 72, dlgStyle != 1, true);
            zones.add(new Zone(560, by, 940, by + 72, Z_DLG_CANCEL, 0));
            zones.add(new Zone(980, by, 1360, by + 72, Z_DLG_OK, 0));
        }
        if (banner != null && SystemClock.uptimeMillis() < bannerUntil) {
            if (bannerTop) {   // 0.1.9: piccolo avviso in alto, come un popup
                float bw = Math.min(1100, ui.width(banner, 24, Ui.MED) + 64);
                ui.rect((W - bw) / 2, 28, (W + bw) / 2, 84, 28, ui.text);
                ui.textC(banner, W / 2f, 65, 24, ui.panel, Ui.MED);
            } else {
                float bw = Math.min(1500, ui.width(banner, 26, Ui.MED) + 80);
                ui.rect((W - bw) / 2, 612, (W + bw) / 2, 680, 34, ui.text);
                ui.textC(banner, W / 2f, 655, 26, ui.panel, Ui.MED);
            }
        } else {
            banner = null;
        }
    }

    // ---- 0.2.6: finestra delle novità (regola comune, Confirm.notice() del launcher) --------------------------------

    static final float NV_W = 1000, NV_R = 28, NV_SIDE = 44, NV_TOP = 36, NV_BOTTOM = 30, NV_TITLE = 32, NV_SUB = 18,
            NV_TEXT = 20, NV_DOT = 8, NV_GAP = 12, NV_BTN_H = 60, NV_MAX_H = 640;
    private float novScroll, novScrollMax, novDragY, novDragFrom = -1;
    private int novShown;

    /** Righe di un testo a capo sulle parole (come Ui.wrap, senza disegnare). */
    private java.util.List<String> lines(String s, float size, float maxW) {
        java.util.List<String> out = new java.util.ArrayList<>();
        StringBuilder row = new StringBuilder();
        for (String w : s.split(" ")) {
            String next = row.length() == 0 ? w : row + " " + w;
            if (ui.width(next, size, Ui.REG) > maxW && row.length() > 0) {
                out.add(row.toString());
                row = new StringBuilder(w);
            } else {
                row = new StringBuilder(next);
            }
        }
        if (row.length() > 0) out.add(row.toString());
        return out;
    }

    /**
     * Riquadro al centro, sfondo scurito (tocchi dietro bloccati), titolo «Novità della versione X.Y.Z», sottotitolo
     * facoltativo, elenco a punti che scorre se è lungo, solo «OK» in basso a destra.
     */
    void novita(String[] voci, String sottotitolo) {
        zones.clear();
        ui.rect(0, 0, W, H, 0, ui.day ? 0x66000000 : 0xB3000000);
        zones.add(new Zone(0, 0, W, H, Z_BLOCK, 0));
        float lh = NV_TEXT * 1.1f, textW = NV_W - 2 * NV_SIDE - 24;
        java.util.List<java.util.List<String>> wrapped = new java.util.ArrayList<>();
        float listH = 0;
        for (int i = 0; i < voci.length; i++) {
            java.util.List<String> l = lines(voci[i], NV_TEXT, textW);
            wrapped.add(l);
            listH += l.size() * lh + (i > 0 ? NV_GAP : 0);
        }
        float head = NV_TOP + NV_TITLE + 8 + (sottotitolo != null ? NV_SUB + 10 : 0) + 22;
        float foot = 24 + NV_BTN_H + NV_BOTTOM;
        float visible = Math.min(listH, NV_MAX_H - head - foot);
        novScrollMax = Math.max(0, listH - visible);
        novScroll = Math.max(0, Math.min(novScroll, novScrollMax));
        float h = head + visible + foot, l = (W - NV_W) / 2, t = (H - h) / 2;
        ui.rect(l, t, l + NV_W, t + h, NV_R, ui.panel);
        float y = t + NV_TOP + NV_TITLE - 4;
        ui.textFit(L.f(R.string.nv_title, BuildInfo.version(ctx)), l + NV_SIDE, y, NV_TITLE, NV_W - 2 * NV_SIDE, ui.text, Ui.MED);
        if (sottotitolo != null) {
            y += 10 + NV_SUB;
            ui.textFit(sottotitolo, l + NV_SIDE, y, NV_SUB, NV_W - 2 * NV_SIDE, ui.sub, Ui.REG);
        }
        float listTop = t + head;
        ui.c.save();
        ui.c.clipRect(l, listTop - 4, l + NV_W, listTop + visible + 4);
        float yy = listTop - novScroll;
        for (int i = 0; i < wrapped.size(); i++) {
            if (i > 0) yy += NV_GAP;
            java.util.List<String> rows = wrapped.get(i);
            ui.circle(l + NV_SIDE + NV_DOT / 2, yy + lh / 2, NV_DOT / 2, ui.text);
            for (String r : rows) {
                ui.text(r, l + NV_SIDE + 24, yy + NV_TEXT - 3, NV_TEXT, ui.text, Ui.REG);
                yy += lh;
            }
        }
        ui.c.restore();
        if (novScrollMax > 0) zones.add(new Zone(l, listTop, l + NV_W, listTop + visible, Z_NOV_TEXT, 0));
        String ok = L.s(R.string.g_ok);
        float bw = Math.max(170, ui.width(ok, 24, Ui.REG) + 56), bx = l + NV_W - NV_SIDE - bw, by = t + h - NV_BOTTOM - NV_BTN_H;
        ui.button(ok, bx, by, bw, NV_BTN_H, true, true);
        zones.add(new Zone(bx, by, bx + bw, by + NV_BTN_H, Z_NOVITA_OK, 0));
        novShown = voci.length;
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
        long left = autoTestAt == 0 ? 0 : Math.max(1, (autoTestAt - SystemClock.uptimeMillis() + 999) / 1000);
        if (test) sub = left > 0 ? L.f(R.string.at_text, (int) left) : Autodiagnosi.testing() ? L.s(R.string.dg_sub_testing)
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
        if (left > 0) {   // conto alla rovescia della prova automatica
            ui.button(L.s(R.string.d_cancel), 64, 616, 440, 64, false, true);
            zones.add(new Zone(64, 616, 504, 680, Z_AT_CANCEL, 0));
            ui.button(L.s(R.string.at_now), 1416, 616, 440, 64, true, true);
            zones.add(new Zone(1416, 616, 1856, 680, Z_AT_NOW, 0));
            return;
        }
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
        bannerTop = false;
        banner = text;
        bannerUntil = SystemClock.uptimeMillis() + 4500;
        invalidate();
        postDelayed(this::invalidate, 4600);
    }

    private void confirm(String title, String text, Runnable ok) {
        dialog(title, text, null, null, 0, ok, null);
    }

    /** 0.2.0: finestra con etichette e stile scelti; no = cosa fare con il pulsante di sinistra o con Indietro. */
    private void dialog(String title, String text, String noLabel, String yesLabel, int style, Runnable ok, Runnable no) {
        dlgTall = style == 1;
        dlgTitle = title;
        dlgText = text;
        dlgOk = ok;
        dlgNo = no;
        dlgNoLabel = noLabel;
        dlgYesLabel = yesLabel;
        dlgStyle = style;
        invalidate();
    }

    private void closeDialog() {
        dlgTitle = null;
        dlgOk = null;
        dlgNo = null;
        dlgNoLabel = null;
        dlgYesLabel = null;
        dlgStyle = 0;
        dlgAsk = null;
    }

    /**
     * 0.2.0: domanda della rete dati (aggiornamento o animazione): «Sei collegato con la connessione dati dell'auto,
     * che ha pochi MB. Scarico lo stesso N MB?», «Più tardi» di serie e «Scarica».
     */
    private void askData(Rete.Ask a) {
        String title = a.app ? L.f(R.string.n_title_app, a.what.replace("app ", "")) : L.s(R.string.n_title_anim);
        dialog(title, L.f(R.string.n_text, String.format(L.locale(), "%.1f", Math.max(0.1, a.bytes / 1048576.0))),
                L.s(R.string.n_later), L.s(R.string.n_download), 1,
                () -> Rete.answer(ctx, a, true), () -> Rete.answer(ctx, a, false));
        dlgAsk = a;
    }

    /** Chiede conferma e manda il comando (prima controlla lo stato attuale per un messaggio immediato). */
    /**
     * 0.1.9 (richiesta di Ernesto del 05/12): tutti i comandi partono subito, senza «Confermi?» e senza la finestra
     * «Invio del comando». Restano il ricontrollo dello stato subito prima dell'invio e la rilettura dopo
     * ({@link Comandi}), nessun comando in marcia; l'esito arriva in un piccolo avviso in alto. Se l'auto non accetta,
     * il controllo torna al valore letto.
     */
    private void quiet(Cmd cmd, int a, int b) {
        // 0.2.2: un orario scelto mentre un altro comando è in corso va in attesa (Comandi), non si perde; «inizio e
        // fine uguali» si controlla sui valori riletti quando il comando parte, non qui su quelli di adesso
        boolean time = Comandi.orario(cmd);
        int why = Autodiagnosi.busy() ? R.string.dg_busy : Comandi.busy() && !time ? R.string.d_sending : Comandi.check(ctx, st, cmd, a, b);
        if (time && why == R.string.c_err_same_time) why = 0;
        if (why != 0) {
            if (cmd == Cmd.LIMIT) Comandi.limitLog(ctx, "prima " + Comandi.limitTxt(st.limitCode) + " · scelta "
                    + Comandi.limitTxt(a) + " · non inviato: " + L.it(why));
            else Store.event(ctx, "comando " + cmd + " " + a + " · non inviato: " + L.it(why));
            topBanner(L.s(why));
            return;
        }
        if (time) {
            Comandi.run(ctx, cmd, a, b, (ok, msg) -> {
                topBanner(msg);
                invalidate();
            });
        } else {
            pendCmd = cmd;
            pendA = a;
            Comandi.run(ctx, cmd, a, b, (ok, msg) -> {
                pendCmd = null;
                topBanner(msg);
            });
        }
        invalidate();
    }

    /** Valore in invio da mostrare sul controllo finché l'auto non risponde, altrimenti quello letto. */
    private int shown(Cmd cmd, int read) {
        return pendCmd == cmd && Comandi.busy() ? pendA : read;
    }

    /** 0.1.9: avviso piccolo in alto, per 3 secondi. */
    private void topBanner(String text) {
        banner = text;
        bannerTop = true;
        bannerUntil = SystemClock.uptimeMillis() + 3000;
        invalidate();
        postDelayed(this::invalidate, 3100);
    }

    // ---- tocchi ------------------------------------------------------------------------------------------------------

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = (e.getX() - offX) / scale, y = (e.getY() - offY) / scale;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                down = find(x, y);
                if (down != null && down.id == Z_NOV_TEXT) {   // 0.2.6: l'elenco delle novità scorre col dito
                    novDragY = y;
                    novDragFrom = novScroll;
                    down = null;
                    return true;
                }
                if (down != null && down.id == Z_LIC_TEXT) {   // 0.2.4: il testo della licenza scorre col dito
                    licDragY = y;
                    licDragFrom = licScroll;
                    down = null;
                    return true;
                }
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
                if (novDragFrom >= 0) {
                    novScroll = Math.max(0, Math.min(novScrollMax, novDragFrom - (y - novDragY)));
                    invalidate();
                    return true;
                }
                if (licDragFrom >= 0) {
                    licScroll = clampLic(licDragFrom - (y - licDragY));
                    invalidate();
                    return true;
                }
                if (drag != null) {
                    int v = sliderValue(drag, x);
                    if (v != dragValue) {
                        dragValue = v;
                        invalidate();
                    }
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (novDragFrom >= 0) {
                    novDragFrom = -1;
                    return true;
                }
                if (licDragFrom >= 0) {
                    licDragFrom = -1;
                    return true;
                }
                if (drag != null) {
                    Zone z = drag;
                    int v = dragValue;
                    drag = null;
                    sliderDone(z, v);
                    invalidate();
                } else {
                    Zone z = find(x, y);
                    tapX = x;
                    if (z != null && down != null && z.id == down.id && z.arg == down.arg) click(z);
                }
                down = null;
                return true;
            case MotionEvent.ACTION_CANCEL:
                licDragFrom = -1;
                novDragFrom = -1;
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
            if (code > 0 && code != st.limitCode) quiet(Cmd.LIMIT, code, 0);
        } else if (z.id == Z_V2L_LIMIT) {
            int code = Stato.v2xCode(v);
            if (code > 0 && code != st.v2xLimitCode) quiet(Cmd.V2L_LIMIT, code, 0);
        }
    }

    private void click(Zone z) {
        switch (z.id) {
            case Z_TAB:
                if (z.arg == TAB_SETTINGS && tab != TAB_SETTINGS) lastTab = tab;
                tab = z.arg;
                updateAnim();
                invalidate();
                break;
            case Z_CURRENT:
                if (z.arg != st.currentCode) {
                    String[] cur = {"6 A", "8 A", "16 A", L.s(R.string.r_current_max)};
                    quiet(Cmd.CURRENT, z.arg, 0);
                }
                break;
            case Z_CHARGE:
                quiet(Cmd.CHARGE, z.arg, 0);
                break;
            case Z_ABRP_ON: {
                boolean v = !Store.abrpOn(ctx);
                if (v && !Abrp.tokenValido(Store.abrpToken(ctx))) {
                    TokenDialog.mostra(ctx, ui, () -> {
                        Store.setAbrpOn(ctx, true);
                        invalidate();
                    });
                    break;
                }
                Store.setAbrpOn(ctx, v);
                invalidate();
                break;
            }
            case Z_ABRP_TOKEN:
                TokenDialog.mostra(ctx, ui, this::invalidate);
                break;
            case Z_ABRP_CLEAR:
                dialog(L.s(R.string.ab_clear_q), L.s(R.string.ab_clear_sub), L.s(R.string.ab_cancel), L.s(R.string.ab_token_clear), 2, () -> {
                    Store.setAbrpToken(ctx, "");
                    Store.setAbrpOn(ctx, false);
                    Store.event(ctx, "abrp: token cancellato · invio spento");
                    abrpTest = -1;
                }, null);
                break;
            case Z_ABRP_POS:
                Store.setAbrpPos(ctx, !Store.abrpPos(ctx));
                invalidate();
                break;
            case Z_ABRP_TEST:
                abrpTesting = true;
                AbrpInvio.get(ctx).prova(st, e -> {
                    abrpTesting = false;
                    abrpTest = e;
                    Store.event(ctx, "abrp: prova invio · " + Abrp.nome(e));
                    invalidate();
                });
                invalidate();
                break;
            case Z_NOVITA_OK:
                Novita.vista(ctx, novShown);
                novScroll = 0;
                invalidate();
                break;
            case Z_OFF_DAYS:
                offGiorni = z.arg;
                invalidate();
                break;
            case Z_OFF_START: {
                final int g = offGiorni;
                confirm(L.f(R.string.o_q_title, g), L.s(R.string.o_q_text), () -> {
                    if (!OfficinaStato.inizia(ctx, g)) showBanner(L.s(R.string.o_no_write));
                    invalidate();
                });
                break;
            }
            case Z_OFF_END:
                if (!OfficinaStato.termina(ctx)) showBanner(L.s(R.string.o_no_write));
                invalidate();
                break;
            case Z_OFF_STORE:
                try {
                    android.content.Intent it = ctx.getPackageManager().getLaunchIntentForPackage("com.mg4.store");
                    if (it == null) showBanner(L.s(R.string.o_no_store));
                    else ctx.startActivity(it.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
                } catch (Throwable e) {
                    showBanner(L.s(R.string.o_no_store));
                }
                break;
            case Z_UNLOCK:
                if (z.arg != 0) showBanner(L.s(z.arg));
                else quiet(Cmd.UNLOCK, 2, 0);
                break;
            case Z_SCHED:
                quiet(Cmd.SCHEDULE, z.arg, 0);
                break;
            case Z_CONTINUE:
                if (st.resCtrl == 1 || st.resCtrl == 3) quiet(Cmd.SCHEDULE, z.arg, 0);
                break;
            case Z_START_T:
            case Z_STOP_T:
                if (!(st.resCtrl == 1 || st.resCtrl == 3)) {   // come l'app originale: gli orari valgono a programmazione accesa
                    showBanner(L.s(R.string.p_need_on));
                    break;
                }
                if (z.id == Z_STOP_T && st.resCtrl == 3) break;
                int why = Comandi.check(ctx, st, Cmd.SCHEDULE_START, 0, 0);
                if (why == R.string.c_err_same_time) why = 0;   // 0.2.2: qui l'orario non è ancora scelto (si controlla all'invio)
                if (why != 0) {
                    showBanner(L.s(why));
                    break;
                }
                timeEdit = z.id == Z_START_T ? 1 : 2;
                int[] chosen = Comandi.orarioScelto(timeEdit == 1 ? Cmd.SCHEDULE_START : Cmd.SCHEDULE_STOP);
                editH = chosen != null ? chosen[0] : Math.max(0, timeEdit == 1 ? st.resStH : st.resSpH);
                editM = chosen != null ? chosen[1] : Math.max(0, timeEdit == 1 ? st.resStM : st.resSpM);
                invalidate();
                break;
            case Z_HEAT:
                if (st.heat >= 0) quiet(Cmd.HEAT, z.arg, 0);
                break;
            case Z_SINCE:
                sinceStart = z.arg == 1;
                invalidate();
                break;
            case Z_V2L:
                quiet(Cmd.V2L, z.arg, 0);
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
                ChargePack.ensure(ctx, Store.color(ctx), Store.wheel(ctx), true);
                stillKey = "";
                updateAnim();
                invalidate();
                break;
            case Z_WHEEL:
                if (Store.launcherWheel(ctx) != null) {   // 0.2.2: il cerchio lo decide il launcher
                    showBanner(L.s(R.string.s_wheel_launcher));
                    break;
                }
                Store.setWheelIndex(ctx, Math.max(0, Math.min(ChargePackLogic.WHEELS.length - 1, z.arg)));
                checkColor();
                break;
            case Z_LANG:
                String next = z.arg == 0 ? L.AUTO : L.CODES[Math.min(L.CODES.length, z.arg) - 1];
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
            case Z_SEC:
                setSec = z.arg;
                invalidate();
                break;
            case Z_CLOSE:
                if (host != null) host.close("X in alto a destra");
                break;
            case Z_ST_MODE:
                statsWeeks = z.arg == 1;
                invalidate();
                break;
            case Z_TRIPS:
                statsTrips = z.arg == 1;
                invalidate();
                break;
            case Z_TR_MODE:
                tripMode = z.arg;
                invalidate();
                break;
            case Z_TR_PAGE:
                tripPage += z.arg;
                invalidate();
                break;
            case Z_TR_GRAPH:
                if (z.arg >= 0 && z.arg < tripShown.size()) openTrip(tripShown.get(z.arg));
                break;
            case Z_TR_TOUCH:
                tripTouchX = tapX;
                invalidate();
                break;
            case Z_UNIT:
                Store.setConsumoUnita(ctx, z.arg);
                Store.event(ctx, "unità del consumo = " + (z.arg == Unita.MIKWH ? "mi/kWh" : "kWh/100 km"));
                invalidate();
                break;
            case Z_TR_CLOSE:
                tripOf = null;
                tripPts = null;
                invalidate();
                break;
            case Z_ST_PAGE:
                statsPage += z.arg;
                invalidate();
                break;
            case Z_ST_CURVE:
                if (z.arg >= 0 && z.arg < shown.size()) openCurve(shown.get(z.arg));
                break;
            case Z_LICENSE:   // 1 = riquadro delle informazioni, 2 = testo completo
                licView = z.arg;
                licScroll = 0;
                invalidate();
                break;
            case Z_LIC_CLOSE:
                licView = licView == 2 ? 1 : 0;
                licDragFrom = -1;
                invalidate();
                break;
            case Z_CURVE_CLOSE:
                curveOf = null;
                curveData = null;
                invalidate();
                break;
            case Z_ST_EXPORT:
                exportStats();
                break;
            case Z_ST_CLEAR:
                dialog(L.s(R.string.q_clear), L.s(R.string.q_clear_sub), null, L.s(R.string.s_clear_btn), 2, () -> Auto.get(ctx).work().post(() -> {
                    int n = Ricariche.clear(ctx);
                    Store.event(ctx, "statistiche: cancellate dalle impostazioni (" + n + " file)");
                    post(() -> showBanner(L.s(R.string.u_cleared)));
                }), null);
                break;
            case Z_SET_CLOSE:
                tab = lastTab == TAB_SETTINGS ? TAB_CHARGE : lastTab;
                updateAnim();
                invalidate();
                break;
            case Z_ASK_DATA:
                Store.setAskOnData(ctx, !Store.askOnData(ctx));
                Store.event(ctx, "aggiornamento.rete: «con la connessione dati chiedi prima» " + (Store.askOnData(ctx) ? "accesa" : "spenta"));
                invalidate();
                break;
            case Z_AUTOTEST:
                Store.setAutoTest(ctx, !Store.autoTest(ctx));
                Store.event(ctx, "prova automatica dei comandi " + (Store.autoTest(ctx) ? "accesa" : "spenta"));
                invalidate();
                break;
            case Z_UNINSTALL:
                dialog(L.s(R.string.q_uninstall), L.s(R.string.s_uninstall_sub), null, L.s(R.string.s_uninstall_btn), 2, () -> {
                    Store.event(ctx, "disinstallazione chiesta dalle impostazioni");
                    // 0.2.0: prima si rimette tutto com'era (accessibilità tolta, l'originale torna a aprirsi da solo)
                    Store.event(ctx, "disinstallazione: " + Guardiano.restoreForUninstall(ctx));
                    // 0.2.6: come MG4 Store (PackageInstaller); se non riesce, messaggio con la strada dello Store
                    Disinstalla.avvia(ctx, motivo -> dialog(L.s(R.string.s_uninstall_fail), L.s(R.string.s_uninstall_fail_sub),
                            null, L.s(R.string.g_ok), 0, null, null));
                }, null);
                break;
            case Z_AT_CANCEL:
                autoTestAt = 0;
                Store.setAutoTestDone(ctx, Autodiagnosi.installKey(ctx));
                Store.event(ctx, "prova automatica dei comandi annullata");
                diagOpen = false;
                invalidate();
                break;
            case Z_AT_NOW:
                startAutoTest();
                break;
            case Z_DIAG_CLOSE:
                if (autoTestAt != 0) {   // chiudere durante il conto alla rovescia = annullare
                    autoTestAt = 0;
                    Store.setAutoTestDone(ctx, Autodiagnosi.installKey(ctx));
                }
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
            case Z_DLG_CANCEL: {
                Runnable no = dlgNo;
                closeDialog();
                timeEdit = 0;
                if (no != null) no.run();
                invalidate();
                break;
            }
            case Z_DLG_OK:
                if (timeEdit != 0) {
                    int which = timeEdit;
                    timeEdit = 0;
                    quiet(which == 1 ? Cmd.SCHEDULE_START : Cmd.SCHEDULE_STOP, editH, editM);
                } else {
                    Runnable r = dlgOk;
                    closeDialog();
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

    /** 0.2.3: testo di «Consumo medio» (anche per le prove: non deve mai lampeggiare). */
    String consumoText() {
        return st.perKmFrom == Consumo.NESSUNO ? "--" : cTxt(st.perKmShown);
    }

    // ---- 0.2.8 (issue #4): unità del consumo. Dentro l'app tutto resta in kWh/100 km; si converte solo per scrivere.

    private int cu() {
        return Store.consumoUnita(ctx);
    }

    /** Unità del consumo scelta (kWh/100 km o mi/kWh). */
    private String cUnit() {
        return L.s(cu() == Unita.MIKWH ? R.string.c_unit_mikwh : R.string.c_unit_per100);
    }

    /** Consumo (kWh/100 km) scritto nell'unità scelta, un decimale; «—» se in mi/kWh non esiste. */
    private String cTxt(float kwh100) {
        return Unita.testo(kwh100, cu(), L.locale());
    }

    /**
     * Etichetta di una riga della griglia dei grafici. La scala resta in kWh/100 km (più in alto = consumo maggiore);
     * con mi/kWh ogni riga porta il suo valore convertito, «—» sullo zero e nel recupero.
     */
    private String cTick(float kwh100) {
        return cu() == Unita.MIKWH ? Unita.testo(kwh100, Unita.MIKWH, L.locale()) : String.format(L.locale(), "%.0f", kwh100);
    }

    /** Intestazione dell'unità dei grafici: con mi/kWh dice anche che la scala è in kWh/100 km. */
    private String cAxis() {
        return cu() == Unita.MIKWH ? L.s(R.string.c_unit_mikwh) + " · " + L.s(R.string.c_axis_kwh) : L.s(R.string.c_unit_per100);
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
