# ESTADO_PROYECTO — ElKing BlurUI

> **Actualizado:** 2026-12-20  
> **Carpeta raíz:** `C:\Users\elkin\Documents\ElKingTech-BlurUI-TempRoot`  
> **Paquete:** `com.elkingtech.blurui` · **Repo GitHub:** `Elkin151123/ElKingTech-BlurUI-TempRoot`  
> **Skills compartidas:** `liquid-glass-maestro` (v3.3.0), `motion-maestro` (v1.2.0), `compatibilidad_andorid` (API 33–36)

---

## 1. Objetivo actual y versión activa
Módulo LSPosed/Xposed (Temp-Root Safe) que aplica estética **Liquid Glass** (refracción, dispersión cromática, filo especular diagonal `30°`/`210°`), centro de control multi-página estilo iOS 26 (Controles → Música → Modos), menús expandidos por pulsación larga (`Haptic Touch`) y notificaciones/volumen translúcidos sobre SystemUI (AOSP y Transsion XOS/HiOS 13–16).

* **Versión activa local:** `2.2.0-beta.10` (`versionCode=229`) — **Validado en Android 16** (solo interfaz y los 8 idiomas `es`, `en`, `id`, `pt-BR`, `ru`, `zh-CN`, `hi`, `ar` + `Sistema / Auto` vía `UiStrings.java`; `API 33 a 35 sin prueba física`; `android:supportsRtl="false"` temporal hasta auditar vistas `Canvas` en RTL; sin publicar aún en GitHub ni Telegram).
* **Último release público en GitHub:** `v2.2.0-beta.7` (pre-release, **144 descargas** al 2026-12-18; `beta.2`: 114 dl, `beta.1`: 155 dl).

---

## 2. Arquitectura y rutas principales para leer primero
Toolchain **Java 11 puro** compilado con `build_apk.ps1` (`javac --release 11`, `aapt2`, `d8 --min-api 33`, `zipalign`, `apksigner`; **sin Gradle ni Kotlin**).

* **Entrada y configuración:**
  * `app/AndroidManifest.xml`, `build_apk.ps1`, `app/src/com/elkingtech/blurui/BlurPrefs.java`, `app/src/com/elkingtech/blurui/MainActivity.java`, `app/src/com/elkingtech/blurui/UpdateChecker.java`
* **Motor óptico y movimiento:**
  * `app/src/com/elkingtech/blurui/glass/LiquidGlassMasterShader.java` (shaders AGSL completos y variantes `*_LITE_API33_AGSL`)
  * `app/src/com/elkingtech/blurui/glass/LiquidGlassRenderer.java` (fallback 2D y `LiquidGlassOverlayDrawable`)
  * `app/src/com/elkingtech/blurui/glass/ThermalGlassGovernor.java`, `app/src/com/elkingtech/blurui/glass/GravitySpecularController.java`, `app/src/com/elkingtech/blurui/glass/AdaptiveContrastSampler.java`
  * `app/src/com/elkingtech/blurui/motion/MotionDirector.java` (animaciones GPU 120 Hz + `ANIMATOR_DURATION_SCALE == 0f`)
* **Hooks SystemUI y UI iOS 26:**
  * `app/src/com/elkingtech/blurui/hook/BlurMainHook.java`
  * `app/src/com/elkingtech/blurui/hook/IosControlCenterPager.java` (página Media transparente + `CleanTrackBar` + indicador lateral limpio)
  * `app/src/com/elkingtech/blurui/hook/IosExpandedControlOverlay.java` (overlays long-press: Brillo, Volumen y Linterna)
  * `app/src/com/elkingtech/blurui/hook/VectorIconDrawable.java` (iconos vectoriales blancos puros, cero emojis)
  * `app/src/com/elkingtech/blurui/hook/VersionedSignatureCache.java`
* **Compatibilidad y diagnóstico:**
  * `app/src/com/elkingtech/blurui/compat/ApiCompat.java`, `app/src/com/elkingtech/blurui/compat/RequiresApi.java`
  * `app/src/com/elkingtech/blurui/diag/ElKingDiagLogger.java`, `app/src/com/elkingtech/blurui/diag/DiagnosticReportExporter.java`, `app/src/com/elkingtech/blurui/diag/GitHubBugReportDispatcher.java`
  * `docs/cloudflare_worker_github_issue.js` (proxy opcional validado con `node --check`)

---

## 3. Compatibilidad obligatoria (Android 13 a 16 / API 33 a 36)
> **Restricción crítica de pruebas:** el desarrollador **solo prueba físicamente en Android 16 (Infinix Note 50 Pro / X6855)**. Por lo tanto, todo cambio debe mantenerse blindado y auditado para **Android 13, 14 y 15 (API 33–35)**.

* **Ruta Dual AGSL (`BlurPrefs.resolveEffectiveRenderRoute`):**
  * **API 33–35:** Ruta A (`Direct setInputShader`) por defecto.
  * **API 36+:** Ruta B (`RenderNode` + `RenderEffect.createChainEffect`) por defecto.
* **Shaders seguros:** usar siempre `safePow(x, e)` (cero `pow(0.0, n)`), exponente adaptativo `effN -> 2.0` (`length(mq)` cuando `effN <= 2.05`), bisel acotado `min(uBevel, minHalf * 0.48)`.
* **Aislamiento de APIs:** `RuntimeShader`, `RenderEffect`, `getLongVersionCode`, `FLASH_INFO_STRENGTH_MAXIMUM_LEVEL`, `turnOnTorchWithStrengthLevel` y háptica API 30/34 viven aislados en `ApiCompat.java` / `MotionDirector.java` con `@RequiresApi`.
* **Auditoría obligatoria tras cambios:** `python "C:\Users\elkin\.gemini\config\skills\compatibilidad_andorid\scripts\audit_android_compat.py" "C:\Users\elkin\Documents\ElKingTech-BlurUI-TempRoot"`.

---

## 4. Decisiones cerradas y enfoques ya descartados
* **Descartado `setOnLongClickListener` / `setOnTouchListener` en SystemUI OEM:** los controles `TrSeekbar` y `TrQSTileViewImpl` consumen `ACTION_DOWN` o pisan listeners al reciclarse. Se usa hook directo en `View.dispatchTouchEvent(MotionEvent)` con timer propio de `380 ms`, `ACTION_CANCEL` sintético (con guarda `reentrantCancel`) y montaje del overlay sobre `(ViewGroup) anchor.getRootView()` (`elevation/translationZ = 120f`).
* **Descartado usar emojis en la página Media:** reemplazados todos por `VectorIconDrawable` (`ICON_PLAY`, `ICON_PAUSE`, `ICON_PREV`, `ICON_NEXT`, `ICON_VOL_LOW`, `ICON_VOL_HIGH`, `ICON_AUDIO_OUTPUT`).
* **Descartado sobrescribir `setBackground()` en vistas nativas de TranSystemUI:** evita `ClassCastException` en XOS 16.3.
* **Descartado incrustar tokens de GitHub en el APK:** `GitHubBugReportDispatcher` mantiene `GITHUB_ISSUE_PROXY_URL = ""` por defecto (copia `fullMarkdown` al portapapeles y abre GitHub en navegador). El permiso `INTERNET` del manifiesto se conserva únicamente para `UpdateChecker.java` (Regla #4).
* **Descartado `Dialog/Activity` hooks dentro de SystemUI:** evita bloqueos/crashes en PiP y Volumen.
* **Reglas permanentes de marca:** mantener botón `Restablecer predeterminados` (preservando `lang_es`), botón `Reportar Bug`, `UpdateChecker`, canal Telegram, PayPal (`https://paypal.me/elkin1511`), mini-banner de soporte (`https://t.me/ELKING1511`) y vista previa obligatoria antes de publicar.

---

## 5. Errores abiertos o tareas pendientes con prioridad
1. **[P0 — Validación física pendiente]** Confirmar en vivo el último ajuste `ACTION_MOVE` del paginador continuo (`Controles → Música → Modos` sin cerrar el panel y cierre desde franja inferior `64dp`). *(Ya validados en Android 16: interfaz, 8 idiomas, diálogo de idioma al 88%, páginas Música/Modos con bisel único + iconos vectoriales sin emojis, y overlays long-press de Brillo/Volumen).*
2. **[P1 — Issue GitHub `#2` abierto]** `not work on hios 14` (`@ahabluys282-code`, 0 comentarios) — pedir feedback o confirmar si `beta.9` (fallback AOSP/HiOS 14) lo resuelve.
3. **[P1 — Issue GitHub `#1` abierto]** `system ui has been stopped` (`@amasry592-lang`, 1 comentario) — esperar reporte del nuevo recolector `ElKingDiagLogger` / `DiagnosticReportExporter`.
4. **[P2 — Publicación]** Solo cuando el usuario lo autorice, preparar vista previa de GitHub Pre-Release + anuncio Telegram English-first para `v2.2.0-beta.10`.

---

## 6. Última compilación confirmada y puntos a revisar en Android 13 a 15
* **APK confirmado:** `ElKingBlurUI_v2.2.0-beta.10.apk` (`193,305` bytes, `2026-12-20 21:17:13`; `ElKingBlurUI_v2.2.0-beta.9.apk` conservado intacto en `185,113` bytes).
* **Estado:** `Validado en Android 16` en **2 equipos** (`Infinix X6855` y `TECNO LI7` con ROM custom `X6886-16.3.0.140SP15`, ambos `API 36` y `mBlurEnabled=false`); último hook `QCPanelView.dispatchTouchEvent` para swipe continuo **instalado en `TECNO-LI7`, pendiente de reinicio de `SystemUI` y prueba en vivo**; `API 33 a 35 sin prueba física`; `android:supportsRtl="false"` temporal hasta auditar vistas `Canvas` en RTL.
* **Verificaciones:** `BUILD_EXIT=0`, `apksigner verify` OK, `audit_android_compat.py` (35 archivos) → `WARNINGS: 0 | INFOS: 0`, paridad i18n `8/8` tablas (`95/95` claves, cero vacías/nulas), `0` claves `BlurPrefs` faltantes en `MainActivity.java`. Respaldos en `C:\Users\elkin\Documents\backups\BlurUI_pre_i18n\` y `C:\Users\elkin\Documents\backups\BlurUI_pre_cc_redesign\`.
* **Verificaciones ADB (Infinix X6855 / Android 16 / API 36, `2026-12-20`):**
  * `0` crashes / `VerifyError` / errores SkSL.
  * Idiomas `hi`, `ru`, `zh-CN`, `ar` validados en `Studio` y `System` sin recortes y con BiDi correcto; diálogo de idioma al `88%` del ancho y centrado.
  * Centro de Control: nuevo `CcBackdropProvider.java` (wallpaper en caché sin modificar props del sistema), hook `ControlCenterController.setExpandedHeightInternal`, bisel único Liquid Glass v3.3.0, **cero emojis** en `Modos` y en los overlays `Brillo`/`Volumen` (`VectorIconDrawable`), altavoz siempre derecho, y fix `ViewGroup.dispatchTouchEvent` que habilitó el long-press (`380 ms`) real en XOS 16.
  * **Segundo equipo (`TECNO LI7` / ROM custom `X6886-16.3.0.140SP15`, `2026-12-20`):** actualizado de `beta.5` → `beta.10`, `0` crashes de `ElKingBlurUI`, 4 pestañas + diálogo de idioma + Música/Modos/Brillo/Volumen validados en vivo; corregida flecha `→`/`←` por `›`/`‹` en `UiStrings.java` por fuente custom (`ESCRÍBENOS ́n` → `ESCRÍBENOS ›`). Añadido hook `QCPanelView.dispatchTouchEvent` para swipe continuo hacia Música sin cerrar el panel.
* **Puntos a revisar específicamente en Android 13–15 (API 33–35):**
  * Compilación SkSL de `REFRACTION_LITE_API33_AGSL` y `SURFACE_LITE_API33_AGSL` en GPUs Mali/Adreno (revisar `ElKingDiagLogger` `SHADER[*]` en logs).
  * Resolución de `TrBrightnessSliderView` / `BrightnessSliderView` / `QSTileViewImpl` en HiOS 14 y XOS 13–14 donde no existe `LiquidGlassShadow`.
  * Comportamiento de `FLASH_INFO_STRENGTH_MAXIMUM_LEVEL` y `turnOnTorchWithStrengthLevel` en equipos con flash de 1 solo nivel o sin permiso cámara en SystemUI.
  * Orden y visibilidad de `IosExpandedControlOverlay` (`elevation=120f`) sobre `QCPanelView` en SystemUI 13–15.
