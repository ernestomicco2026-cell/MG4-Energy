// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;

import java.util.List;

/**
 * 0.1.7 (issue SWI132 #5): la X e il tasto indietro (anche lo swipe del launcher dal bordo basso) chiudono MG4 Energia
 * e riportano davanti l'app da cui si era arrivati, di solito il launcher. Come in MG4 Clima, mai l'intent HOME.
 * <ol>
 *   <li>davanti il task dell'app che ha aperto MG4 Energia (chiamante o app che c'era davanti), se c'è ancora;</li>
 *   <li>altrimenti il task più recente che non sia MG4 Energia né l'app Energia originale (che sta proprio sotto
 *       quando MG4 Energia l'ha sostituita: non si deve rivedere);</li>
 *   <li>se non si trova niente: il nostro task va dietro (moveTaskToBack).</li>
 * </ol>
 * Servono REAL_GET_TASKS (vedere i task delle altre app) e REORDER_TASKS (riportarne uno davanti); senza resta
 * la chiusura semplice. Nei log solo nomi di pacchetto, nessun dato personale.
 */
final class Ritorno {
    /** App da cui è stata aperta la schermata (pacchetto) e come lo si è saputo. */
    private static volatile String from = "-", via = "-";
    /** Ultima chiusura, per la diagnostica. */
    private static volatile String last = "nessuna chiusura in questa accensione";

    private Ritorno() {
    }

    static String last() {
        return last;
    }

    /** All'apertura (onCreate e onNewIntent): chi ci ha aperto. */
    static void onOpen(Activity a, Intent i, boolean fromOriginal) {
        String caller = null;
        try {
            Uri ref = a.getReferrer();
            if (ref != null && "android-app".equals(ref.getScheme())) caller = ref.getHost();
        } catch (Throwable ignored) {
        }
        String orig = Guardiano.originalPkg(a);
        if (caller != null && (caller.equals(a.getPackageName()) || caller.equals(orig))) caller = null;
        if (caller != null) {
            from = caller;
            via = "chiamante";
            return;
        }
        String[] other = new String[1];
        otherTask(a, orig, other);
        from = other[0] != null ? other[0] : "-";
        via = fromOriginal ? "al posto dell'originale" : "app davanti prima";
    }

    /** I due permessi che servono per tornare all'app di prima (con la firma platform ci sono). */
    static boolean full(Context c) {
        return c.checkSelfPermission("android.permission.REAL_GET_TASKS") == PackageManager.PERMISSION_GRANTED
                && c.checkSelfPermission("android.permission.REORDER_TASKS") == PackageManager.PERMISSION_GRANTED;
    }

    /** Chiusura: riporta davanti l'app di prima; dopo l'attività chiama finish(). Restituisce la riga per il log. */
    static String back(Activity a, String how) {
        String opened = from, openedVia = via;
        String orig = Guardiano.originalPkg(a);
        String result = null, note = null;
        if (!"-".equals(opened)) {
            int task = taskOf(a, opened, orig);
            if (task >= 0 && toFront(a, task)) result = opened + " davanti (task " + task + ")";
            else note = task < 0 ? "task di " + opened + " non trovato" : "non riportato davanti";
        }
        if (result == null) {
            String[] other = new String[1];
            int task = otherTask(a, orig, other);
            if (task >= 0 && toFront(a, task)) result = other[0] + " davanti (task più recente, " + task + ")";
        }
        if (result == null) {
            boolean moved;
            try {
                moved = a.moveTaskToBack(true);
            } catch (Throwable e) {
                moved = false;
            }
            result = moved ? "app di prima (moveTaskToBack + finish)" : "app di prima (solo finish)";
        }
        String line = "chiusura: " + how + " · aperta da " + opened + " (" + openedVia + ") · tornata a " + result
                + (note != null ? " · " + note : "");
        last = line;
        from = "-";
        via = "-";
        return line;
    }

    private static boolean toFront(Context c, int task) {
        try {
            ((ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE)).moveTaskToFront(task, 0);
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    @SuppressWarnings("deprecation")
    private static List<ActivityManager.RunningTaskInfo> tasks(Context c) {
        try {
            return ((ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE)).getRunningTasks(30);
        } catch (Throwable e) {
            return null;
        }
    }

    /** Task dell'app indicata; non quello con sopra l'app Energia originale (si rivedrebbe l'originale). */
    private static int taskOf(Activity a, String pkg, String orig) {
        List<ActivityManager.RunningTaskInfo> list = tasks(a);
        if (list == null) return -1;
        int mine = a.getTaskId();
        for (ActivityManager.RunningTaskInfo t : list) {
            if (t.id == mine || t.topActivity == null) continue;
            if (orig.equals(t.topActivity.getPackageName())) continue;
            if (pkg.equals(t.topActivity.getPackageName())
                    || (t.baseActivity != null && pkg.equals(t.baseActivity.getPackageName()))) return t.id;
        }
        return -1;
    }

    /** Task più recente che non sia il nostro né quello dell'app Energia originale. */
    private static int otherTask(Activity a, String orig, String[] pkgOut) {
        List<ActivityManager.RunningTaskInfo> list = tasks(a);
        if (list == null) return -1;
        int mine = a.getTaskId();
        for (ActivityManager.RunningTaskInfo t : list) {
            if (t.id == mine || t.topActivity == null) continue;
            String p = t.topActivity.getPackageName();
            String base = t.baseActivity != null ? t.baseActivity.getPackageName() : p;
            if (p.equals(a.getPackageName()) || p.equals(orig) || base.equals(orig)) continue;
            pkgOut[0] = p;
            return t.id;
        }
        return -1;
    }
}
