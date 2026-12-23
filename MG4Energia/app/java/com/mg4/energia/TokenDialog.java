// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
package com.mg4.energia;

import android.app.Dialog;
import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 0.2.6: inserimento del token ABRP. Serve un campo di testo vero (tastiera dell'auto, tieni premuto → Incolla), quindi
 * è un Dialog con viste Android e non un disegno sulla tela. Colori dalla palette del tema (Ui), angoli 28 come la
 * finestra delle novità, errore sotto il campo in rosso Ui.DANGER. Il token non va mai nei log.
 */
final class TokenDialog {
    private TokenDialog() {
    }

    interface Salvato {
        void fatto();
    }

    static void mostra(Context ctx, Ui ui, Salvato cb) {
        Dialog d = new Dialog(ctx);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        FrameLayout root = new FrameLayout(ctx);
        root.setBackgroundColor(ui.day ? 0x66000000 : 0xB3000000);   // stesso scurito della finestra delle novità

        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(44, 36, 44, 30);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(ui.panel);
        bg.setCornerRadius(28);
        box.setBackground(bg);
        root.addView(box, new FrameLayout.LayoutParams(1000, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        TextView title = text(ctx, L.s(R.string.ab_token_title), 32, ui.text);
        box.addView(title);
        TextView sub = text(ctx, L.s(R.string.ab_token_help), 18, ui.sub);
        sub.setPadding(0, 8, 0, 20);
        box.addView(sub);

        EditText field = new EditText(ctx);
        field.setSingleLine(true);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);   // niente suggerimenti: la tastiera non lo impara
        field.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        field.setHint("xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx");
        field.setTextSize(TypedValue.COMPLEX_UNIT_PX, 24);
        field.setTextColor(ui.text);
        field.setHintTextColor(ui.sub);
        field.setPadding(24, 0, 24, 0);
        GradientDrawable fb = new GradientDrawable();
        fb.setColor(ui.chip);
        fb.setCornerRadius(16);
        field.setBackground(fb);
        box.addView(field, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 64));

        TextView err = text(ctx, "", 18, Ui.DANGER);
        err.setPadding(4, 10, 0, 0);
        err.setVisibility(View.GONE);
        box.addView(err);

        LinearLayout row = new LinearLayout(ctx);
        row.setGravity(Gravity.END);
        row.setPadding(0, 24, 0, 0);
        TextView cancel = button(ctx, L.s(R.string.ab_cancel), ui.chip, ui.text);
        TextView save = button(ctx, L.s(R.string.ab_save), ui.text, ui.panel);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, 60);
        lp.leftMargin = 16;
        row.addView(cancel, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, 60));
        row.addView(save, lp);
        box.addView(row);

        Runnable salva = () -> {
            String t = Abrp.normalizza(field.getText().toString());
            if (!Abrp.tokenValido(t)) {
                err.setText(L.f(R.string.ab_token_bad, t.length()));
                err.setVisibility(View.VISIBLE);
                return;
            }
            Store.setAbrpToken(ctx, t);
            Store.event(ctx, "abrp: token salvato (impronta " + AbrpInvio.impronta(t) + ")");
            d.dismiss();
            cb.fatto();
        };
        save.setOnClickListener(v -> salva.run());
        cancel.setOnClickListener(v -> d.dismiss());
        field.setOnEditorActionListener((v, a, e) -> {
            salva.run();
            return true;
        });
        root.setOnClickListener(v -> { });   // i tocchi fuori dal riquadro non passano dietro
        box.setOnClickListener(v -> { });

        d.setContentView(root);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN);
            w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_FULLSCREEN);
        }
        d.show();
        field.requestFocus();
    }

    private static TextView text(Context c, String s, int px, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, px);
        t.setTextColor(color);
        t.setTypeface(px >= 30 ? Ui.MED : Ui.REG);
        return t;
    }

    private static TextView button(Context c, String s, int fill, int color) {
        TextView b = text(c, s, 24, color);
        b.setGravity(Gravity.CENTER);
        b.setPadding(40, 0, 40, 0);
        b.setMinWidth(170);
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(30);
        b.setBackground(g);
        return b;
    }
}
