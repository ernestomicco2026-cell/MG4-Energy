// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.Locale;

/**
 * Impostazioni (in device-protected storage, leggibili anche prima dello sblocco) e diagnostica su file
 * (Android/data/com.mg4.energia/files/diagnostica.txt), come MG4 Clima.
 * Nei log niente dati personali: né telaio, né posizione, né indirizzi o contatti.
 */
public final class Store {
    private static final String TAG = "MG4Energia";

    private Store() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().createDeviceProtectedStorageContext()
                .getSharedPreferences("mg4energia", Context.MODE_PRIVATE);
    }

    // ---- sostituzione dell'app Energia originale --------------------------------------------------------------

    /** Aprire MG4 Energia al posto dell'app Energia originale (solo dopo la verifica riuscita). */
    public static boolean replace(Context c) {
        return sp(c).getBoolean("sostituisci", true);
    }

    public static void setReplace(Context c, boolean on) {
        sp(c).edit().putBoolean("sostituisci", on).apply();
    }

    /** Versioni dell'app Energia originale verificate su quest'auto (verifica in sola lettura riuscita). */
    public static boolean isVerified(Context c, String v) {
        return ("|" + sp(c).getString("verificate", "") + "|").contains("|" + v + "|");
    }

    public static void addVerified(Context c, String v) {
        if (v == null || v.isEmpty() || isVerified(c, v)) return;
        String old = sp(c).getString("verificate", "");
        sp(c).edit().putString("verificate", old.isEmpty() ? v : old + "|" + v).apply();
    }

    /** Ultimo esito della verifica: testo per le impostazioni e per i log. */
    public static String verifyResult(Context c) {
        return sp(c).getString("esitoVerifica", "");
    }

    public static void setVerifyResult(Context c, String s) {
        sp(c).edit().putString("esitoVerifica", s == null ? "" : s).apply();
    }

    /** Per un po' l'app originale non viene coperta (aperta apposta dalle impostazioni). */
    public static void bypass(Context c, long ms) {
        sp(c).edit().putLong("bypassFinoA", System.currentTimeMillis() + ms).apply();
    }

    public static boolean bypassed(Context c) {
        return System.currentTimeMillis() < sp(c).getLong("bypassFinoA", 0);
    }

    // ---- aspetto ------------------------------------------------------------------------------------------------

    /** Tema: Automatico (come il launcher), Chiaro, Scuro. */
    public static final int THEME_AUTO = 0, THEME_LIGHT = 1, THEME_DARK = 2;

    /** 0.2.8 (issue #4): unità del consumo (Unita.KWH100 di serie, Unita.MIKWH). Memoria non cifrata: sempre leggibile. */
    public static int consumoUnita(Context c) {
        return Unita.norm(sp(c).getInt("consumoUnita", Unita.KWH100));
    }

    public static void setConsumoUnita(Context c, int u) {
        sp(c).edit().putInt("consumoUnita", Unita.norm(u)).apply();
    }

    public static int themeMode(Context c) {
        return sp(c).getInt("temaScelto", THEME_AUTO);
    }

    public static void setThemeMode(Context c, int m) {
        sp(c).edit().putInt("temaScelto", m).apply();
    }

    /** Lingua: "auto" = quella dell'auto, altrimenti il codice scelto. */
    public static String language(Context c) {
        return sp(c).getString("lingua", L.AUTO);
    }

    public static void setLanguage(Context c, String code) {
        sp(c).edit().putString("lingua", code).apply();
    }

    /** Colori dell'auto come nel launcher (stessi pacchetti dell'animazione). */
    public static final String[] CAR_COLORS = {
            "Arctic White", "Black Pearl", "Camden Grey", "Cosmic Silver",
            "Ealing Green", "Piccadilly Blue", "Dynamic Red", "Volcano Orange"};
    /** Colori dei pallini, uguali a Prefs.CAR_COLOR_VALUES del launcher SWI68. */
    public static final int[] CAR_COLOR_VALUES = {
            0xFFE8E9E6, 0xFF202227, 0xFF5D6166, 0xFFA9ADB2,
            0xFF4C6A5A, 0xFF2E5597, 0xFFA5161E, 0xFFE1621F};

    /**
     * Chiave di sistema (Settings.Global) in cui il launcher MG4 scrive il colore dell'auto scelto nelle sue impostazioni,
     * con il nome inglese di {@link #CAR_COLORS} (es. "Arctic White"). Le impostazioni del launcher sono private: questa è
     * l'unica strada per leggerle da un'altra app (come il tema, che il launcher scrive nel sistema).
     */
    public static final String LAUNCHER_COLOR_KEY = "mg4_car_color";

    /** Colore dell'auto scritto dal launcher MG4, o null se il launcher non lo scrive (versioni fino alla 1.0.7). */
    public static String launcherColor(Context c) {
        try {
            String v = android.provider.Settings.Global.getString(c.getContentResolver(), LAUNCHER_COLOR_KEY);
            if (v != null) for (String k : CAR_COLORS) if (k.equalsIgnoreCase(v.trim())) return k;
        } catch (Throwable ignored) {
        }
        return null;
    }

    /** Colore scelto a mano in MG4 Energia (di serie Piccadilly Blue, come il launcher): vale solo senza quello del launcher. */
    public static int colorIndex(Context c) {
        return Math.max(0, Math.min(CAR_COLORS.length - 1, sp(c).getInt("colore", 5)));
    }

    public static void setColorIndex(Context c, int i) {
        sp(c).edit().putInt("colore", i).apply();
    }

    /** Colore dell'animazione: quello del launcher MG4 se lo scrive, altrimenti quello scelto a mano. */
    public static String color(Context c) {
        String l = launcherColor(c);
        return l != null ? l : CAR_COLORS[colorIndex(c)];
    }

    /** 0.2.2: chiave di sistema in cui il launcher MG4 (SWI68 1.4.4 e seguenti) scrive il cerchio dell'auto. */
    public static final String LAUNCHER_WHEEL_KEY = "mg4_car_wheel";

    /** Cerchio scritto dal launcher MG4 (nero16 / aero17 / luxury18 / xpower18), null se manca o è sconosciuto. */
    public static String launcherWheel(Context c) {
        try {
            String v = android.provider.Settings.Global.getString(c.getContentResolver(), LAUNCHER_WHEEL_KEY);
            if (v != null && ChargePackLogic.known(v.trim())) return v.trim();
        } catch (Throwable ignored) {
        }
        return null;
    }

    /** Cerchio scelto a mano in MG4 Energia (indice di ChargePackLogic.WHEELS, di serie 17" Aero): vale solo senza il launcher. */
    public static int wheelIndex(Context c) {
        return Math.max(0, Math.min(ChargePackLogic.WHEELS.length - 1, sp(c).getInt("cerchio", 1)));
    }

    public static void setWheelIndex(Context c, int i) {
        sp(c).edit().putInt("cerchio", i).apply();
    }

    /** Cerchio dell'animazione: quello del launcher MG4 se lo scrive, altrimenti quello scelto a mano. */
    public static String wheel(Context c) {
        String l = launcherWheel(c);
        return l != null ? l : ChargePackLogic.WHEELS[wheelIndex(c)];
    }

    /** Animazione di ricarica accesa. */
    public static boolean animation(Context c) {
        return sp(c).getBoolean("animazione", true);
    }

    public static void setAnimation(Context c, boolean on) {
        sp(c).edit().putBoolean("animazione", on).apply();
    }

    /** Modello scelto a mano ("" = riconosciuto in automatico). Per ora non si sceglie dalle impostazioni. */
    public static String model(Context c) {
        return sp(c).getString("modello", "");
    }

    // ---- consumi salvati da noi (SWI69/SWI132: l'app originale li tiene nel suo database) -----------------------

    /** Ultimi valori di consumo (kWh/100 km), separati da ';' (al massimo 50, come l'originale). */
    public static String history(Context c) {
        return sp(c).getString("consumi", "");
    }

    public static void setHistory(Context c, String v) {
        sp(c).edit().putString("consumi", v).apply();
    }

    /** 0.2.5: la lista dei consumi è già stata riscritta col punto (una volta per installazione). */
    public static boolean listaRiscritta(Context c) {
        return sp(c).getBoolean("consumiRiscritti025", false);
    }

    public static void setListaRiscritta(Context c) {
        sp(c).edit().putBoolean("consumiRiscritti025", true).apply();
    }

    // ---- 0.2.6: modalità officina di Energia (fine in ms UTC, 0 = spenta; quella comune è in Settings.Global) ----------

    public static long officinaFino(Context c) {
        return sp(c).getLong("officinaFino", 0);
    }

    /** 0.2.7: dopo il passaggio all'officina comune il vecchio stato si cancella. */
    public static void removeOfficinaFino(Context c) {
        sp(c).edit().remove("officinaFino").apply();
    }

    // ---- 0.2.6: ABRP (il token resta solo qui, mai nei log) ---------------------------------------------------------

    /** Invio ad ABRP acceso (di serie spento). */
    public static boolean abrpOn(Context c) {
        return sp(c).getBoolean("abrpOn", false);
    }

    public static void setAbrpOn(Context c, boolean v) {
        sp(c).edit().putBoolean("abrpOn", v).apply();
    }

    /** Invia anche la posizione (di serie acceso; vale solo con l'invio acceso). */
    public static boolean abrpPos(Context c) {
        return sp(c).getBoolean("abrpPos", true);
    }

    public static void setAbrpPos(Context c, boolean v) {
        sp(c).edit().putBoolean("abrpPos", v).apply();
    }

    /** Token generico dell'utente, normalizzato ("" = nessuno). */
    public static String abrpToken(Context c) {
        return sp(c).getString("abrpToken", "");
    }

    /** Salva il token (o lo cancella con ""); un token nuovo toglie il blocco «token non valido». */
    public static void setAbrpToken(Context c, String t) {
        sp(c).edit().putString("abrpToken", t == null ? "" : t).remove("abrpTokenRifiutato").apply();
    }

    /** Impronta del token rifiutato da ABRP (stop degli invii finché l'utente non lo cambia); "" = nessuno. */
    public static String abrpTokenRifiutato(Context c) {
        return sp(c).getString("abrpTokenRifiutato", "");
    }

    public static void setAbrpTokenRifiutato(Context c, String impronta) {
        sp(c).edit().putString("abrpTokenRifiutato", impronta == null ? "" : impronta).apply();
    }

    // ---- 0.2.6: finestra delle novità -------------------------------------------------------------------------------

    /** Ultima versione per cui la finestra delle novità è stata mostrata ("" = mai). */
    public static String novitaVista(Context c) {
        return sp(c).getString("novitaVista", "");
    }

    public static void setNovitaVista(Context c, String v) {
        sp(c).edit().putString("novitaVista", v).apply();
    }

    /** Versione installata all'ultimo avvio ("" = prima installazione di un'app che non lo salvava). */
    public static String ultimaVersione(Context c) {
        return sp(c).getString("ultimaVersione", "");
    }

    public static void setUltimaVersione(Context c, String v) {
        sp(c).edit().putString("ultimaVersione", v).apply();
    }

    /** 0.2.3: ultimo consumo al km valido con la sua ora («valore;ms», vedi Consumo.Memoria). */
    public static String lastPerKm(Context c) {
        return sp(c).getString("consumoUltimo", "");
    }

    public static void setLastPerKm(Context c, String v) {
        sp(c).edit().putString("consumoUltimo", v).apply();
    }

    /** Codice anonimo di questa installazione (per la cartella dei log). */
    public static String installId(Context c) {
        String id = sp(c).getString("id", "");
        if (id.isEmpty()) {
            id = java.util.UUID.randomUUID().toString().substring(0, 8);
            sp(c).edit().putString("id", id).apply();
        }
        return id;
    }

    /** Prova dei comandi automatica dopo ogni aggiornamento (di serie accesa, scelta di Ernesto del 28/11). */
    /** 0.2.0: con la connessione dati dell'auto chiedere prima di scaricare (accesa di serie). */
    public static boolean askOnData(Context c) {
        return sp(c).getBoolean("datiChiediPrima", true);
    }

    public static void setAskOnData(Context c, boolean v) {
        sp(c).edit().putBoolean("datiChiediPrima", v).apply();
    }

    /** 0.2.0: quando si è risposto «Più tardi» per questa cosa (0 = mai). */
    public static long askLater(Context c, String key) {
        return sp(c).getLong("datiPiuTardi." + key, 0);
    }

    public static void setAskLater(Context c, String key, long at) {
        sp(c).edit().putLong("datiPiuTardi." + key, at).apply();
    }

    /** 0.2.0: l'accessibilità generale l'ha accesa MG4 Energia (per rimetterla com'era alla disinstallazione). */
    public static boolean a11yTurnedOn(Context c) {
        return sp(c).getBoolean("accessibilitaAccesaDaNoi", false);
    }

    public static void setA11yTurnedOn(Context c, boolean v) {
        sp(c).edit().putBoolean("accessibilitaAccesaDaNoi", v).apply();
    }

    public static boolean autoTest(Context c) {
        return sp(c).getBoolean("provaAutomatica", true);
    }

    public static void setAutoTest(Context c, boolean v) {
        sp(c).edit().putBoolean("provaAutomatica", v).apply();
    }

    /** Installazione per cui la prova automatica è già fatta (o annullata): "versionCode|ora dell'installazione". */
    public static String autoTestDone(Context c) {
        return sp(c).getString("provaFatta", "");
    }

    public static void setAutoTestDone(Context c, String key) {
        sp(c).edit().putString("provaFatta", key).apply();
    }

    /** 0.2.1: installazione per cui si è già provato a concedersi ACCESS_NETWORK_STATE ("versionCode|ora"). */
    public static String netGrantTried(Context c) {
        return sp(c).getString("reteConcessione", "");
    }

    public static void setNetGrantTried(Context c, String key) {
        sp(c).edit().putString("reteConcessione", key).apply();
    }

    /** Tentativi di installazione obbligatoria ("minima") per versione. */
    public static int forcedTries(Context c, String version) {
        return sp(c).getInt("aggObbligatorio:" + version, 0);
    }

    public static void setForcedTries(Context c, String version, int n) {
        sp(c).edit().putInt("aggObbligatorio:" + version, n).apply();
    }

    /** Giorno (yyyy-MM-dd) dell'ultima riga di errore del controllo aggiornamenti nel registro. */
    public static String updateErrorDay(Context c) {
        return sp(c).getString("aggErroreGiorno", "");
    }

    public static void setUpdateErrorDay(Context c, String d) {
        sp(c).edit().putString("aggErroreGiorno", d).apply();
    }

    /** Versione già proposta con l'avviso all'apertura (per non riproporla a ogni apertura). */
    public static String updateOffered(Context c) {
        return sp(c).getString("aggProposta", "");
    }

    public static void setUpdateOffered(Context c, String v) {
        sp(c).edit().putString("aggProposta", v).apply();
    }

    // ---- autodiagnosi -----------------------------------------------------------------------------------------

    /** Installazione per cui l'autodiagnosi del primo avvio è già fatta ("versionCode|ora dell'installazione"). */
    public static String diagDone(Context c) {
        return sp(c).getString("diagnosiFatta", "");
    }

    public static void setDiagDone(Context c, String key) {
        sp(c).edit().putString("diagnosiFatta", key).apply();
    }

    /** Ora dell'ultima autodiagnosi (ms). */
    public static long diagAt(Context c) {
        return sp(c).getLong("diagnosiAlle", 0);
    }

    public static void setDiagAt(Context c, long ms) {
        sp(c).edit().putLong("diagnosiAlle", ms).apply();
    }

    /** Quello che l'autodiagnosi ha trovato (vedi {@link Profilo}): "chiave=valore;…". */
    public static String profile(Context c) {
        return sp(c).getString("profilo", "");
    }

    public static void setProfile(Context c, String v) {
        sp(c).edit().putString("profilo", v).apply();
    }

    /** 0.1.6: profilo già convertito alla regola dei 2 fallimenti. */
    public static boolean profileMigrated(Context c) {
        return sp(c).getBoolean("profilo016", false);
    }

    public static void setProfileMigrated(Context c) {
        sp(c).edit().putBoolean("profilo016", true).apply();
    }

    /** Fonte dei dati trovata dall'autodiagnosi: "saic", "car" o "" (scelta dal modello). */
    public static String source(Context c) {
        return sp(c).getString("fonte", "");
    }

    public static void setSource(Context c, String v) {
        sp(c).edit().putString("fonte", v).apply();
    }

    // ---- diagnostica ---------------------------------------------------------------------------------------------

    private static final ArrayDeque<String> EVENTS = new ArrayDeque<>();
    private static String lastState = "";
    private static long lastWrite;
    private static int eventCount, sentCount;

    public static synchronized boolean unsent() {
        return eventCount != sentCount;
    }

    public static synchronized void markSent() {
        sentCount = eventCount;
    }

    public static synchronized void event(Context c, String what) {
        eventCount++;
        String line = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date()) + "  " + what;
        Log.i(TAG, what);
        EVENTS.addLast(line);
        while (EVENTS.size() > 400) EVENTS.removeFirst();
        write(c, true);
    }

    /** Stato letto dall'auto: si scrive solo se cambia (o al massimo ogni 30 s). */
    public static synchronized void diag(Context c, String state) {
        boolean changed = !state.equals(lastState);
        lastState = state;
        if (changed || System.currentTimeMillis() - lastWrite > 30_000) write(c, changed);
    }

    public static synchronized String text(Context c) {
        StringBuilder sb = new StringBuilder();
        sb.append("MG4 Energia ").append(BuildInfo.version(c)).append(" · ")
                .append(new SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.US).format(new Date())).append('\n');
        sb.append("modello: ").append(Model.get(c)).append(" (riconosciuto: ").append(Model.how(c)).append(")")
                .append(" · software ").append(Model.software().isEmpty() ? "?" : Model.software()).append('\n');
        sb.append("dati: ").append(Auto.get(c).backendName()).append('\n');
        sb.append("lingua: ").append(language(c)).append(" · tema = ").append(Tema.stateText(c)).append('\n');
        sb.append("animazione: ").append(animation(c) ? "accesa" : "spenta").append(" · colore ").append(color(c))
                .append(launcherColor(c) != null ? " (dal launcher)" : " (scelto a mano: il launcher non lo scrive)")
                .append(" · ").append(ChargePack.state()).append(" · ").append(ChargeAnimView.phaseTxt).append('\n');
        sb.append("app Energia originale: ").append(Guardiano.originalLine(c)).append('\n');
        sb.append("sostituzione: ").append(replace(c) ? "attiva" : "spenta").append(bypassed(c) ? " (sospesa: originale aperta apposta)" : "")
                .append(" · accessibilità: ").append(Guardiano.enabledState(c)).append('\n');
        sb.append("verifica: ").append(verifyResult(c).isEmpty() ? "mai fatta" : verifyResult(c)).append('\n');
        sb.append(Verifiche.line(c)).append('\n');
        sb.append("autodiagnosi: ").append(diagAt(c) == 0 ? "mai fatta"
                : new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(new Date(diagAt(c))))
                .append(" · fonte ").append(source(c).isEmpty() ? "dal modello" : source(c)).append('\n');
        sb.append("profilo: ").append(Profilo.line(c)).append('\n');
        sb.append("aggiornamenti: ").append(Updater.get(c).autoState()).append('\n');
        sb.append("\n== STATO LETTO ==\n").append(lastState).append('\n');
        sb.append("\n== EVENTI ==\n");
        for (String e : EVENTS) sb.append(e).append('\n');
        return sb.toString();
    }

    private static void write(Context c, boolean log) {
        lastWrite = System.currentTimeMillis();
        try {
            File dir = c.getApplicationContext().getExternalFilesDir(null);
            if (dir == null) return;
            try (FileOutputStream o = new FileOutputStream(new File(dir, "diagnostica.txt"))) {
                o.write(text(c).getBytes("UTF-8"));
            }
        } catch (Throwable e) {
            if (log) Log.w(TAG, "diagnostica: " + e);
        }
    }
}
