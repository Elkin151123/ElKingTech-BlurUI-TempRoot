package com.elkingtech.blurui;

import android.app.Activity;
import android.app.Dialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.util.Locale;

public class MainActivity extends Activity {
    private boolean isEs = true;
    private SharedPreferences prefs;
    private ScrollView rootScroll;
    private TextView xposedStatusTv;
    private TextView hwBlurStatusTv;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = BlurPrefs.getPrefs(this);
        isEs = BlurPrefs.isSpanish(this);
        buildUi();
        refreshStatus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
    }

    private String t(String es, String en) {
        return isEs ? es : en;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable cardBg(int strokeColor) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(0xE0111826);
        gd.setCornerRadius(dp(18));
        gd.setStroke(dp(1), strokeColor);
        return gd;
    }

    private GradientDrawable pillBtnBg(int fillColor, int strokeColor) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fillColor);
        gd.setCornerRadius(dp(14));
        gd.setStroke(dp(1), strokeColor);
        return gd;
    }

    private void buildUi() {
        rootScroll = new ScrollView(this);
        rootScroll.setBackgroundColor(0xFF070B12);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(18), dp(16), dp(28));
        rootScroll.addView(root);

        // 1. Header Card
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setBackground(cardBg(0x6600E5FF));
        header.setPadding(dp(18), dp(16), dp(18), dp(16));
        root.addView(header);

        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(topRow);

        TextView brand = new TextView(this);
        brand.setText("ELKING TECH SOLUTIONS");
        brand.setTextColor(0xFFD4AF37);
        brand.setTextSize(12f);
        brand.setTypeface(Typeface.DEFAULT_BOLD);
        topRow.addView(brand, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView langBtn = new TextView(this);
        langBtn.setText(isEs ? "ES / EN" : "EN / ES");
        langBtn.setTextColor(0xFF00E5FF);
        langBtn.setTextSize(11f);
        langBtn.setTypeface(Typeface.DEFAULT_BOLD);
        langBtn.setPadding(dp(10), dp(4), dp(10), dp(4));
        langBtn.setBackground(pillBtnBg(0x2200E5FF, 0x6600E5FF));
        langBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                isEs = !isEs;
                prefs.edit().putBoolean(BlurPrefs.KEY_LANG_ES, isEs).apply();
                recreate();
            }
        });
        topRow.addView(langBtn);

        TextView title = new TextView(this);
        title.setText("ElKing BlurUI  v1.0.4");
        title.setTextColor(Color.WHITE);
        title.setTextSize(22f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(0, dp(6), 0, dp(2));
        header.addView(title);

        TextView slogan = new TextView(this);
        slogan.setText(t("Rey absoluto del sistema de tu equipo • Liquid Glass SystemUI & Apps",
                "Absolute king of your device's system • Liquid Glass SystemUI & Apps"));
        slogan.setTextColor(0xFFA9C0D8);
        slogan.setTextSize(12.5f);
        header.addView(slogan);

        // 2. Status Card
        LinearLayout statusCard = new LinearLayout(this);
        statusCard.setOrientation(LinearLayout.VERTICAL);
        statusCard.setBackground(cardBg(0x44FFFFFF));
        statusCard.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        scLp.topMargin = dp(12);
        root.addView(statusCard, scLp);

        xposedStatusTv = new TextView(this);
        xposedStatusTv.setTextSize(13.5f);
        xposedStatusTv.setTypeface(Typeface.DEFAULT_BOLD);
        statusCard.addView(xposedStatusTv);

        hwBlurStatusTv = new TextView(this);
        hwBlurStatusTv.setTextSize(12f);
        hwBlurStatusTv.setPadding(0, dp(4), 0, 0);
        statusCard.addView(hwBlurStatusTv);

        TextView scopeHintTv = new TextView(this);
        scopeHintTv.setText(t(
                "Scope recomendado en LSPosed/Vector: System UI (com.android.systemui) + tu Launcher + apps (Ajustes, Telegram, etc.).",
                "Recommended LSPosed/Vector Scope: System UI (com.android.systemui) + Launcher + apps (Settings, Telegram, etc.)."));
        scopeHintTv.setTextColor(0xFFB8C7DB);
        scopeHintTv.setTextSize(11.5f);
        scopeHintTv.setPadding(0, dp(6), 0, 0);
        statusCard.addView(scopeHintTv);

        // 3. Toggles Card
        LinearLayout togglesCard = new LinearLayout(this);
        togglesCard.setOrientation(LinearLayout.VERTICAL);
        togglesCard.setBackground(cardBg(0x4400E5FF));
        togglesCard.setPadding(dp(16), dp(12), dp(16), dp(12));
        LinearLayout.LayoutParams tcLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tcLp.topMargin = dp(12);
        root.addView(togglesCard, tcLp);

        addSectionTitle(togglesCard, t("FUNCIONES LSPOSED (CERO BOOTLOOP)", "LSPOSED FEATURES (ZERO BOOTLOOP)"));
        addToggle(togglesCard, BlurPrefs.KEY_ENABLED, true,
                t("Activar ElKing BlurUI", "Enable ElKing BlurUI"),
                t("Habilita los hooks en System UI y apps del Scope", "Enables blur hooks in System UI & scoped apps"));
        addToggle(togglesCard, BlurPrefs.KEY_UNLOCK_API, true,
                t("Desbloquear API Blur (System UI + Apps)", "Unlock Blur API (System UI + Apps)"),
                t("Desbloquea BlurUtils, isHighEndGfx (SystemUI) e isCrossWindowBlurEnabled()", "Unlocks BlurUtils, isHighEndGfx (SystemUI) & isCrossWindowBlurEnabled()"));
        addToggle(togglesCard, BlurPrefs.KEY_RENDER_EFFECT_BLUR, true,
                t("Blur GPU universal (RenderEffect)", "Universal GPU Blur (RenderEffect)"),
                t("Funciona en MediaTek/Transsion aunque el sistema desactive blur nativo", "Works on MediaTek/Transsion even when system native blur is disabled"));
        addToggle(togglesCard, BlurPrefs.KEY_SYSTEMUI_GLASS, true,
                t("Liquid Glass en Volumen y Centro de Control", "Liquid Glass on Volume & Control Center"),
                t("Aplica brillo especular, borde cristal y blur dinámico en SystemUI", "Applies specular sheen, glass rim & dynamic blur in SystemUI"));
        addToggle(togglesCard, BlurPrefs.KEY_DIALOG_BLUR, true,
                t("Desenfoque detrás de Diálogos (Liquid Glass)", "Dialog Blur-Behind (Liquid Glass)"),
                t("Aplica FLAG_BLUR_BEHIND al abrir diálogos y popups", "Applies FLAG_BLUR_BEHIND when dialogs open"));
        addToggle(togglesCard, BlurPrefs.KEY_WINDOW_BG_BLUR, false,
                t("Desenfoque de fondo en ventana de diálogo", "Dialog Window Background Blur"),
                t("Aplica setBackgroundBlurRadius (opcional en ventanas claras)", "Applies setBackgroundBlurRadius on dialog windows"));
        addToggle(togglesCard, BlurPrefs.KEY_GLASS_TINT, true,
                t("Tinte oscuro translúcido", "Dark translucent tint"),
                t("Añade dim controlado para mejorar legibilidad del vidrio", "Adds controlled dim for better glass contrast"));

        // 4. Sliders Card
        LinearLayout slidersCard = new LinearLayout(this);
        slidersCard.setOrientation(LinearLayout.VERTICAL);
        slidersCard.setBackground(cardBg(0x44D4AF37));
        slidersCard.setPadding(dp(16), dp(12), dp(16), dp(12));
        LinearLayout.LayoutParams slLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        slLp.topMargin = dp(12);
        root.addView(slidersCard, slLp);

        addSectionTitle(slidersCard, t("INTENSIDAD LIQUID GLASS", "LIQUID GLASS INTENSITY"));
        addIntSlider(slidersCard, BlurPrefs.KEY_BLUR_RADIUS, 32, 10, 64,
                t("Radio de desenfoque", "Blur radius"), "px");
        addFloatSlider(slidersCard, BlurPrefs.KEY_DIM_AMOUNT, 0.32f, 0.10f, 0.65f,
                t("Oscurecimiento de fondo", "Background dim"), "%");

        // 5. Preview Button
        TextView previewBtn = new TextView(this);
        previewBtn.setText(t("PROBAR EFECTO LIQUID GLASS", "PREVIEW LIQUID GLASS BLUR"));
        previewBtn.setTextColor(0xFF070B12);
        previewBtn.setTextSize(14f);
        previewBtn.setTypeface(Typeface.DEFAULT_BOLD);
        previewBtn.setGravity(Gravity.CENTER);
        previewBtn.setPadding(dp(16), dp(14), dp(16), dp(14));
        previewBtn.setBackground(pillBtnBg(0xFF00E5FF, 0xFFFFFFFF));
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        pbLp.topMargin = dp(16);
        previewBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showBlurPreviewDialog();
            }
        });
        root.addView(previewBtn, pbLp);

        // 5.5 Reset to Defaults Button
        TextView resetBtn = new TextView(this);
        resetBtn.setText(t("RESTABLECER PREDETERMINADOS", "RESET TO DEFAULTS"));
        resetBtn.setTextColor(0xFFFF8A80);
        resetBtn.setTextSize(13f);
        resetBtn.setTypeface(Typeface.DEFAULT_BOLD);
        resetBtn.setGravity(Gravity.CENTER);
        resetBtn.setPadding(dp(14), dp(12), dp(14), dp(12));
        resetBtn.setBackground(pillBtnBg(0x28FF5252, 0x88FF5252));
        LinearLayout.LayoutParams rbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rbLp.topMargin = dp(10);
        resetBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                prefs.edit()
                        .putBoolean(BlurPrefs.KEY_ENABLED, true)
                        .putBoolean(BlurPrefs.KEY_UNLOCK_API, true)
                        .putBoolean(BlurPrefs.KEY_RENDER_EFFECT_BLUR, true)
                        .putBoolean(BlurPrefs.KEY_SYSTEMUI_GLASS, true)
                        .putBoolean(BlurPrefs.KEY_DIALOG_BLUR, true)
                        .putBoolean(BlurPrefs.KEY_WINDOW_BG_BLUR, false)
                        .putBoolean(BlurPrefs.KEY_GLASS_TINT, true)
                        .putInt(BlurPrefs.KEY_BLUR_RADIUS, 32)
                        .putFloat(BlurPrefs.KEY_DIM_AMOUNT, 0.32f)
                        .putBoolean(BlurPrefs.KEY_LANG_ES, isEs)
                        .apply();
                Toast.makeText(MainActivity.this,
                        t("Valores predeterminados restablecidos", "Defaults restored"),
                        Toast.LENGTH_SHORT).show();
                recreate();
            }
        });
        root.addView(resetBtn, rbLp);

        TextView tip = new TextView(this);
        tip.setText(t("Sin permiso 'su' requerido. Si actualizas desde v1.0.0, desinstala v1.0.0 antes o activa System UI + tus apps en el Scope.",
                "No 'su' permission needed. When updating from v1.0.0, uninstall v1.0.0 first or check System UI + your apps in Scope."));
        tip.setTextColor(0xFF9FB4CC);
        tip.setTextSize(12f);
        tip.setGravity(Gravity.CENTER);
        tip.setPadding(dp(4), dp(10), dp(4), 0);
        root.addView(tip);

        TextView tgBtn = new TextView(this);
        tgBtn.setText(t("Canal Oficial Telegram (@ElKingTechSolutions)", "Official Telegram Channel (@ElKingTechSolutions)"));
        tgBtn.setTextColor(0xFFD4AF37);
        tgBtn.setTextSize(13f);
        tgBtn.setTypeface(Typeface.DEFAULT_BOLD);
        tgBtn.setGravity(Gravity.CENTER);
        tgBtn.setPadding(dp(12), dp(12), dp(12), dp(12));
        tgBtn.setBackground(pillBtnBg(0xFF151E2E, 0x88D4AF37));
        LinearLayout.LayoutParams tgLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tgLp.topMargin = dp(12);
        tgBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/ElKingTechSolutions")));
            }
        });
        root.addView(tgBtn, tgLp);

        setContentView(rootScroll);
    }

    private void showBlurPreviewDialog() {
        final Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(22), dp(20), dp(22), dp(20));

        GradientDrawable boxBg = new GradientDrawable();
        boxBg.setColor(0xB8111826);
        boxBg.setCornerRadius(dp(22));
        boxBg.setStroke(dp(1), 0x9900E5FF);
        box.setBackground(boxBg);

        TextView h = new TextView(this);
        h.setText("ElKing Tech • Liquid Glass v1.0.1");
        h.setTextColor(0xFFD4AF37);
        h.setTextSize(16f);
        h.setTypeface(Typeface.DEFAULT_BOLD);
        box.addView(h);

        int radius = prefs.getInt(BlurPrefs.KEY_BLUR_RADIUS, 32);
        float dim = prefs.getFloat(BlurPrefs.KEY_DIM_AMOUNT, 0.32f);
        boolean useGpuRenderEffect = prefs.getBoolean(BlurPrefs.KEY_RENDER_EFFECT_BLUR, true);

        TextView body = new TextView(this);
        body.setText(t(
                "Vista previa en vivo (Radio: " + radius + "px • GPU RenderEffect: " + (useGpuRenderEffect ? "ON" : "OFF") + ").\nObserva cómo el fondo detrás de esta tarjeta se difumina limpiamente en Android 12–16.",
                "Live preview (Radius: " + radius + "px • GPU RenderEffect: " + (useGpuRenderEffect ? "ON" : "OFF") + ").\nNotice the smoothly blurred background behind this card on Android 12–16."));
        body.setTextColor(Color.WHITE);
        body.setTextSize(13f);
        body.setPadding(0, dp(10), 0, dp(16));
        box.addView(body);

        TextView close = new TextView(this);
        close.setText(t("CERRAR", "CLOSE"));
        close.setTextColor(0xFF070B12);
        close.setTextSize(13f);
        close.setTypeface(Typeface.DEFAULT_BOLD);
        close.setGravity(Gravity.CENTER);
        close.setPadding(dp(14), dp(10), dp(14), dp(10));
        close.setBackground(pillBtnBg(0xFF00E5FF, 0xFFFFFFFF));
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        box.addView(close);

        dlg.setContentView(box);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            if (Build.VERSION.SDK_INT >= 31) {
                w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
                w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
                WindowManager.LayoutParams lp = w.getAttributes();
                lp.setBlurBehindRadius(radius);
                lp.dimAmount = dim;
                w.setAttributes(lp);
                w.setBackgroundBlurRadius(radius);
            }
        }

        if (Build.VERSION.SDK_INT >= 31 && useGpuRenderEffect && rootScroll != null) {
            float gpuR = Math.max(4f, radius * 0.55f);
            rootScroll.setRenderEffect(RenderEffect.createBlurEffect(gpuR, gpuR, Shader.TileMode.CLAMP));
        }

        dlg.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface dialog) {
                if (Build.VERSION.SDK_INT >= 31 && rootScroll != null) {
                    rootScroll.setRenderEffect(null);
                }
            }
        });

        dlg.show();
    }

    private void addSectionTitle(LinearLayout parent, String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(0xFF00E5FF);
        tv.setTextSize(11.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(0, dp(2), 0, dp(8));
        parent.addView(tv);
    }

    private void addToggle(LinearLayout parent, final String key, boolean defVal, String title, String sub) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(8), 0, dp(8));

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        colLp.rightMargin = dp(10);

        TextView tvT = new TextView(this);
        tvT.setText(title);
        tvT.setTextColor(Color.WHITE);
        tvT.setTextSize(14f);
        tvT.setTypeface(Typeface.DEFAULT_BOLD);
        textCol.addView(tvT);

        TextView tvS = new TextView(this);
        tvS.setText(sub);
        tvS.setTextColor(0xFF8FA5BE);
        tvS.setTextSize(11.5f);
        textCol.addView(tvS);

        row.addView(textCol, colLp);

        Switch sw = new Switch(this);
        sw.setChecked(prefs.getBoolean(key, defVal));
        sw.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(android.widget.CompoundButton buttonView, boolean isChecked) {
                prefs.edit().putBoolean(key, isChecked).apply();
            }
        });
        row.addView(sw);
        parent.addView(row);
    }

    private void addFloatSlider(LinearLayout parent, final String key, float defVal,
                                final float minVal, final float maxVal, final String title, final String unit) {
        float cur = prefs.getFloat(key, defVal);
        int curPct = Math.round(((cur - minVal) / (maxVal - minVal)) * 100f);

        final TextView label = new TextView(this);
        label.setText(String.format(Locale.US, "%s: %d%s", title, Math.round(cur * 100f), unit));
        label.setTextColor(Color.WHITE);
        label.setTextSize(13f);
        label.setPadding(0, dp(8), 0, dp(2));
        parent.addView(label);

        SeekBar sb = new SeekBar(this);
        sb.setMax(100);
        sb.setProgress(Math.max(0, Math.min(100, curPct)));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                float val = minVal + (progress / 100f) * (maxVal - minVal);
                label.setText(String.format(Locale.US, "%s: %d%s", title, Math.round(val * 100f), unit));
                if (fromUser) {
                    prefs.edit().putFloat(key, val).apply();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        parent.addView(sb);
    }

    private void addIntSlider(LinearLayout parent, final String key, int defVal,
                              final int minVal, final int maxVal, final String title, final String unit) {
        int cur = prefs.getInt(key, defVal);
        final TextView label = new TextView(this);
        label.setText(String.format(Locale.US, "%s: %d %s", title, cur, unit));
        label.setTextColor(Color.WHITE);
        label.setTextSize(13f);
        label.setPadding(0, dp(8), 0, dp(2));
        parent.addView(label);

        SeekBar sb = new SeekBar(this);
        sb.setMax(maxVal - minVal);
        sb.setProgress(Math.max(0, Math.min(maxVal - minVal, cur - minVal)));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int val = minVal + progress;
                label.setText(String.format(Locale.US, "%s: %d %s", title, val, unit));
                if (fromUser) {
                    prefs.edit().putInt(key, val).apply();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        parent.addView(sb);
    }

    private void refreshStatus() {
        boolean xposedReady = BlurPrefs.isWorldReadableActive(this);
        if (xposedReady) {
            xposedStatusTv.setText(t("● LSPosed / Vector Activo (XSharedPreferences listo)",
                    "● LSPosed / Vector Active (XSharedPreferences ready)"));
            xposedStatusTv.setTextColor(0xFF00E676);
        } else {
            xposedStatusTv.setText(t("● Activa ElKing BlurUI en LSPosed / Vector",
                    "● Enable ElKing BlurUI inside LSPosed / Vector"));
            xposedStatusTv.setTextColor(0xFFFFD54F);
        }

        boolean hwBlur = false;
        if (Build.VERSION.SDK_INT >= 31) {
            try {
                hwBlur = getWindowManager().isCrossWindowBlurEnabled();
            } catch (Throwable ignored) {}
        }
        if (hwBlur) {
            hwBlurStatusTv.setText(t("✔ Cross-Window Blur nativo habilitado + RenderEffect GPU activo",
                    "✔ Native Cross-Window Blur enabled + GPU RenderEffect active"));
            hwBlurStatusTv.setTextColor(0xFF00E5FF);
        } else {
            hwBlurStatusTv.setText(t("✔ RenderEffect GPU activo (funciona aunque el blur nativo esté apagado en MediaTek/Transsion)",
                    "✔ GPU RenderEffect active (works even with native blur OFF on MediaTek/Transsion)"));
            hwBlurStatusTv.setTextColor(0xFF00E5FF);
        }
    }
}
