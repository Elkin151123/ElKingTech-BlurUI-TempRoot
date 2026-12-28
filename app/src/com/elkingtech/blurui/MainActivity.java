package com.elkingtech.blurui;

import android.app.Activity;
import android.app.Dialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Insets;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.elkingtech.blurui.compat.ApiCompat;
import com.elkingtech.blurui.diag.DiagnosticReportExporter;
import com.elkingtech.blurui.diag.ElKingDiagLogger;
import com.elkingtech.blurui.glass.GravitySpecularController;
import com.elkingtech.blurui.glass.LiquidGlassBackdropHost;
import com.elkingtech.blurui.glass.LiquidGlassMasterShader;
import com.elkingtech.blurui.glass.LiquidGlassRenderer;
import com.elkingtech.blurui.glass.ThermalGlassGovernor;
import com.elkingtech.blurui.i18n.UiStrings;
import com.elkingtech.blurui.motion.MotionDirector;
import com.elkingtech.blurui.statusbar.StatusBarIconDrawables;
import com.elkingtech.blurui.ui.ClearPanelPreviewView;
import com.elkingtech.blurui.ui.LiquidGlassDockView;
import com.elkingtech.blurui.ui.LiquidGlassSegmentedView;
import com.elkingtech.blurui.ui.LiquidGlassSliderView;
import com.elkingtech.blurui.ui.LiquidGlassSwitchView;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final String APP_VERSION = "2.2.0-beta.24";
    private static final String TELEGRAM_CHANNEL_URL = "https://t.me/ElKingTechSolutions";
    private static final String PAYPAL_DONATE_URL = "https://paypal.me/elkin1511";
    private static final String DIRECT_CONTACT_URL = "https://t.me/ELKING1511";
    private static final String STATE_ACTIVE_TAB = "active_tab";

    // Paleta de tokens alineada con code.html (Dark AMOLED / Liquid Glass)
    private static final int COL_BG = 0xFF05080F;
    private static final int COL_PRIMARY = 0xFF00E5FF;
    private static final int COL_ON_PRIMARY = 0xFF001F24;
    private static final int COL_PRIMARY_CONTAINER = 0xFF00363D;
    private static final int COL_SECONDARY = 0xFFD4AF37;
    private static final int COL_SECONDARY_CONTAINER = 0xFF3C2F00;
    private static final int COL_SURFACE_LOW = 0xFF0C1420;
    private static final int COL_SURFACE_CARD = 0xB80C1420;
    private static final int COL_SURFACE_CONTAINER = 0xFF121B2B;
    private static final int COL_SURFACE_HIGH = 0xFF192438;
    private static final int COL_ON_SURFACE = 0xFFECF0FF;
    private static final int COL_ON_SURFACE_VARIANT = 0xFFA5ABBC;
    private static final int COL_OUTLINE = 0xFF2A3548;
    private static final int COL_OUTLINE_VARIANT = 0xFF1D2738;
    private static final int COL_SUCCESS = 0xFF22C55E;
    private static final int COL_ERROR = 0xFFDE3730;
    private static final int COL_ERROR_CONTAINER = 0xFF410002;
    private static final int COL_ON_ERROR_CONTAINER = 0xFFFFB4AB;
    private static final int COL_DOCK_FILL = 0xE00A111E;

    private static final int TAB_STUDIO = 0;
    private static final int TAB_SURFACES = 1;
    private static final int TAB_OPTICS = 2;
    private static final int TAB_SYSTEM = 3;

    private boolean isEs = true;
    private String langPref = UiStrings.LANG_AUTO;
    private String langCode = UiStrings.LANG_ES;
    private int activeTab = TAB_STUDIO;
    private SharedPreferences prefs;

    // Contenedores raíz y navegación por pestañas
    private FrameLayout rootContainer;
    private ScrollView rootScroll;
    private LinearLayout contentCol;
    private FrameLayout dockWrapper;
    private LiquidGlassDockView dockView;
    private LiquidGlassBackdropHost dockBackdropHost;
    private final LinearLayout[] tabPanels = new LinearLayout[4];

    // Vistas de estado y vista previa
    private TextView xposedStatusTv;
    private TextView hwBlurStatusTv;
    private TextView romInfoTv;
    private TextView thermalBadgeTv;
    private TextView thermalDescTv;
    private TextView headerSubtitleTv;
    private LiquidGlassPreviewView previewView;
    private ClearPanelPreviewView clearPanelPreviewView;
    private GravitySpecularController gravityController;
    private ThermalGlassGovernor thermalGovernor;
    private LiquidGlassSegmentedView styleSegmented;
    private LiquidGlassSegmentedView routeSegmented;
    private LinearLayout updateCard;
    private TextView updateTitleTv;
    private TextView updateBodyTv;
    private String pendingDownloadUrl;

    private final ThermalGlassGovernor.Listener thermalListener =
            new ThermalGlassGovernor.Listener() {
                @Override
                public void onThermalTierChanged(final int tier, final float captureScale, final boolean allowGravity) {
                    syncThermalHint();
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            updateThermalBadge(tier, captureScale, allowGravity);
                        }
                    });
                }
            };

    private void syncThermalHint() {
        if (thermalGovernor != null) {
            MotionDirector.setThermalHint(
                    thermalGovernor.isThrottled(), thermalGovernor.isPowerSaveMode());
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null) {
            activeTab = Math.max(TAB_STUDIO, Math.min(TAB_SYSTEM, savedInstanceState.getInt(STATE_ACTIVE_TAB, TAB_STUDIO)));
        }
        prefs = BlurPrefs.getPrefs(this);
        langPref = BlurPrefs.getLangPref(this);
        langCode = UiStrings.resolveEffectiveLang(langPref);
        isEs = UiStrings.LANG_ES.equals(langCode);
        BlurPrefs.setLangPref(prefs, langPref);
        ElKingDiagLogger.logSessionStart(BlurPrefs.PKG, APP_VERSION, APP_VERSION);
        gravityController = new GravitySpecularController(this);
        thermalGovernor = new ThermalGlassGovernor(this);
        thermalGovernor.bindGravityController(gravityController);
        syncThermalHint();
        buildUi();
        if (previewView != null) {
            previewView.bindGravityController(gravityController);
        }
        if (dockView != null) {
            dockView.bindGravityController(gravityController);
            dockView.setRenderRoutePref(prefs.getInt(BlurPrefs.KEY_RENDER_ROUTE, BlurPrefs.ROUTE_AUTO));
        }
        switchTab(activeTab, false);
        refreshStatus();
        refreshStyleButtons();
        refreshRouteButtons();
        refreshLivePreview();
        updateThermalBadge(
                thermalGovernor.getCurrentTier(),
                thermalGovernor.getCurrentCaptureScale(),
                thermalGovernor.allowGravitySensor());
        runUpdateCheck(false);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_ACTIVE_TAB, activeTab);
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (thermalGovernor != null) {
            thermalGovernor.registerListener(thermalListener);
            thermalGovernor.start();
            syncThermalHint();
        } else if (gravityController != null) {
            gravityController.start();
        }
    }

    @Override
    protected void onStop() {
        if (thermalGovernor != null) {
            thermalGovernor.unregisterListener(thermalListener);
            thermalGovernor.stop();
        }
        if (gravityController != null) {
            gravityController.stop();
        }
        super.onStop();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
        refreshLivePreview();
        if (dockBackdropHost != null) {
            dockBackdropHost.invalidateBackdrop();
        }
    }

    @Override
    protected void onDestroy() {
        if (dockBackdropHost != null) {
            dockBackdropHost.release();
            dockBackdropHost = null;
        }
        for (int i = 0; i < tabPanels.length; i++) {
            if (tabPanels[i] != null) {
                tabPanels[i].animate().cancel();
            }
        }
        super.onDestroy();
    }

    private String tr(int key) {
        return UiStrings.get(langCode, key);
    }

    private String trFmt(int key, Object... args) {
        return UiStrings.fmt(langCode, key, args);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private float dpf(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    /** Tarjeta ahumada con borde especular diagonal (sin RenderEffect anidado para evitar sobre-dibujado GPU). */
    private Drawable glassCardBg(float radiusDp, float strokeDp, int fillColor, int startStroke, int endStroke) {
        return new SpecularCardDrawable(fillColor, dpf(radiusDp), dpf(strokeDp), startStroke, endStroke);
    }

    private GradientDrawable surfaceRowBg() {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(COL_SURFACE_LOW);
        gd.setCornerRadius(dp(16));
        gd.setStroke(dp(1), COL_OUTLINE_VARIANT);
        return gd;
    }

    private GradientDrawable pillContainerBg() {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(COL_SURFACE_CONTAINER);
        gd.setCornerRadius(dp(999));
        gd.setStroke(dp(1), COL_OUTLINE);
        return gd;
    }

    private GradientDrawable pillBtnBg(int fillColor, int strokeColor) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fillColor);
        gd.setCornerRadius(dp(999));
        if (strokeColor != Color.TRANSPARENT) {
            gd.setStroke(dp(1), strokeColor);
        }
        return gd;
    }

    private GradientDrawable chipBg(int fillColor, int strokeColor) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fillColor);
        gd.setCornerRadius(dp(999));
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
        int routePref = prefs.getInt(BlurPrefs.KEY_RENDER_ROUTE, BlurPrefs.ROUTE_AUTO);
        return new LiquidGlassRenderer.Config(style, blur, refract, reflect, rim, shadow, density, routePref);
    }

    private void refreshLivePreview() {
        if (previewView != null) {
            int routePref = prefs.getInt(BlurPrefs.KEY_RENDER_ROUTE, BlurPrefs.ROUTE_AUTO);
            previewView.updateConfig(readCurrentConfig(), langCode, routePref);
        }
        if (clearPanelPreviewView != null) {
            clearPanelPreviewView.setGlassConfig(readCurrentConfig());
        }
        if (dockBackdropHost != null) {
            dockBackdropHost.invalidateBackdrop();
        }
    }

    private void refreshRouteButtons() {
        int curRoute = prefs.getInt(BlurPrefs.KEY_RENDER_ROUTE, BlurPrefs.ROUTE_AUTO);
        if (routeSegmented != null) {
            routeSegmented.setSelectedIndex(curRoute, false);
        }
        if (dockView != null) {
            dockView.setRenderRoutePref(curRoute);
        }
    }

    private void refreshStyleButtons() {
        if (styleSegmented != null) {
            styleSegmented.setSelectedIndex(prefs.getInt(BlurPrefs.KEY_GLASS_STYLE, BlurPrefs.DEF_GLASS_STYLE), false);
        }
    }

    private void updateThermalBadge(int tier, float captureScale, boolean allowGravity) {
        if (thermalBadgeTv == null || thermalDescTv == null) return;
        int pct = Math.round(captureScale * 100f);
        ThermalGlassGovernor.BlurUpdateMode blurMode = (thermalGovernor != null)
                ? thermalGovernor.filterBlurUpdateMode(ThermalGlassGovernor.BlurUpdateMode.AUTO)
                : ThermalGlassGovernor.BlurUpdateMode.STATIC;
        MotionDirector.BudgetTier budget = MotionDirector.resolveBudget(this);
        String budgetLabel;
        if (budget == MotionDirector.BudgetTier.REDUCED_MOTION) {
            budgetLabel = tr(UiStrings.K_BUDGET_REDUCED);
        } else if (budget == MotionDirector.BudgetTier.BALANCED_60HZ) {
            budgetLabel = "60Hz";
        } else {
            budgetLabel = "120Hz";
        }

        if (tier == ThermalGlassGovernor.TIER_SEVERE_FALLBACK) {
            thermalBadgeTv.setText(tr(UiStrings.K_THERMAL_SEVERE));
            thermalBadgeTv.setTextColor(COL_ON_ERROR_CONTAINER);
            thermalBadgeTv.setBackground(chipBg(COL_ERROR_CONTAINER, COL_ERROR));
            thermalDescTv.setText(trFmt(UiStrings.K_THERMAL_DESC_HIGH, blurMode.name(), pct, budgetLabel));
        } else if (tier == ThermalGlassGovernor.TIER_MODERATE) {
            thermalBadgeTv.setText(tr(UiStrings.K_THERMAL_MODERATE));
            thermalBadgeTv.setTextColor(COL_SECONDARY);
            thermalBadgeTv.setBackground(chipBg(COL_SECONDARY_CONTAINER, COL_SECONDARY));
            thermalDescTv.setText(trFmt(UiStrings.K_THERMAL_DESC_MOD, blurMode.name(), pct, budgetLabel));
        } else {
            thermalBadgeTv.setText(tr(UiStrings.K_THERMAL_OPTIMAL));
            thermalBadgeTv.setTextColor(COL_SUCCESS);
            thermalBadgeTv.setBackground(chipBg(0x2622C55E, COL_SUCCESS));
            thermalDescTv.setText(trFmt(
                    UiStrings.K_THERMAL_DESC_OPT,
                    blurMode.name(),
                    pct,
                    budgetLabel,
                    tr(allowGravity ? UiStrings.K_SENSOR_ACTIVE : UiStrings.K_SENSOR_PAUSED)));
        }
    }

    private void buildUi() {
        rootContainer = new FrameLayout(this);
        rootContainer.setBackground(new SilkBackgroundDrawable());
        rootContainer.setClipChildren(false);
        rootContainer.setClipToPadding(false);

        rootScroll = new ScrollView(this);
        rootScroll.setFillViewport(true);
        rootScroll.setClipToPadding(false);
        rootScroll.setVerticalScrollBarEnabled(false);
        rootContainer.addView(rootScroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        contentCol = new LinearLayout(this);
        contentCol.setOrientation(LinearLayout.VERTICAL);
        contentCol.setPadding(dp(16), dp(16), dp(16), dp(112));
        rootScroll.addView(contentCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 1. Header compacto estilo code.html (incluye interruptor maestro KEY_ENABLED y ES / EN)
        buildHeaderCard(contentCol);

        // 1.5 Banner de actualización disponible (visible cuando GitHub tiene versión nueva)
        buildUpdateBanner(contentCol);

        // 2. Paneles de las 4 pestañas (Studio, Surfaces, Optics, System)
        tabPanels[TAB_STUDIO] = buildStudioTab();
        tabPanels[TAB_SURFACES] = buildSurfacesTab();
        tabPanels[TAB_OPTICS] = buildOpticsTab();
        tabPanels[TAB_SYSTEM] = buildSystemTab();
        for (int i = 0; i < tabPanels.length; i++) {
            LinearLayout.LayoutParams tpLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            tpLp.topMargin = dp(12);
            contentCol.addView(tabPanels[i], tpLp);
        }

        // 3. Dock inferior flotante tipo cápsula Liquid Glass (4 pestañas)
        buildFloatingDock(rootContainer);

        // Ajuste seguro de WindowInsets (API 30+; evita solapamiento con barra del sistema en Android 15/16)
        final int baseTopPad = dp(16);
        final int baseDockBottomMargin = dp(16);
        final int dockClearance = dp(104);
        rootContainer.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                int topInset = 0;
                int bottomInset = 0;
                if (Build.VERSION.SDK_INT >= 30) {
                    Insets sys = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                    topInset = sys.top;
                    bottomInset = sys.bottom;
                } else {
                    topInset = insets.getSystemWindowInsetTop();
                    bottomInset = insets.getSystemWindowInsetBottom();
                }
                contentCol.setPadding(dp(16), baseTopPad + topInset, dp(16), dockClearance + bottomInset);
                FrameLayout.LayoutParams dLp = (FrameLayout.LayoutParams) dockWrapper.getLayoutParams();
                if (dLp != null) {
                    dLp.bottomMargin = baseDockBottomMargin + bottomInset;
                    dockWrapper.setLayoutParams(dLp);
                }
                return insets;
            }
        });

        setContentView(rootContainer);
    }

    private void buildHeaderCard(LinearLayout parent) {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setBackground(glassCardBg(24f, 1.15f, COL_SURFACE_CARD, 0xD600E5FF, 0x85D4AF37));
        header.setPadding(dp(16), dp(14), dp(16), dp(14));
        parent.addView(header, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        // Fila superior: punto de estado + marca + badge AGSL/2D + botón ES / EN
        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(topRow);

        View dot = new View(this);
        dot.setBackground(pillBtnBg(COL_SUCCESS, Color.TRANSPARENT));
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(9), dp(9));
        dotLp.rightMargin = dp(8);
        topRow.addView(dot, dotLp);

        TextView brand = new TextView(this);
        brand.setText("ELKING TECH • LIQUID GLASS v3.3");
        brand.setTextDirection(View.TEXT_DIRECTION_LTR);
        brand.setTextColor(COL_SECONDARY);
        brand.setTextSize(11f);
        brand.setTypeface(Typeface.DEFAULT_BOLD);
        topRow.addView(brand, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView engineBadge = new TextView(this);
        engineBadge.setText(Build.VERSION.SDK_INT >= 33 ? "AGSL" : "2D");
        engineBadge.setTextDirection(View.TEXT_DIRECTION_LTR);
        engineBadge.setTextColor(COL_SECONDARY);
        engineBadge.setTextSize(10.5f);
        engineBadge.setTypeface(Typeface.DEFAULT_BOLD);
        engineBadge.setPadding(dp(8), dp(4), dp(8), dp(4));
        engineBadge.setBackground(chipBg(COL_SECONDARY_CONTAINER, COL_SECONDARY));
        LinearLayout.LayoutParams ebLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ebLp.rightMargin = dp(6);
        topRow.addView(engineBadge, ebLp);

        TextView langBtn = new TextView(this);
        langBtn.setText(UiStrings.badgeCode(langPref));
        langBtn.setTextDirection(View.TEXT_DIRECTION_LTR);
        langBtn.setTextColor(COL_PRIMARY);
        langBtn.setTextSize(10.5f);
        langBtn.setTypeface(Typeface.DEFAULT_BOLD);
        langBtn.setPadding(dp(10), dp(4), dp(10), dp(4));
        langBtn.setBackground(chipBg(COL_PRIMARY_CONTAINER, COL_PRIMARY));
        MotionDirector.attachMicroTap(langBtn, 0.94f);
        langBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MotionDirector.hapticTick(v);
                showLanguageDialog();
            }
        });
        topRow.addView(langBtn);

        // Fila inferior: título + subtítulo OS real + Switch maestro KEY_ENABLED
        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams trLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        trLp.topMargin = dp(8);
        header.addView(titleRow, trLp);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tcLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tcLp.rightMargin = dp(10);

        TextView title = new TextView(this);
        title.setText("ElKing BlurUI  v" + APP_VERSION);
        title.setTextColor(COL_ON_SURFACE);
        title.setTextSize(20f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        titleCol.addView(title);

        headerSubtitleTv = new TextView(this);
        headerSubtitleTv.setText("SystemUI + Apps • Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")");
        headerSubtitleTv.setTextColor(COL_ON_SURFACE_VARIANT);
        headerSubtitleTv.setTextSize(12f);
        titleCol.addView(headerSubtitleTv);
        titleRow.addView(titleCol, tcLp);

        LiquidGlassSwitchView masterSwitch = new LiquidGlassSwitchView(this);
        masterSwitch.setContentDescription(tr(UiStrings.K_MASTER_ENABLE));
        masterSwitch.setChecked(prefs.getBoolean(BlurPrefs.KEY_ENABLED, true), false);
        masterSwitch.setOnCheckedChangeListener(new LiquidGlassSwitchView.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(LiquidGlassSwitchView view, boolean isChecked) {
                prefs.edit().putBoolean(BlurPrefs.KEY_ENABLED, isChecked).apply();
            }
        });
        titleRow.addView(masterSwitch);
    }

    private void buildUpdateBanner(LinearLayout parent) {
        updateCard = new LinearLayout(this);
        updateCard.setOrientation(LinearLayout.VERTICAL);
        updateCard.setBackground(glassCardBg(20f, 1.15f, COL_SURFACE_CARD, 0xD4D4AF37, 0x8000E5FF));
        updateCard.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams ucLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ucLp.topMargin = dp(12);
        updateCard.setVisibility(View.GONE);
        parent.addView(updateCard, ucLp);

        updateTitleTv = new TextView(this);
        updateTitleTv.setTextColor(COL_SECONDARY);
        updateTitleTv.setTextSize(14f);
        updateTitleTv.setTypeface(Typeface.DEFAULT_BOLD);
        updateCard.addView(updateTitleTv);

        updateBodyTv = new TextView(this);
        updateBodyTv.setTextColor(COL_ON_SURFACE);
        updateBodyTv.setTextSize(12f);
        updateBodyTv.setPadding(0, dp(4), 0, dp(10));
        updateCard.addView(updateBodyTv);

        TextView downloadUpdBtn = new TextView(this);
        downloadUpdBtn.setText(tr(UiStrings.K_DOWNLOAD_UPDATE));
        downloadUpdBtn.setTextColor(COL_ON_PRIMARY);
        downloadUpdBtn.setTextSize(12.5f);
        downloadUpdBtn.setTypeface(Typeface.DEFAULT_BOLD);
        downloadUpdBtn.setGravity(Gravity.CENTER);
        downloadUpdBtn.setPadding(dp(12), dp(10), dp(12), dp(10));
        downloadUpdBtn.setBackground(pillBtnBg(COL_SECONDARY, Color.TRANSPARENT));
        MotionDirector.attachMicroTap(downloadUpdBtn, 0.96f);
        downloadUpdBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (pendingDownloadUrl != null && !pendingDownloadUrl.isEmpty()) {
                    openUrl(pendingDownloadUrl);
                }
            }
        });
        updateCard.addView(downloadUpdBtn);
    }

    private LinearLayout buildStudioTab() {
        LinearLayout panel = createTabPanel();

        // Tarjeta de estudio en vivo (única con superficie óptica real LiquidGlassPreviewView)
        LinearLayout studioCard = createGlassCard(0xD600E5FF, 0x85D4AF37);
        panel.addView(studioCard);

        addSectionTitle(studioCard, tr(UiStrings.K_STUDIO_TITLE), COL_PRIMARY);

        previewView = new LiquidGlassPreviewView(this, readCurrentConfig(), isEs);
        previewView.updateConfig(readCurrentConfig(), langCode,
                prefs.getInt(BlurPrefs.KEY_RENDER_ROUTE, BlurPrefs.ROUTE_AUTO));
        LinearLayout.LayoutParams pvLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(205));
        pvLp.topMargin = dp(4);
        studioCard.addView(previewView, pvLp);

        TextView dragHint = new TextView(this);
        dragHint.setText(tr(UiStrings.K_DRAG_HINT));
        dragHint.setTextColor(COL_ON_SURFACE_VARIANT);
        dragHint.setTextSize(11.5f);
        dragHint.setGravity(Gravity.CENTER);
        dragHint.setPadding(0, dp(8), 0, dp(10));
        studioCard.addView(dragHint);

        // Cápsula segmentada Liquid Glass de 5 estilos oficiales (KEY_GLASS_STYLE)
        String[] styleLabels = new String[]{
                tr(UiStrings.K_STYLE_NEUTRAL),
                "Frosted",
                "AMOLED",
                "ElKing",
                tr(UiStrings.K_STYLE_CLEAR)
        };
        styleSegmented = new LiquidGlassSegmentedView(this);
        styleSegmented.setAccentStyle(true);
        styleSegmented.setOptions(styleLabels, prefs.getInt(BlurPrefs.KEY_GLASS_STYLE, BlurPrefs.DEF_GLASS_STYLE));
        styleSegmented.setOnOptionSelectedListener(new LiquidGlassSegmentedView.OnOptionSelectedListener() {
            @Override
            public void onOptionSelected(int index) {
                prefs.edit().putInt(BlurPrefs.KEY_GLASS_STYLE, index).apply();
                refreshLivePreview();
            }
        });
        studioCard.addView(styleSegmented, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(46)));

        // Cápsula segmentada Liquid Glass de ruta gráfica AGSL (KEY_RENDER_ROUTE)
        TextView routeLbl = new TextView(this);
        routeLbl.setText(tr(UiStrings.K_ROUTE_LABEL));
        routeLbl.setTextColor(COL_ON_SURFACE_VARIANT);
        routeLbl.setTextSize(10.5f);
        routeLbl.setTypeface(Typeface.DEFAULT_BOLD);
        routeLbl.setPadding(0, dp(12), 0, dp(6));
        studioCard.addView(routeLbl);

        String[] routeLabels = new String[]{
                tr(UiStrings.K_ROUTE_AUTO),
                tr(UiStrings.K_ROUTE_A),
                tr(UiStrings.K_ROUTE_B)
        };
        routeSegmented = new LiquidGlassSegmentedView(this);
        routeSegmented.setAccentStyle(false);
        routeSegmented.setOptions(routeLabels, prefs.getInt(BlurPrefs.KEY_RENDER_ROUTE, BlurPrefs.ROUTE_AUTO));
        routeSegmented.setOnOptionSelectedListener(new LiquidGlassSegmentedView.OnOptionSelectedListener() {
            @Override
            public void onOptionSelected(int index) {
                prefs.edit().putInt(BlurPrefs.KEY_RENDER_ROUTE, index).apply();
                if (dockView != null) {
                    dockView.setRenderRoutePref(index);
                }
                refreshLivePreview();
            }
        });
        studioCard.addView(routeSegmented, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(46)));

        // Botón principal CTA para probar diálogo Liquid Glass
        TextView previewBtn = new TextView(this);
        previewBtn.setText(tr(UiStrings.K_PREVIEW_DIALOG_BTN));
        previewBtn.setTextColor(COL_ON_PRIMARY);
        previewBtn.setTextSize(13f);
        previewBtn.setTypeface(Typeface.DEFAULT_BOLD);
        previewBtn.setGravity(Gravity.CENTER);
        previewBtn.setMinHeight(dp(46));
        previewBtn.setPadding(dp(16), dp(12), dp(16), dp(12));
        previewBtn.setBackground(pillBtnBg(COL_PRIMARY, Color.TRANSPARENT));
        MotionDirector.attachMicroTap(previewBtn, 0.96f);
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        pbLp.topMargin = dp(12);
        previewBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MotionDirector.hapticConfirm(v);
                showBlurPreviewDialog();
            }
        });
        panel.addView(previewBtn, pbLp);

        // Tarjeta de estado real (LSPosed, Blur HW/AGSL, RomDetector, Scope)
        LinearLayout statusCard = createGlassCard(0x552A3548, 0x33D4AF37);
        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        scLp.topMargin = dp(12);
        panel.addView(statusCard, scLp);

        addSectionTitle(statusCard, tr(UiStrings.K_SYSTEM_STATUS), COL_SECONDARY);

        xposedStatusTv = new TextView(this);
        xposedStatusTv.setTextSize(13f);
        xposedStatusTv.setTypeface(Typeface.DEFAULT_BOLD);
        statusCard.addView(xposedStatusTv);

        hwBlurStatusTv = new TextView(this);
        hwBlurStatusTv.setTextSize(12f);
        hwBlurStatusTv.setPadding(0, dp(4), 0, 0);
        statusCard.addView(hwBlurStatusTv);

        romInfoTv = new TextView(this);
        romInfoTv.setTextColor(COL_SECONDARY);
        romInfoTv.setTextSize(12f);
        romInfoTv.setTypeface(Typeface.DEFAULT_BOLD);
        romInfoTv.setPadding(0, dp(5), 0, 0);
        statusCard.addView(romInfoTv);

        TextView scopeHintTv = new TextView(this);
        scopeHintTv.setText(tr(UiStrings.K_SCOPE_HINT));
        scopeHintTv.setTextColor(COL_ON_SURFACE_VARIANT);
        scopeHintTv.setTextSize(11.5f);
        scopeHintTv.setPadding(0, dp(6), 0, 0);
        statusCard.addView(scopeHintTv);

        return panel;
    }

    private LinearLayout buildSurfacesTab() {
        LinearLayout panel = createTabPanel();

        // Card 1: Control Center & QS
        LinearLayout ccCard = createGlassCard(0xCC00E5FF, 0x55D4AF37);
        panel.addView(ccCard);
        addSectionTitle(ccCard, tr(UiStrings.K_SURFACES_CC_TITLE), COL_PRIMARY);

        addToggleRow(ccCard, BlurPrefs.KEY_QS_TILES_GLASS, true,
                tr(UiStrings.K_QS_TILES_T), tr(UiStrings.K_QS_TILES_S), false);
        addToggleRow(ccCard, BlurPrefs.KEY_QS_SLIDERS_GLASS, true,
                tr(UiStrings.K_QS_SLIDERS_T), tr(UiStrings.K_QS_SLIDERS_S), true);
        addToggleRow(ccCard, BlurPrefs.KEY_QS_MEDIA_GLASS, true,
                tr(UiStrings.K_QS_MEDIA_T), tr(UiStrings.K_QS_MEDIA_S), true);
        addToggleRow(ccCard, BlurPrefs.KEY_IOS_MULTIPAGE_CC, true,
                tr(UiStrings.K_IOS_MULTIPAGE_T), tr(UiStrings.K_IOS_MULTIPAGE_S), true);
        addToggleRow(ccCard, BlurPrefs.KEY_IOS_EXPANDED_MENUS, true,
                tr(UiStrings.K_IOS_EXPANDED_T), tr(UiStrings.K_IOS_EXPANDED_S), true);

        // Card 2: Volumen, Notificaciones y Apps
        LinearLayout sysCard = createGlassCard(0x66D4AF37, 0x8800E5FF);
        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        scLp.topMargin = dp(12);
        panel.addView(sysCard, scLp);
        addSectionTitle(sysCard, tr(UiStrings.K_SURFACES_SYS_TITLE), COL_SECONDARY);

        addToggleRow(sysCard, BlurPrefs.KEY_VOLUME_GLASS, true,
                tr(UiStrings.K_VOLUME_T), tr(UiStrings.K_VOLUME_S), false);
        // Contenedor colapsable con deslizante de opacidad y reinicio para tarjetas de notificaciones
        final LinearLayout notifControlsBox = new LinearLayout(this);
        notifControlsBox.setOrientation(LinearLayout.VERTICAL);
        notifControlsBox.setPadding(dp(4), dp(4), dp(4), dp(6));
        final boolean notifGlassInit = prefs.getBoolean(BlurPrefs.KEY_NOTIF_GLASS, true);
        notifControlsBox.setVisibility(notifGlassInit ? View.VISIBLE : View.GONE);
        notifControlsBox.setAlpha(notifGlassInit ? 1f : 0f);

        final LiquidGlassSwitchView notifGlassSw = addToggleRowWithCallback(
                sysCard, BlurPrefs.KEY_NOTIF_GLASS, true,
                tr(UiStrings.K_NOTIF_T), tr(UiStrings.K_NOTIF_S), true, new Runnable() {
                    @Override
                    public void run() {
                        boolean on = prefs.getBoolean(BlurPrefs.KEY_NOTIF_GLASS, true);
                        MotionDirector.BudgetTier budget = MotionDirector.resolveBudget(MainActivity.this);
                        notifControlsBox.animate().cancel();
                        if (budget == MotionDirector.BudgetTier.REDUCED_MOTION) {
                            notifControlsBox.setAlpha(on ? 1f : 0f);
                            notifControlsBox.setVisibility(on ? View.VISIBLE : View.GONE);
                            return;
                        }
                        if (on) {
                            notifControlsBox.setAlpha(0f);
                            notifControlsBox.setVisibility(View.VISIBLE);
                            notifControlsBox.animate()
                                    .alpha(1f)
                                    .setDuration(MotionDirector.DUR_EXPAND_MEDIUM)
                                    .start();
                        } else {
                            notifControlsBox.animate()
                                    .alpha(0f)
                                    .setDuration(MotionDirector.DUR_COLLAPSE_MEDIUM)
                                    .withEndAction(new Runnable() {
                                        @Override
                                        public void run() {
                                            if (!prefs.getBoolean(BlurPrefs.KEY_NOTIF_GLASS, true)) {
                                                notifControlsBox.setVisibility(View.GONE);
                                            }
                                        }
                                    }).start();
                        }
                    }
                });
        if (notifGlassSw == null) { /* keep ref used */ }

        final LiquidGlassSliderView notifOpacitySl = addIntSliderWithCallback(
                notifControlsBox, BlurPrefs.KEY_NOTIF_OPACITY_PCT, BlurPrefs.DEF_NOTIF_OPACITY_PCT,
                0, 100, tr(UiStrings.K_NOTIF_OPACITY_SLIDER), "%", null);

        TextView resetNotifBtn = new TextView(this);
        resetNotifBtn.setText(tr(UiStrings.K_NOTIF_OPACITY_RESET));
        resetNotifBtn.setTextColor(COL_PRIMARY);
        resetNotifBtn.setTextSize(11.5f);
        resetNotifBtn.setTypeface(Typeface.DEFAULT_BOLD);
        resetNotifBtn.setGravity(Gravity.END);
        resetNotifBtn.setPadding(0, dp(4), dp(2), dp(2));
        MotionDirector.attachMicroTap(resetNotifBtn, 0.96f);
        resetNotifBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MotionDirector.hapticTick(v);
                prefs.edit()
                        .putInt(BlurPrefs.KEY_NOTIF_OPACITY_PCT, BlurPrefs.DEF_NOTIF_OPACITY_PCT)
                        .apply();
                notifOpacitySl.setValue(BlurPrefs.DEF_NOTIF_OPACITY_PCT);
            }
        });
        notifControlsBox.addView(resetNotifBtn);
        sysCard.addView(notifControlsBox);
        // Contenedor colapsable con previsualizador 120 Hz y 2 deslizantes (v3.3.1) para fondo claro
        final LinearLayout clearBgControlsBox = new LinearLayout(this);
        clearBgControlsBox.setOrientation(LinearLayout.VERTICAL);
        clearBgControlsBox.setPadding(dp(4), dp(8), dp(4), dp(6));
        final boolean clearBgInit = prefs.getBoolean(BlurPrefs.KEY_CLEAR_PANEL_BG, false);
        clearBgControlsBox.setVisibility(clearBgInit ? View.VISIBLE : View.GONE);
        clearBgControlsBox.setAlpha(clearBgInit ? 1f : 0f);

        final LiquidGlassSwitchView clearBgSw = addToggleRowWithCallback(
                sysCard, BlurPrefs.KEY_CLEAR_PANEL_BG, false,
                tr(UiStrings.K_CLEAR_BG_T), tr(UiStrings.K_CLEAR_BG_S), true, new Runnable() {
                    @Override
                    public void run() {
                        boolean on = prefs.getBoolean(BlurPrefs.KEY_CLEAR_PANEL_BG, false);
                        MotionDirector.BudgetTier budget = MotionDirector.resolveBudget(MainActivity.this);
                        clearBgControlsBox.animate().cancel();
                        if (budget == MotionDirector.BudgetTier.REDUCED_MOTION) {
                            clearBgControlsBox.setAlpha(on ? 1f : 0f);
                            clearBgControlsBox.setVisibility(on ? View.VISIBLE : View.GONE);
                            return;
                        }
                        if (on) {
                            clearBgControlsBox.setAlpha(0f);
                            clearBgControlsBox.setVisibility(View.VISIBLE);
                            clearBgControlsBox.animate()
                                    .alpha(1f)
                                    .setDuration(MotionDirector.DUR_EXPAND_MEDIUM)
                                    .start();
                        } else {
                            clearBgControlsBox.animate()
                                    .alpha(0f)
                                    .setDuration(MotionDirector.DUR_COLLAPSE_MEDIUM)
                                    .withEndAction(new Runnable() {
                                        @Override
                                        public void run() {
                                            if (!prefs.getBoolean(BlurPrefs.KEY_CLEAR_PANEL_BG, false)) {
                                                clearBgControlsBox.setVisibility(View.GONE);
                                            }
                                        }
                                    }).start();
                        }
                    }
                });
        if (clearBgSw == null) { /* keep ref used */ }

        TextView clearPreviewLbl = new TextView(this);
        clearPreviewLbl.setText(tr(UiStrings.K_CLEAR_BG_PREVIEW_TITLE));
        clearPreviewLbl.setTextColor(COL_ON_SURFACE_VARIANT);
        clearPreviewLbl.setTextSize(11.5f);
        clearPreviewLbl.setTypeface(Typeface.DEFAULT_BOLD);
        clearPreviewLbl.setPadding(0, dp(2), 0, dp(6));
        clearBgControlsBox.addView(clearPreviewLbl);

        final int initClearBlur = prefs.getInt(BlurPrefs.KEY_CLEAR_PANEL_BLUR_PCT, BlurPrefs.DEF_CLEAR_PANEL_BLUR_PCT);
        final int initClearDim = prefs.getInt(BlurPrefs.KEY_CLEAR_PANEL_DIM_PCT, BlurPrefs.DEF_CLEAR_PANEL_DIM_PCT);
        final ClearPanelPreviewView clearPrev = new ClearPanelPreviewView(
                this, readCurrentConfig(), initClearBlur, initClearDim);
        clearPrev.setLabels(
                tr(UiStrings.K_CLEAR_BG_MOCK_QS),
                tr(UiStrings.K_CLEAR_BG_MOCK_NOTIF_T),
                tr(UiStrings.K_CLEAR_BG_MOCK_NOTIF_S));
        clearPanelPreviewView = clearPrev;
        LinearLayout.LayoutParams cpLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(124));
        cpLp.bottomMargin = dp(4);
        clearBgControlsBox.addView(clearPrev, cpLp);

        final LiquidGlassSliderView clearBlurSl = addIntSliderWithCallback(
                clearBgControlsBox, BlurPrefs.KEY_CLEAR_PANEL_BLUR_PCT, BlurPrefs.DEF_CLEAR_PANEL_BLUR_PCT,
                0, 100, tr(UiStrings.K_CLEAR_BG_BLUR_SLIDER), "%", new Runnable() {
                    @Override
                    public void run() {
                        int val = prefs.getInt(BlurPrefs.KEY_CLEAR_PANEL_BLUR_PCT, BlurPrefs.DEF_CLEAR_PANEL_BLUR_PCT);
                        clearPrev.setBlurPct(val);
                    }
                });
        final LiquidGlassSliderView clearDimSl = addIntSliderWithCallback(
                clearBgControlsBox, BlurPrefs.KEY_CLEAR_PANEL_DIM_PCT, BlurPrefs.DEF_CLEAR_PANEL_DIM_PCT,
                0, 60, tr(UiStrings.K_CLEAR_BG_DIM_SLIDER), "%", new Runnable() {
                    @Override
                    public void run() {
                        int val = prefs.getInt(BlurPrefs.KEY_CLEAR_PANEL_DIM_PCT, BlurPrefs.DEF_CLEAR_PANEL_DIM_PCT);
                        clearPrev.setDimPct(val);
                    }
                });

        TextView resetClearBtn = new TextView(this);
        resetClearBtn.setText(tr(UiStrings.K_CLEAR_BG_RESET));
        resetClearBtn.setTextColor(COL_PRIMARY);
        resetClearBtn.setTextSize(11.5f);
        resetClearBtn.setTypeface(Typeface.DEFAULT_BOLD);
        resetClearBtn.setGravity(Gravity.END);
        resetClearBtn.setPadding(0, dp(4), dp(2), dp(2));
        MotionDirector.attachMicroTap(resetClearBtn, 0.96f);
        resetClearBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MotionDirector.hapticTick(v);
                prefs.edit()
                        .putInt(BlurPrefs.KEY_CLEAR_PANEL_BLUR_PCT, BlurPrefs.DEF_CLEAR_PANEL_BLUR_PCT)
                        .putInt(BlurPrefs.KEY_CLEAR_PANEL_DIM_PCT, BlurPrefs.DEF_CLEAR_PANEL_DIM_PCT)
                        .apply();
                clearBlurSl.setValue(BlurPrefs.DEF_CLEAR_PANEL_BLUR_PCT);
                clearDimSl.setValue(BlurPrefs.DEF_CLEAR_PANEL_DIM_PCT);
                clearPrev.setBlurPct(BlurPrefs.DEF_CLEAR_PANEL_BLUR_PCT);
                clearPrev.setDimPct(BlurPrefs.DEF_CLEAR_PANEL_DIM_PCT);
            }
        });
        clearBgControlsBox.addView(resetClearBtn);
        sysCard.addView(clearBgControlsBox);
        addToggleRow(sysCard, BlurPrefs.KEY_DIALOG_BLUR, true,
                tr(UiStrings.K_DIALOG_BLUR_T), tr(UiStrings.K_DIALOG_BLUR_S), true);
        addToggleRow(sysCard, BlurPrefs.KEY_UNLOCK_API, true,
                tr(UiStrings.K_UNLOCK_API_T), tr(UiStrings.K_UNLOCK_API_S), true);

        // Card 3: iOS Status Bar (colapsable, sin quinta pestaña en LiquidGlassDockView)
        buildStatusBarCollapsibleCard(panel);

        return panel;
    }

    private void buildStatusBarCollapsibleCard(LinearLayout panel) {
        final LinearLayout sbCard = createGlassCard(0x9900E5FF, 0x66D4AF37);
        LinearLayout.LayoutParams sbCardLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sbCardLp.topMargin = dp(12);
        panel.addView(sbCard, sbCardLp);

        boolean initialExpanded = prefs.getBoolean(BlurPrefs.KEY_SB_ENABLED, BlurPrefs.DEF_SB_ENABLED);

        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        headerRow.setPadding(0, dp(2), 0, dp(2));
        sbCard.addView(headerRow);

        LinearLayout hTextCol = new LinearLayout(this);
        hTextCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams hColLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        hColLp.rightMargin = dp(10);

        TextView hTitle = new TextView(this);
        hTitle.setText(tr(UiStrings.K_SB_CARD_TITLE));
        hTitle.setTextColor(COL_PRIMARY);
        hTitle.setTextSize(11.5f);
        hTitle.setTypeface(Typeface.DEFAULT_BOLD);
        hTextCol.addView(hTitle);

        TextView hSub = new TextView(this);
        hSub.setText(tr(UiStrings.K_SB_CARD_SUB));
        hSub.setTextColor(COL_ON_SURFACE_VARIANT);
        hSub.setTextSize(11.2f);
        hSub.setPadding(0, dp(2), 0, 0);
        hTextCol.addView(hSub);
        headerRow.addView(hTextCol, hColLp);

        final TextView chevron = new TextView(this);
        chevron.setText("›");
        chevron.setTextDirection(View.TEXT_DIRECTION_LTR);
        chevron.setTextColor(COL_SECONDARY);
        chevron.setTextSize(20f);
        chevron.setTypeface(Typeface.DEFAULT_BOLD);
        chevron.setGravity(Gravity.CENTER);
        chevron.setRotation(initialExpanded ? 90f : 0f);
        LinearLayout.LayoutParams chLp = new LinearLayout.LayoutParams(dp(28), dp(28));
        headerRow.addView(chevron, chLp);

        final LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setVisibility(initialExpanded ? View.VISIBLE : View.GONE);
        LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bodyLp.topMargin = dp(10);
        sbCard.addView(body, bodyLp);

        // Franja de vista previa estatica ligera (sin RenderEffect ni vidrio anidado)
        LinearLayout previewStrip = new LinearLayout(this);
        previewStrip.setOrientation(LinearLayout.HORIZONTAL);
        previewStrip.setGravity(Gravity.CENTER);
        previewStrip.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        previewStrip.setPadding(dp(14), dp(10), dp(14), dp(10));
        previewStrip.setBackground(surfaceRowBg());
        LinearLayout.LayoutParams psLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        psLp.bottomMargin = dp(10);

        float dens = getResources().getDisplayMetrics().density;
        final StatusBarIconDrawables.IosSignalDrawable pvSig = new StatusBarIconDrawables.IosSignalDrawable(dens);
        final StatusBarIconDrawables.IosWifiDrawable pvWifi = new StatusBarIconDrawables.IosWifiDrawable(dens);
        final StatusBarIconDrawables.IosBatteryDrawable pvBat = new StatusBarIconDrawables.IosBatteryDrawable(dens);
        final StatusBarIconDrawables.IosBatteryDrawable pvBatChg = new StatusBarIconDrawables.IosBatteryDrawable(dens);

        int initStyle = prefs.getInt(BlurPrefs.KEY_SB_ICON_STYLE, BlurPrefs.DEF_SB_ICON_STYLE);
        int initBat26Mode = prefs.getInt(BlurPrefs.KEY_SB_BAT_IOS26_PCT_MODE, BlurPrefs.DEF_SB_BAT_IOS26_PCT_MODE);
        boolean initPvInside = (initStyle == BlurPrefs.SB_STYLE_IOS_27) || (initBat26Mode == BlurPrefs.SB_BAT_PCT_INSIDE);
        boolean initPvSide = (initStyle == BlurPrefs.SB_STYLE_IOS_26) && (initBat26Mode == BlurPrefs.SB_BAT_PCT_SIDE);
        pvSig.updateState(initStyle, 3, false, false, Color.WHITE);
        pvWifi.updateState(initStyle, 3, true, false, Color.WHITE);
        pvBat.updateState(initStyle, 63, false, false, initPvInside, initPvSide, Color.WHITE);
        pvBatChg.updateState(initStyle, 100, true, false, initPvInside, initPvSide, Color.WHITE);

        addPreviewIcon(previewStrip, pvSig, dp(22), dp(15), dp(12));
        addPreviewIcon(previewStrip, pvWifi, dp(20), dp(15), dp(12));
        final ImageView pvBatIv = addPreviewIconReturn(previewStrip, pvBat, dp(initPvSide ? 50 : 34), dp(15), dp(12));
        final ImageView pvBatChgIv = addPreviewIconReturn(previewStrip, pvBatChg, dp(initPvSide ? 50 : 34), dp(15), 0);
        body.addView(previewStrip, psLp);

        // Switch maestro sb_enabled (aviso de reinicio tanto al activar como al desactivar)
        LinearLayout enableRow = new LinearLayout(this);
        enableRow.setOrientation(LinearLayout.HORIZONTAL);
        enableRow.setGravity(Gravity.CENTER_VERTICAL);
        enableRow.setPadding(dp(12), dp(10), dp(12), dp(10));
        enableRow.setBackground(surfaceRowBg());

        LinearLayout enTextCol = new LinearLayout(this);
        enTextCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams enColLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        enColLp.rightMargin = dp(10);

        TextView enTitle = new TextView(this);
        enTitle.setText(tr(UiStrings.K_SB_ENABLE_T));
        enTitle.setTextColor(COL_ON_SURFACE);
        enTitle.setTextSize(13.5f);
        enTitle.setTypeface(Typeface.DEFAULT_BOLD);
        enTextCol.addView(enTitle);

        TextView enSub = new TextView(this);
        enSub.setText(tr(UiStrings.K_SB_ENABLE_S));
        enSub.setTextColor(COL_SECONDARY);
        enSub.setTextSize(11.2f);
        enTextCol.addView(enSub);
        enableRow.addView(enTextCol, enColLp);

        LiquidGlassSwitchView sbMasterSw = new LiquidGlassSwitchView(this);
        sbMasterSw.setContentDescription(tr(UiStrings.K_SB_ENABLE_T));
        sbMasterSw.setChecked(prefs.getBoolean(BlurPrefs.KEY_SB_ENABLED, BlurPrefs.DEF_SB_ENABLED), false);
        sbMasterSw.setOnCheckedChangeListener(new LiquidGlassSwitchView.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(LiquidGlassSwitchView view, boolean isChecked) {
                prefs.edit().putBoolean(BlurPrefs.KEY_SB_ENABLED, isChecked).apply();
                Toast.makeText(MainActivity.this, tr(UiStrings.K_SB_ENABLE_S), Toast.LENGTH_LONG).show();
            }
        });
        enableRow.addView(sbMasterSw);
        body.addView(enableRow);

        // Selector de Preset rapido: iOS Puro | Hibrido | Personalizado
        TextView presetLbl = new TextView(this);
        presetLbl.setText(tr(UiStrings.K_SB_PRESET_LABEL));
        presetLbl.setTextColor(COL_ON_SURFACE_VARIANT);
        presetLbl.setTextSize(10.5f);
        presetLbl.setTypeface(Typeface.DEFAULT_BOLD);
        presetLbl.setPadding(0, dp(10), 0, dp(6));
        body.addView(presetLbl);

        final int[] presetMap = new int[]{
                BlurPrefs.SB_PRESET_IOS_PURE,
                BlurPrefs.SB_PRESET_HYBRID,
                BlurPrefs.SB_PRESET_CUSTOM
        };
        int curPreset = prefs.getInt(BlurPrefs.KEY_SB_PRESET, BlurPrefs.DEF_SB_PRESET);
        int initPresetIdx = (curPreset == BlurPrefs.SB_PRESET_IOS_PURE) ? 0
                : (curPreset == BlurPrefs.SB_PRESET_HYBRID ? 1 : 2);
        final LiquidGlassSegmentedView sbPresetSeg = new LiquidGlassSegmentedView(this);
        sbPresetSeg.setAccentStyle(false);
        sbPresetSeg.setOptions(new String[]{
                tr(UiStrings.K_SB_PRESET_IOS),
                tr(UiStrings.K_SB_PRESET_HYBRID),
                tr(UiStrings.K_SB_PRESET_CUSTOM)
        }, initPresetIdx);
        body.addView(sbPresetSeg, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(44)));

        // Selector segmentado iOS 26 | iOS 27
        TextView styleLbl = new TextView(this);
        styleLbl.setText(tr(UiStrings.K_SB_STYLE_LABEL));
        styleLbl.setTextColor(COL_ON_SURFACE_VARIANT);
        styleLbl.setTextSize(10.5f);
        styleLbl.setTypeface(Typeface.DEFAULT_BOLD);
        styleLbl.setPadding(0, dp(10), 0, dp(6));
        body.addView(styleLbl);

        final LiquidGlassSegmentedView sbStyleSeg = new LiquidGlassSegmentedView(this);
        sbStyleSeg.setAccentStyle(true);
        sbStyleSeg.setOptions(new String[]{"iOS 26", "iOS 27"}, initStyle);
        body.addView(sbStyleSeg, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(46)));

        // Helper para marcar preset como Personalizado al tocar cualquier control individual
        final Runnable markCustomPreset = new Runnable() {
            @Override
            public void run() {
                prefs.edit().putInt(BlurPrefs.KEY_SB_PRESET, BlurPrefs.SB_PRESET_CUSTOM).apply();
                sbPresetSeg.setSelectedIndex(2, false);
            }
        };

        // Helper para refrescar preview de bateria segun estilo y modo de % iOS 26
        final TextView[] batPctLblRef = new TextView[1];
        final LiquidGlassSegmentedView[] batPctSegRef = new LiquidGlassSegmentedView[1];
        final Runnable refreshSbPreview = new Runnable() {
            @Override
            public void run() {
                int st = prefs.getInt(BlurPrefs.KEY_SB_ICON_STYLE, BlurPrefs.DEF_SB_ICON_STYLE);
                int b26 = prefs.getInt(BlurPrefs.KEY_SB_BAT_IOS26_PCT_MODE, BlurPrefs.DEF_SB_BAT_IOS26_PCT_MODE);
                boolean is27 = (st == BlurPrefs.SB_STYLE_IOS_27);
                boolean showInside = is27 || (b26 == BlurPrefs.SB_BAT_PCT_INSIDE);
                boolean showSide = (!is27) && (b26 == BlurPrefs.SB_BAT_PCT_SIDE);
                pvSig.updateState(st, 3, false, false, Color.WHITE);
                pvWifi.updateState(st, 3, true, false, Color.WHITE);
                pvBat.updateState(st, 63, false, false, showInside, showSide, Color.WHITE);
                pvBatChg.updateState(st, 100, true, false, showInside, showSide, Color.WHITE);
                int batW = dp(showSide ? 50 : 34);
                ViewGroup.LayoutParams lp1 = pvBatIv.getLayoutParams();
                ViewGroup.LayoutParams lp2 = pvBatChgIv.getLayoutParams();
                if (lp1 != null && lp1.width != batW) { lp1.width = batW; pvBatIv.setLayoutParams(lp1); }
                if (lp2 != null && lp2.width != batW) { lp2.width = batW; pvBatChgIv.setLayoutParams(lp2); }
                int pctRowVis = is27 ? View.GONE : View.VISIBLE;
                if (batPctLblRef[0] != null) batPctLblRef[0].setVisibility(pctRowVis);
                if (batPctSegRef[0] != null) batPctSegRef[0].setVisibility(pctRowVis);
            }
        };

        sbStyleSeg.setOnOptionSelectedListener(new LiquidGlassSegmentedView.OnOptionSelectedListener() {
            @Override
            public void onOptionSelected(int index) {
                int st = (index == 1) ? BlurPrefs.SB_STYLE_IOS_27 : BlurPrefs.SB_STYLE_IOS_26;
                prefs.edit().putInt(BlurPrefs.KEY_SB_ICON_STYLE, st).apply();
                markCustomPreset.run();
                refreshSbPreview.run();
            }
        });

        // Sub-toggles base (true por defecto)
        final LiquidGlassSwitchView sigIosSw = addToggleRowWithCallback(
                body, BlurPrefs.KEY_SB_SIGNAL_IOS, BlurPrefs.DEF_SB_SIGNAL_IOS,
                tr(UiStrings.K_SB_SIGNAL_T), tr(UiStrings.K_SB_SIGNAL_S), true, markCustomPreset);
        final LiquidGlassSwitchView wifiIosSw = addToggleRowWithCallback(
                body, BlurPrefs.KEY_SB_WIFI_IOS, BlurPrefs.DEF_SB_WIFI_IOS,
                tr(UiStrings.K_SB_WIFI_T), tr(UiStrings.K_SB_WIFI_S), true, markCustomPreset);
        final LiquidGlassSwitchView batIosSw = addToggleRowWithCallback(
                body, BlurPrefs.KEY_SB_BATTERY_IOS, BlurPrefs.DEF_SB_BATTERY_IOS,
                tr(UiStrings.K_SB_BATTERY_T), tr(UiStrings.K_SB_BATTERY_S), true, markCustomPreset);

        // Selector de porcentaje en bateria iOS 26 (oculto cuando iOS 27 esta activo)
        TextView batPctLbl = new TextView(this);
        batPctLbl.setText(tr(UiStrings.K_SB_BAT_PCT_LABEL));
        batPctLbl.setTextColor(COL_ON_SURFACE_VARIANT);
        batPctLbl.setTextSize(10.5f);
        batPctLbl.setTypeface(Typeface.DEFAULT_BOLD);
        batPctLbl.setPadding(0, dp(10), 0, dp(6));
        batPctLbl.setVisibility(initStyle == BlurPrefs.SB_STYLE_IOS_27 ? View.GONE : View.VISIBLE);
        body.addView(batPctLbl);
        batPctLblRef[0] = batPctLbl;

        final LiquidGlassSegmentedView sbBatPctSeg = new LiquidGlassSegmentedView(this);
        sbBatPctSeg.setAccentStyle(false);
        sbBatPctSeg.setOptions(new String[]{
                tr(UiStrings.K_SB_BAT_PCT_NONE),
                tr(UiStrings.K_SB_BAT_PCT_INSIDE),
                tr(UiStrings.K_SB_BAT_PCT_SIDE)
        }, Math.max(0, Math.min(2, initBat26Mode)));
        sbBatPctSeg.setVisibility(initStyle == BlurPrefs.SB_STYLE_IOS_27 ? View.GONE : View.VISIBLE);
        sbBatPctSeg.setOnOptionSelectedListener(new LiquidGlassSegmentedView.OnOptionSelectedListener() {
            @Override
            public void onOptionSelected(int index) {
                prefs.edit().putInt(BlurPrefs.KEY_SB_BAT_IOS26_PCT_MODE, index).apply();
                markCustomPreset.run();
                refreshSbPreview.run();
            }
        });
        body.addView(sbBatPctSeg, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(42)));
        batPctSegRef[0] = sbBatPctSeg;

        // Selector Bluetooth: Nativo | Oculto | Solo conectado
        TextView btLbl = new TextView(this);
        btLbl.setText(tr(UiStrings.K_SB_BT_LABEL));
        btLbl.setTextColor(COL_ON_SURFACE_VARIANT);
        btLbl.setTextSize(10.5f);
        btLbl.setTypeface(Typeface.DEFAULT_BOLD);
        btLbl.setPadding(0, dp(10), 0, dp(6));
        body.addView(btLbl);

        final LiquidGlassSegmentedView sbBtSeg = new LiquidGlassSegmentedView(this);
        sbBtSeg.setAccentStyle(false);
        sbBtSeg.setOptions(new String[]{
                tr(UiStrings.K_SB_BT_NATIVE),
                tr(UiStrings.K_SB_BT_HIDDEN),
                tr(UiStrings.K_SB_BT_CONNECTED)
        }, Math.max(0, Math.min(2, prefs.getInt(BlurPrefs.KEY_SB_BT_MODE, BlurPrefs.DEF_SB_BT_MODE))));
        sbBtSeg.setOnOptionSelectedListener(new LiquidGlassSegmentedView.OnOptionSelectedListener() {
            @Override
            public void onOptionSelected(int index) {
                prefs.edit().putInt(BlurPrefs.KEY_SB_BT_MODE, index).apply();
                markCustomPreset.run();
            }
        });
        body.addView(sbBtSeg, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(42)));

        // Ocultar velocidad de red KB/S solo barra superior
        final LiquidGlassSwitchView hideSpeedSw = addToggleRowWithCallback(
                body, BlurPrefs.KEY_SB_HIDE_NET_SPEED, BlurPrefs.DEF_SB_HIDE_NET_SPEED,
                tr(UiStrings.K_SB_HIDE_SPEED_T), tr(UiStrings.K_SB_HIDE_SPEED_S), true, markCustomPreset);

        // Notificaciones en barra colapsada: Nativas | Ocultas | Max 3
        TextView notifLbl = new TextView(this);
        notifLbl.setText(tr(UiStrings.K_SB_NOTIF_LABEL));
        notifLbl.setTextColor(COL_ON_SURFACE_VARIANT);
        notifLbl.setTextSize(10.5f);
        notifLbl.setTypeface(Typeface.DEFAULT_BOLD);
        notifLbl.setPadding(0, dp(10), 0, dp(6));
        body.addView(notifLbl);

        final LiquidGlassSegmentedView sbNotifSeg = new LiquidGlassSegmentedView(this);
        sbNotifSeg.setAccentStyle(false);
        sbNotifSeg.setOptions(new String[]{
                tr(UiStrings.K_SB_NOTIF_NATIVE),
                tr(UiStrings.K_SB_NOTIF_HIDDEN),
                tr(UiStrings.K_SB_NOTIF_MAX3)
        }, Math.max(0, Math.min(2, prefs.getInt(BlurPrefs.KEY_SB_NOTIF_MODE, BlurPrefs.DEF_SB_NOTIF_MODE))));
        sbNotifSeg.setOnOptionSelectedListener(new LiquidGlassSegmentedView.OnOptionSelectedListener() {
            @Override
            public void onOptionSelected(int index) {
                prefs.edit().putInt(BlurPrefs.KEY_SB_NOTIF_MODE, index).apply();
                markCustomPreset.run();
            }
        });
        body.addView(sbNotifSeg, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(42)));

        // Reloj estilo iOS (toggle + sliders + enlace rapido para restablecer reloj)
        final LiquidGlassSwitchView clockIosSw = addToggleRowWithCallback(
                body, BlurPrefs.KEY_SB_CLOCK_IOS, BlurPrefs.DEF_SB_CLOCK_IOS,
                tr(UiStrings.K_SB_CLOCK_T), tr(UiStrings.K_SB_CLOCK_S), true, markCustomPreset);

        final LiquidGlassSliderView clkSizeSl = addIntSliderWithCallback(
                body, BlurPrefs.KEY_SB_CLOCK_SIZE_PCT, BlurPrefs.DEF_SB_CLOCK_SIZE_PCT,
                85, 120, tr(UiStrings.K_SB_CLOCK_SIZE), "%", markCustomPreset);
        final LiquidGlassSliderView clkSpaceSl = addIntSliderWithCallback(
                body, BlurPrefs.KEY_SB_CLOCK_LETTER_SPACING, BlurPrefs.DEF_SB_CLOCK_LETTER_SPACING,
                -4, 4, tr(UiStrings.K_SB_CLOCK_SPACING), "", markCustomPreset);
        final LiquidGlassSliderView clkWeightSl = addIntSliderWithCallback(
                body, BlurPrefs.KEY_SB_CLOCK_WEIGHT, BlurPrefs.DEF_SB_CLOCK_WEIGHT,
                400, 700, tr(UiStrings.K_SB_CLOCK_WEIGHT), "", markCustomPreset);

        TextView resetClockLink = new TextView(this);
        resetClockLink.setText(tr(UiStrings.K_SB_RESET_CLOCK));
        resetClockLink.setTextColor(COL_PRIMARY);
        resetClockLink.setTextSize(11.5f);
        resetClockLink.setTypeface(Typeface.DEFAULT_BOLD);
        resetClockLink.setGravity(Gravity.END);
        resetClockLink.setPadding(0, dp(4), dp(2), dp(4));
        MotionDirector.attachMicroTap(resetClockLink, 0.96f);
        resetClockLink.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MotionDirector.hapticTick(v);
                prefs.edit()
                        .putBoolean(BlurPrefs.KEY_SB_CLOCK_IOS, false)
                        .putInt(BlurPrefs.KEY_SB_CLOCK_SIZE_PCT, 100)
                        .putInt(BlurPrefs.KEY_SB_CLOCK_LETTER_SPACING, 0)
                        .putInt(BlurPrefs.KEY_SB_CLOCK_WEIGHT, 600)
                        .apply();
                clockIosSw.setChecked(false, true);
                clkSizeSl.setValue(100);
                clkSpaceSl.setValue(0);
                clkWeightSl.setValue(600);
            }
        });
        body.addView(resetClockLink);

        // ---------------------------------------------------------------------
        // Lote 2: Iconos secundarios (CSV), 4G/5G/VoLTE, flechas I/O,
        // punto de privacidad iOS y geometria de barra/bloqueo
        // ---------------------------------------------------------------------
        TextView secIconsLbl = new TextView(this);
        secIconsLbl.setText(tr(UiStrings.K_SB_SEC_ICONS_LABEL));
        secIconsLbl.setTextColor(COL_ON_SURFACE_VARIANT);
        secIconsLbl.setTextSize(11.5f);
        secIconsLbl.setTypeface(Typeface.DEFAULT_BOLD);
        secIconsLbl.setPadding(0, dp(10), 0, dp(4));
        body.addView(secIconsLbl);

        final int[] slotLabelKeys = new int[]{
                UiStrings.K_SB_SLOT_ALARM,
                UiStrings.K_SB_SLOT_SILENT,
                UiStrings.K_SB_SLOT_DND,
                UiStrings.K_SB_SLOT_LOCATION,
                UiStrings.K_SB_SLOT_VPN,
                UiStrings.K_SB_SLOT_NFC,
                UiStrings.K_SB_SLOT_HOTSPOT,
                UiStrings.K_SB_SLOT_OTHER
        };
        final String[][] slotTokenGroups = new String[][]{
                new String[]{"alarm_clock"},
                new String[]{"mute", "volume"},
                new String[]{"zen"},
                new String[]{"location"},
                new String[]{"vpn"},
                new String[]{"nfc"},
                new String[]{"hotspot"},
                new String[]{"power_save", "rotate", "data_saver", "headset"}
        };
        final TextView[] slotChipViews = new TextView[slotLabelKeys.length];
        final Runnable refreshSlotChips = new Runnable() {
            @Override
            public void run() {
                String csv = prefs.getString(BlurPrefs.KEY_SB_HIDDEN_SLOTS, BlurPrefs.DEF_SB_HIDDEN_SLOTS);
                for (int i = 0; i < slotChipViews.length; i++) {
                    TextView chip = slotChipViews[i];
                    if (chip == null) continue;
                    boolean active = BlurPrefs.hasCsvToken(csv, slotTokenGroups[i][0]);
                    chip.setTextColor(active ? COL_PRIMARY : COL_ON_SURFACE_VARIANT);
                    chip.setBackground(pillBtnBg(
                            active ? 0x2800E5FF : 0x16FFFFFF,
                            active ? 0xD600E5FF : 0x33FFFFFF));
                }
            }
        };

        for (int rowIdx = 0; rowIdx < 2; rowIdx++) {
            LinearLayout chipRow = new LinearLayout(this);
            chipRow.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams crLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            crLp.bottomMargin = dp(6);
            for (int col = 0; col < 4; col++) {
                final int idx = rowIdx * 4 + col;
                final TextView chip = new TextView(this);
                chip.setText(tr(slotLabelKeys[idx]));
                chip.setTextSize(10.5f);
                chip.setTypeface(Typeface.DEFAULT_BOLD);
                chip.setGravity(Gravity.CENTER);
                chip.setMaxLines(1);
                chip.setEllipsize(android.text.TextUtils.TruncateAt.END);
                chip.setPadding(dp(4), dp(7), dp(4), dp(7));
                chip.setMinHeight(dp(34));
                MotionDirector.attachMicroTap(chip, 0.94f);
                chip.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        MotionDirector.hapticTick(v);
                        String curCsv = prefs.getString(BlurPrefs.KEY_SB_HIDDEN_SLOTS, BlurPrefs.DEF_SB_HIDDEN_SLOTS);
                        boolean isActive = BlurPrefs.hasCsvToken(curCsv, slotTokenGroups[idx][0]);
                        String nextCsv = BlurPrefs.toggleCsvTokens(curCsv, slotTokenGroups[idx], !isActive);
                        prefs.edit().putString(BlurPrefs.KEY_SB_HIDDEN_SLOTS, nextCsv).apply();
                        refreshSlotChips.run();
                        markCustomPreset.run();
                    }
                });
                slotChipViews[idx] = chip;
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                        0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                if (col < 3) clp.rightMargin = dp(5);
                chipRow.addView(chip, clp);
            }
            body.addView(chipRow, crLp);
        }
        refreshSlotChips.run();

        final LiquidGlassSwitchView hideMobTypeSw = addToggleRowWithCallback(
                body, BlurPrefs.KEY_SB_HIDE_MOBILE_TYPE, BlurPrefs.DEF_SB_HIDE_MOBILE_TYPE,
                tr(UiStrings.K_SB_HIDE_MOB_TYPE_T), tr(UiStrings.K_SB_HIDE_MOB_TYPE_S), true, markCustomPreset);
        final LiquidGlassSwitchView hideIoSw = addToggleRowWithCallback(
                body, BlurPrefs.KEY_SB_HIDE_IO_ARROWS, BlurPrefs.DEF_SB_HIDE_IO_ARROWS,
                tr(UiStrings.K_SB_HIDE_IO_T), tr(UiStrings.K_SB_HIDE_IO_S), true, markCustomPreset);
        final LiquidGlassSwitchView privDotSw = addToggleRowWithCallback(
                body, BlurPrefs.KEY_SB_PRIVACY_DOT_IOS, BlurPrefs.DEF_SB_PRIVACY_DOT_IOS,
                tr(UiStrings.K_SB_PRIVACY_DOT_T), tr(UiStrings.K_SB_PRIVACY_DOT_S), true, markCustomPreset);

        TextView layoutLbl = new TextView(this);
        layoutLbl.setText(tr(UiStrings.K_SB_LAYOUT_LABEL));
        layoutLbl.setTextColor(COL_ON_SURFACE_VARIANT);
        layoutLbl.setTextSize(11.5f);
        layoutLbl.setTypeface(Typeface.DEFAULT_BOLD);
        layoutLbl.setPadding(0, dp(10), 0, dp(2));
        body.addView(layoutLbl);

        final LiquidGlassSliderView sidePadSl = addIntSliderWithCallback(
                body, BlurPrefs.KEY_SB_SIDE_PADDING_DP, BlurPrefs.DEF_SB_SIDE_PADDING_DP,
                -8, 16, tr(UiStrings.K_SB_SIDE_PAD), "dp", markCustomPreset);
        final LiquidGlassSliderView iconScaleSl = addIntSliderWithCallback(
                body, BlurPrefs.KEY_SB_ICON_SCALE_PCT, BlurPrefs.DEF_SB_ICON_SCALE_PCT,
                85, 125, tr(UiStrings.K_SB_ICON_SCALE), "%", markCustomPreset);

        TextView resetLayoutLink = new TextView(this);
        resetLayoutLink.setText(tr(UiStrings.K_SB_RESET_LAYOUT));
        resetLayoutLink.setTextColor(COL_PRIMARY);
        resetLayoutLink.setTextSize(11.5f);
        resetLayoutLink.setTypeface(Typeface.DEFAULT_BOLD);
        resetLayoutLink.setGravity(Gravity.END);
        resetLayoutLink.setPadding(0, dp(4), dp(2), dp(4));
        MotionDirector.attachMicroTap(resetLayoutLink, 0.96f);
        resetLayoutLink.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MotionDirector.hapticTick(v);
                prefs.edit()
                        .putInt(BlurPrefs.KEY_SB_SIDE_PADDING_DP, BlurPrefs.DEF_SB_SIDE_PADDING_DP)
                        .putInt(BlurPrefs.KEY_SB_ICON_SCALE_PCT, BlurPrefs.DEF_SB_ICON_SCALE_PCT)
                        .apply();
                sidePadSl.setValue(BlurPrefs.DEF_SB_SIDE_PADDING_DP);
                iconScaleSl.setValue(BlurPrefs.DEF_SB_ICON_SCALE_PCT);
            }
        });
        body.addView(resetLayoutLink);

        // Boton local: restablece unicamente KEY_SB_* sin tocar sb_enabled ni el resto de BlurUI
        TextView resetSbBtn = new TextView(this);
        resetSbBtn.setText(tr(UiStrings.K_SB_RESET_LOCAL));
        resetSbBtn.setTextColor(COL_ON_ERROR_CONTAINER);
        resetSbBtn.setTextSize(12f);
        resetSbBtn.setTypeface(Typeface.DEFAULT_BOLD);
        resetSbBtn.setGravity(Gravity.CENTER);
        resetSbBtn.setMinHeight(dp(42));
        resetSbBtn.setPadding(dp(12), dp(9), dp(12), dp(9));
        resetSbBtn.setBackground(pillBtnBg(COL_ERROR_CONTAINER, COL_ERROR));
        MotionDirector.attachMicroTap(resetSbBtn, 0.96f);
        LinearLayout.LayoutParams rsbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rsbLp.topMargin = dp(10);
        resetSbBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MotionDirector.hapticConfirm(v);
                BlurPrefs.resetStatusBarDefaultsKeepEnabled(prefs);
                sbPresetSeg.setSelectedIndex(2, true);
                sbStyleSeg.setSelectedIndex(BlurPrefs.DEF_SB_ICON_STYLE, true);
                sigIosSw.setChecked(BlurPrefs.DEF_SB_SIGNAL_IOS, true);
                wifiIosSw.setChecked(BlurPrefs.DEF_SB_WIFI_IOS, true);
                batIosSw.setChecked(BlurPrefs.DEF_SB_BATTERY_IOS, true);
                sbBatPctSeg.setSelectedIndex(BlurPrefs.DEF_SB_BAT_IOS26_PCT_MODE, true);
                sbBtSeg.setSelectedIndex(BlurPrefs.DEF_SB_BT_MODE, true);
                hideSpeedSw.setChecked(BlurPrefs.DEF_SB_HIDE_NET_SPEED, true);
                sbNotifSeg.setSelectedIndex(BlurPrefs.DEF_SB_NOTIF_MODE, true);
                clockIosSw.setChecked(BlurPrefs.DEF_SB_CLOCK_IOS, true);
                clkSizeSl.setValue(BlurPrefs.DEF_SB_CLOCK_SIZE_PCT);
                clkSpaceSl.setValue(BlurPrefs.DEF_SB_CLOCK_LETTER_SPACING);
                clkWeightSl.setValue(BlurPrefs.DEF_SB_CLOCK_WEIGHT);
                hideMobTypeSw.setChecked(BlurPrefs.DEF_SB_HIDE_MOBILE_TYPE, true);
                hideIoSw.setChecked(BlurPrefs.DEF_SB_HIDE_IO_ARROWS, true);
                privDotSw.setChecked(BlurPrefs.DEF_SB_PRIVACY_DOT_IOS, true);
                sidePadSl.setValue(BlurPrefs.DEF_SB_SIDE_PADDING_DP);
                iconScaleSl.setValue(BlurPrefs.DEF_SB_ICON_SCALE_PCT);
                refreshSlotChips.run();
                refreshSbPreview.run();
                Toast.makeText(MainActivity.this, tr(UiStrings.K_SB_RESET_LOCAL_DONE), Toast.LENGTH_SHORT).show();
            }
        });
        body.addView(resetSbBtn, rsbLp);

        // Conectar presets despues de instanciar controles
        sbPresetSeg.setOnOptionSelectedListener(new LiquidGlassSegmentedView.OnOptionSelectedListener() {
            @Override
            public void onOptionSelected(int index) {
                int p = presetMap[Math.max(0, Math.min(2, index))];
                SharedPreferences.Editor ed = prefs.edit().putInt(BlurPrefs.KEY_SB_PRESET, p);
                if (p == BlurPrefs.SB_PRESET_IOS_PURE) {
                    ed.putInt(BlurPrefs.KEY_SB_ICON_STYLE, BlurPrefs.SB_STYLE_IOS_27)
                            .putInt(BlurPrefs.KEY_SB_BT_MODE, BlurPrefs.SB_BT_CONNECTED_ONLY)
                            .putBoolean(BlurPrefs.KEY_SB_HIDE_NET_SPEED, true)
                            .putInt(BlurPrefs.KEY_SB_NOTIF_MODE, BlurPrefs.SB_NOTIF_HIDDEN)
                            .putBoolean(BlurPrefs.KEY_SB_CLOCK_IOS, true)
                            .putBoolean(BlurPrefs.KEY_SB_HIDE_IO_ARROWS, true)
                            .apply();
                    sbStyleSeg.setSelectedIndex(1, true);
                    sbBtSeg.setSelectedIndex(2, true);
                    hideSpeedSw.setChecked(true, true);
                    sbNotifSeg.setSelectedIndex(1, true);
                    clockIosSw.setChecked(true, true);
                    hideIoSw.setChecked(true, true);
                } else if (p == BlurPrefs.SB_PRESET_HYBRID) {
                    ed.putInt(BlurPrefs.KEY_SB_ICON_STYLE, BlurPrefs.SB_STYLE_IOS_26)
                            .putInt(BlurPrefs.KEY_SB_BT_MODE, BlurPrefs.SB_BT_NATIVE)
                            .putBoolean(BlurPrefs.KEY_SB_HIDE_NET_SPEED, true)
                            .putInt(BlurPrefs.KEY_SB_NOTIF_MODE, BlurPrefs.SB_NOTIF_MAX3)
                            .putBoolean(BlurPrefs.KEY_SB_CLOCK_IOS, true)
                            .putBoolean(BlurPrefs.KEY_SB_HIDE_IO_ARROWS, false)
                            .apply();
                    sbStyleSeg.setSelectedIndex(0, true);
                    sbBtSeg.setSelectedIndex(0, true);
                    hideSpeedSw.setChecked(true, true);
                    sbNotifSeg.setSelectedIndex(2, true);
                    clockIosSw.setChecked(true, true);
                    hideIoSw.setChecked(false, true);
                } else {
                    ed.apply();
                }
                refreshSbPreview.run();
            }
        });

        final boolean[] expandedState = new boolean[]{initialExpanded};
        MotionDirector.attachMicroTap(headerRow, 0.985f);
        headerRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MotionDirector.hapticTick(v);
                expandedState[0] = !expandedState[0];
                boolean expand = expandedState[0];
                MotionDirector.BudgetTier budget = MotionDirector.resolveBudget(MainActivity.this);
                chevron.animate().cancel();
                body.animate().cancel();
                if (budget == MotionDirector.BudgetTier.REDUCED_MOTION) {
                    chevron.setRotation(expand ? 90f : 0f);
                    body.setAlpha(expand ? 1f : 0f);
                    body.setVisibility(expand ? View.VISIBLE : View.GONE);
                    return;
                }
                long dur = expand ? MotionDirector.DUR_EXPAND_MEDIUM : MotionDirector.DUR_COLLAPSE_MEDIUM;
                chevron.animate().rotation(expand ? 90f : 0f).setDuration(dur).start();
                if (expand) {
                    body.setAlpha(0f);
                    body.setVisibility(View.VISIBLE);
                    body.animate().alpha(1f).setDuration(dur).start();
                } else {
                    body.animate().alpha(0f).setDuration(dur).withEndAction(new Runnable() {
                        @Override
                        public void run() {
                            if (!expandedState[0]) {
                                body.setVisibility(View.GONE);
                            }
                        }
                    }).start();
                }
            }
        });
    }

    private void addPreviewIcon(LinearLayout parent, Drawable d, int widthPx, int heightPx, int rightMarginPx) {
        addPreviewIconReturn(parent, d, widthPx, heightPx, rightMarginPx);
    }

    private ImageView addPreviewIconReturn(LinearLayout parent, Drawable d, int widthPx, int heightPx, int rightMarginPx) {
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(d);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(widthPx, heightPx);
        lp.rightMargin = rightMarginPx;
        parent.addView(iv, lp);
        return iv;
    }

    private LinearLayout buildOpticsTab() {
        LinearLayout panel = createTabPanel();

        LinearLayout optCard = createGlassCard(0xCC00E5FF, 0x85D4AF37);
        panel.addView(optCard);

        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        headerRow.setPadding(0, dp(2), 0, dp(8));
        optCard.addView(headerRow);

        TextView title = new TextView(this);
        title.setText(tr(UiStrings.K_OPTICS_TITLE));
        title.setTextColor(COL_PRIMARY);
        title.setTextSize(11.5f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        headerRow.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView engVer = new TextView(this);
        engVer.setText("v3.3 Engine");
        engVer.setTextDirection(View.TEXT_DIRECTION_LTR);
        engVer.setTextColor(COL_SECONDARY);
        engVer.setTextSize(11.5f);
        engVer.setTypeface(Typeface.MONOSPACE);
        headerRow.addView(engVer);

        // Rangos reales del repositorio: Blur 8-64 px; resto 0-150 %
        addIntSlider(optCard, BlurPrefs.KEY_BLUR_RADIUS, BlurPrefs.DEF_BLUR_RADIUS, 8, 64,
                tr(UiStrings.K_SLIDER_BLUR), "px");
        addIntSlider(optCard, BlurPrefs.KEY_REFRACTION_PCT, BlurPrefs.DEF_REFRACTION, 0, 150,
                tr(UiStrings.K_SLIDER_REFRACT), "%");
        addIntSlider(optCard, BlurPrefs.KEY_REFLECTION_PCT, BlurPrefs.DEF_REFLECTION, 0, 150,
                tr(UiStrings.K_SLIDER_REFLECT), "%");
        addIntSlider(optCard, BlurPrefs.KEY_RIM_PCT, BlurPrefs.DEF_RIM, 0, 150,
                tr(UiStrings.K_SLIDER_RIM), "%");
        addIntSlider(optCard, BlurPrefs.KEY_SHADOW_PCT, BlurPrefs.DEF_SHADOW, 0, 150,
                tr(UiStrings.K_SLIDER_SHADOW), "%");

        // Badge de solo lectura de ThermalGlassGovernor (sin switch falso)
        View divider = new View(this);
        divider.setBackgroundColor(COL_OUTLINE_VARIANT);
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1));
        divLp.topMargin = dp(12);
        divLp.bottomMargin = dp(12);
        optCard.addView(divider, divLp);

        LinearLayout thermalRow = new LinearLayout(this);
        thermalRow.setOrientation(LinearLayout.HORIZONTAL);
        thermalRow.setGravity(Gravity.CENTER_VERTICAL);
        thermalRow.setPadding(dp(12), dp(10), dp(12), dp(10));
        thermalRow.setBackground(surfaceRowBg());
        optCard.addView(thermalRow);

        LinearLayout tCol = new LinearLayout(this);
        tCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tColLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tColLp.rightMargin = dp(10);

        TextView tTitle = new TextView(this);
        tTitle.setText("Thermal Glass Governor");
        tTitle.setTextColor(COL_ON_SURFACE);
        tTitle.setTextSize(13.5f);
        tTitle.setTypeface(Typeface.DEFAULT_BOLD);
        tCol.addView(tTitle);

        thermalDescTv = new TextView(this);
        thermalDescTv.setTextColor(COL_ON_SURFACE_VARIANT);
        thermalDescTv.setTextSize(11.5f);
        tCol.addView(thermalDescTv);
        thermalRow.addView(tCol, tColLp);

        thermalBadgeTv = new TextView(this);
        thermalBadgeTv.setTextSize(10.5f);
        thermalBadgeTv.setTypeface(Typeface.DEFAULT_BOLD);
        thermalBadgeTv.setPadding(dp(10), dp(5), dp(10), dp(5));
        thermalRow.addView(thermalBadgeTv);

        return panel;
    }

    private LinearLayout buildSystemTab() {
        LinearLayout panel = createTabPanel();

        // Card 1: Root & SystemUI + Restablecer predeterminados
        LinearLayout rootCard = createGlassCard(0xCC00E5FF, 0x55D4AF37);
        panel.addView(rootCard);
        addSectionTitle(rootCard, tr(UiStrings.K_SYS_ROOT_TITLE), COL_PRIMARY);

        TextView restartUiBtn = new TextView(this);
        restartUiBtn.setText(tr(UiStrings.K_RESTART_SYSUI));
        restartUiBtn.setTextColor(COL_PRIMARY);
        restartUiBtn.setTextSize(12.5f);
        restartUiBtn.setTypeface(Typeface.DEFAULT_BOLD);
        restartUiBtn.setGravity(Gravity.CENTER);
        restartUiBtn.setMaxLines(2);
        restartUiBtn.setMinHeight(dp(46));
        restartUiBtn.setPadding(dp(14), dp(12), dp(14), dp(12));
        restartUiBtn.setBackground(pillBtnBg(COL_PRIMARY_CONTAINER, COL_PRIMARY));
        MotionDirector.attachMicroTap(restartUiBtn, 0.96f);
        restartUiBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MotionDirector.hapticConfirm(v);
                restartSystemUiWithRoot();
            }
        });
        rootCard.addView(restartUiBtn);

        TextView resetBtn = new TextView(this);
        resetBtn.setText(tr(UiStrings.K_RESET_DEFAULTS));
        resetBtn.setTextColor(COL_ON_ERROR_CONTAINER);
        resetBtn.setTextSize(12.5f);
        resetBtn.setTypeface(Typeface.DEFAULT_BOLD);
        resetBtn.setGravity(Gravity.CENTER);
        resetBtn.setMaxLines(2);
        resetBtn.setMinHeight(dp(46));
        resetBtn.setPadding(dp(14), dp(12), dp(14), dp(12));
        resetBtn.setBackground(pillBtnBg(COL_ERROR_CONTAINER, COL_ERROR));
        MotionDirector.attachMicroTap(resetBtn, 0.96f);
        LinearLayout.LayoutParams rbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rbLp.topMargin = dp(10);
        resetBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MotionDirector.hapticConfirm(v);
                BlurPrefs.resetDefaults(prefs, langPref);
                refreshLivePreview();
                Toast.makeText(MainActivity.this,
                        tr(UiStrings.K_DEFAULTS_RESTORED),
                        Toast.LENGTH_SHORT).show();
                recreate();
            }
        });
        rootCard.addView(resetBtn, rbLp);

        TextView tip = new TextView(this);
        tip.setText(tr(UiStrings.K_LIVE_TIP));
        tip.setTextColor(COL_ON_SURFACE_VARIANT);
        tip.setTextSize(11.5f);
        tip.setGravity(Gravity.CENTER);
        tip.setPadding(dp(4), dp(10), dp(4), 0);
        rootCard.addView(tip);

        // Card 2: Soporte ElKing Tech (Updates, Bug Report, Telegram, PayPal, Contacto)
        LinearLayout supportCard = createGlassCard(0xCCFFD54F, 0x7700E5FF);
        LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        spLp.topMargin = dp(12);
        panel.addView(supportCard, spLp);
        addSectionTitle(supportCard, tr(UiStrings.K_SUPPORT_TITLE), COL_SECONDARY);

        LinearLayout ghActionRow = new LinearLayout(this);
        ghActionRow.setOrientation(LinearLayout.HORIZONTAL);
        supportCard.addView(ghActionRow, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        TextView checkUpdBtn = new TextView(this);
        checkUpdBtn.setText(tr(UiStrings.K_CHECK_UPDATES));
        checkUpdBtn.setTextColor(COL_PRIMARY);
        checkUpdBtn.setTextSize(12f);
        checkUpdBtn.setTypeface(Typeface.DEFAULT_BOLD);
        checkUpdBtn.setGravity(Gravity.CENTER);
        checkUpdBtn.setMaxLines(2);
        checkUpdBtn.setMinHeight(dp(46));
        checkUpdBtn.setPadding(dp(10), dp(10), dp(10), dp(10));
        checkUpdBtn.setBackground(pillBtnBg(COL_PRIMARY_CONTAINER, COL_PRIMARY));
        MotionDirector.attachMicroTap(checkUpdBtn, 0.95f);
        checkUpdBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                runUpdateCheck(true);
            }
        });
        LinearLayout.LayoutParams cuLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        cuLp.rightMargin = dp(8);
        ghActionRow.addView(checkUpdBtn, cuLp);

        TextView bugBtn = new TextView(this);
        bugBtn.setText(tr(UiStrings.K_REPORT_BUG));
        bugBtn.setTextColor(COL_SECONDARY);
        bugBtn.setTextSize(12f);
        bugBtn.setTypeface(Typeface.DEFAULT_BOLD);
        bugBtn.setGravity(Gravity.CENTER);
        bugBtn.setMaxLines(2);
        bugBtn.setMinHeight(dp(46));
        bugBtn.setPadding(dp(10), dp(10), dp(10), dp(10));
        bugBtn.setBackground(pillBtnBg(COL_SECONDARY_CONTAINER, COL_SECONDARY));
        MotionDirector.attachMicroTap(bugBtn, 0.95f);
        bugBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                DiagnosticReportExporter.showBugReportDialog(
                        MainActivity.this, APP_VERSION, readCurrentConfig(), langCode);
            }
        });
        ghActionRow.addView(bugBtn, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout communityRow = new LinearLayout(this);
        communityRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams crLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        crLp.topMargin = dp(10);
        supportCard.addView(communityRow, crLp);

        TextView tgBtn = new TextView(this);
        tgBtn.setText(tr(UiStrings.K_TELEGRAM_CHANNEL));
        tgBtn.setTextColor(COL_PRIMARY);
        tgBtn.setTextSize(12f);
        tgBtn.setTypeface(Typeface.DEFAULT_BOLD);
        tgBtn.setGravity(Gravity.CENTER);
        tgBtn.setMaxLines(2);
        tgBtn.setMinHeight(dp(46));
        tgBtn.setPadding(dp(10), dp(10), dp(10), dp(10));
        tgBtn.setBackground(pillBtnBg(COL_SURFACE_HIGH, COL_OUTLINE));
        MotionDirector.attachMicroTap(tgBtn, 0.95f);
        tgBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openUrl(TELEGRAM_CHANNEL_URL);
            }
        });
        LinearLayout.LayoutParams tgColLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tgColLp.rightMargin = dp(8);
        communityRow.addView(tgBtn, tgColLp);

        TextView donateBtn = new TextView(this);
        donateBtn.setText(tr(UiStrings.K_DONATE));
        donateBtn.setTextColor(COL_SECONDARY);
        donateBtn.setTextSize(12f);
        donateBtn.setTypeface(Typeface.DEFAULT_BOLD);
        donateBtn.setGravity(Gravity.CENTER);
        donateBtn.setMaxLines(2);
        donateBtn.setMinHeight(dp(46));
        donateBtn.setPadding(dp(10), dp(10), dp(10), dp(10));
        donateBtn.setBackground(pillBtnBg(COL_SECONDARY_CONTAINER, COL_SECONDARY));
        MotionDirector.attachMicroTap(donateBtn, 0.95f);
        donateBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openUrl(PAYPAL_DONATE_URL);
            }
        });
        communityRow.addView(donateBtn, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        // Mini-banner de soporte y proyectos (DIRECT_CONTACT_URL)
        LinearLayout bannerBox = new LinearLayout(this);
        bannerBox.setOrientation(LinearLayout.VERTICAL);
        bannerBox.setPadding(dp(12), dp(12), dp(12), dp(12));
        bannerBox.setBackground(surfaceRowBg());
        LinearLayout.LayoutParams sbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sbLp.topMargin = dp(10);

        TextView sbTitle = new TextView(this);
        sbTitle.setText(tr(UiStrings.K_BANNER_TITLE));
        sbTitle.setTextColor(COL_ON_SURFACE);
        sbTitle.setTextSize(13f);
        sbTitle.setTypeface(Typeface.DEFAULT_BOLD);
        bannerBox.addView(sbTitle);

        TextView sbSub = new TextView(this);
        sbSub.setText(tr(UiStrings.K_BANNER_SUB));
        sbSub.setTextColor(COL_ON_SURFACE_VARIANT);
        sbSub.setTextSize(11.5f);
        sbSub.setPadding(0, dp(2), 0, dp(8));
        bannerBox.addView(sbSub);

        TextView sbCta = new TextView(this);
        sbCta.setText(tr(UiStrings.K_BANNER_CTA));
        sbCta.setTextColor(COL_ON_SURFACE);
        sbCta.setTextSize(12f);
        sbCta.setTypeface(Typeface.DEFAULT_BOLD);
        sbCta.setGravity(Gravity.CENTER);
        sbCta.setMinHeight(dp(40));
        sbCta.setPadding(dp(10), dp(9), dp(10), dp(9));
        sbCta.setBackground(pillBtnBg(COL_SURFACE_HIGH, COL_OUTLINE));
        MotionDirector.attachMicroTap(sbCta, 0.96f);
        bannerBox.addView(sbCta);

        View.OnClickListener openContact = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openUrl(DIRECT_CONTACT_URL);
            }
        };
        bannerBox.setOnClickListener(openContact);
        sbCta.setOnClickListener(openContact);
        supportCard.addView(bannerBox, sbLp);

        return panel;
    }

    private void buildFloatingDock(FrameLayout parent) {
        dockWrapper = new FrameLayout(this);
        dockWrapper.setPadding(dp(16), 0, dp(16), 0);
        dockWrapper.setClipChildren(false);
        dockWrapper.setClipToPadding(false);

        dockView = new LiquidGlassDockView(this, new String[]{"Studio", "Surfaces", "Optics", "System"});
        dockBackdropHost = new LiquidGlassBackdropHost(rootContainer, rootScroll, thermalGovernor);
        dockView.attachBackdropHost(dockBackdropHost);
        dockView.setRenderRoutePref(prefs.getInt(BlurPrefs.KEY_RENDER_ROUTE, BlurPrefs.ROUTE_AUTO));
        dockView.setOnTabSelectedListener(new LiquidGlassDockView.OnTabSelectedListener() {
            @Override
            public void onTabSelected(int index) {
                switchTab(index, true);
            }
        });

        FrameLayout.LayoutParams dockInnerLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(68), Gravity.CENTER);
        dockWrapper.addView(dockView, dockInnerLp);

        FrameLayout.LayoutParams wrapLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        wrapLp.bottomMargin = dp(16);
        parent.addView(dockWrapper, wrapLp);
    }

    private void switchTab(int targetIdx, boolean animate) {
        activeTab = targetIdx;
        if (dockView != null) {
            dockView.selectTab(targetIdx, animate);
        }
        for (int i = 0; i < 4; i++) {
            boolean selected = (i == targetIdx);
            LinearLayout panel = tabPanels[i];
            panel.animate().cancel();
            if (selected) {
                panel.setVisibility(View.VISIBLE);
                if (!animate) {
                    panel.setAlpha(1f);
                    panel.setTranslationY(0f);
                } else {
                    MotionDirector.animateTabEnter(panel, dpf(8f));
                }
            } else {
                panel.setVisibility(View.GONE);
                panel.setAlpha(0f);
                panel.setTranslationY(0f);
            }
        }
        if (rootScroll != null && animate) {
            rootScroll.scrollTo(0, 0);
        }
        if (dockBackdropHost != null && rootContainer != null) {
            rootContainer.post(new Runnable() {
                @Override
                public void run() {
                    if (dockBackdropHost != null) {
                        dockBackdropHost.invalidateBackdrop();
                    }
                }
            });
        }
    }

    private LinearLayout createTabPanel() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        return panel;
    }

    private LinearLayout createGlassCard(int startStroke, int endStroke) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(glassCardBg(24f, 1.15f, COL_SURFACE_CARD, startStroke, endStroke));
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        return card;
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Throwable ignored) {}
    }

    private void showLanguageDialog() {
        final Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(16), dp(18), dp(16));
        box.setBackground(glassCardBg(24f, 1.25f, 0xF00C1420, 0xD800E5FF, 0xA8D4AF37));

        TextView title = new TextView(this);
        title.setText(tr(UiStrings.K_LANG_DIALOG_TITLE));
        title.setTextColor(COL_PRIMARY);
        title.setTextSize(15.5f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 0, 0, dp(10));
        box.addView(title);

        ScrollView listScroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        listScroll.addView(list);

        addLanguageOptionRow(list, dlg, UiStrings.LANG_AUTO, tr(UiStrings.K_LANG_SYSTEM_AUTO), false);
        for (int i = 0; i < UiStrings.LANG_COUNT; i++) {
            addLanguageOptionRow(list, dlg, UiStrings.SUPPORTED_CODES[i], UiStrings.NATIVE_ENDONYMS[i], true);
        }

        LinearLayout.LayoutParams lsLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lsLp.bottomMargin = dp(10);
        box.addView(listScroll, lsLp);

        TextView closeBtn = new TextView(this);
        closeBtn.setText(tr(UiStrings.K_CLOSE));
        closeBtn.setTextColor(COL_ON_PRIMARY);
        closeBtn.setTextSize(12.5f);
        closeBtn.setTypeface(Typeface.DEFAULT_BOLD);
        closeBtn.setGravity(Gravity.CENTER);
        closeBtn.setMinHeight(dp(42));
        closeBtn.setPadding(dp(12), dp(10), dp(12), dp(10));
        closeBtn.setBackground(pillBtnBg(COL_PRIMARY, Color.TRANSPARENT));
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        box.addView(closeBtn);

        dlg.setContentView(box);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            // Ancho explícito (~88 % de pantalla) para evitar columna angosta en Dialog sin tema.
            int dlgWidth = (int) (getResources().getDisplayMetrics().widthPixels * 0.88f);
            w.setLayout(dlgWidth, WindowManager.LayoutParams.WRAP_CONTENT);
        }
        dlg.show();
    }

    private void addLanguageOptionRow(
            LinearLayout parent, final Dialog dlg, final String code, String label, boolean topGap) {
        boolean selected = code.equalsIgnoreCase(langPref);
        TextView row = new TextView(this);
        row.setText(selected ? ("●  " + label) : label);
        row.setTextColor(selected ? COL_PRIMARY : COL_ON_SURFACE);
        row.setTextSize(13.5f);
        row.setTypeface(selected ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        row.setMinHeight(dp(44));
        row.setGravity(Gravity.CENTER);
        row.setPadding(dp(14), dp(10), dp(14), dp(10));
        row.setBackground(selected
                ? pillBtnBg(COL_PRIMARY_CONTAINER, COL_PRIMARY)
                : surfaceRowBg());
        MotionDirector.attachMicroTap(row, 0.96f);
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MotionDirector.hapticConfirm(v);
                dlg.dismiss();
                if (!code.equalsIgnoreCase(langPref)) {
                    BlurPrefs.setLangPref(prefs, code);
                    recreate();
                }
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        if (topGap) lp.topMargin = dp(6);
        parent.addView(row, lp);
    }

    private void runUpdateCheck(final boolean manual) {
        if (manual) {
            Toast.makeText(this,
                    tr(UiStrings.K_UPD_CHECKING),
                    Toast.LENGTH_SHORT).show();
        }
        UpdateChecker.check(this, APP_VERSION, new UpdateChecker.Callback() {
            @Override
            public void onResult(UpdateChecker.Result res) {
                if (isFinishing() || isDestroyed() || res == null) return;
                if (res.error != null) {
                    if (manual) {
                        Toast.makeText(MainActivity.this,
                                trFmt(UiStrings.K_UPD_ERROR, res.error),
                                Toast.LENGTH_SHORT).show();
                    }
                    return;
                }
                if (res.hasUpdate) {
                    pendingDownloadUrl = res.downloadUrl;
                    if (updateCard != null) {
                        String kind = res.isPrerelease ? " (Beta)" : "";
                        updateTitleTv.setText(trFmt(UiStrings.K_UPD_AVAILABLE, res.latestTag, kind));
                        String notes = (res.changelog != null && !res.changelog.isEmpty())
                                ? res.changelog
                                : tr(UiStrings.K_UPD_NOTES_FALLBACK);
                        updateBodyTv.setText(notes);
                        updateCard.setVisibility(View.VISIBLE);
                    }
                    if (manual) {
                        showUpdateDialog(res);
                    }
                } else if (manual) {
                    Toast.makeText(MainActivity.this,
                            trFmt(UiStrings.K_UPD_LATEST, APP_VERSION),
                            Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void showUpdateDialog(final UpdateChecker.Result res) {
        final Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LiquidGlassRenderer.Config cfg = readCurrentConfig();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(22), dp(20), dp(22), dp(20));
        box.setBackground(new LiquidGlassRenderer.LiquidGlassOverlayDrawable(cfg, dp(24), true));

        boolean frosted = (cfg.style == BlurPrefs.STYLE_FROSTED);
        TextView h = new TextView(this);
        h.setText(trFmt(UiStrings.K_UPD_DLG_TITLE, res.latestTag));
        h.setTextColor(frosted ? 0xFF07101E : COL_SECONDARY);
        h.setTextSize(16f);
        h.setTypeface(Typeface.DEFAULT_BOLD);
        box.addView(h);

        TextView body = new TextView(this);
        body.setText((res.changelog != null && !res.changelog.isEmpty())
                ? res.changelog
                : tr(UiStrings.K_UPD_DLG_FALLBACK));
        body.setTextColor(frosted ? 0xFF0E1B2E : Color.WHITE);
        body.setTextSize(13f);
        body.setPadding(0, dp(10), 0, dp(16));
        box.addView(body);

        TextView dlBtn = new TextView(this);
        dlBtn.setText(tr(UiStrings.K_DOWNLOAD_APK));
        dlBtn.setTextColor(COL_ON_PRIMARY);
        dlBtn.setTextSize(13f);
        dlBtn.setTypeface(Typeface.DEFAULT_BOLD);
        dlBtn.setGravity(Gravity.CENTER);
        dlBtn.setPadding(dp(14), dp(10), dp(14), dp(10));
        dlBtn.setBackground(pillBtnBg(COL_PRIMARY, Color.TRANSPARENT));
        dlBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                openUrl(res.downloadUrl);
            }
        });
        box.addView(dlBtn);

        dlg.setContentView(box);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            // Ancho explícito (~88 % de pantalla) para evitar columna angosta en Dialog sin tema.
            int dlgWidth = (int) (getResources().getDisplayMetrics().widthPixels * 0.88f);
            w.setLayout(dlgWidth, WindowManager.LayoutParams.WRAP_CONTENT);
        }
        dlg.show();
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
        h.setText("ElKing Tech • Liquid Glass v" + APP_VERSION);
        h.setTextColor(frosted ? 0xFF07101E : COL_SECONDARY);
        h.setTextSize(16f);
        h.setTypeface(Typeface.DEFAULT_BOLD);
        box.addView(h);

        float dim = Math.max(0.10f, Math.min(0.68f, 0.14f + (cfg.shadowPct / 150f) * 0.48f));
        TextView body = new TextView(this);
        body.setText(trFmt(UiStrings.K_PREVIEW_DLG_BODY, cfg.blurRadius, cfg.refractionPct, cfg.rimPct));
        body.setTextColor(frosted ? 0xFF0E1B2E : Color.WHITE);
        body.setTextSize(13f);
        body.setPadding(0, dp(10), 0, dp(16));
        box.addView(body);

        TextView close = new TextView(this);
        close.setText(tr(UiStrings.K_CLOSE));
        close.setTextColor(COL_ON_PRIMARY);
        close.setTextSize(13f);
        close.setTypeface(Typeface.DEFAULT_BOLD);
        close.setGravity(Gravity.CENTER);
        close.setPadding(dp(14), dp(10), dp(14), dp(10));
        close.setBackground(pillBtnBg(COL_PRIMARY, Color.TRANSPARENT));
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
                ApiCompat.applyWindowBlur(w, cfg.blurRadius, dim, true, true);
            }
        }

        // Aplicar desenfoque GPU sobre el nuevo contenedor raíz (incluye el dock flotante)
        final View blurTarget = (rootContainer != null) ? rootContainer : rootScroll;
        if (Build.VERSION.SDK_INT >= 31 && blurTarget != null) {
            float density = getResources().getDisplayMetrics().density;
            float blurDp = Math.max(4f, (cfg.blurRadius / Math.max(0.5f, density)) * 0.65f);
            RenderEffect cappedBlur = LiquidGlassMasterShader.buildCappedBlurChain(blurDp, density);
            if (cappedBlur != null) {
                ApiCompat.setViewRenderEffect(blurTarget, cappedBlur);
            }
        }

        dlg.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface dialog) {
                if (Build.VERSION.SDK_INT >= 31 && blurTarget != null) {
                    ApiCompat.setViewRenderEffect(blurTarget, null);
                }
            }
        });

        dlg.show();
    }

    private void addSectionTitle(LinearLayout parent, String text, int color) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(color);
        tv.setTextSize(11.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(0, dp(2), 0, dp(10));
        parent.addView(tv);
    }

    private void addToggleRow(LinearLayout parent, final String key, boolean defVal,
                              String title, String sub, boolean topGap) {
        addToggleRowWithCallback(parent, key, defVal, title, sub, topGap, null);
    }

    private LiquidGlassSwitchView addToggleRowWithCallback(
            LinearLayout parent, final String key, boolean defVal,
            String title, String sub, boolean topGap, final Runnable onChanged) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        row.setBackground(surfaceRowBg());

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        colLp.rightMargin = dp(10);

        TextView tvT = new TextView(this);
        tvT.setText(title);
        tvT.setTextColor(COL_ON_SURFACE);
        tvT.setTextSize(13.5f);
        tvT.setTypeface(Typeface.DEFAULT_BOLD);
        textCol.addView(tvT);

        TextView tvS = new TextView(this);
        tvS.setText(sub);
        tvS.setTextColor(COL_ON_SURFACE_VARIANT);
        tvS.setTextSize(11.5f);
        textCol.addView(tvS);

        row.addView(textCol, colLp);

        LiquidGlassSwitchView sw = new LiquidGlassSwitchView(this);
        sw.setContentDescription(title);
        sw.setChecked(prefs.getBoolean(key, defVal), false);
        sw.setOnCheckedChangeListener(new LiquidGlassSwitchView.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(LiquidGlassSwitchView view, boolean isChecked) {
                prefs.edit().putBoolean(key, isChecked).apply();
                if (onChanged != null) onChanged.run();
            }
        });
        row.addView(sw);

        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        if (topGap) rowLp.topMargin = dp(8);
        parent.addView(row, rowLp);
        return sw;
    }

    private void addIntSlider(LinearLayout parent, final String key, int defVal,
                              final int minVal, final int maxVal, final String title, final String unit) {
        addIntSliderWithCallback(parent, key, defVal, minVal, maxVal, title, unit, null);
    }

    private LiquidGlassSliderView addIntSliderWithCallback(LinearLayout parent, final String key, int defVal,
                                                         final int minVal, final int maxVal, final String title,
                                                         final String unit, final Runnable onChanged) {
        int cur = prefs.getInt(key, defVal);
        LinearLayout labelRow = new LinearLayout(this);
        labelRow.setOrientation(LinearLayout.HORIZONTAL);
        labelRow.setPadding(0, dp(8), 0, dp(2));

        TextView titleTv = new TextView(this);
        titleTv.setText(title);
        titleTv.setTextColor(COL_ON_SURFACE);
        titleTv.setTextSize(13.5f);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        labelRow.addView(titleTv, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        final TextView valueTv = new TextView(this);
        valueTv.setText(String.format(Locale.US, "%d %s", cur, unit));
        valueTv.setTextDirection(View.TEXT_DIRECTION_LTR);
        valueTv.setTextColor(COL_PRIMARY);
        valueTv.setTextSize(12.5f);
        valueTv.setTypeface(Typeface.MONOSPACE);
        labelRow.addView(valueTv);
        parent.addView(labelRow);

        LiquidGlassSliderView sb = new LiquidGlassSliderView(this);
        sb.setRange(minVal, maxVal);
        sb.setValue(cur);
        sb.setOnValueChangeListener(new LiquidGlassSliderView.OnValueChangeListener() {
            @Override
            public void onValueChanged(int value, boolean fromUser) {
                valueTv.setText(String.format(Locale.US, "%d %s", value, unit));
                if (fromUser) {
                    prefs.edit().putInt(key, value).apply();
                    if (onChanged != null) {
                        onChanged.run();
                    } else {
                        refreshLivePreview();
                    }
                }
            }
        });
        parent.addView(sb, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(38)));
        return sb;
    }

    private void refreshStatus() {
        boolean xposedReady = BlurPrefs.isWorldReadableActive(this);
        if (xposedReady) {
            xposedStatusTv.setText(tr(UiStrings.K_STATUS_XPOSED_OK));
            xposedStatusTv.setTextColor(COL_SUCCESS);
        } else {
            xposedStatusTv.setText(tr(UiStrings.K_STATUS_XPOSED_OFF));
            xposedStatusTv.setTextColor(COL_SECONDARY);
        }

        boolean agslReady = Build.VERSION.SDK_INT >= 33;
        boolean hwBlur = false;
        if (Build.VERSION.SDK_INT >= 31) {
            try {
                hwBlur = ApiCompat.isCrossWindowBlurEnabled(getWindowManager());
            } catch (Throwable ignored) {}
        }
        if (hwBlur) {
            hwBlurStatusTv.setText(tr(agslReady ? UiStrings.K_STATUS_HW_BLUR_AGSL : UiStrings.K_STATUS_HW_BLUR_ONLY));
        } else {
            hwBlurStatusTv.setText(tr(agslReady ? UiStrings.K_STATUS_GPU_AGSL : UiStrings.K_STATUS_GPU_ONLY));
        }
        hwBlurStatusTv.setTextColor(COL_PRIMARY);

        String romSummary = RomDetector.getSummary();
        if (romInfoTv != null) {
            romInfoTv.setText(tr(UiStrings.K_DETECTED_OS) + romSummary);
        }
        if (headerSubtitleTv != null) {
            headerSubtitleTv.setText(romSummary);
        }
    }

    private void restartSystemUiWithRoot() {
        Toast.makeText(this,
                tr(UiStrings.K_RESTARTING_SYSUI),
                Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override
            public void run() {
                int code = -1;
                try {
                    Process p = Runtime.getRuntime().exec(new String[]{
                            "su", "-c", "pkill -f com.android.systemui || killall com.android.systemui || kill $(pidof com.android.systemui)"
                    });
                    code = p.waitFor();
                } catch (Throwable ignored) {}
                final boolean ok = (code == 0);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (!ok) {
                            Toast.makeText(MainActivity.this,
                                    tr(UiStrings.K_ROOT_DENIED),
                                    Toast.LENGTH_LONG).show();
                        }
                    }
                });
            }
        }).start();
    }

    /** Fondo oscuro AMOLED con destellos radiales suaves (replica .lg-silk-bg sin GC por frame). */
    private static final class SilkBackgroundDrawable extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private Shader orbCyanTop;
        private Shader orbGoldRight;
        private Shader orbCyanBottom;

        @Override
        protected void onBoundsChange(Rect bounds) {
            super.onBoundsChange(bounds);
            float w = Math.max(1f, bounds.width());
            float h = Math.max(1f, bounds.height());
            orbCyanTop = new RadialGradient(w * 0.20f, h * 0.14f, Math.max(w, h) * 0.42f,
                    new int[]{0x3800E5FF, Color.TRANSPARENT}, new float[]{0f, 1f}, Shader.TileMode.CLAMP);
            orbGoldRight = new RadialGradient(w * 0.84f, h * 0.24f, Math.max(w, h) * 0.40f,
                    new int[]{0x2CD4AF37, Color.TRANSPARENT}, new float[]{0f, 1f}, Shader.TileMode.CLAMP);
            orbCyanBottom = new RadialGradient(w * 0.50f, h * 0.82f, Math.max(w, h) * 0.48f,
                    new int[]{0x2400E5FF, Color.TRANSPARENT}, new float[]{0f, 1f}, Shader.TileMode.CLAMP);
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            paint.setShader(null);
            paint.setColor(COL_BG);
            canvas.drawRect(b, paint);
            if (orbCyanTop != null) {
                paint.setShader(orbCyanTop);
                canvas.drawRect(b, paint);
            }
            if (orbGoldRight != null) {
                paint.setShader(orbGoldRight);
                canvas.drawRect(b, paint);
            }
            if (orbCyanBottom != null) {
                paint.setShader(orbCyanBottom);
                canvas.drawRect(b, paint);
            }
            paint.setShader(null);
        }

        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter colorFilter) {}
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }

    /** Tarjeta ahumada con borde especular diagonal cyan -> sutil -> dorado (cero asignaciones en draw). */
    private static final class SpecularCardDrawable extends Drawable {
        private final int fillColor;
        private final float radiusPx;
        private final float strokePx;
        private final int startStroke;
        private final int endStroke;
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();

        SpecularCardDrawable(int fillColor, float radiusPx, float strokePx, int startStroke, int endStroke) {
            this.fillColor = fillColor;
            this.radiusPx = radiusPx;
            this.strokePx = strokePx;
            this.startStroke = startStroke;
            this.endStroke = endStroke;
            fillPaint.setStyle(Paint.Style.FILL);
            fillPaint.setColor(fillColor);
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeWidth(strokePx);
        }

        @Override
        protected void onBoundsChange(Rect bounds) {
            super.onBoundsChange(bounds);
            float half = strokePx * 0.5f;
            rect.set(bounds.left + half, bounds.top + half, bounds.right - half, bounds.bottom - half);
            float w = Math.max(1f, rect.width());
            float h = Math.max(1f, rect.height());
            strokePaint.setShader(new LinearGradient(
                    rect.left, rect.top, rect.left + w, rect.top + h,
                    new int[]{startStroke, 0x16FFFFFF, 0x0AFFFFFF, endStroke},
                    new float[]{0f, 0.30f, 0.68f, 1f},
                    Shader.TileMode.CLAMP));
        }

        @Override
        public void draw(Canvas canvas) {
            float effR = Math.min(radiusPx, Math.min(rect.width(), rect.height()) * 0.5f);
            canvas.drawRoundRect(rect, effR, effR, fillPaint);
            canvas.drawRoundRect(rect, effR, effR, strokePaint);
        }

        @Override public void setAlpha(int alpha) { fillPaint.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter colorFilter) { fillPaint.setColorFilter(colorFilter); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
