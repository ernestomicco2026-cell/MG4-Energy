// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;

import java.util.Locale;

/**
 * Lingua di MG4 Energia (1.2.0, come il launcher MG4). "auto" segue la lingua di sistema dell'auto (se non è tra quelle tradotte si usa l'inglese);
 * altrimenti la lingua scelta nelle impostazioni. I testi sono in res/values-xx/strings.xml
 * (generati da tools/i18n.py).
 */
public final class L {
    public static final String AUTO = "auto";
    /** Lingue tradotte, con il loro nome nella lingua stessa. */
    public static final String[] CODES = {"it", "en", "es", "de", "pt", "fr", "tr", "pl"};
    public static final String[] NAMES = {"Italiano", "English", "Español", "Deutsch", "Português", "Français", "Türkçe", "Polski"};

    private static volatile Resources res, itRes;
    /** Testi del log: sempre in italiano, qualunque sia la lingua dello schermo (vale solo per il thread che lo chiede). */
    private static final ThreadLocal<Boolean> italian = new ThreadLocal<>();

    /** Testo costruito con L.s / L.f: si può valutare nella lingua dello schermo e in italiano. */
    public interface Txt {
        String get();
    }
    private static volatile Locale locale = Locale.ITALY;
    private static String systemTag = "";

    private L() {}

    /** Lingua di sistema dell'auto (quella che "auto" seguirebbe). */
    /** 1.4.2: lingua in uso nell'app (codice a due lettere: it, en, es, de, pt, fr, tr, pl). */
    public static String lang() {
        return locale.getLanguage();
    }

    public static Locale systemLocale() {
        Configuration sys = Resources.getSystem().getConfiguration();
        return sys.getLocales().isEmpty() ? Locale.getDefault() : sys.getLocales().get(0);
    }

    /** Codice effettivo: per "auto" la lingua di sistema se tradotta, altrimenti inglese. */
    public static String resolve(String pref) {
        if (pref != null && !AUTO.equals(pref)) return pref;
        String sys = systemLocale().getLanguage();
        for (String c : CODES) if (c.equals(sys)) return c;
        return "en";
    }

    public static String nameOf(String code) {
        for (int i = 0; i < CODES.length; i++) if (CODES[i].equals(code)) return NAMES[i];
        return code;
    }

    /** Prepara i testi per la lingua scelta. Restituisce true se la lingua è cambiata. */
    public static synchronized boolean init(Context c, String pref) {
        String code = resolve(pref);
        String tag = code + "|" + systemLocale().toLanguageTag();
        if (res != null && tag.equals(systemTag)) return false;
        systemTag = tag;
        Locale l = forCode(code);
        Configuration cfg = new Configuration(c.getApplicationContext().getResources().getConfiguration());
        cfg.setLocale(l);
        res = c.getApplicationContext().createConfigurationContext(cfg).getResources();
        locale = l;
        if (itRes == null) {
            Configuration it = new Configuration(c.getApplicationContext().getResources().getConfiguration());
            it.setLocale(Locale.ITALY);
            itRes = c.getApplicationContext().createConfigurationContext(it).getResources();
        }
        return true;
    }

    private static Locale forCode(String code) {
        switch (code) {
            case "it": return Locale.ITALY;
            case "en": return Locale.UK;
            case "es": return new Locale("es", "ES");
            case "de": return Locale.GERMANY;
            case "pt": return new Locale("pt", "PT");
            case "fr": return Locale.FRANCE;
            case "tr": return new Locale("tr", "TR");
            case "pl": return new Locale("pl", "PL");
            default: return new Locale(code);
        }
    }

    public static Locale locale() {
        return Boolean.TRUE.equals(italian.get()) ? Locale.ITALY : locale;
    }

    /** { testo per lo schermo, testo in italiano per il log } */
    public static String[] both(Txt t) {
        String screen = safe(t);
        italian.set(Boolean.TRUE);
        try {
            return new String[]{screen, safe(t)};
        } finally {
            italian.remove();
        }
    }

    /** Un testo in italiano, per il log. */
    public static String it(int id) {
        italian.set(Boolean.TRUE);
        try {
            return s(id);
        } finally {
            italian.remove();
        }
    }

    private static String safe(Txt t) {
        try {
            String v = t.get();
            return v == null ? "" : v;
        } catch (Throwable e) {
            return "";
        }
    }

    public static String s(int id) {
        Resources r = Boolean.TRUE.equals(italian.get()) && itRes != null ? itRes : res;
        if (r == null) r = Resources.getSystem();
        try {
            return r.getString(id);
        } catch (Throwable e) {
            return "";
        }
    }

    public static String f(int id, Object... args) {
        return String.format(locale(), s(id), args);
    }
}
