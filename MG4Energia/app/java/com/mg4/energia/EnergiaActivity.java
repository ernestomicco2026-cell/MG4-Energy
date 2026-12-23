// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import android.app.Activity;
import android.content.Intent;
import android.content.res.Configuration;
import android.database.ContentObserver;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;

/**
 * Schermata di MG4 Energia. Si apre dall'elenco app, dal launcher MG4 (azione com.mg4.energia.APRI con l'extra
 * "scheda": ricarica, programma, consumi, v2l, statistiche, impostazioni) o dal Guardiano al posto dell'app Energia originale.
 * Al primo avvio di ogni installazione mostra l'autodiagnosi ({@link Autodiagnosi}); finché l'app originale non è
 * verificata la ripete in silenzio ogni 6 ore.
 */
public final class EnergiaActivity extends Activity implements Auto.Listener, EnergiaView.Host {
    static final String EXTRA_FROM_ORIGINAL = "daOriginale", EXTRA_TAB = "scheda";

    private EnergiaView view;
    private boolean fromOriginal;

    /** Come MG4 Clima: niente barre di sistema, la schermata occupa tutti i 1920×720. */
    private static final int IMMERSIVE = View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;

    /** Colore dell'auto scritto dal launcher MG4: se cambia, l'animazione lo segue subito. */
    private final ContentObserver colorObserver = new ContentObserver(new Handler(Looper.getMainLooper())) {
        @Override
        public void onChange(boolean self) {
            if (view != null) view.checkColor();
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Diag.init(this);
        L.init(this, Store.language(this));
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().getDecorView().setSystemUiVisibility(IMMERSIVE);
        view = new EnergiaView(this, this);
        setContentView(view);
        try {
            getContentResolver().registerContentObserver(Settings.Global.getUriFor(Store.LAUNCHER_COLOR_KEY), false, colorObserver);
            // 0.2.2: anche il cerchio scritto dal launcher (stesso controllo del colore)
            getContentResolver().registerContentObserver(Settings.Global.getUriFor(Store.LAUNCHER_WHEEL_KEY), false, colorObserver);
        } catch (Throwable ignored) {
        }
        OfficinaStato.osserva(getApplicationContext());   // 0.2.6 (anche se il servizio di accessibilità è spento)
        handle(getIntent());
        Ritorno.onOpen(this, getIntent(), fromOriginal);   // 0.1.7: alla chiusura si torna lì
        if (!Autodiagnosi.firstRun(this)) Guardiano.ensureEnabled(this);
        Profilo.migrate(this);   // 0.1.6: un solo fallimento non spegne più un comando   // al primo avvio lo fa l'autodiagnosi
        Tema.start(this);
        Tema.listener = () -> {
            if (view != null) view.setDay(Tema.isDay(this));
        };
        Auto.get(this).start();
        view.checkColor();   // scarica il pacchetto del colore (del launcher, se lo scrive)
        Store.event(this, "schermata aperta" + (fromOriginal ? " al posto dell'originale" : "") + " · " + Model.get(this)
                + " · " + Guardiano.originalLine(this));
        // autodiagnosi: al primo avvio di ogni installazione si apre da sola e si vede; finché l'originale non è verificata
        // si ripete in silenzio al massimo ogni 6 ore (ogni volta manda il suo log)
        if (Autodiagnosi.firstRun(this)) {
            view.openDiag();
            Autodiagnosi.run(this, "primo avvio");
        } else if (!Guardiano.verified(this) && Guardiano.hasOriginal(this)
                && System.currentTimeMillis() - Store.diagAt(this) > 6 * 3600_000L) {
            Autodiagnosi.run(this, "ripetuta, originale non verificata");
        }
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        handle(i);
        Ritorno.onOpen(this, i, fromOriginal);
    }

    private void handle(Intent i) {
        if (i == null) return;
        fromOriginal = i.getBooleanExtra(EXTRA_FROM_ORIGINAL, false);
        String t = i.getStringExtra(EXTRA_TAB);
        if (t == null) return;
        switch (t) {
            case "ricarica": view.setTab(EnergiaView.TAB_CHARGE); break;
            case "programma": view.setTab(EnergiaView.TAB_SCHEDULE); break;
            case "consumi": view.setTab(EnergiaView.TAB_CONSUMPTION); break;
            case "v2l": view.setTab(EnergiaView.TAB_V2L); break;
            case "statistiche": view.setTab(EnergiaView.TAB_STATS); break;
            case "impostazioni": view.setTab(EnergiaView.TAB_SETTINGS); break;
            default: break;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (L.init(this, Store.language(this))) view.invalidate();
        getWindow().getDecorView().setSystemUiVisibility(IMMERSIVE);
        view.checkColor();
        view.setDay(Tema.isDay(this));
        view.onState(Auto.get(this).last());
        Auto.get(this).setListener(this);
        Autodiagnosi.listener = view::invalidate;
        Updater u = Updater.get(this);
        Updater.screenOpen = true;
        u.onNewer = view::offerUpdate;
        u.startAuto();
        u.checkIfOld();
        view.offerUpdate();   // versione nuova già trovata dal controllo automatico
        Rete.onAsk = view::invalidate;   // 0.2.0: domanda della rete dati in attesa
        view.invalidate();
        // 0.2.0: se si era chiesta la disinstallazione e poi la si è annullata, l'accessibilità torna attiva
        if (!Autodiagnosi.firstRun(this)) Guardiano.ensureEnabled(this);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) getWindow().getDecorView().setSystemUiVisibility(IMMERSIVE);   // dopo dialoghi e tendine
    }

    @Override
    protected void onDestroy() {
        try {
            getContentResolver().unregisterContentObserver(colorObserver);
        } catch (Throwable ignored) {
        }
        super.onDestroy();
    }

    @Override
    protected void onPause() {
        Auto.get(this).setListener(null);
        Autodiagnosi.listener = null;
        Updater.screenOpen = false;
        Updater.get(this).onNewer = null;
        Rete.onAsk = null;
        view.pauseAnim();
        super.onPause();
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        Tema.onConfigurationChanged(this);
    }

    @Override
    public void onState(Stato s) {
        view.onState(s);
    }

    @Override
    public void onBackPressed() {
        if (view.closeOverlay()) return;
        close("tasto indietro o swipe dal bordo");
    }

    /**
     * 0.1.7: chiusura con la X o con il tasto indietro (anche lo swipe del launcher dal bordo basso). Si torna all'app
     * di prima, mai all'intent HOME e mai all'app Energia originale che sta sotto quando MG4 Energia l'ha sostituita.
     */
    @Override
    public void close(String how) {
        if (isFinishing()) return;
        Store.event(this, Ritorno.back(this, how));
        finish();
    }

    @Override
    public void openOriginal() {
        if (Guardiano.openOriginal(this)) finish();
    }
}
