<div align="center">
  <img src="./assets/elkingtech_logo.jpg" alt="ElKing Tech Solutions Logo" width="480" />

  # [ElKing Tech] Blur & UI Smoothness — Temp Root Safe

  **Rey absoluto del sistema de tu equipo.**

  [![Version](https://img.shields.io/badge/Version-v1.0.0-00E5FF?style=for-the-badge)](https://github.com/Elkin151123/ElKingTech-BlurUI-TempRoot/releases)
  [![Mode](https://img.shields.io/badge/100%25%20RAM--Only-Zero%20%2Fsystem%20Edits-D4AF37?style=for-the-badge)](#)
  [![Risk](https://img.shields.io/badge/Riesgo-Bajo-FFC107?style=for-the-badge)](#)
  [![Telegram](https://img.shields.io/badge/Telegram-ElKingTechSolutions-26A5E4?style=for-the-badge&logo=telegram)](https://t.me/ElKingTechSolutions)

  *Desarrollado por **Elkin Wilson Alejandro Dominguez (ELKIN)** — Santa Elena, Ecuador*

  [🇪🇸 Español](#-español) • [🇬🇧 English](#-english)
</div>

---

## 🇪🇸 Español

Módulo **100% en RAM y no destructivo** desarrollado por **ElKing Tech Solutions** para habilitar el **desenfoque nativo de ventanas (*Background Blur*)** y mejorar la fluidez visual de **SurfaceFlinger** en dispositivos Android 12–16 con **Root Temporal** (**DirtyFrag / DFRoot**, **KernelSU / Next**, **BakaSU**, **SukiSU**, **APatch** y **Magisk**).

### Propiedades aplicadas en RAM (Sin cambios permanentes)
* `ro.surface_flinger.supports_background_blur=1` — Habilita la composición de desenfoque en ventanas/paneles.
* `ro.sf.blurs_are_expensive=0` — Indica a SurfaceFlinger que no degrade el desenfoque.
* `ro.launcher.blur.appLaunch=1` — Activa el desenfoque al abrir/cerrar apps cuando el launcher lo soporta.
* `debug.sf.latch_unsignaled=1` y `debug.sf.enable_gl_backpressure=1` — Mejoran la suavidad de fotogramas en transiciones.

> **Seguridad ante todo:** Este módulo **no** toca `/system`, **no** modifica `ro.product.*` (cámara intacta), **no** escribe `persist.*` en disco y **no** fuerza `skiavk` (Vulkan), evitando cuelgues en GPUs MediaTek. Un reinicio completo sin root temporal limpia todas las propiedades de la RAM.

### Guía de Instalación
1. Descarga `ElKingTech-BlurUI-TempRoot_v1.0.0.zip` desde [**Releases**](https://github.com/Elkin151123/ElKingTech-BlurUI-TempRoot/releases).
2. Instala desde tu gestor → **Módulos** → **Instalar desde almacenamiento**.
3. Realiza un **Soft Reboot** (deja **desactivado** *Start at Boot / Autorun* en tu primera prueba, especialmente en equipos MediaTek / Tecno / Infinix).
4. Entra a **Ajustes → Sistema → Opciones de Desarrollador** y activa **Permitir desenfoques a nivel de ventana** (*Allow window-level blurs*).
5. Puedes usar el botón de acción (**▶**) en la tarjeta del módulo dentro de KernelSU para alternar el desenfoque **ON / OFF** al instante.

> **Nota para MediaTek:** Si tu dispositivo inicia normal pero los paneles siguen sólidos, significa que el controlador gráfico de tu ROM no incluye el pipeline de blur en hardware. Si notas lag o inestabilidad, un reinicio completo forzado limpia la RAM al instante.

### Verificar en Termux / ADB (`su`)
```sh
getprop | grep -E "elkingtech|blur"
```

---

## 🇬🇧 English

A **100% RAM-only, non-destructive** module by **ElKing Tech Solutions** that enables native **window-level background blur** and **SurfaceFlinger UI smoothness** on Android 12–16 devices using **Temporary Root** (**DirtyFrag / DFRoot**, **KernelSU / Next**, **BakaSU**, **SukiSU**, **APatch**, and **Magisk**).

### Runtime RAM Properties (Zero Permanent Edits)
* `ro.surface_flinger.supports_background_blur=1` — Enables hardware window blur composition.
* `ro.sf.blurs_are_expensive=0` — Prevents SurfaceFlinger from throttling blur quality.
* `ro.launcher.blur.appLaunch=1` — Enables app-launch blur when supported by the launcher.
* `debug.sf.latch_unsignaled=1` & `debug.sf.enable_gl_backpressure=1` — Improves transition frame pacing.

> **Safety First:** This module does **not** touch `/system`, does **not** spoof `ro.product.*` (stock camera stays safe), does **not** write `persist.*` flags to disk, and avoids forcing `skiavk` on MediaTek GPUs. A normal full reboot without temp root wipes all changes cleanly.

### Installation Guide
1. Download `ElKingTech-BlurUI-TempRoot_v1.0.0.zip` from [**Releases**](https://github.com/Elkin151123/ElKingTech-BlurUI-TempRoot/releases).
2. Flash via your Root Manager → **Modules** → **Install from storage**.
3. Perform a **Soft Reboot** (keep *Start at Boot / Autorun* **OFF** on your first test, especially on MediaTek / Tecno / Infinix devices).
4. Go to **Settings → System → Developer Options** and toggle on **Allow window-level blurs**.
5. Use the **Action button (▶)** inside KernelSU to toggle blur **ON / OFF** anytime.

> **MediaTek Note:** If your device boots cleanly yet panels remain flat/opaque, your ROM's graphics blobs lack hardware blur support. If any UI lag occurs, a normal reboot restores stock immediately.

### Verify in Termux / ADB (`su`)
```sh
getprop | grep -E "elkingtech|blur"
```

---

## Canal Oficial / Official Channel
* **Telegram:** [t.me/ElKingTechSolutions](https://t.me/ElKingTechSolutions)
