// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.RemoteException;

/**
 * Collegamento a un servizio di sistema con riconnessione automatica (come il launcher MG4). Se il servizio muore
 * 3 volte in un minuto subito dopo il collegamento, non lo si usa più fino al prossimo avvio (protezione del launcher).
 */
final class ServiceLink implements ServiceConnection, IBinder.DeathRecipient {
    private static final long RETRY_MS = 3000, QUICK_MS = 6000, FRAGILE_WINDOW_MS = 60_000;
    private static final int FRAGILE_DEATHS = 3;

    private final Context ctx;
    private final Intent intent;
    private final String name;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private volatile IBinder binder;
    private boolean wanted;
    private long connectedAt, firstQuickDeath;
    private int quickDeaths;
    private volatile boolean fragile;
    private volatile String state = "non collegato";

    ServiceLink(Context c, String name, Intent intent) {
        this.ctx = c.getApplicationContext();
        this.name = name;
        this.intent = intent;
    }

    static Intent byAction(String pkg, String action) {
        return new Intent(action).setPackage(pkg);
    }

    IBinder binder() {
        IBinder b = binder;
        return b != null && b.isBinderAlive() ? b : null;
    }

    String state() {
        return state;
    }

    void start() {
        handler.post(() -> {
            if (fragile || wanted) return;
            wanted = true;
            bind();
        });
    }

    private void bind() {
        if (!wanted) return;
        boolean ok;
        try {
            ok = ctx.bindService(intent, this, Context.BIND_AUTO_CREATE);
        } catch (Exception e) {
            ok = false;
        }
        state = ok ? "collegamento…" : "bindService non riuscito";
        if (!ok) handler.postDelayed(this::bind, RETRY_MS * 3);
    }

    @Override
    public void onServiceConnected(ComponentName cn, IBinder service) {
        binder = service;
        connectedAt = android.os.SystemClock.uptimeMillis();
        state = "collegato";
        try {
            service.linkToDeath(this, 0);
        } catch (RemoteException ignored) {
        }
    }

    @Override
    public void onServiceDisconnected(ComponentName cn) {
        binder = null;
        state = "scollegato";
    }

    @Override
    public void binderDied() {
        binder = null;
        state = "servizio riavviato";
        long now = android.os.SystemClock.uptimeMillis();
        if (now - connectedAt < QUICK_MS) {
            if (quickDeaths == 0 || now - firstQuickDeath > FRAGILE_WINDOW_MS) {
                quickDeaths = 0;
                firstQuickDeath = now;
            }
            if (++quickDeaths >= FRAGILE_DEATHS) {
                fragile = true;
                state = "il servizio " + name + " muore subito dopo il collegamento: non lo uso più fino al riavvio";
            }
        }
        handler.post(() -> {
            try {
                ctx.unbindService(this);
            } catch (Exception ignored) {
            }
            if (fragile) wanted = false;
            else handler.postDelayed(this::bind, RETRY_MS);
        });
    }
}
