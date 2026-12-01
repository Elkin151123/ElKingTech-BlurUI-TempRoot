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
import com.elkingtech.blurui.glass.LiquidGlassRenderer;
import java.util.Locale;

public class MainActivity extends Activity {
    private boolean isEs = true;
    private SharedPreferences prefs;
    private ScrollView rootScroll;
    private TextView xposedStatusTv;
    private TextView hwBlurStatusTv;
    private LiquidGlassPreviewView previewView;
    private final TextView[] styleButtons = new TextView[3];

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = BlurPrefs.getPrefs(this);
        isEs = BlurPrefs.isSpanish(this);
        buildUi();
        refreshStatus();
        refreshStyleButtons();
        refreshLivePreview();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
        refreshLivePreview();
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

    private LiquidGlassRenderer.Config readCurrentConfig() {
        float density = getResources().getDisplayMetrics().density;
        int style = prefs.getInt(BlurPrefs.KEY_GLASS_STYLE, BlurPrefs.DEF_GLASS_STYLE);
        int blur = prefs.getInt(BlurPrefs.KEY_BLUR_RADIUS, BlurPrefs.DEF_BLUR_RADIUS);
        int refract = prefs.getInt(BlurPrefs.KEY_REFRACTION_PCT, BlurPrefs.DEF_REFRACTION);
        int reflect = prefs.getInt(BlurPrefs.KEY_REFLECTION_PCT, BlurPrefs.DEF_REFLECTION);
        int rim = prefs.getInt(BlurPrefs.KEY_RIM_PCT, BlurPrefs.DEF_RIM);
        int shadow = prefs.getInt(BlurPrefs.KEY_SHADOW_PCT, BlurPrefs.DEF_SHADOW);
        return new LiquidGlassRenderer.Config(style, blur, refract, reflect, rim, shadow, density);
    }

    private void refreshLivePreview() {
        if (previewView != null) {
            previewView.updateConfig(readCurrentConfig(), isEs);
        }
    }

    private void refreshStyleButtons() {
        int curStyle = prefs.getInt(BlurPrefs.KEY_GLASS_STYLE, BlurPrefs.DEF_GLASS_STYLE);
        for (int i = 0; i < styleButtons.length; i++) {
            TextView b = styleButtons[i];
            if (b == null) continue;
            boolean active = (i == curStyle);
            b.setBackground(pillBtnBg(active ? 0x3300E5FF : 0x14FFFFFF, active ? 0xFF00E5FF : 0x33FFFFFF));
            b.setTextColor(active ? Color.WHITE : 0xFFA9C0D8);
        }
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
        title.setText("ElKing BlurUI  v2.1.0");
        title.setTextColor(Color.WHITE);
        title.setTextSize(22f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(0, dp(6), 0, dp(2));
        header.addView(title);

        TextView slogan = new TextView(this);
        slogan.setText(t("Rey absoluto del sistema • Liquid Glass Studio (SystemUI & Apps)",
                "Absolute king of your system • Liquid Glass Studio (SystemUI & Apps)"));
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
                "Scope LSPosed/Vector: System UI (com.android.systemui) + Launcher + apps.",
                "LSPosed/Vector Scope: System UI (com.android.systemui) + Launcher + apps."));
        scopeHintTv.setTextColor(0xFFB8C7DB);
        scopeHintTv.setTextSize(11.5f);
        scopeHintTv.setPadding(0, dp(6), 0, 0);
        statusCard.addView(scopeHintTv);

        // 3. Interactive Live Studio Preview + Style Presets Card
        LinearLayout studioCard = new LinearLayout(this);
        studioCard.setOrientation(LinearLayout.VERTICAL);
        studioCard.setBackground(cardBg(0x6600E5FF));
        studioCard.setPadding(dp(14), dp(14), dp(14), dp(14));
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        stLp.topMargin = dp(12);
        root.addView(studioCard, stLp);

        addSectionTitle(studioCard, t("ESTUDIO EN VIVO LIQUID GLASS", "LIVE LIQUID GLASS STUDIO"));

        previewView = new LiquidGlassPreviewView(this, readCurrentConfig(), isEs);
        LinearLayout.LayoutParams pvLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(205));
        pvLp.topMargin = dp(4);
        studioCard.addView(previewView, pvLp);

        TextView dragHint = new TextView(this);
        dragHint.setText(t(
                "Arrastra la píldora de cristal para probar refracción y desenfoque en vivo",
                "Drag the glass lens to test live refraction & blur"));
        dragHint.setTextColor(0xFF8FA5BE);
        dragHint.setTextSize(11.5f);
        dragHint.setGravity(Gravity.CENTER);
        dragHint.setPadding(0, dp(8), 0, dp(10));
        studioCard.addView(dragHint);

        LinearLayout styleRow = new LinearLayout(this);
        styleRow.setOrientation(LinearLayout.HORIZONTAL);
        studioCard.addView(styleRow, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        String[] styleLabels = new String[]{
                t("Liquid", "Liquid"),
                t("Frosted", "Frosted"),
                t("Ahumado", "Smoked")
        };
        for (int i = 0; i < 3; i++) {
            final int styleIdx = i;
            TextView btn = new TextView(this);
            btn.setText(styleLabels[i]);
            btn.setTextSize(12.5f);
            btn.setTypeface(Typeface.DEFAULT_BOLD);
            btn.setGravity(Gravity.CENTER);
            btn.setPadding(dp(8), dp(10), dp(8), dp(10));
            btn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    prefs.edit().putInt(BlurPrefs.KEY_GLASS_STYLE, styleIdx).apply();
                    refreshStyleButtons();
                    refreshLivePreview();
                }
            });
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) bLp.leftMargin = dp(8);
            styleRow.addView(btn, bLp);
            styleButtons[i] = btn;
        }

        // 4. Studio Sliders Card
        LinearLayout slidersCard = new LinearLayout(this);
        slidersCard.setOrientation(LinearLayout.VERTICAL);
        slidersCard.setBackground(cardBg(0x44D4AF37));
        slidersCard.setPadding(dp(16), dp(12), dp(16), dp(14));
        LinearLayout.LayoutParams slLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        slLp.topMargin = dp(12);
        root.addView(slidersCard, slLp);

        addSectionTitle(slidersCard, t("AJUSTES ÓPTICOS LIQUID GLASS", "LIQUID GLASS OPTICAL STUDIO"));
        addIntSlider(slidersCard, BlurPrefs.KEY_BLUR_RADIUS, BlurPrefs.DEF_BLUR_RADIUS, 8, 64,
                t("Desenfoque (Blur)", "Blur radius"), "px");
        addIntSlider(slidersCard, BlurPrefs.KEY_REFRACTION_PCT, BlurPrefs.DEF_REFRACTION, 0, 100,
                t("Refracción óptica", "Optical refraction"), "%");
        addIntSlider(slidersCard, BlurPrefs.KEY_REFLECTION_PCT, BlurPrefs.DEF_REFLECTION, 0, 150,
                t("Reflexión especular", "Specular reflection"), "%");
        addIntSlider(slidersCard, BlurPrefs.KEY_RIM_PCT, BlurPrefs.DEF_RIM, 0, 150,
                t("Borde cristal (Rim)", "Crystal rim border"), "%");
        addIntSlider(slidersCard, BlurPrefs.KEY_SHADOW_PCT, BlurPrefs.DEF_SHADOW, 0, 150,
                t("Sombra y contraste", "Shadow & depth tint"), "%");

        // 5. System Surfaces Toggles Card
        LinearLayout togglesCard = new LinearLayout(this);
        togglesCard.setOrientation(LinearLayout.VERTICAL);
        togglesCard.setBackground(cardBg(0x4400E5FF));
        togglesCard.setPadding(dp(16), dp(12), dp(16), dp(12));
        LinearLayout.LayoutParams tcLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tcLp.topMargin = dp(12);
        root.addView(togglesCard, tcLp);

        addSectionTitle(togglesCard, t("SUPERFICIES DEL SISTEMA", "SYSTEM SURFACES"));
        addToggle(togglesCard, BlurPrefs.KEY_ENABLED, true,
                t("Activar ElKing BlurUI", "Enable ElKing BlurUI"),
                t("Interruptor maestro de hooks en System UI y apps", "Master switch for System UI & scoped app hooks"));
        addToggle(togglesCard, BlurPrefs.KEY_QS_TILES_GLASS, true,
                t("Centro de Control: Tiles y Tarjetas", "Control Center: Tiles & Cards"),
                t("Brillo especular, refracción y borde cristal en tiles QS", "Specular sheen, refraction & glass rim on QS tiles"));
        addToggle(togglesCard, BlurPrefs.KEY_QS_SLIDERS_GLASS, true,
                t("Centro de Control: Brillo y Volumen", "Control Center: Brightness & Volume Sliders"),
                t("Borde luminoso y reflejo de vidrio en barras verticales", "Luminous glass rim & specular highlight on vertical sliders"));
        addToggle(togglesCard, BlurPrefs.KEY_QS_MEDIA_GLASS, true,
                t("Centro de Control: Reproductor Multimedia", "Control Center: Media Player"),
                t("Aplica estilo Liquid Glass a la tarjeta de reproducción", "Applies Liquid Glass surface styling to media card"));
        addToggle(togglesCard, BlurPrefs.KEY_IOS_MULTIPAGE_CC, true,
                t("Centro de Control iOS Multi-Página (Música y Modos)", "iOS Multi-Page Control Center (Music & Modes)"),
                t("Desliza o usa la barra lateral para Música en pantalla completa y Modos", "Swipe or use the side rail for full-screen Music & Connectivity Modes"));
        addToggle(togglesCard, BlurPrefs.KEY_VOLUME_GLASS, true,
                t("Panel de Volumen Flotante", "Floating Volume Panel"),
                t("Cápsula translúcida y blur dinámico al subir/bajar volumen", "Translucent glass capsule & dynamic blur on volume panel"));
        addToggle(togglesCard, BlurPrefs.KEY_NOTIF_GLASS, true,
                t("Tarjetas de Notificaciones", "Notification Cards"),
                t("Notificaciones translúcidas Liquid Glass sobre el fondo difuminado", "Translucent Liquid Glass notification cards over shade blur"));
        addToggle(togglesCard, BlurPrefs.KEY_DIALOG_BLUR, true,
                t("Diálogos y Popups en Apps (RenderEffect GPU)", "App Dialogs & Popups (GPU RenderEffect)"),
                t("Desenfoque detrás de diálogos compatible con MediaTek/Transsion", "Dialog backdrop blur compatible with MediaTek/Transsion"));
        addToggle(togglesCard, BlurPrefs.KEY_UNLOCK_API, true,
                t("Desbloquear API Blur (AOSP / Apps)", "Unlock Blur API (AOSP / Apps)"),
                t("Habilita BlurUtils e isCrossWindowBlurEnabled() en apps del Scope", "Enables BlurUtils & isCrossWindowBlurEnabled() in scoped apps"));

        // 6. Preview Dialog Button
        TextView previewBtn = new TextView(this);
        previewBtn.setText(t("PROBAR DIÁLOGO LIQUID GLASS", "PREVIEW LIQUID GLASS DIALOG"));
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

        // 7. Mandatory Reset to Defaults Button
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
                BlurPrefs.resetDefaults(prefs, isEs);
                refreshLivePreview();
                Toast.makeText(MainActivity.this,
                        t("Valores predeterminados restablecidos", "Defaults restored"),
                        Toast.LENGTH_SHORT).show();
                recreate();
            }
        });
        root.addView(resetBtn, rbLp);

        TextView tip = new TextView(this);
        tip.setText(t(
                "Sin permiso 'su' requerido. Los cambios de diseño se aplican en tiempo real en System UI (puede tardar ~2s tras volver al panel).",
                "No 'su' permission required. Style adjustments apply dynamically in System UI (~2s after returning to the panel)."));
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

        LiquidGlassRenderer.Config cfg = readCurrentConfig();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(22), dp(20), dp(22), dp(20));
        box.setBackground(new LiquidGlassRenderer.LiquidGlassOverlayDrawable(cfg, dp(24), true));

        boolean frosted = (cfg.style == BlurPrefs.STYLE_FROSTED);
        TextView h = new TextView(this);
        h.setText("ElKing Tech • Liquid Glass v2.1.0");
        h.setTextColor(frosted ? 0xFF07101E : 0xFFD4AF37);
        h.setTextSize(16f);
        h.setTypeface(Typeface.DEFAULT_BOLD);
        box.addView(h);

        float dim = Math.max(0.10f, Math.min(0.68f, 0.14f + (cfg.shadowPct / 150f) * 0.48f));
        TextView body = new TextView(this);
        body.setText(t(
                "Vista previa óptica (Blur: " + cfg.blurRadius + "px • Refracción: " + cfg.refractionPct + "% • Rim: " + cfg.rimPct + "%).\nObserva el desenfoque GPU detrás de este diálogo Liquid Glass.",
                "Optical preview (Blur: " + cfg.blurRadius + "px • Refraction: " + cfg.refractionPct + "% • Rim: " + cfg.rimPct + "%).\nNotice the smooth GPU blur behind this Liquid Glass dialog."));
        body.setTextColor(frosted ? 0xFF0E1B2E : Color.WHITE);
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
                lp.setBlurBehindRadius(cfg.blurRadius);
                lp.dimAmount = dim;
                w.setAttributes(lp);
                w.setBackgroundBlurRadius(cfg.blurRadius);
            }
        }

        if (Build.VERSION.SDK_INT >= 31 && rootScroll != null) {
            float gpuR = Math.max(4f, cfg.blurRadius * 0.55f);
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
                    refreshLivePreview();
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

        boolean agslReady = Build.VERSION.SDK_INT >= 33;
        boolean hwBlur = false;
        if (Build.VERSION.SDK_INT >= 31) {
            try {
                hwBlur = getWindowManager().isCrossWindowBlurEnabled();
            } catch (Throwable ignored) {}
        }
        if (hwBlur) {
            hwBlurStatusTv.setText(t("✔ Blur nativo + GPU RenderEffect" + (agslReady ? " + AGSL activos" : " activos"),
                    "✔ Native blur + GPU RenderEffect" + (agslReady ? " + AGSL active" : " active")));
            hwBlurStatusTv.setTextColor(0xFF00E5FF);
        } else {
            hwBlurStatusTv.setText(t("✔ RenderEffect GPU" + (agslReady ? " + Refracción AGSL activos" : " activo") + " (Android 12–16)",
                    "✔ GPU RenderEffect" + (agslReady ? " + AGSL Refraction active" : " active") + " (Android 12–16)"));
            hwBlurStatusTv.setTextColor(0xFF00E5FF);
        }
    }
}
