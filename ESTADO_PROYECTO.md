# ESTADO_PROYECTO — ElKing BlurUI

> **Actualizado:** 2026-12-27  
> **Carpeta raíz:** `C:\Users\elkin\Documents\ElKingTech-BlurUI-TempRoot`  
> **Paquete:** `com.elkingtech.blurui` · **Repo GitHub:** `Elkin151123/ElKingTech-BlurUI-TempRoot`  
> **Skills compartidas:** `liquid-glass-maestro` (v3.3.0), `motion-maestro` (v1.2.0), `compatibilidad_andorid` (API 33–36)

---

## 1. Objetivo actual y versión activa
Módulo LSPosed/Xposed (Temp-Root Safe) que aplica estética **Liquid Glass** (refracción, dispersión cromática, filo especular diagonal `30°`/`210°`), centro de control multi-página estilo iOS 26 (Controles → Música → Modos), menús expandidos por pulsación larga (`Haptic Touch`) y notificaciones/volumen translúcidos sobre SystemUI (AOSP y Transsion XOS/HiOS 13–16).

* **Versión activa local:** `2.2.0-beta.24` (`versionCode=243`, rama `feat/ios-statusbar`) — **Validado en Android 16 (Infinix X6855)** (`SystemUI PID 14719`, `0` errores). Añade el deslizante **`Opacidad de notificaciones`** (`notif_opacity_pct`, `0..100 %`, defecto `35 %`) + botón **`Restablecer notificaciones`** en bloque colapsable bajo `Tarjetas de Notificaciones`, y corrige el bypass de `com.transsion.utils.LiquidGlassShadow.draw` acotado a `inNotifDraw` para que la opacidad actúe de forma real y continua tanto con `Fondo claro` activo como desactivado. Conserva el fix EGL progresivo de `beta.23` (`EglTextureView.blurBitmapInner`). `8` idiomas `160/160`, `24/24` claves enlazadas; `API 33 a 35 sin prueba física`; `android:supportsRtl="false"` temporal; sin publicar en GitHub ni Telegram. APKs `beta.10`–`beta.23` intactos.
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
  * `app/src/com/elkingtech/blurui/hook/StatusBarHook.java` (hooks aislados iOS Status Bar, solo instalados si `sb_enabled=true`)
  * `app/src/com/elkingtech/blurui/statusbar/StatusBarIconDrawables.java` (drawables Java 11 `iOS 26` / `iOS 27`, cero GC en `draw`)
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
1. **[P1 — Issue GitHub `#2` abierto]** `not work on hios 14` (`@ahabluys282-code`, 0 comentarios) — pedir feedback o confirmar si `beta.9` (fallback AOSP/HiOS 14) lo resuelve.
2. **[P1 — Issue GitHub `#1` abierto]** `system ui has been stopped` (`@amasry592-lang`, 1 comentario) — esperar reporte del nuevo recolector `ElKingDiagLogger` / `DiagnosticReportExporter`.
3. **[P2 — Publicación]** Solo cuando el usuario lo autorice, preparar vista previa de GitHub Pre-Release + anuncio Telegram English-first.

---

## 6. Última compilación confirmada y puntos a revisar en Android 13 a 15
* **APK confirmado:** `ElKingBlurUI_v2.2.0-beta.24.apk` (`246,553` bytes, `2026-12-27`; `beta.23`: `242,457` B, `beta.22`: `242,457` B, `beta.21`: `242,457` B, `beta.20`: `238,361` B, `beta.19`: `226,073` B, `beta.18`–`beta.10` todos intactos).
* **Estado:** `Validado en Android 16` (`Infinix X6855` / `API 36`, `SystemUI PID 14719`, `0` errores en `ElKingDiag`/`AndroidRuntime:E`/`NoSuchMethodError`); `API 33 a 35 sin prueba física`; `android:supportsRtl="false"` temporal hasta auditar vistas `Canvas` en RTL.
* **Verificaciones (`beta.24`):** `BUILD_EXIT=0`, `apksigner verify` OK, `audit_android_compat.py` (32 archivos en `app`) → `WARNINGS: 0 | INFOS: 1` (`RES_ID` en `StatusBarHook.java`), paridad i18n `8/8` tablas (`160/160` claves, cero vacías, `0` diffs de especificadores, `IDX_AR` `U+2066/U+2069` balanceados vía `ltr(...)`), `24/24` claves `KEY_SB_*` + `KEY_CLEAR_PANEL_*` + `KEY_NOTIF_OPACITY_PCT` enlazadas (`missing_in_main=[]`).
  * **Opacidad real de notificaciones (`X6855`, `PID 14719`):** `b24_shade_notif_85_v2.png` (`~85 %`, tarjetas sólidas de alto contraste) vs `b24_shade_notif_05_v2.png` (`~5 %`, cristal ultra transparente) + `Restablecer notificaciones` → `35 %` (`b24_notif_reset.png`).
  * **Blur progresivo real EGL en `Fondo claro` (`X6855`, `PID 8332`):** `EglTextureView.blurBitmapInner pct=66 orig=200 scaled=132` (`b23_qs_blur_65_v2.png` vs `b23_qs_blur_0_v2.png`).
  * **Lote 2 en vivo (`sb_enabled=true`, `X6855`, `PID 8332`):** chips `Alarma`/`Ubicación`, `Ocultar 4G/5G y VoLTE` (`VoLTE` se conserva en header QS según diseño), `Margen lateral 8 dp` y `Escala de iconos 110 %` verificados en barra superior, QS (`Claro` intacto) y pantalla de bloqueo sin recortes ni saltos (`b23_lote2_top_scaled.png`, `b23_lote2_qs_scaled.png`, `b23_lote2_lockscreen.png`), restaurado a `0 dp / 100 %` y `OFF`.
  * Respaldos en `C:\Users\elkin\Documents\backups\BlurUI_pre_i18n\`, `BlurUI_pre_cc_redesign\`, `sysui_dump_X6855.txt` y `TranSystemUI_X6855.apk`.
* **Verificaciones ADB `iOS Status Bar` (Infinix X6855 / Android 16 / API 36, `2026-12-25`, `SystemUI PID 3615`):**
  * `0` `NoSuchMethodError`, `0` `FAIL[`, `0` `FATAL`/`Exception`/`VerifyError`.
  * `iOS Puro` (`iOS 27`): barra superior y Centro de Control (QS) con señal y Wi-Fi brillantes (`rgb(255,255,255)`), batería verde sólida con `%` legible sin rayo ni `%` duplicado, `KB/S` oculto arriba y visible en QS, Bluetooth oculto cuando está desconectado, reloj SF Pro.
  * `iOS 26`: modos `Sin %`, `Al lado` y `Dentro` validados en barra superior y QS (un solo `%` en QS y sin rayo duplicado).
  * Notificaciones colapsadas: `Nativas`, `Ocultas` y `Máx. 3` (con punto de desborde) validados en vivo.
  * Resets locales: `Restablecer solo reloj` (`100 %`, `0`, `600`) y `Restablecer barra de estado` (`94 %`, `-2`, `600`, `sb_enabled` en `ON`) actualizan controles y etiquetas numéricas en pantalla sin `recreate()`.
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
