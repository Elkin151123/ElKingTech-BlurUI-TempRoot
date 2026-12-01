<div align="center">
  <img src="./assets/elkingtech_logo.jpg" alt="ElKing Tech Solutions Logo" width="480" />

  # [ElKing Tech] ElKing BlurUI v2.2.0-beta.1 — Liquid Glass Studio

  **Rey absoluto del sistema de tu equipo.**

  [![Version](https://img.shields.io/badge/Version-v2.2.0--beta.1-00E5FF?style=for-the-badge)](https://github.com/Elkin151123/ElKingTech-BlurUI-TempRoot/releases/tag/v2.2.0-beta.1)
  [![Status](https://img.shields.io/badge/Status-Public%20Beta-D4AF37?style=for-the-badge)](https://github.com/Elkin151123/ElKingTech-BlurUI-TempRoot/releases/tag/v2.2.0-beta.1)
  [![Framework](https://img.shields.io/badge/LSPosed%20%2F%20Vector-API%2093%2B-D4AF37?style=for-the-badge)](#)
  [![Risk](https://img.shields.io/badge/Riesgo-Cero%20Bootloop-00E676?style=for-the-badge)](#)
  [![Report Bug](https://img.shields.io/badge/Report-Bug%20%2F%20Feedback-FF5252?style=for-the-badge)](https://github.com/Elkin151123/ElKingTech-BlurUI-TempRoot/issues/new?template=bug_report.yml)
  [![Telegram](https://img.shields.io/badge/Telegram-ElKingTechSolutions-26A5E4?style=for-the-badge&logo=telegram)](https://t.me/ElKingTechSolutions)

  *Desarrollado por **Elkin Wilson Alejandro Dominguez (ELKIN)** — Santa Elena, Ecuador*

  [🇪🇸 Español](#-español) • [🇬🇧 English](#-english)
</div>

<p align="center">
  <img src="./assets/preview_blurui_v220_beta.png" alt="ElKing BlurUI v2.2.0 Beta Preview" width="100%" />
  <br/><br/>
  <img src="./assets/preview_blurui_extras.png" alt="ElKing BlurUI System Surfaces" width="100%" />
</p>

---

## 🇪🇸 Español

**ElKing BlurUI v2.2.0-beta.1 (Liquid Glass Studio)** es una aplicación y módulo **LSPosed / Xposed** 100% original de **ElKing Tech Solutions** para Android 12–16 (API 31+), diseñado para operar **100% en memoria sin modificar archivos del sistema** (si lo desactivas o desinstalas, todo vuelve a la normalidad al instante).

> [!NOTE]
> Esta compilación se publica como **Beta Pública** para recibir pruebas en más dispositivos y ROMs y seguir puliendo detalles menores. Si encuentras cualquier fallo visual o funcional, repórtalo directo desde el botón **"Reportar Bug"** dentro de la app o en [**GitHub Issues**](https://github.com/Elkin151123/ElKingTech-BlurUI-TempRoot/issues/new?template=bug_report.yml).

### Novedades v2.2.0-beta.1
* **Actualizador automático vía GitHub Releases + Botón "Reportar Bug":** Comprueba al instante nuevas versiones estables o Beta directamente desde GitHub Releases (banner de descarga dentro de la app + botón manual **"Buscar actualizaciones"**) y abre el formulario guiado de bugs con un toque.
* **Centro de Control iOS Multi-Página (Controles → Música → Modos):**
  * **Página 1 (Controles):** Tus tiles y sliders nativos en Liquid Glass con indicador flotante lateral (`⊞ / ♫ / ◎`).
  * **Página 2 (Música en pantalla completa):** Carátula Liquid Glass, controles de reproducción (`⏮ / ▶ / ⏭`) y barra de volumen multimedia.
  * **Página 3 (Modos y Conectividad):** Accesos directos iOS en vivo para Wi-Fi, Datos Móviles, Bluetooth, Modo Avión, No Molestar, Modo Timbre (Sonido/Vibración/Silencio), Linterna y Punto de Acceso.
* **Corrección anti-deformación en Volumen (`TrSeekbar` / `EdgeDragHandler`):** Evita doble borde o deformación al arrastrar el volumen por debajo del 0% y añade Liquid Glass limpio al panel expandido de 4 sliders.
* **Estudio interactivo en vivo (`Liquid` / `Frosted` / `Ahumado`):** Desenfoque GPU (`RenderEffect`) + refracción AGSL (Android 13–16), 5 deslizadores ópticos en tiempo real, tarjetas de notificaciones translúcidas y botón obligatorio **"Restablecer predeterminados"**.

### Guía de Instalación
1. Asegúrate de tener activos **ReZygisk** (o `ZygiskNext`) + **LSPosed / Vector**.
2. Instala **`ElKingBlurUI_v2.2.0-beta.1.apk`** desde el [**Release v2.2.0-beta.1**](https://github.com/Elkin151123/ElKingTech-BlurUI-TempRoot/releases/tag/v2.2.0-beta.1).
3. Abre **LSPosed / Vector** → **Módulos** → activa **`ElKing BlurUI`** y confirma **`System UI`** (`com.android.systemui`) + tu Launcher y apps en el *Scope*. ❌ *No marques `Sistema Android` (`android`).*
4. Reinicia **System UI** (o aplica Soft Reboot) y tus apps del Scope.
5. Abre **ElKing BlurUI**, ajusta tu estilo Liquid Glass y reporta cualquier bug menor para mejorarlo en la siguiente actualización.

---

## 🇬🇧 English

**ElKing BlurUI v2.2.0-beta.1 (Liquid Glass Studio)** is a 100% original **LSPosed / Xposed** app and module by **ElKing Tech Solutions** for Android 12–16 (API 31+), running **100% in-memory without modifying system partitions** (disabling or uninstalling immediately restores stock behavior).

> [!NOTE]
> Released as a **Public Beta** to gather community feedback across different devices and ROMs. Please submit any minor UI or hook issues using the in-app **Report Bug** button or our [**GitHub Bug Report Form**](https://github.com/Elkin151123/ElKingTech-BlurUI-TempRoot/issues/new?template=bug_report.yml).

### What's New in v2.2.0-beta.1
* **Built-in GitHub Update Checker + Bug Report Form:** Automatically detects new stable and Beta pre-releases from GitHub Releases with an in-app update banner, manual **Check Updates** button, and 1-tap **Report Bug** form.
* **iOS Multi-Page Control Center (Controls → Music → Modes):**
  * **Page 1 (Controls):** Native Liquid Glass tiles & sliders with a floating right-edge iOS page rail (`⊞ / ♫ / ◎`).
  * **Page 2 (Full-Screen Music):** Liquid Glass Now Playing card with album art, transport controls (`⏮ / ▶ / ⏭`), and media volume slider.
  * **Page 3 (Connectivity & Focus Modes):** Live iOS Liquid Glass grid for Wi-Fi, Mobile Data, Bluetooth, Airplane Mode, Do Not Disturb, Ringer Mode, Flashlight, and Hotspot.
* **Volume Over-Drag Anti-Deformation Fix (`TrSeekbar`):** Prevents double borders or clipping when dragging volume past 0% and styles the expanded 4-slider volume panel in Liquid Glass.
* **Live Interactive Studio (`Liquid` / `Frosted` / `Smoked`):** Real-time GPU `RenderEffect` blur + AGSL edge refraction (Android 13–16), 5 optical sliders, translucent notification cards, and mandatory **"Reset to Defaults"** button.

### Installation Guide
1. Ensure **ReZygisk** (or `ZygiskNext`) + **LSPosed / Vector** are active.
2. Install **`ElKingBlurUI_v2.2.0-beta.1.apk`** from [**Release v2.2.0-beta.1**](https://github.com/Elkin151123/ElKingTech-BlurUI-TempRoot/releases/tag/v2.2.0-beta.1).
3. Open **LSPosed / Vector** → **Modules** → enable **`ElKing BlurUI`** with **`System UI`** (`com.android.systemui`) + your Launcher/apps checked in Scope. ❌ *Do NOT check `Android System` (`android`).*
4. Restart **System UI** (or Soft Reboot) and reopened scoped apps.
5. Open **ElKing BlurUI**, customize your Liquid Glass optics, and use **Report Bug** for any feedback.

---

## Canal Oficial / Official Channel
* **Telegram:** [t.me/ElKingTechSolutions](https://t.me/ElKingTechSolutions)
