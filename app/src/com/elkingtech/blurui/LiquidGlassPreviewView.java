package com.elkingtech.blurui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.RenderEffect;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.ViewParent;
import android.widget.FrameLayout;
import com.elkingtech.blurui.glass.LiquidGlassRenderer;

/**
 * Vista previa interactiva en vivo del estudio ElKing BlurUI.
 * Muestra desenfoque GPU en tiempo real, refracción de borde (AGSL API 33+) y capas ópticas
 * mientras el usuario arrastra la píldora de cristal o desliza los controles.
 */
public final class LiquidGlassPreviewView extends FrameLayout {

    private static final String AGSL_EDGE_REFRACT =
            "uniform shader content;\n"
            + "uniform float2 uSize;\n"
            + "uniform float uCorner;\n"
            + "uniform float uRefract;\n"
            + "half4 main(float2 fragCoord) {\n"
            + "  float2 halfSize = max(uSize * 0.5, float2(1.0, 1.0));\n"
            + "  float2 p = fragCoord - halfSize;\n"
            + "  float r = min(uCorner, min(halfSize.x, halfSize.y));\n"
            + "  float2 q = abs(p) - (halfSize - float2(r, r));\n"
            + "  float dist = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;\n"
            + "  float band = smoothstep(-28.0, 0.0, dist);\n"
            + "  float2 dir = (length(p) > 0.001) ? normalize(p) : float2(0.0, 0.0);\n"
            + "  float2 samplePos = fragCoord - dir * (band * uRefract);\n"
            + "  samplePos = clamp(samplePos, float2(0.5, 0.5), uSize - float2(0.5, 0.5));\n"
            + "  return content.eval(samplePos);\n"
            + "}\n";

    private final float density;
    private final BackdropView backdropView;
    private final LensBackdropView lensBackdropView;
    private final LensOverlayView lensOverlayView;

    private Bitmap backdropBmp;
    private LiquidGlassRenderer.Config config;
    private boolean isEs = true;

    private int viewW;
    private int viewH;
    private int lensW;
    private int lensH;
    private float lensX;
    private float lensY;
    private boolean positionInitialized = false;

    private float dragOffsetX;
    private float dragOffsetY;

    public LiquidGlassPreviewView(Context context, LiquidGlassRenderer.Config initialConfig, boolean isEs) {
        super(context);
        this.density = context.getResources().getDisplayMetrics().density;
        this.config = initialConfig;
        this.isEs = isEs;

        setClipToPadding(false);
        setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(20));
            }
        });
        setClipToOutline(true);

        backdropView = new BackdropView(context);
        addView(backdropView, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        lensBackdropView = new LensBackdropView(context);
        lensBackdropView.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                float r = Math.min(dp(28), Math.min(view.getWidth(), view.getHeight()) * 0.5f);
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), r);
            }
        });
        lensBackdropView.setClipToOutline(true);
        addView(lensBackdropView, new LayoutParams(10, 10));

        lensOverlayView = new LensOverlayView(context);
        addView(lensOverlayView, new LayoutParams(10, 10));
    }

    public void updateConfig(LiquidGlassRenderer.Config cfg, boolean isEs) {
        if (cfg == null) return;
        this.config = cfg;
        this.isEs = isEs;
        applyLensRenderEffect();
        lensOverlayView.invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        int h = MeasureSpec.getSize(heightMeasureSpec);
        if (w > 0 && h > 0) {
            int lw = Math.round(w * 0.72f);
            int lh = Math.round(h * 0.58f);
            ViewGroup.LayoutParams lp1 = lensBackdropView.getLayoutParams();
            if (lp1 != null && (lp1.width != lw || lp1.height != lh)) {
                lp1.width = lw;
                lp1.height = lh;
            }
            ViewGroup.LayoutParams lp2 = lensOverlayView.getLayoutParams();
            if (lp2 != null && (lp2.width != lw || lp2.height != lh)) {
                lp2.width = lw;
                lp2.height = lh;
            }
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w <= 0 || h <= 0) return;
        viewW = w;
        viewH = h;
        rebuildBackdropBitmap(w, h);

        lensW = Math.round(w * 0.72f);
        lensH = Math.round(h * 0.58f);
        if (!positionInitialized) {
            lensX = (w - lensW) * 0.5f;
            lensY = (h - lensH) * 0.5f;
            positionInitialized = true;
        } else {
            clampLensPosition();
        }

        LayoutParams lp1 = (LayoutParams) lensBackdropView.getLayoutParams();
        lp1.width = lensW;
        lp1.height = lensH;
        lensBackdropView.setLayoutParams(lp1);

        LayoutParams lp2 = (LayoutParams) lensOverlayView.getLayoutParams();
        lp2.width = lensW;
        lp2.height = lensH;
        lensOverlayView.setLayoutParams(lp2);

        syncLensPosition();
        applyLensRenderEffect();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (backdropBmp != null && !backdropBmp.isRecycled()) {
            backdropBmp.recycle();
            backdropBmp = null;
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (viewW <= 0 || viewH <= 0) return super.onTouchEvent(event);
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                ViewParent p = getParent();
                if (p != null) p.requestDisallowInterceptTouchEvent(true);
                dragOffsetX = event.getX() - lensX;
                dragOffsetY = event.getY() - lensY;
                return true;
            case MotionEvent.ACTION_MOVE:
                lensX = event.getX() - dragOffsetX;
                lensY = event.getY() - dragOffsetY;
                clampLensPosition();
                syncLensPosition();
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                ViewParent pEnd = getParent();
                if (pEnd != null) pEnd.requestDisallowInterceptTouchEvent(false);
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    private void clampLensPosition() {
        float margin = dp(8);
        float maxX = Math.max(margin, viewW - lensW - margin);
        float maxY = Math.max(margin, viewH - lensH - margin);
        lensX = Math.max(margin, Math.min(maxX, lensX));
        lensY = Math.max(margin, Math.min(maxY, lensY));
    }

    private void syncLensPosition() {
        lensBackdropView.setTranslationX(lensX);
        lensBackdropView.setTranslationY(lensY);
        lensOverlayView.setTranslationX(lensX);
        lensOverlayView.setTranslationY(lensY);
        lensBackdropView.invalidate();
    }

    private void applyLensRenderEffect() {
        if (Build.VERSION.SDK_INT < 31 || config == null) return;
        try {
            float blurPx = Math.max(1f, config.blurRadius * 0.65f);
            RenderEffect blur = RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP);
            RenderEffect finalEffect = blur;

            if (Build.VERSION.SDK_INT >= 33 && config.refractionPct > 0 && lensW > 0 && lensH > 0) {
                try {
                    RuntimeShader shader = new RuntimeShader(AGSL_EDGE_REFRACT);
                    shader.setFloatUniform("uSize", (float) lensW, (float) lensH);
                    shader.setFloatUniform("uCorner", dp(28));
                    shader.setFloatUniform("uRefract", (config.refractionPct / 100f) * dp(18));
                    RenderEffect refract = RenderEffect.createRuntimeShaderEffect(shader, "content");
                    finalEffect = RenderEffect.createChainEffect(refract, blur);
                } catch (Throwable ignored) {
                    finalEffect = blur;
                }
            }
            lensBackdropView.setRenderEffect(finalEffect);
        } catch (Throwable ignored) {}
    }

    private void rebuildBackdropBitmap(int w, int h) {
        if (backdropBmp != null && !backdropBmp.isRecycled()) {
            backdropBmp.recycle();
        }
        backdropBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(backdropBmp);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        // Fondo base oscuro ElKing Tech
        p.setShader(new LinearGradient(0f, 0f, w, h,
                new int[]{0xFF070B12, 0xFF0E1B2E, 0xFF070B12},
                new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0f, 0f, w, h, p);

        // Cuadrícula sutil de estudio para notar la distorsión y el desenfoque
        p.setShader(null);
        p.setColor(0x16FFFFFF);
        float step = dp(20);
        for (float x = step; x < w; x += step) {
            for (float y = step; y < h; y += step) {
                c.drawCircle(x, y, dp(1.2f), p);
            }
        }

        // Orbes luminosos Cian Neón, Dorado Metálico y Azul Eléctrico detrás del cristal
        drawOrb(c, w * 0.24f, h * 0.36f, h * 0.48f, 0xEE00E5FF, 0x4400B0FF);
        drawOrb(c, w * 0.78f, h * 0.30f, h * 0.44f, 0xEED4AF37, 0x44FF8F00);
        drawOrb(c, w * 0.52f, h * 0.78f, h * 0.50f, 0xDD2979FF, 0x337C4DFF);

        // Texto y pastillas de fondo nítidas para comprobar legibilidad tras el cristal
        p.setShader(null);
        p.setColor(0xEEFFFFFF);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(dp(22));
        c.drawText("ELKING TECH", w * 0.5f, h * 0.45f, p);

        p.setColor(0xCC00E5FF);
        p.setTextSize(dp(12));
        c.drawText("LIQUID GLASS STUDIO • ANDROID 12–16", w * 0.5f, h * 0.61f, p);

        backdropView.invalidate();
        lensBackdropView.invalidate();
    }

    private void drawOrb(Canvas c, float cx, float cy, float radius, int coreColor, int midColor) {
        Paint orb = new Paint(Paint.ANTI_ALIAS_FLAG);
        orb.setShader(new RadialGradient(cx, cy, radius,
                new int[]{coreColor, midColor, Color.TRANSPARENT},
                new float[]{0f, 0.52f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, radius, orb);
    }

    private float dp(float v) {
        return v * density;
    }

    private final class BackdropView extends View {
        BackdropView(Context ctx) { super(ctx); }

        @Override
        protected void onDraw(Canvas canvas) {
            if (backdropBmp != null && !backdropBmp.isRecycled()) {
                canvas.drawBitmap(backdropBmp, 0f, 0f, null);
            }
        }
    }

    private final class LensBackdropView extends View {
        LensBackdropView(Context ctx) { super(ctx); }

        @Override
        protected void onDraw(Canvas canvas) {
            if (backdropBmp != null && !backdropBmp.isRecycled()) {
                canvas.save();
                canvas.translate(-lensX, -lensY);
                canvas.drawBitmap(backdropBmp, 0f, 0f, null);
                canvas.restore();
            }
        }
    }

    private final class LensOverlayView extends View {
        private final RectF rectF = new RectF();
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint subPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint badgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        LensOverlayView(Context ctx) {
            super(ctx);
            textPaint.setColor(Color.WHITE);
            textPaint.setTypeface(Typeface.DEFAULT_BOLD);
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setTextSize(dp(14));

            subPaint.setColor(0xDDE0F7FA);
            subPaint.setTextAlign(Paint.Align.CENTER);
            subPaint.setTextSize(dp(11));

            badgePaint.setColor(0x2EFFFFFF);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (config == null || getWidth() <= 0 || getHeight() <= 0) return;
            rectF.set(0f, 0f, getWidth(), getHeight());
            float corner = Math.min(dp(28), Math.min(getWidth(), getHeight()) * 0.5f);
            LiquidGlassRenderer.drawGlassSurface(canvas, rectF, corner, config, true);

            String styleName;
            if (config.style == BlurPrefs.STYLE_FROSTED) {
                styleName = isEs ? "Frosted" : "Frosted";
            } else if (config.style == BlurPrefs.STYLE_SMOKED) {
                styleName = isEs ? "Ahumado" : "Smoked";
            } else {
                styleName = "Liquid";
            }

            float cx = getWidth() * 0.5f;
            float cy = getHeight() * 0.5f;

            // Tres pequeños círculos simulando tiles dentro de la píldora
            float dotR = dp(11);
            float gap = dp(30);
            badgePaint.setColor(0xCC00E5FF);
            canvas.drawCircle(cx - gap, cy - dp(16), dotR, badgePaint);
            badgePaint.setColor(0xCCD4AF37);
            canvas.drawCircle(cx, cy - dp(16), dotR, badgePaint);
            badgePaint.setColor(0x44FFFFFF);
            canvas.drawCircle(cx + gap, cy - dp(16), dotR, badgePaint);

            textPaint.setColor(config.style == BlurPrefs.STYLE_FROSTED ? 0xFF0A1220 : Color.WHITE);
            subPaint.setColor(config.style == BlurPrefs.STYLE_FROSTED ? 0xCC1E2C42 : 0xDDE0F7FA);

            canvas.drawText(styleName + " • Blur " + config.blurRadius + "px", cx, cy + dp(14), textPaint);
            canvas.drawText(
                    "Ref " + config.refractionPct + "%  •  Rim " + config.rimPct + "%  •  Shad " + config.shadowPct + "%",
                    cx, cy + dp(31), subPaint);
        }
    }
}
