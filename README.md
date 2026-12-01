<div align="center">
  <img src="./assets/elkingtech_logo.jpg" alt="ElKing Tech Solutions Logo" width="480" />

  # [ElKing Tech] ElKing BlurUI — LSPosed SystemUI & Per-App

  **Rey absoluto del sistema de tu equipo.**

  [![Version](https://img.shields.io/badge/Version-v1.0.4-00E5FF?style=for-the-badge)](https://github.com/Elkin151123/ElKingTech-BlurUI-TempRoot/releases)
  [![Framework](https://img.shields.io/badge/LSPosed%20%2F%20Vector-API%2093%2B-D4AF37?style=for-the-badge)](#)
  [![Risk](https://img.shields.io/badge/Riesgo-Cero%20Bootloop-00E676?style=for-the-badge)](#)
  [![Telegram](https://img.shields.io/badge/Telegram-ElKingTechSolutions-26A5E4?style=for-the-badge&logo=telegram)](https://t.me/ElKingTechSolutions)

  *Desarrollado por **Elkin Wilson Alejandro Dominguez (ELKIN)** — Santa Elena, Ecuador*

  [🇪🇸 Español](#-español) • [🇬🇧 English](#-english)
</div>

---

## 🇪🇸 Español

**ElKing BlurUI** es una aplicación y módulo **LSPosed / Xposed** desarrollado por **ElKing Tech Solutions** para Android 12–16 (API 31+), diseñado para habilitar **Liquid Glass Blur** en `System UI` y aplicaciones seleccionadas sin tocar `/system` y **sin requerir permiso `su` en KernelSU**.

### Novedades v1.0.4
* **Liquid Glass real en Centro de Control y Panel de Volumen (`TranSystemUI`):** Aplica cápsula cristal ahumada (`TrVolumeDialogImpl`), brillo especular iOS 26 y borde luminoso en sliders (`SeekLayout`), y potencia dinámica del blur (`TranDepthController.updateEffectBlurRadius <= 200`, `enableVolumeBackgroundEffectBlur`).
* **Soporte Android 16 / Transsion (`TranDepthController` + `com.transsion.launcher3`):** Añade `com.transsion.launcher3` al `xposedscope` y desbloquea `TranDepthController.canPanelDepth()` / `canUnionRenderEffect()`.
* **Botón "Restablecer predeterminados":** Restaura al instante los valores originales sin perder tu idioma elegido.
* **Scope recomendado (`xposedscope`) incluido:** Pre-recomienda automáticamente `System UI` (`com.android.systemui`), Launchers Transsion (`XOSLauncher`, `HiLauncher`), `Launcher3`, `Pixel Launcher` y `Ajustes` al activar el módulo en Vector/LSPosed.
* **Blur GPU universal (`RenderEffect`):** Funciona visiblemente tras diálogos y popups en **cualquier teléfono Android 12–16 (incluyendo MediaTek / TranssionOS)** incluso cuando SurfaceFlinger desactiva el blur nativo.
* **Desbloqueo específico para `System UI`:** Desbloquea `BlurUtils.supportsBlursOnWindows()`, `blurRadiusOfRatio()` e `ActivityManager.isHighEndGfx()` solo dentro de `com.android.systemui`, además de `isCrossWindowBlurEnabled()` en apps seleccionadas.
* **Vista previa en vivo garantizada:** Usa `RenderEffect` + `FLAG_BLUR_BEHIND` al instante dentro de la app.

### Guía de Instalación
1. Asegúrate de tener activos **ReZygisk** (o `ZygiskNext`) + **LSPosed / Vector**.
2. Si tenías una versión anterior, desinstálala primero para que Vector dispare la notificación de módulo nuevo. Instala **`ElKingBlurUI_v1.0.4.apk`** desde [**Releases**](https://github.com/Elkin151123/ElKingTech-BlurUI-TempRoot/releases).
3. Abre **LSPosed / Vector** → **Módulos** → activa **`ElKing BlurUI`** y confirma **`System UI`** + tu Launcher/apps en el *Scope*. ❌ *No marques `Sistema Android` (`android`).*
4. Reinicia las apps seleccionadas o aplica **Soft Reboot** si marcaste `System UI`.
5. Abre **ElKing BlurUI**, ajusta radio (`10–64 px`) y tinte, y pulsa **"Probar Efecto Liquid Glass"**.

---

## 🇬🇧 English

**ElKing BlurUI** is an **LSPosed / Xposed** app and module developed by **ElKing Tech Solutions** for Android 12–16 (API 31+), bringing **Liquid Glass Blur** to `System UI` and chosen apps without touching `/system` or requiring **`su` permission**.

### What's New in v1.0.4
* **Real Liquid Glass for Control Center & Volume Panel (`TranSystemUI`):** Styles the Volume capsule (`TrVolumeDialogImpl`) in frosted smoked glass, adds iOS 26 specular sheen + luminous borders on sliders (`SeekLayout`), and dynamically scales blur depth (`TranDepthController`).
* **Android 16 / Transsion Support (`TranDepthController` + `com.transsion.launcher3`):** Adds `com.transsion.launcher3` to `xposedscope` and unlocks `TranDepthController.canPanelDepth()` / `canUnionRenderEffect()`.
* **Reset to Defaults button:** Instantly restores factory settings while keeping your selected language.
* **Built-in `xposedscope`:** Automatically recommends `System UI` (`com.android.systemui`), Transsion Launchers (`XOSLauncher`, `HiLauncher`), `Launcher3`, `Pixel Launcher`, and `Settings` in LSPosed/Vector.
* **Universal GPU Blur (`RenderEffect`):** Blurs dialog backdrops on **all Android 12–16 devices (including MediaTek / TranssionOS)** even when SurfaceFlinger native window blur is disabled.
* **Dedicated `System UI` Hooks:** Unlocks `BlurUtils.supportsBlursOnWindows()`, `blurRadiusOfRatio()`, and `ActivityManager.isHighEndGfx()` inside `com.android.systemui`, alongside `isCrossWindowBlurEnabled()` per app.
* **Guaranteed Live Preview:** Uses `RenderEffect` + `FLAG_BLUR_BEHIND` right inside the companion app.

### Installation Guide
1. Ensure **ReZygisk** (or `ZygiskNext`) + **LSPosed / Vector** are active.
2. Uninstall any older version first if upgrading, then install **`ElKingBlurUI_v1.0.4.apk`** from [**Releases**](https://github.com/Elkin151123/ElKingTech-BlurUI-TempRoot/releases).
3. Open **LSPosed / Vector** → **Modules** → enable **`ElKing BlurUI`** and keep **`System UI`** + your Launcher/apps checked in Scope. ❌ *Do NOT select `Android System` (`android`).*
4. Reopen target apps (or perform a **Soft Reboot** for `System UI`).
5. Open **ElKing BlurUI**, tune blur radius (`10–64 px`) and dim, and tap **"Preview Liquid Glass Blur"**.

---

## Canal Oficial / Official Channel
* **Telegram:** [t.me/ElKingTechSolutions](https://t.me/ElKingTechSolutions)
