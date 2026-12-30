// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import android.accessibilityservice.AccessibilityService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.accessibility.AccessibilityEvent;

import java.util.ArrayDeque;

/**
 * Affianca l'app Energia originale senza toccarla (come ClimaGuard di MG4 Clima). Quando la schermata Energia originale
 * va in primo piano apre sopra MG4 Energia. Solo eventi di cambio finestra: nessun contenuto dello schermo.
 * <ul>
 *   <li>SWI68: com.saicmotor.hmi.vehiclesettings / ChargeManagementActivity (dentro le Impostazioni veicolo: le altre
 *       schermate delle impostazioni non si toccano);</li>
 *   <li>SWI133: com.saicmotor.hmi.chargesettings / ChargeManagementActivity;</li>
 *   <li>SWI69 / SWI132: com.saicmotor.saicev / MainActivity (che si apre anche da sola su un segnale del BMS).</li>
 * </ul>
 * Protezioni: solo con la versione dell'originale verificata su quest'auto (verifica in sola lettura riuscita),
 * interruttore nelle impostazioni, sospensione quando l'originale si apre apposta, anti-ciclo (più di 3 in 30 s →
 * pausa di 2 minuti). Se MG4 Energia non c'è o va in crash, l'originale resta usabile.
 */
public final class Guardiano extends AccessibilityService {

    /** {pacchetto, schermata} dell'app Energia originale del modello. */
    private static String[] original(Context c) {
        switch (Model.get(c)) {
            case Model.SWI68:
                return new String[]{"com.saicmotor.hmi.vehiclesettings", "com.saicmotor.hmi.vehiclesettings.chargemanagement.ui.ChargeManagementActivity"};
            case Model.SWI133:
                return new String[]{"com.saicmotor.hmi.chargesettings", "com.saicmotor.hmi.chargesettings.chargemanagement.ui.ChargeManagementActivity"};
            default:   // SWI69, SWI132
                return new String[]{"com.saicmotor.saicev", "com.saicmotor.saicev.activity.MainActivity"};
        }
    }

    /** Versioni studiate (APK del firmware): solo informazione per i log, la sostituzione vuole la verifica sull'auto. */
    private static final String[] STUDIED = {"1.0.0_EH32_SOP_2502201112", "0.9.0_EH32_MCE24_SOP_20240227_2502201115",
            "A9_EV_V1.1.40", "A9_EV_V1.1.87"};

    static String originalPkg(Context c) {
        return original(c)[0];
    }

    static String originalCls(Context c) {
        return original(c)[1];
    }

    static boolean hasOriginal(Context c) {
        try {
            c.getPackageManager().getActivityInfo(new ComponentName(originalPkg(c), originalCls(c)), 0);
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    static String originalVersion(Context c) {
        try {
            String v = c.getPackageManager().getPackageInfo(originalPkg(c), 0).versionName;
            return v == null || v.isEmpty() ? "senza nome" : v;
        } catch (Exception e) {
            return "assente";
        }
    }

    static boolean verified(Context c) {
        return Store.isVerified(c, originalVersion(c));
    }

    static String originalLine(Context c) {
        String v = originalVersion(c);
        boolean studied = false;
        for (String s : STUDIED) if (s.equals(v)) studied = true;
        return originalPkg(c) + " " + v + (hasOriginal(c) ? "" : " (schermata assente)") + (studied ? " · studiata" : " · non studiata")
                + (verified(c) ? " · verificata su quest'auto" : " · non verificata: niente sostituzione");
    }

    /** Apre l'app Energia originale e per 2 minuti non la copre. */
    static boolean openOriginal(Context c) {
        try {
            Store.bypass(c, 2 * 60_000L);
            Intent i = new Intent(Intent.ACTION_MAIN).setComponent(new ComponentName(originalPkg(c), originalCls(c)))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
            Store.event(c, "app Energia originale aperta dalle impostazioni");
            return true;
        } catch (Throwable e) {
            Store.event(c, "app Energia originale non aperta: " + e);
            return false;
        }
    }

    /**
     * Attiva il servizio in modo permanente (WRITE_SECURE_SETTINGS, chiave di piattaforma), senza toccare gli altri.
     * Restituisce true se l'ha appena attivato.
     */
    static boolean ensureEnabled(Context c) {
        boolean changed = false;
        try {
            String me = new ComponentName(c, Guardiano.class).flattenToString();
            String cur = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            boolean listed = false;
            if (!TextUtils.isEmpty(cur)) for (String s : cur.split(":")) if (s.equalsIgnoreCase(me)) listed = true;
            if (!listed) {
                Settings.Secure.putString(c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                        TextUtils.isEmpty(cur) ? me : cur + ":" + me);
                Store.event(c, "accessibilità attivata");
                changed = true;
            }
            if (Settings.Secure.getInt(c.getContentResolver(), Settings.Secure.ACCESSIBILITY_ENABLED, 0) != 1) {
                Settings.Secure.putInt(c.getContentResolver(), Settings.Secure.ACCESSIBILITY_ENABLED, 1);
                Store.setA11yTurnedOn(c, true);   // 0.2.0: per rimetterla com'era alla disinstallazione
                changed = true;
            }
        } catch (Throwable e) {
            Store.event(c, "accessibilità: errore " + e);
        }
        return changed;
    }

    /**
     * 0.2.0: prima della disinstallazione si rimette tutto com'era: il servizio si toglie dall'elenco dell'accessibilità
     * (gli altri restano), l'accessibilità generale si spegne solo se l'aveva accesa MG4 Energia e non resta nessun
     * altro servizio; così l'app Energia originale torna a aprirsi da sola. L'originale non viene mai disattivata, quindi
     * non c'è altro da riattivare. Restituisce la riga per il log.
     */
    static String restoreForUninstall(Context c) {
        StringBuilder out = new StringBuilder();
        try {
            String me = new ComponentName(c, Guardiano.class).flattenToString();
            String cur = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            StringBuilder keep = new StringBuilder();
            boolean removed = false;
            if (!TextUtils.isEmpty(cur)) for (String x : cur.split(":")) {
                if (x.equalsIgnoreCase(me)) {
                    removed = true;
                    continue;
                }
                if (x.isEmpty()) continue;
                if (keep.length() > 0) keep.append(':');
                keep.append(x);
            }
            if (removed) Settings.Secure.putString(c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, keep.toString());
            out.append(removed ? "accessibilità di MG4 Energia tolta" : "accessibilità già tolta");
            if (keep.length() == 0 && Store.a11yTurnedOn(c)) {
                Settings.Secure.putInt(c.getContentResolver(), Settings.Secure.ACCESSIBILITY_ENABLED, 0);
                out.append(", accessibilità generale rispenta (l'aveva accesa MG4 Energia)");
            }
            out.append(", app Energia originale mai disattivata: torna a aprirsi da sola");
        } catch (Throwable e) {
            out.append("ripristino non riuscito: ").append(e.getClass().getSimpleName());
        }
        return out.toString();
    }

    static String enabledState(Context c) {
        try {
            String me = new ComponentName(c, Guardiano.class).flattenToString();
            String cur = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            return cur != null && cur.toLowerCase().contains(me.toLowerCase()) ? "attiva" : "non attiva";
        } catch (Throwable e) {
            return "?";
        }
    }

    // ---- servizio ------------------------------------------------------------------------------------------------

    private static final long LOOP_WINDOW_MS = 30_000, LOOP_PAUSE_MS = 2 * 60_000L, DUP_MS = 1500, GAP_MS = 4000;
    private static final int LOOP_MAX = 3;
    private final ArrayDeque<Long> seen = new ArrayDeque<>();
    private long lastReplaceAt = -60_000, pausedUntil = -1;
    private String pkg = "", cls = "";

    @Override
    protected void onServiceConnected() {
        pkg = originalPkg(this);
        cls = originalCls(this);
        Store.event(this, "servizio collegato · " + Model.get(this) + " · originale " + originalLine(this));
        AvvioBloccato.pronto(this, "avvio.servizio", null);   // 0.2.8: segna l'avvio a utente bloccato e si iscrive allo sblocco
        Tema.start(this);
        Auto.get(this).start();   // consumi salvati anche con la schermata chiusa (SWI69/SWI132)
        Updater.get(this).startAuto();   // aggiornamenti: dopo 2 minuti, poi ogni 6 ore
        OfficinaStato.osserva(this);     // 0.2.6: chiave comune mg4_officina_fino (la scrive lo Store)
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e == null || e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        if (e.getPackageName() == null || !pkg.contentEquals(e.getPackageName())) return;
        CharSequence c = e.getClassName();
        if (c == null || !cls.contentEquals(c)) return;   // solo la schermata Energia
        // 0.2.6: in modalità officina si lascia l'originale (mai disattivata: semplicemente non la si sostituisce)
        if (OfficinaStato.attiva(this)) {
            Store.event(this, "Energia originale lasciata (modalità officina)");
            return;
        }
        if (!Store.replace(this)) {
            Store.event(this, "Energia originale lasciata (sostituzione spenta)");
            return;
        }
        if (Store.bypassed(this)) {
            Store.event(this, "Energia originale lasciata (aperta apposta)");
            return;
        }
        if (!verified(this)) {
            Store.event(this, "Energia originale " + originalVersion(this) + " non verificata: niente sostituzione");
            return;
        }
        long now = SystemClock.elapsedRealtime();
        if (pausedUntil > now) {
            Store.event(this, "Energia originale lasciata (pausa anti-ciclo)");
            return;
        }
        if (now - lastReplaceAt < DUP_MS) return;   // stesso evento arrivato due volte
        if (now - lastReplaceAt < GAP_MS) {
            Store.event(this, "Energia originale riaperta subito dopo la sostituzione: lasciata");
            return;
        }
        seen.addLast(now);
        while (!seen.isEmpty() && now - seen.peekFirst() > LOOP_WINDOW_MS) seen.removeFirst();
        if (seen.size() > LOOP_MAX) {
            pausedUntil = now + LOOP_PAUSE_MS;
            seen.clear();
            Store.event(this, "sostituzione sospesa 2 minuti (l'app Energia originale si è riaperta troppe volte)");
            return;
        }
        try {
            lastReplaceAt = now;
            startActivity(new Intent(this, EnergiaActivity.class)
                    .putExtra(EnergiaActivity.EXTRA_FROM_ORIGINAL, true)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
            Store.event(this, "Energia originale sostituita");
        } catch (Throwable t) {
            Store.event(this, "sostituzione non riuscita: " + t);
        }
    }

    @Override
    public void onInterrupt() {
    }
}
