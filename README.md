<div align="center">
  <img src="./assets/elkingtech_logo.jpg" alt="ElKing Tech Solutions Logo" width="480" />

  # [ElKing Tech] ElKing BlurUI — LSPosed Per-App Edition

  **Rey absoluto del sistema de tu equipo.**

  [![Version](https://img.shields.io/badge/Version-v1.0.0-00E5FF?style=for-the-badge)](https://github.com/Elkin151123/ElKingTech-BlurUI-TempRoot/releases)
  [![Framework](https://img.shields.io/badge/LSPosed%20%2F%20Vector-API%2093%2B-D4AF37?style=for-the-badge)](#)
  [![Risk](https://img.shields.io/badge/Riesgo-Cero%20Bootloop-00E676?style=for-the-badge)](#)
  [![Telegram](https://img.shields.io/badge/Telegram-ElKingTechSolutions-26A5E4?style=for-the-badge&logo=telegram)](https://t.me/ElKingTechSolutions)

  *Desarrollado por **Elkin Wilson Alejandro Dominguez (ELKIN)** — Santa Elena, Ecuador*

  [🇪🇸 Español](#-español) • [🇬🇧 English](#-english)
</div>

---

## 🇪🇸 Español

**ElKing BlurUI** es una aplicación y módulo **LSPosed / Xposed** desarrollado por **ElKing Tech Solutions** para Android 12–16 (API 31+), diseñado para habilitar el efecto **Liquid Glass (desenfoque detrás de diálogos/ventanas)** y desbloquear la API `isCrossWindowBlurEnabled()` **por aplicación** sin riesgo de *bootloop* y **sin requerir permiso `su` en KernelSU**.

### ¿Por qué es 0% Bootloop y ideal para Root Temporal?
* **Scope por aplicación (sin `System Framework`):** No marca ni modifica `android` (`System Framework`) por defecto. Solo actúa dentro de las apps de usuario que tú selecciones (Launcher, Ajustes, Telegram, WhatsApp, etc.). Si una app fallara, solo se cierra esa app — nunca el teléfono.
* **Sin necesidad de `su`:** Usa `XSharedPreferences` (`MODE_WORLD_READABLE`) directamente a través de **LSPosed / Vector**, sin pedir permiso Superuser en KernelSU/BakaSU/SukiSU.
* **Vista previa en vivo:** Incluye botón **"Probar Efecto Liquid Glass"** dentro de la app para comprobar al instante cómo renderiza tu equipo con el radio y opacidad elegidos.
* **Cero cambios en `/system` o `ro.product.*`:** Totalmente reversible al desactivar el módulo o reiniciar sin root temporal.

### Guía de Instalación
1. Asegúrate de tener activos **ReZygisk** (o `ZygiskNext`) + **LSPosed / Vector**.
2. Descarga e instala **`ElKingBlurUI_v1.0.0.apk`** desde [**Releases**](https://github.com/Elkin151123/ElKingTech-BlurUI-TempRoot/releases).
3. Abre **LSPosed / Vector** → **Módulos** → activa **`ElKing BlurUI`**.
4. Marca **únicamente las aplicaciones** donde quieras aplicar el desenfoque (ej. tu Launcher, Ajustes, Telegram, WhatsApp). ❌ *No marques `Sistema Android` (`android`).*
5. Fuerza el cierre de esas apps y vuelve a abrirlas (o haz *Soft Reboot*).
6. Abre **ElKing BlurUI**, ajusta el radio (`10–64 px`) y oscurecimiento, y usa **"Probar Efecto Liquid Glass"** para verificarlo.
   > **Tip:** Si el blur nativo aparece apagado en la tarjeta de estado, activa **Permitir desenfoques a nivel de ventana** (*Allow window-level blurs*) en *Opciones de Desarrollador*.

---

## 🇬🇧 English

**ElKing BlurUI** is an **LSPosed / Xposed** app and module developed by **ElKing Tech Solutions** for Android 12–16 (API 31+), bringing **Liquid Glass dialog blur** and per-app `isCrossWindowBlurEnabled()` unlocking with **zero bootloop risk** and **zero `su` permission required**.

### Why is it 0% Bootloop & Temp-Root Friendly?
* **Per-App Scope (No `System Framework`):** Does not select `android` (`System Framework`) by default. It runs strictly inside the user apps you pick (Launcher, Settings, Telegram, WhatsApp, etc.).
* **No `su` needed:** Uses LSPosed/Vector `XSharedPreferences` (`MODE_WORLD_READABLE`) directly — no KernelSU Superuser toggle needed.
* **Live In-App Preview:** Tap **"Preview Liquid Glass Blur"** right inside the app to test your radius and dim settings immediately.
* **Zero `/system` or `ro.product.*` edits:** 100% reversible when disabled or upon rebooting without temp root.

### Installation Guide
1. Ensure **ReZygisk** (or `ZygiskNext`) + **LSPosed / Vector** are active.
2. Download and install **`ElKingBlurUI_v1.0.0.apk`** from [**Releases**](https://github.com/Elkin151123/ElKingTech-BlurUI-TempRoot/releases).
3. Open **LSPosed / Vector** → **Modules** → enable **`ElKing BlurUI`**.
4. Select **only the user apps** you want to blur (e.g. Launcher, Settings, Telegram, WhatsApp). ❌ *Do NOT check `Android System` (`android`).*
5. Force-stop and reopen those apps (or perform a *Soft Reboot*).
6. Open **ElKing BlurUI**, tune radius (`10–64 px`) and dim, and tap **"Preview Liquid Glass Blur"**.
   > **Tip:** If system blur shows OFF in the status card, toggle on **Allow window-level blurs** in *Developer Options*.

---

## Canal Oficial / Official Channel
* **Telegram:** [t.me/ElKingTechSolutions](https://t.me/ElKingTechSolutions)
