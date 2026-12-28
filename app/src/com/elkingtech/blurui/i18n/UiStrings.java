package com.elkingtech.blurui.i18n;

import java.util.Locale;

/**
 * Tabla centralizada de cadenas i18n (Java 11 puro, O(1) por índice entero).
 *
 * Idiomas soportados (8 + auto):
 *   0 = es, 1 = en, 2 = id (acepta "id" e "in"), 3 = pt-BR,
 *   4 = ru, 5 = zh-CN (zh-TW/HK/Hant -> en), 6 = hi, 7 = ar.
 *
 * Respeta términos fijos de GLOSARIO_I18N.md: Temp Root, LSPosed, Vector, Scope,
 * Liquid Glass, AGSL, KernelSU, SystemUI, WaEnhancer y ElKing Tech Solutions.
 */
public final class UiStrings {
    public static final String LANG_AUTO = "auto";
    public static final String LANG_ES = "es";
    public static final String LANG_EN = "en";
    public static final String LANG_ID = "id";
    public static final String LANG_PT_BR = "pt-BR";
    public static final String LANG_RU = "ru";
    public static final String LANG_ZH_CN = "zh-CN";
    public static final String LANG_HI = "hi";
    public static final String LANG_AR = "ar";

    public static final int IDX_ES = 0;
    public static final int IDX_EN = 1;
    public static final int IDX_ID = 2;
    public static final int IDX_PT_BR = 3;
    public static final int IDX_RU = 4;
    public static final int IDX_ZH_CN = 5;
    public static final int IDX_HI = 6;
    public static final int IDX_AR = 7;
    public static final int LANG_COUNT = 8;

    public static final String[] SUPPORTED_CODES = new String[]{
            LANG_ES, LANG_EN, LANG_ID, LANG_PT_BR, LANG_RU, LANG_ZH_CN, LANG_HI, LANG_AR
    };

    public static final String[] NATIVE_ENDONYMS = new String[]{
            "Español",
            "English",
            "Bahasa Indonesia",
            "Português (Brasil)",
            "Русский",
            "简体中文",
            "हिन्दी",
            "العربية"
    };

    // Claves de idioma (todas las tablas deben tener exactamente KEY_COUNT elementos)
    public static final int K_LANG_DIALOG_TITLE = 0;
    public static final int K_LANG_SYSTEM_AUTO = 1;
    public static final int K_CLOSE = 2;
    public static final int K_CANCEL = 3;
    public static final int K_MASTER_ENABLE = 4;
    public static final int K_DOWNLOAD_UPDATE = 5;
    public static final int K_DOWNLOAD_APK = 6;
    public static final int K_STUDIO_TITLE = 7;
    public static final int K_DRAG_HINT = 8;
    public static final int K_STYLE_NEUTRAL = 9;
    public static final int K_STYLE_CLEAR = 10;
    public static final int K_STYLE_CLEAR_FULL = 11;
    public static final int K_ROUTE_LABEL = 12;
    public static final int K_ROUTE_AUTO = 13;
    public static final int K_ROUTE_A = 14;
    public static final int K_ROUTE_B = 15;
    public static final int K_PREVIEW_DIALOG_BTN = 16;
    public static final int K_SYSTEM_STATUS = 17;
    public static final int K_SCOPE_HINT = 18;
    public static final int K_STATUS_XPOSED_OK = 19;
    public static final int K_STATUS_XPOSED_OFF = 20;
    public static final int K_STATUS_HW_BLUR_AGSL = 21;
    public static final int K_STATUS_HW_BLUR_ONLY = 22;
    public static final int K_STATUS_GPU_AGSL = 23;
    public static final int K_STATUS_GPU_ONLY = 24;
    public static final int K_DETECTED_OS = 25;
    public static final int K_SURFACES_CC_TITLE = 26;
    public static final int K_QS_TILES_T = 27;
    public static final int K_QS_TILES_S = 28;
    public static final int K_QS_SLIDERS_T = 29;
    public static final int K_QS_SLIDERS_S = 30;
    public static final int K_QS_MEDIA_T = 31;
    public static final int K_QS_MEDIA_S = 32;
    public static final int K_IOS_MULTIPAGE_T = 33;
    public static final int K_IOS_MULTIPAGE_S = 34;
    public static final int K_IOS_EXPANDED_T = 35;
    public static final int K_IOS_EXPANDED_S = 36;
    public static final int K_SURFACES_SYS_TITLE = 37;
    public static final int K_VOLUME_T = 38;
    public static final int K_VOLUME_S = 39;
    public static final int K_NOTIF_T = 40;
    public static final int K_NOTIF_S = 41;
    public static final int K_CLEAR_BG_T = 42;
    public static final int K_CLEAR_BG_S = 43;
    public static final int K_DIALOG_BLUR_T = 44;
    public static final int K_DIALOG_BLUR_S = 45;
    public static final int K_UNLOCK_API_T = 46;
    public static final int K_UNLOCK_API_S = 47;
    public static final int K_OPTICS_TITLE = 48;
    public static final int K_SLIDER_BLUR = 49;
    public static final int K_SLIDER_REFRACT = 50;
    public static final int K_SLIDER_REFLECT = 51;
    public static final int K_SLIDER_RIM = 52;
    public static final int K_SLIDER_SHADOW = 53;
    public static final int K_BUDGET_REDUCED = 54;
    public static final int K_THERMAL_SEVERE = 55;
    public static final int K_THERMAL_MODERATE = 56;
    public static final int K_THERMAL_OPTIMAL = 57;
    public static final int K_THERMAL_DESC_HIGH = 58;
    public static final int K_THERMAL_DESC_MOD = 59;
    public static final int K_THERMAL_DESC_OPT = 60;
    public static final int K_SENSOR_ACTIVE = 61;
    public static final int K_SENSOR_PAUSED = 62;
    public static final int K_SYS_ROOT_TITLE = 63;
    public static final int K_RESTART_SYSUI = 64;
    public static final int K_RESET_DEFAULTS = 65;
    public static final int K_DEFAULTS_RESTORED = 66;
    public static final int K_LIVE_TIP = 67;
    public static final int K_SUPPORT_TITLE = 68;
    public static final int K_CHECK_UPDATES = 69;
    public static final int K_REPORT_BUG = 70;
    public static final int K_TELEGRAM_CHANNEL = 71;
    public static final int K_DONATE = 72;
    public static final int K_BANNER_TITLE = 73;
    public static final int K_BANNER_SUB = 74;
    public static final int K_BANNER_CTA = 75;
    public static final int K_UPD_CHECKING = 76;
    public static final int K_UPD_ERROR = 77;
    public static final int K_UPD_AVAILABLE = 78;
    public static final int K_UPD_NOTES_FALLBACK = 79;
    public static final int K_UPD_LATEST = 80;
    public static final int K_UPD_DLG_TITLE = 81;
    public static final int K_UPD_DLG_FALLBACK = 82;
    public static final int K_PREVIEW_DLG_BODY = 83;
    public static final int K_RESTARTING_SYSUI = 84;
    public static final int K_ROOT_DENIED = 85;
    public static final int K_BUG_TITLE = 86;
    public static final int K_BUG_DESC = 87;
    public static final int K_BUG_HINT = 88;
    public static final int K_BUG_COLLECT_BTN = 89;
    public static final int K_BUG_COLLECTING = 90;
    public static final int K_GH_CREATED = 91;
    public static final int K_GH_SUBMITTED = 92;
    public static final int K_GH_COPIED = 93;
    public static final int K_GH_NO_BROWSER = 94;
    public static final int K_SB_CARD_TITLE = 95;
    public static final int K_SB_CARD_SUB = 96;
    public static final int K_SB_ENABLE_T = 97;
    public static final int K_SB_ENABLE_S = 98;
    public static final int K_SB_STYLE_LABEL = 99;
    public static final int K_SB_SIGNAL_T = 100;
    public static final int K_SB_SIGNAL_S = 101;
    public static final int K_SB_WIFI_T = 102;
    public static final int K_SB_WIFI_S = 103;
    public static final int K_SB_BATTERY_T = 104;
    public static final int K_SB_BATTERY_S = 105;
    public static final int K_SB_PRESET_LABEL = 106;
    public static final int K_SB_PRESET_IOS = 107;
    public static final int K_SB_PRESET_HYBRID = 108;
    public static final int K_SB_PRESET_CUSTOM = 109;
    public static final int K_SB_BAT_PCT_LABEL = 110;
    public static final int K_SB_BAT_PCT_NONE = 111;
    public static final int K_SB_BAT_PCT_INSIDE = 112;
    public static final int K_SB_BAT_PCT_SIDE = 113;
    public static final int K_SB_BT_LABEL = 114;
    public static final int K_SB_BT_NATIVE = 115;
    public static final int K_SB_BT_HIDDEN = 116;
    public static final int K_SB_BT_CONNECTED = 117;
    public static final int K_SB_HIDE_SPEED_T = 118;
    public static final int K_SB_HIDE_SPEED_S = 119;
    public static final int K_SB_NOTIF_LABEL = 120;
    public static final int K_SB_NOTIF_NATIVE = 121;
    public static final int K_SB_NOTIF_HIDDEN = 122;
    public static final int K_SB_NOTIF_MAX3 = 123;
    public static final int K_SB_CLOCK_T = 124;
    public static final int K_SB_CLOCK_S = 125;
    public static final int K_SB_CLOCK_SIZE = 126;
    public static final int K_SB_CLOCK_SPACING = 127;
    public static final int K_SB_CLOCK_WEIGHT = 128;
    public static final int K_SB_RESET_LOCAL = 129;
    public static final int K_SB_RESET_LOCAL_DONE = 130;
    public static final int K_SB_RESET_CLOCK = 131;
    public static final int K_SB_SEC_ICONS_LABEL = 132;
    public static final int K_SB_SLOT_ALARM = 133;
    public static final int K_SB_SLOT_SILENT = 134;
    public static final int K_SB_SLOT_DND = 135;
    public static final int K_SB_SLOT_LOCATION = 136;
    public static final int K_SB_SLOT_VPN = 137;
    public static final int K_SB_SLOT_NFC = 138;
    public static final int K_SB_SLOT_HOTSPOT = 139;
    public static final int K_SB_SLOT_OTHER = 140;
    public static final int K_SB_HIDE_MOB_TYPE_T = 141;
    public static final int K_SB_HIDE_MOB_TYPE_S = 142;
    public static final int K_SB_HIDE_IO_T = 143;
    public static final int K_SB_HIDE_IO_S = 144;
    public static final int K_SB_PRIVACY_DOT_T = 145;
    public static final int K_SB_PRIVACY_DOT_S = 146;
    public static final int K_SB_LAYOUT_LABEL = 147;
    public static final int K_SB_SIDE_PAD = 148;
    public static final int K_SB_ICON_SCALE = 149;
    public static final int K_SB_RESET_LAYOUT = 150;
    public static final int K_CLEAR_BG_PREVIEW_TITLE = 151;
    public static final int K_CLEAR_BG_BLUR_SLIDER = 152;
    public static final int K_CLEAR_BG_DIM_SLIDER = 153;
    public static final int K_CLEAR_BG_RESET = 154;
    public static final int K_CLEAR_BG_MOCK_QS = 155;
    public static final int K_CLEAR_BG_MOCK_NOTIF_T = 156;
    public static final int K_CLEAR_BG_MOCK_NOTIF_S = 157;
    public static final int K_NOTIF_OPACITY_SLIDER = 158;
    public static final int K_NOTIF_OPACITY_RESET = 159;
    public static final int KEY_COUNT = 160;

    private static final String[][] TABLE = new String[LANG_COUNT][];

    static {
        // 0: Español (es)
        TABLE[IDX_ES] = new String[]{
                "Idioma",
                "Sistema / Auto",
                "CERRAR",
                "Cancelar",
                "Activar ElKing BlurUI",
                "DESCARGAR ACTUALIZACIÓN",
                "DESCARGAR APK",
                "ESTUDIO EN VIVO LIQUID GLASS",
                "Arrastra la píldora de cristal para probar refracción y desenfoque en vivo",
                "Neutro",
                "Transp.",
                "Transparente",
                "RUTA GRÁFICA AGSL (Auto: Directa API 33–35 • RenderNode API 36+)",
                "Auto (Rec.)",
                "Ruta A",
                "Ruta B",
                "PROBAR DIÁLOGO LIQUID GLASS",
                "ESTADO DEL SISTEMA",
                "Scope LSPosed / Vector: SystemUI (com.android.systemui) + Launcher + apps.",
                "● LSPosed / Vector Activo (XSharedPreferences listo)",
                "● Activa ElKing BlurUI en LSPosed / Vector",
                "✔ Blur nativo + GPU RenderEffect + AGSL activos",
                "✔ Blur nativo + GPU RenderEffect activos",
                "✔ RenderEffect GPU + Refracción AGSL activos (Android 13–16)",
                "✔ RenderEffect GPU activo (Android 13–16)",
                "Sistema detectado: ",
                "CENTRO DE CONTROL Y QS",
                "Tiles y Tarjetas",
                "Brillo especular, refracción y borde cristal en tiles QS",
                "Sliders de Brillo y Volumen",
                "Borde luminoso y reflejo de vidrio en barras verticales",
                "Reproductor Multimedia",
                "Aplica estilo Liquid Glass a la tarjeta de reproducción",
                "Centro de Control iOS Multi-Página",
                "Desliza o usa la barra lateral para Música y Modos",
                "Menús expandidos (Pulsación larga iOS)",
                "Mantén pulsado Brillo, Volumen o Linterna para abrir su modal",
                "VOLUMEN, NOTIFICACIONES Y APPS",
                "Panel de Volumen Flotante",
                "Cápsula translúcida y blur dinámico al subir/bajar volumen",
                "Tarjetas de Notificaciones",
                "Notificaciones translúcidas Liquid Glass sobre el fondo difuminado",
                "Fondo claro en Panel y Notificaciones",
                "Mantiene nítido el fondo detrás del panel (ideal en Transparente)",
                "Diálogos y Popups en Apps (RenderEffect)",
                "Desenfoque detrás de diálogos compatible con MediaTek/Transsion",
                "Desbloquear API Blur (AOSP / Apps)",
                "Habilita BlurUtils e isCrossWindowBlurEnabled() en el Scope",
                "PARÁMETROS ÓPTICOS",
                "Desenfoque (Blur)",
                "Refracción óptica",
                "Reflexión especular",
                "Borde cristal (Rim)",
                "Sombra y contraste",
                "Reducido",
                "SEVERO",
                "MODERADO",
                "ÓPTIMO",
                "Carga térmica alta • Blur %s • %d%% • %s",
                "Carga térmica media • Blur %s • %d%% • %s",
                "Solo lectura • Blur %s • %d%% • %s • Sensor %s",
                "activo",
                "en pausa",
                "ROOT Y SYSTEMUI",
                "Reiniciar SystemUI (Root)",
                "Restablecer predeterminados",
                "Valores predeterminados restablecidos",
                "Los ajustes se aplican en tiempo real (~2s). Si acabas de instalar una actualización o cambiar el fondo del panel, usa «Reiniciar SystemUI (Root)».",
                "SOPORTE ELKING TECH SOLUTIONS",
                "Buscar actualizaciones",
                "Reportar Bug",
                "Canal Telegram",
                "☕ Donar",
                "¿Necesitas soporte o tienes algún proyecto en mente?",
                "Apps a medida • Módulos Android • Desbrick remoto AMT",
                "ESCRÍBENOS ›",
                "Buscando actualizaciones en GitHub...",
                "Sin conexión o límite de GitHub (%s)",
                "Nueva actualización disponible: %s%s",
                "Toca abajo para descargar el APK más reciente desde GitHub.",
                "Tienes la última versión (v%s)",
                "Actualización disponible • %s",
                "Hay una nueva versión disponible en GitHub Releases.",
                "Vista previa óptica (Blur: %dpx • Refracción: %d%% • Rim: %d%%).\nObserva el desenfoque GPU detrás de este diálogo Liquid Glass.",
                "Reiniciando SystemUI...",
                "Permiso Root no concedido en KernelSU Next / Magisk. Recarga SystemUI desde Vector.",
                "Reportar Bug • Diagnóstico Técnico",
                "Se recopilarán datos del dispositivo (API, ROM, HWUI/EGL) y logs filtrados de ElKingDiag/LSPosed sin información personal.",
                "Opcional: describe qué superficie falló (Panel, Volumen, Notifs, Estudio)...",
                "Generar y Reportar",
                "Recopilando diagnóstico técnico...",
                "Reporte enviado a GitHub: %s",
                "Reporte enviado automáticamente a GitHub Issues.",
                "Reporte técnico copiado al portapapeles. Abriendo GitHub Issues...",
                "No se pudo abrir el navegador; el reporte quedó en tu portapapeles.",
                "BARRA DE ESTADO iOS",
                "Iconos iOS 26 / iOS 27 (opcional, requiere reiniciar SystemUI)",
                "Activar barra de estado iOS",
                "Al activar o desactivar, pulsa «Reiniciar SystemUI (Root)»",
                "Estilo de iconos",
                "Señal celular iOS",
                "Barras rediseñadas (soporta Dual SIM y avión)",
                "Icono Wi-Fi iOS",
                "Arcos iOS con indicador de sin internet",
                "Batería iOS",
                "Cápsula dinámica, carga, ahorro y porcentaje",
                "Preset rápido",
                "iOS Puro",
                "Híbrido",
                "Personal.",
                "Porcentaje en batería iOS 26",
                "Sin %",
                "Dentro",
                "Al lado",
                "Icono Bluetooth",
                "Nativo",
                "Oculto",
                "Conect.",
                "Ocultar velocidad de red",
                "Oculta KB/S arriba (sigue visible en QS)",
                "Notificaciones (barra colapsada)",
                "Nativas",
                "Ocultas",
                "Máx. 3",
                "Reloj estilo iOS",
                "Tamaño, tnum y espaciado (SF Pro estática ignora peso)",
                "Tamaño del reloj",
                "Espaciado de letras (x0.01)",
                "Peso del reloj",
                "Restablecer barra de estado",
                "Barra de estado restablecida (sin reiniciar SystemUI)",
                "Restablecer solo reloj",
                "Ocultar iconos secundarios",
                "Alarma",
                "Silencio",
                "No molestar",
                "Ubicación",
                "VPN",
                "NFC",
                "Hotspot",
                "Ahorro/Giro",
                "Ocultar 4G/5G y VoLTE",
                "Solo en barra superior (conserva operador en QS)",
                "Ocultar flechas de actividad",
                "Quita las flechitas de subida/bajada en señal y Wi-Fi",
                "Punto de privacidad iOS",
                "Convierte el chip de cámara/micrófono en puntos discretos",
                "Geometría de barra y bloqueo",
                "Margen lateral",
                "Escala de iconos",
                "Restablecer geometría",
                "Vista previa de fondo claro",
                "Desenfoque del fondo",
                "Oscurecimiento (velo)",
                "Restablecer fondo claro",
                "Control",
                "ElKing BlurUI",
                "Notificación sobre fondo claro",
                "Opacidad de notificaciones",
                "Restablecer notificaciones"
        };

        // 1: English (en)
        TABLE[IDX_EN] = new String[]{
                "Language",
                "System / Auto",
                "CLOSE",
                "Cancel",
                "Enable ElKing BlurUI",
                "DOWNLOAD UPDATE",
                "DOWNLOAD APK",
                "LIVE LIQUID GLASS STUDIO",
                "Drag the glass lens to test live refraction & blur",
                "Neutral",
                "Clear",
                "Transparent",
                "AGSL GRAPHICS ROUTE (Auto: Direct API 33–35 • RenderNode API 36+)",
                "Auto (Rec.)",
                "Route A",
                "Route B",
                "PREVIEW LIQUID GLASS DIALOG",
                "SYSTEM STATUS",
                "LSPosed / Vector Scope: SystemUI (com.android.systemui) + Launcher + apps.",
                "● LSPosed / Vector Active (XSharedPreferences ready)",
                "● Enable ElKing BlurUI inside LSPosed / Vector",
                "✔ Native blur + GPU RenderEffect + AGSL active",
                "✔ Native blur + GPU RenderEffect active",
                "✔ GPU RenderEffect + AGSL Refraction active (Android 13–16)",
                "✔ GPU RenderEffect active (Android 13–16)",
                "Detected OS: ",
                "CONTROL CENTER & QS",
                "Tiles & Cards",
                "Specular sheen, refraction & glass rim on QS tiles",
                "Brightness & Volume Sliders",
                "Luminous glass rim & specular highlight on vertical sliders",
                "Media Player",
                "Applies Liquid Glass surface styling to media card",
                "iOS Multi-Page Control Center",
                "Swipe or use the side rail for Music & Connectivity Modes",
                "Expanded Menus (iOS Long-Press)",
                "Long-press Brightness, Volume, or Flashlight for expanded modal",
                "VOLUME, NOTIFICATIONS & APPS",
                "Floating Volume Capsule",
                "Translucent glass pill & dynamic blur on volume panel",
                "Notification Cards",
                "Translucent Liquid Glass notification cards over shade blur",
                "Clear Panel & Notifications Backdrop",
                "Keep wallpaper sharp behind panel (ideal for Clear mode; off = blurred)",
                "App Dialogs & Popups (GPU RenderEffect)",
                "Dialog backdrop blur compatible with MediaTek/Transsion",
                "Unlock Blur API (AOSP / Apps)",
                "Enables BlurUtils & isCrossWindowBlurEnabled() in Scope",
                "OPTICAL PARAMETERS",
                "Blur Radius",
                "Optical Refraction",
                "Specular Reflection",
                "Crystal Rim Border",
                "Shadow & Depth Tint",
                "Reduced",
                "SEVERE",
                "MODERATE",
                "OPTIMAL",
                "High thermal load • Blur %s • %d%% • %s",
                "Moderate thermal load • Blur %s • %d%% • %s",
                "Read-only • Blur %s • %d%% • %s • Sensor %s",
                "active",
                "paused",
                "ROOT & SYSTEMUI",
                "Restart SystemUI (Root)",
                "Reset to Defaults",
                "Defaults restored",
                "Style changes apply dynamically (~2s). After updating the module or toggling the panel backdrop, tap \"Restart SystemUI (Root)\".",
                "ELKING TECH SOLUTIONS SUPPORT",
                "Check for Updates",
                "Report Bug",
                "Telegram Channel",
                "☕ Donate",
                "Need support or have a project in mind?",
                "Custom Apps • Android Modules • Remote AMT Unbrick",
                "CONTACT US ›",
                "Checking GitHub for updates...",
                "Offline or GitHub rate limit (%s)",
                "New update available: %s%s",
                "Tap below to download the latest APK from GitHub.",
                "You are on the latest version (v%s)",
                "Update available • %s",
                "A new release is available on GitHub Releases.",
                "Optical preview (Blur: %dpx • Refraction: %d%% • Rim: %d%%).\nNotice the smooth GPU blur behind this Liquid Glass dialog.",
                "Restarting SystemUI...",
                "Root permission denied in KernelSU Next / Magisk. Grant Superuser or reload SystemUI from Vector.",
                "Report Bug • Technical Diagnostics",
                "Device metadata (API, ROM, HWUI/EGL) and filtered ElKingDiag/LSPosed logs will be collected with personal data redacted.",
                "Optional: describe what failed (Control Center, Volume, Notifs, Studio)...",
                "Collect & Report",
                "Collecting diagnostic report...",
                "Issue created on GitHub: %s",
                "Bug report submitted to GitHub Issues.",
                "Technical report copied to clipboard. Opening GitHub Issues...",
                "Could not open browser; report stays in your clipboard.",
                "iOS STATUS BAR",
                "iOS 26 / iOS 27 icons (optional, requires SystemUI restart)",
                "Enable iOS Status Bar",
                "After enabling or disabling, tap \"Restart SystemUI (Root)\"",
                "Icon style",
                "iOS Cellular Signal",
                "Redesigned signal bars (Dual SIM & airplane support)",
                "iOS Wi-Fi Icon",
                "iOS arcs with no-internet indicator",
                "iOS Battery",
                "Dynamic capsule, charging, saver & percentage",
                "Quick preset",
                "Pure iOS",
                "Hybrid",
                "Custom",
                "iOS 26 battery percentage",
                "No %",
                "Inside",
                "Side",
                "Bluetooth icon",
                "Native",
                "Hidden",
                "Conn.",
                "Hide network speed",
                "Hides KB/S on top bar only (keeps QS)",
                "Notifications (collapsed bar)",
                "Native",
                "Hidden",
                "Max 3",
                "iOS-style clock",
                "Size, tnum & spacing (static SF Pro ignores weight)",
                "Clock size",
                "Letter spacing (x0.01)",
                "Clock weight",
                "Reset Status Bar",
                "Status bar settings reset (no SystemUI restart)",
                "Reset clock only",
                "Hide secondary icons",
                "Alarm",
                "Silent",
                "DND",
                "Location",
                "VPN",
                "NFC",
                "Hotspot",
                "Saver/Rot.",
                "Hide 4G/5G & VoLTE",
                "Top bar only (keeps carrier name in QS)",
                "Hide activity arrows",
                "Removes upload/download arrows on signal and Wi-Fi",
                "iOS privacy dot",
                "Turns the camera/mic chip into compact colored dots",
                "Status bar & lockscreen geometry",
                "Side margin",
                "Icon scale",
                "Reset geometry",
                "Clear backdrop preview",
                "Backdrop blur",
                "Backdrop dim",
                "Reset clear backdrop",
                "Control",
                "ElKing BlurUI",
                "Notification on clear backdrop",
                "Notification opacity",
                "Reset notifications"
        };

        // 2: Bahasa Indonesia (id / in)
        TABLE[IDX_ID] = new String[]{
                "Bahasa",
                "Sistem / Otomatis",
                "TUTUP",
                "Batal",
                "Aktifkan ElKing BlurUI",
                "UNDUH PEMBARUAN",
                "UNDUH APK",
                "STUDIO LANGSUNG LIQUID GLASS",
                "Geser lensa kaca untuk menguji refraksi & blur langsung",
                "Netral",
                "Bening",
                "Transparan",
                "RUTE GRAFIS AGSL (Otomatis: Langsung API 33–35 • RenderNode API 36+)",
                "Otomatis",
                "Rute A",
                "Rute B",
                "PRATINJAU DIALOG LIQUID GLASS",
                "STATUS SISTEM",
                "Scope LSPosed / Vector: SystemUI (com.android.systemui) + Launcher + aplikasi.",
                "● LSPosed / Vector Aktif (XSharedPreferences siap)",
                "● Aktifkan ElKing BlurUI di dalam LSPosed / Vector",
                "✔ Blur asli + GPU RenderEffect + AGSL aktif",
                "✔ Blur asli + GPU RenderEffect aktif",
                "✔ RenderEffect GPU + Refraksi AGSL aktif (Android 13–16)",
                "✔ RenderEffect GPU aktif (Android 13–16)",
                "OS terdeteksi: ",
                "PUSAT KONTROL & QS",
                "Tile & Kartu",
                "Kilau spekular, refraksi & tepi kaca pada tile QS",
                "Slider Kecerahan & Volume",
                "Tepi kaca bercahaya pada slider vertikal",
                "Pemutar Media",
                "Terapkan gaya Liquid Glass pada kartu pemutar media",
                "Pusat Kontrol iOS Multi-Halaman",
                "Geser atau gunakan bilah samping untuk Musik & Mode",
                "Menu Diperluas (Tekan Lama iOS)",
                "Tekan lama Kecerahan, Volume, atau Senter untuk membuka modal",
                "VOLUME, NOTIFIKASI & APLIKASI",
                "Kapsul Volume Mengambang",
                "Kapsul kaca transparan & blur dinamis pada panel volume",
                "Kartu Notifikasi",
                "Kartu notifikasi Liquid Glass transparan di atas blur panel",
                "Latar Panel & Notifikasi Jernih",
                "Jaga wallpaper tetap tajam di belakang panel (cocok untuk Bening)",
                "Dialog & Popup Aplikasi (RenderEffect)",
                "Blur latar dialog kompatibel dengan MediaTek/Transsion",
                "Buka API Blur (AOSP / Aplikasi)",
                "Aktifkan BlurUtils & isCrossWindowBlurEnabled() di Scope",
                "PARAMETER OPTIK",
                "Radius Blur",
                "Refraksi Optik",
                "Refleksi Spekular",
                "Tepi Kristal (Rim)",
                "Bayangan & Kontras",
                "Terbatas",
                "BERAT",
                "SEDANG",
                "OPTIMAL",
                "Beban termal tinggi • Blur %s • %d%% • %s",
                "Beban termal sedang • Blur %s • %d%% • %s",
                "Hanya baca • Blur %s • %d%% • %s • Sensor %s",
                "aktif",
                "jeda",
                "ROOT & SYSTEMUI",
                "Mulai ulang SystemUI (Root)",
                "Reset ke Default",
                "Pengaturan default dipulihkan",
                "Perubahan gaya diterapkan otomatis (~2d). Setelah memperbarui modul atau mengubah latar panel, tekan \"Mulai ulang SystemUI (Root)\".",
                "DUKUNGAN ELKING TECH SOLUTIONS",
                "Periksa Pembaruan",
                "Laporkan Bug",
                "Kanal Telegram",
                "☕ Donasi",
                "Butuh dukungan atau punya ide proyek?",
                "Aplikasi Kustom • Modul Android • Unbrick AMT Jarak Jauh",
                "HUBUNGI KAMI ›",
                "Memeriksa pembaruan di GitHub...",
                "Luring atau batas permintaan GitHub (%s)",
                "Pembaruan baru tersedia: %s%s",
                "Ketuk di bawah untuk mengunduh APK terbaru dari GitHub.",
                "Anda sudah memakai versi terbaru (v%s)",
                "Pembaruan tersedia • %s",
                "Rilis baru tersedia di GitHub Releases.",
                "Pratinjau optik (Blur: %dpx • Refraksi: %d%% • Rim: %d%%).\nPerhatikan blur GPU halus di belakang dialog Liquid Glass ini.",
                "Memulai ulang SystemUI...",
                "Izin Root ditolak di KernelSU Next / Magisk. Muat ulang SystemUI dari Vector.",
                "Laporkan Bug • Diagnostik Teknis",
                "Metadata perangkat (API, ROM, HWUI/EGL) dan log ElKingDiag/LSPosed tersaring akan dikumpulkan tanpa data pribadi.",
                "Opsional: jelaskan bagian yang bermasalah (Panel, Volume, Notif, Studio)...",
                "Kumpulkan & Laporkan",
                "Mengumpulkan laporan diagnostik...",
                "Laporan dikirim ke GitHub: %s",
                "Laporan bug dikirim ke GitHub Issues.",
                "Laporan teknis disalin ke papan klip. Membuka GitHub Issues...",
                "Tidak dapat membuka peramban; laporan tetap di papan klip.",
                "BILAH STATUS iOS",
                "Ikon iOS 26 / iOS 27 (opsional, perlu mulai ulang SystemUI)",
                "Aktifkan bilah status iOS",
                "Setelah aktif/nonaktif, tekan \"Mulai ulang SystemUI (Root)\"",
                "Gaya ikon",
                "Sinyal seluler iOS",
                "Batang sinyal baru (Dual SIM & mode pesawat)",
                "Ikon Wi-Fi iOS",
                "Lengkungan iOS dengan indikator tanpa internet",
                "Baterai iOS",
                "Kapsul dinamis, pengisian, hemat daya & persentase",
                "Preset cepat",
                "iOS Murni",
                "Hibrida",
                "Kustom",
                "Persentase baterai iOS 26",
                "Tanpa %",
                "Dalam",
                "Samping",
                "Ikon Bluetooth",
                "Asli",
                "Sembunyi",
                "Terhub.",
                "Sembunyikan kecepatan jaringan",
                "Sembunyikan KB/S hanya di bilah atas",
                "Notifikasi (bilah terlipat)",
                "Asli",
                "Sembunyi",
                "Maks 3",
                "Jam gaya iOS",
                "Ukuran, tnum & spasi (SF Pro statis abaikan tebal)",
                "Ukuran jam",
                "Spasi huruf (x0.01)",
                "Ketebalan jam",
                "Reset Bilah Status",
                "Bilah status direset (tanpa mulai ulang SystemUI)",
                "Reset jam saja",
                "Sembunyikan ikon sekunder",
                "Alarm",
                "Senyap",
                "DND",
                "Lokasi",
                "VPN",
                "NFC",
                "Hotspot",
                "Hemat/Rot.",
                "Sembunyikan 4G/5G & VoLTE",
                "Hanya bilah atas (nama operator tetap di QS)",
                "Sembunyikan panah aktivitas",
                "Hapus panah naik/turun pada sinyal dan Wi-Fi",
                "Titik privasi iOS",
                "Ubah chip kamera/mikrofon menjadi titik kecil",
                "Geometri bilah & layar kunci",
                "Margin samping",
                "Skala ikon",
                "Reset geometri",
                "Pratinjau latar jernih",
                "Blur latar",
                "Gelap latar (veil)",
                "Reset latar jernih",
                "Kontrol",
                "ElKing BlurUI",
                "Notifikasi di latar jernih",
                "Opasitas notifikasi",
                "Reset notifikasi"
        };

        // 3: Português (Brasil) (pt-BR)
        TABLE[IDX_PT_BR] = new String[]{
                "Idioma",
                "Sistema / Auto",
                "FECHAR",
                "Cancelar",
                "Ativar ElKing BlurUI",
                "BAIXAR ATUALIZAÇÃO",
                "BAIXAR APK",
                "ESTÚDIO AO VIVO LIQUID GLASS",
                "Arraste a lente de vidro para testar refração e desfoque ao vivo",
                "Neutro",
                "Transp.",
                "Transparente",
                "ROTA GRÁFICA AGSL (Auto: Direta API 33–35 • RenderNode API 36+)",
                "Auto (Rec.)",
                "Rota A",
                "Rota B",
                "TESTAR DIÁLOGO LIQUID GLASS",
                "STATUS DO SISTEMA",
                "Scope LSPosed / Vector: SystemUI (com.android.systemui) + Launcher + apps.",
                "● LSPosed / Vector Ativo (XSharedPreferences pronto)",
                "● Ative o ElKing BlurUI no LSPosed / Vector",
                "✔ Blur nativo + GPU RenderEffect + AGSL ativos",
                "✔ Blur nativo + GPU RenderEffect ativos",
                "✔ RenderEffect GPU + Refração AGSL ativos (Android 13–16)",
                "✔ RenderEffect GPU ativo (Android 13–16)",
                "Sistema detectado: ",
                "CENTRAL DE CONTROLE E QS",
                "Tiles e Cartões",
                "Brilho especular, refração e borda cristal nos tiles QS",
                "Controles de Brilho e Volume",
                "Borda luminosa e reflexo de vidro nas barras verticais",
                "Reprodutor de Mídia",
                "Aplica o estilo Liquid Glass ao cartão de mídia",
                "Central iOS Multi-Página",
                "Deslize ou use a barra lateral para Música e Modos",
                "Menus expandidos (Toque longo iOS)",
                "Segure Brilho, Volume ou Lanterna para abrir o modal",
                "VOLUME, NOTIFICAÇÕES E APPS",
                "Cápsula de Volume Flutuante",
                "Cápsula translúcida e blur dinâmico no painel de volume",
                "Cartões de Notificações",
                "Notificações Liquid Glass translúcidas sobre o desfoque",
                "Fundo nítido no Painel e Notificações",
                "Mantém o papel de parede nítido atrás do painel (ideal em Transp.)",
                "Diálogos e Popups em Apps (RenderEffect)",
                "Desfoque atrás de diálogos compatível com MediaTek/Transsion",
                "Desbloquear API Blur (AOSP / Apps)",
                "Ativa BlurUtils e isCrossWindowBlurEnabled() no Scope",
                "PARÂMETROS ÓPTICOS",
                "Raio de Desfoque",
                "Refração óptica",
                "Reflexo especular",
                "Borda cristal (Rim)",
                "Sombra e contraste",
                "Reduzido",
                "SEVERO",
                "MODERADO",
                "ÓTIMO",
                "Carga térmica alta • Blur %s • %d%% • %s",
                "Carga térmica média • Blur %s • %d%% • %s",
                "Somente leitura • Blur %s • %d%% • %s • Sensor %s",
                "ativo",
                "pausado",
                "ROOT E SYSTEMUI",
                "Reiniciar SystemUI (Root)",
                "Restaurar padrões",
                "Padrões restaurados",
                "As alterações são aplicadas em tempo real (~2s). Após atualizar o módulo ou mudar o fundo do painel, toque em \"Reiniciar SystemUI (Root)\".",
                "SUPORTE ELKING TECH SOLUTIONS",
                "Verificar atualizações",
                "Reportar Bug",
                "Canal do Telegram",
                "☕ Doar",
                "Precisa de suporte ou tem um projeto em mente?",
                "Apps sob medida • Módulos Android • Unbrick remoto AMT",
                "FALE CONOSCO ›",
                "Verificando atualizações no GitHub...",
                "Sem conexão ou limite do GitHub (%s)",
                "Nova atualização disponível: %s%s",
                "Toque abaixo para baixar o APK mais recente no GitHub.",
                "Você já está na versão mais recente (v%s)",
                "Atualização disponível • %s",
                "Uma nova versão está disponível no GitHub Releases.",
                "Prévia óptica (Blur: %dpx • Refração: %d%% • Rim: %d%%).\nObserve o desfoque GPU suave atrás deste diálogo Liquid Glass.",
                "Reiniciando SystemUI...",
                "Permissão Root negada no KernelSU Next / Magisk. Recarregue o SystemUI pelo Vector.",
                "Reportar Bug • Diagnóstico Técnico",
                "Serão coletados dados do dispositivo (API, ROM, HWUI/EGL) e logs filtrados de ElKingDiag/LSPosed sem dados pessoais.",
                "Opcional: descreva o que falhou (Painel, Volume, Notifs, Estúdio)...",
                "Coletar e Reportar",
                "Coletando diagnóstico técnico...",
                "Relatório enviado ao GitHub: %s",
                "Relatório enviado automaticamente para GitHub Issues.",
                "Relatório técnico copiado. Abrindo GitHub Issues...",
                "Não foi possível abrir o navegador; o relatório ficou na área de transferência.",
                "BARRA DE STATUS iOS",
                "Ícones iOS 26 / iOS 27 (opcional, requer reiniciar SystemUI)",
                "Ativar barra de status iOS",
                "Ao ativar ou desativar, toque em \"Reiniciar SystemUI (Root)\"",
                "Estilo dos ícones",
                "Sinal celular iOS",
                "Barras redesenhadas (Dual SIM e modo avião)",
                "Ícone Wi-Fi iOS",
                "Arcos iOS com indicador sem internet",
                "Bateria iOS",
                "Cápsula dinâmica, carga, economia e porcentagem",
                "Preset rápido",
                "iOS Puro",
                "Híbrido",
                "Custom.",
                "Porcentagem na bateria iOS 26",
                "Sem %",
                "Dentro",
                "Ao lado",
                "Ícone Bluetooth",
                "Nativo",
                "Oculto",
                "Conect.",
                "Ocultar velocidade de rede",
                "Oculta KB/S apenas na barra superior",
                "Notificações (barra recolhida)",
                "Nativas",
                "Ocultas",
                "Máx. 3",
                "Relógio estilo iOS",
                "Tamanho, tnum e espaço (SF Pro estática ignora peso)",
                "Tamanho do relógio",
                "Espaçamento (x0.01)",
                "Peso do relógio",
                "Restaurar barra de status",
                "Barra de status restaurada (sem reiniciar SystemUI)",
                "Restaurar só relógio",
                "Ocultar ícones secundários",
                "Alarme",
                "Silêncio",
                "Não pert.",
                "Local",
                "VPN",
                "NFC",
                "Hotspot",
                "Econ./Rot.",
                "Ocultar 4G/5G e VoLTE",
                "Apenas barra superior (mantém operadora no QS)",
                "Ocultar setas de atividade",
                "Remove setas de dados no sinal e Wi-Fi",
                "Ponto de privacidade iOS",
                "Transforma o chip de câmera/mic em pontos compactos",
                "Geometria da barra e bloqueio",
                "Margem lateral",
                "Escala de ícones",
                "Restaurar geometria",
                "Prévia do fundo claro",
                "Desfoque do fundo",
                "Escurecimento (véu)",
                "Restaurar fundo claro",
                "Controle",
                "ElKing BlurUI",
                "Notificação no fundo claro",
                "Opacidade das notificações",
                "Redefinir notificações"
        };

        // 4: Русский (ru)
        TABLE[IDX_RU] = new String[]{
                "Язык",
                "Система / Авто",
                "ЗАКРЫТЬ",
                "Отмена",
                "Включить ElKing BlurUI",
                "СКАЧАТЬ ОБНОВЛЕНИЕ",
                "СКАЧАТЬ APK",
                "ЖИВАЯ СТУДИЯ LIQUID GLASS",
                "Перетаскивайте линзу, чтобы проверить преломление и размытие",
                "Нейтр.",
                "Прозр.",
                "Прозрачный",
                "ГРАФИЧЕСКИЙ ПУТЬ AGSL (Авто: Direct API 33–35 • RenderNode API 36+)",
                "Авто (рек.)",
                "Путь A",
                "Путь B",
                "ПРЕДПРОСМОТР ДИАЛОГА LIQUID GLASS",
                "СОСТОЯНИЕ СИСТЕМЫ",
                "Scope LSPosed / Vector: SystemUI (com.android.systemui) + Launcher + приложения.",
                "● LSPosed / Vector активен (XSharedPreferences готов)",
                "● Включите ElKing BlurUI в LSPosed / Vector",
                "✔ Нативное размытие + GPU RenderEffect + AGSL активны",
                "✔ Нативное размытие + GPU RenderEffect активны",
                "✔ GPU RenderEffect + преломление AGSL активны (Android 13–16)",
                "✔ GPU RenderEffect активен (Android 13–16)",
                "Обнаруженная ОС: ",
                "ПАНЕЛЬ УПРАВЛЕНИЯ И QS",
                "Плитки и карточки",
                "Блики, преломление и стеклянная грань на плитках QS",
                "Ползунки яркости и громкости",
                "Светящийся обод и блики на вертикальных ползунках",
                "Медиаплеер",
                "Применяет стиль Liquid Glass к карточке плеера",
                "Мультистраничная панель iOS",
                "Свайп или боковая панель для музыки и режимов",
                "Расширенные меню (долгое нажатие iOS)",
                "Удерживайте яркость, громкость или фонарик для открытия меню",
                "ГРОМКОСТЬ, УВЕДОМЛЕНИЯ И ПРИЛОЖЕНИЯ",
                "Плавающая капсула громкости",
                "Полупрозрачная капсула и динамическое размытие громкости",
                "Карточки уведомлений",
                "Полупрозрачные уведомления Liquid Glass поверх размытия",
                "Чёткий фон панели и уведомлений",
                "Сохраняет резкий фон за панелью (для прозрачного режима)",
                "Диалоги и окна в приложениях (RenderEffect)",
                "Размытие под диалогами (совместимо с MediaTek/Transsion)",
                "Разблокировать API Blur (AOSP / приложения)",
                "Включает BlurUtils и isCrossWindowBlurEnabled() в Scope",
                "ОПТИЧЕСКИЕ ПАРАМЕТРЫ",
                "Радиус размытия",
                "Преломление",
                "Зеркальный блик",
                "Кромка стекла (Rim)",
                "Тень и контраст",
                "Снижено",
                "ВЫСОКИЙ",
                "СРЕДНИЙ",
                "ОПТИМУМ",
                "Высокий нагрев • Blur %s • %d%% • %s",
                "Средний нагрев • Blur %s • %d%% • %s",
                "Только чтение • Blur %s • %d%% • %s • Сенсор %s",
                "активен",
                "пауза",
                "ROOT И SYSTEMUI",
                "Перезагрузить SystemUI (Root)",
                "Сбросить настройки",
                "Настройки по умолчанию восстановлены",
                "Изменения применяются за ~2с. После обновления модуля или смены фона нажмите «Перезагрузить SystemUI (Root)».",
                "ПОДДЕРЖКА ELKING TECH SOLUTIONS",
                "Проверить обновления",
                "Сообщить об ошибке",
                "Канал Telegram",
                "☕ Поддержать",
                "Нужна помощь или есть идея проекта?",
                "Приложения на заказ • Модули Android • Удалённый unbrick AMT",
                "НАПИСАТЬ НАМ ›",
                "Проверка обновлений на GitHub...",
                "Нет сети или лимит GitHub (%s)",
                "Доступно обновление: %s%s",
                "Нажмите ниже, чтобы скачать свежий APK с GitHub.",
                "У вас последняя версия (v%s)",
                "Доступно обновление • %s",
                "Новая версия доступна в GitHub Releases.",
                "Предпросмотр (Blur: %dpx • Преломл.: %d%% • Rim: %d%%).\nОцените плавное GPU-размытие за этим диалогом Liquid Glass.",
                "Перезагрузка SystemUI...",
                "Нет доступа Root в KernelSU Next / Magisk. Перезапустите SystemUI из Vector.",
                "Сообщить об ошибке • Диагностика",
                "Будут собраны данные устройства (API, ROM, HWUI/EGL) и фильтрованные логи ElKingDiag/LSPosed без личных данных.",
                "Необязательно: опишите проблему (панель, громкость, уведомления)...",
                "Собрать и отправить",
                "Сбор диагностического отчёта...",
                "Отчёт отправлен в GitHub: %s",
                "Отчёт об ошибке отправлен в GitHub Issues.",
                "Отчёт скопирован в буфер. Открытие GitHub Issues...",
                "Не удалось открыть браузер; отчёт сохранён в буфере обмена.",
                "СТРОКА СОСТОЯНИЯ iOS",
                "Иконки iOS 26 / iOS 27 (опц., нужен перезапуск SystemUI)",
                "Включить строку состояния iOS",
                "После вкл./выкл. нажмите «Перезагрузить SystemUI (Root)»",
                "Стиль иконок",
                "Сигнал сети iOS",
                "Новые полосы сигнала (Dual SIM и авиарежим)",
                "Иконка Wi-Fi iOS",
                "Дуги iOS с индикатором отсутствия интернета",
                "Батарея iOS",
                "Динамическая капсула, зарядка, экономия и %",
                "Быстрый пресет",
                "Чистый iOS",
                "Гибрид",
                "Свой",
                "Процент батареи iOS 26",
                "Без %",
                "Внутри",
                "Рядом",
                "Иконка Bluetooth",
                "Штатно",
                "Скрыта",
                "Подкл.",
                "Скрыть скорость сети",
                "Скрывает KB/S только в верхней строке",
                "Уведомления (свёрнутая строка)",
                "Штатно",
                "Скрыть",
                "Макс. 3",
                "Часы в стиле iOS",
                "Размер, tnum и интервал (статичный SF Pro игн. вес)",
                "Размер часов",
                "Межбуквенный интервал (x0.01)",
                "Толщина часов",
                "Сбросить строку состояния",
                "Настройки строки сброшены (без перезапуска SystemUI)",
                "Сбросить только часы",
                "Скрыть вторичные значки",
                "Будильн.",
                "Без звука",
                "Не бесп.",
                "Локация",
                "VPN",
                "NFC",
                "Hotspot",
                "Экон./Пов.",
                "Скрыть 4G/5G и VoLTE",
                "Только верхняя строка (оператор в QS остаётся)",
                "Скрыть стрелки активности",
                "Убирает стрелки трафика у сигнала и Wi-Fi",
                "Точка приватности iOS",
                "Превращает индикатор камеры/микрофона в компактные точки",
                "Геометрия строки и экрана блок.",
                "Боковой отступ",
                "Масштаб значков",
                "Сбросить геометрию",
                "Предпросмотр прозрачного фона",
                "Размытие фона",
                "Затемнение (вуаль)",
                "Сбросить прозрачный фон",
                "Управление",
                "ElKing BlurUI",
                "Уведомление на прозрачном фоне",
                "Непрозрачность уведомлений",
                "Сбросить уведомления"
        };

        // 5: 简体中文 (zh-CN)
        TABLE[IDX_ZH_CN] = new String[]{
                "语言",
                "系统 / 自动",
                "关闭",
                "取消",
                "启用 ElKing BlurUI",
                "下载更新",
                "下载 APK",
                "LIQUID GLASS 实时工作室",
                "拖动玻璃透镜以实时测试折射与模糊效果",
                "中性",
                "透明",
                "透明",
                "AGSL 图形路线（自动：API 33–35 直连 • API 36+ RenderNode）",
                "自动（推荐）",
                "路线 A",
                "路线 B",
                "预览 LIQUID GLASS 对话框",
                "系统状态",
                "LSPosed / Vector Scope：SystemUI (com.android.systemui) + 启动器 + 应用。",
                "● LSPosed / Vector 已激活（XSharedPreferences 就绪）",
                "● 请在 LSPosed / Vector 中启用 ElKing BlurUI",
                "✔ 原生模糊 + GPU RenderEffect + AGSL 已启用",
                "✔ 原生模糊 + GPU RenderEffect 已启用",
                "✔ GPU RenderEffect + AGSL 折射已启用（Android 13–16）",
                "✔ GPU RenderEffect 已启用（Android 13–16）",
                "检测到系统：",
                "控制中心与 QS",
                "磁贴与卡片",
                "在 QS 磁贴上应用高光、折射与玻璃边缘",
                "亮度与音量滑块",
                "在垂直滑块上应用发光玻璃边缘与高光",
                "媒体播放器",
                "为媒体卡片应用 Liquid Glass 质感",
                "iOS 多页控制中心",
                "滑动或点击侧边栏切换音乐与模式",
                "扩展菜单（iOS 长按）",
                "长按亮度、音量或手电筒打开扩展面板",
                "音量、通知与应用",
                "悬浮音量胶囊",
                "音量面板应用半透明玻璃胶囊与动态模糊",
                "通知卡片",
                "在模糊背景上显示半透明 Liquid Glass 通知卡片",
                "清晰面板与通知背景",
                "保持面板后方壁纸清晰（适合透明模式）",
                "应用对话框与弹窗（RenderEffect）",
                "兼容联发科 / Transsion 的对话框背景模糊",
                "解锁 Blur API（AOSP / 应用）",
                "在 Scope 内启用 BlurUtils 与 isCrossWindowBlurEnabled()",
                "光学参数",
                "模糊半径",
                "光学折射",
                "镜面反射",
                "晶体边缘（Rim）",
                "阴影与对比度",
                "精简",
                "严重",
                "适中",
                "最佳",
                "高热负载 • Blur %s • %d%% • %s",
                "中等热负载 • Blur %s • %d%% • %s",
                "只读 • Blur %s • %d%% • %s • 传感器%s",
                "运行中",
                "已暂停",
                "ROOT 与 SYSTEMUI",
                "重启 SystemUI (Root)",
                "恢复默认设置",
                "已恢复默认设置",
                "设置约 2 秒内实时生效。更新模块或切换面板背景后，请点击“重启 SystemUI (Root)”。",
                "ELKING TECH SOLUTIONS 支持",
                "检查更新",
                "报告 Bug",
                "Telegram 频道",
                "☕ 捐赠",
                "需要支持或有项目想法？",
                "定制应用 • Android 模块 • AMT 远程救砖",
                "联系我们 ›",
                "正在 GitHub 检查更新...",
                "离线或达到 GitHub 速率限制（%s）",
                "发现新版本：%s%s",
                "点击下方从 GitHub 下载最新 APK。",
                "当前已是最新版本（v%s）",
                "有可用更新 • %s",
                "GitHub Releases 上有新版本可用。",
                "光学预览（模糊：%dpx • 折射：%d%% • 边缘：%d%%）。\n请观察此 Liquid Glass 对话框后方的流畅 GPU 模糊。",
                "正在重启 SystemUI...",
                "KernelSU Next / Magisk 未授予 Root 权限，请在 Vector 中重载 SystemUI。",
                "报告 Bug • 技术诊断",
                "将收集设备信息（API、ROM、HWUI/EGL）和已脱敏的 ElKingDiag/LSPosed 日志。",
                "可选：描述出现问题的界面（控制中心、音量、通知、工作室）...",
                "收集并报告",
                "正在收集诊断报告...",
                "报告已发送至 GitHub：%s",
                "错误报告已提交至 GitHub Issues。",
                "技术报告已复制到剪贴板，正在打开 GitHub Issues...",
                "无法打开浏览器，报告已保留在剪贴板中。",
                "iOS 状态栏",
                "iOS 26 / iOS 27 图标（可选，需重启 SystemUI）",
                "启用 iOS 状态栏",
                "启用或关闭后，请点击“重启 SystemUI (Root)”",
                "图标样式",
                "iOS 蜂窝信号",
                "重绘信号格（支持双卡与飞行模式）",
                "iOS Wi-Fi 图标",
                "iOS 弧形图标与无网络提示",
                "iOS 电池",
                "动态胶囊、充电、省电与百分比",
                "快捷预设",
                "纯 iOS",
                "混合",
                "自定义",
                "iOS 26 电池百分比",
                "无 %",
                "内部",
                "侧边",
                "Bluetooth 图标",
                "原生",
                "隐藏",
                "已连接",
                "隐藏网速",
                "仅在顶部状态栏隐藏 KB/S",
                "通知图标（折叠状态栏）",
                "原生",
                "隐藏",
                "最多 3 个",
                "iOS 风格时钟",
                "字号、tnum 与字距（静态 SF Pro 忽略字重）",
                "时钟大小",
                "字间距 (x0.01)",
                "时钟字重",
                "重置状态栏",
                "已重置状态栏设置（无需重启 SystemUI）",
                "仅重置时钟",
                "隐藏次要图标",
                "闹钟",
                "静音",
                "勿扰",
                "定位",
                "VPN",
                "NFC",
                "热点",
                "省电/旋转",
                "隐藏 4G/5G 与 VoLTE",
                "仅顶部状态栏（QS 保留运营商）",
                "隐藏上下行箭头",
                "移除信号与 Wi-Fi 上的流量小箭头",
                "iOS 隐私圆点",
                "将相机/麦克风提示转换为简洁小圆点",
                "状态栏与锁屏几何布局",
                "左右边距",
                "图标缩放",
                "重置几何布局",
                "通透背景预览",
                "背景模糊",
                "背景压暗（蒙层）",
                "重置通透背景",
                "控制",
                "ElKing BlurUI",
                "通透背景上的通知",
                "通知卡片不透明度",
                "重置通知设置"
        };

        // 6: हिन्दी (hi)
        TABLE[IDX_HI] = new String[]{
                "भाषा",
                "सिस्टम / ऑटो",
                "बंद करें",
                "रद्द करें",
                "ElKing BlurUI चालू करें",
                "अपडेट डाउनलोड करें",
                "APK डाउनलोड करें",
                "लाइव LIQUID GLASS स्टूडियो",
                "लाइव रिफ्रेक्शन और ब्लर जांचने के लिए ग्लास लेंस ड्रैग करें",
                "न्यूट्रल",
                "क्लियर",
                "ट्रांसपेरेंट",
                "AGSL ग्राफ़िक्स रूट (ऑटो: डायरेक्ट API 33–35 • RenderNode API 36+)",
                "ऑटो (सुझाया)",
                "रूट A",
                "रूट B",
                "LIQUID GLASS डायलॉग प्रीव्यू",
                "सिस्टम स्थिति",
                "LSPosed / Vector Scope: SystemUI (com.android.systemui) + Launcher + ऐप्स।",
                "● LSPosed / Vector सक्रिय (XSharedPreferences तैयार)",
                "● LSPosed / Vector में ElKing BlurUI चालू करें",
                "✔ नेटिव ब्लर + GPU RenderEffect + AGSL सक्रिय",
                "✔ नेटिव ब्लर + GPU RenderEffect सक्रिय",
                "✔ GPU RenderEffect + AGSL रिफ्रेक्शन सक्रिय (Android 13–16)",
                "✔ GPU RenderEffect सक्रिय (Android 13–16)",
                "पहचाना गया OS: ",
                "कंट्रोल सेंटर और QS",
                "टाइल्स और कार्ड्स",
                "QS टाइल्स पर स्पेक्युलर चमक, रिफ्रेक्शन और ग्लास रिम",
                "ब्राइटनेस और वॉल्यूम स्लाइडर्स",
                "वर्टिकल स्लाइडर्स पर चमकदार ग्लास किनारा और रिफ्लेक्शन",
                "मीडिया प्लेयर",
                "मीडिया कार्ड पर Liquid Glass स्टाइल लागू करता है",
                "iOS मल्टी-पेज कंट्रोल सेंटर",
                "म्यूजिक और मोड्स के लिए स्वाइप या साइड रेल उपयोग करें",
                "विस्तारित मेनू (iOS लॉन्ग-प्रेस)",
                "मॉडल खोलने के लिए ब्राइटनेस, वॉल्यूम या टॉर्च दबाए रखें",
                "वॉल्यूम, नोटिफ़िकेशन और ऐप्स",
                "फ्लोटिंग वॉल्यूम कैप्सूल",
                "वॉल्यूम पैनल पर पारदर्शी ग्लास कैप्सूल और डायनामिक ब्लर",
                "नोटिफ़िकेशन कार्ड्स",
                "शेड ब्लर के ऊपर पारदर्शी Liquid Glass नोटिफ़िकेशन कार्ड्स",
                "पैनल और नोटिफ़िकेशन का साफ़ बैकग्राउंड",
                "पैनल के पीछे वॉलपेपर शार्प रखता है (क्लियर मोड हेतु उपयुक्त)",
                "ऐप डायलॉग्स और पॉपअप (RenderEffect)",
                "MediaTek/Transsion संगत डायलॉग बैकड्रॉप ब्लर",
                "Blur API अनलॉक करें (AOSP / ऐप्स)",
                "Scope में BlurUtils और isCrossWindowBlurEnabled() चालू करें",
                "ऑप्टिकल पैरामीटर्स",
                "ब्लर रेडियस",
                "ऑप्टिकल रिफ्रेक्शन",
                "स्पेक्युलर रिफ्लेक्शन",
                "क्रिस्टल रिम बॉर्डर",
                "शैडो और कंट्रास्ट",
                "कम",
                "गंभीर",
                "मध्यम",
                "उत्तम",
                "उच्च थर्मल लोड • Blur %s • %d%% • %s",
                "मध्यम थर्मल लोड • Blur %s • %d%% • %s",
                "केवल पढ़ने हेतु • Blur %s • %d%% • %s • सेंसर %s",
                "सक्रिय",
                "रुका",
                "ROOT और SYSTEMUI",
                "SystemUI रीस्टार्ट करें (Root)",
                "डिफ़ॉल्ट पर रीसेट करें",
                "डिफ़ॉल्ट सेटिंग्स पुनर्स्थापित की गईं",
                "बदलाव लगभग 2 सेकंड में लागू होते हैं। मॉड्यूल अपडेट करने या पैनल बैकग्राउंड बदलने के बाद «SystemUI रीस्टार्ट करें (Root)» दबाएं।",
                "ELKING TECH SOLUTIONS सहायता",
                "अपडेट जांचें",
                "बग रिपोर्ट करें",
                "Telegram चैनल",
                "☕ दान करें",
                "क्या सहायता चाहिए या कोई प्रोजेक्ट विचार है?",
                "कस्टम ऐप्स • Android मॉड्यूल्स • रिमोट AMT अनब्रिक",
                "संपर्क करें ›",
                "GitHub पर अपडेट खोज रहे हैं...",
                "ऑफ़लाइन या GitHub लिमिट (%s)",
                "नया अपडेट उपलब्ध: %s%s",
                "GitHub से नवीनतम APK डाउनलोड करने के लिए नीचे टैप करें।",
                "आप नवीनतम संस्करण (v%s) पर हैं",
                "अपडेट उपलब्ध • %s",
                "GitHub Releases पर नया संस्करण उपलब्ध है।",
                "ऑप्टिकल प्रीव्यू (Blur: %dpx • रिफ्रेक्शन: %d%% • Rim: %d%%)।\nइस Liquid Glass डायलॉग के पीछे स्मूथ GPU ब्लर देखें।",
                "SystemUI रीस्टार्ट हो रहा है...",
                "KernelSU Next / Magisk में Root अनुमति नहीं मिली। Vector से SystemUI रीलोड करें।",
                "बग रिपोर्ट करें • तकनीकी डायग्नोस्टिक्स",
                "डिवाइस जानकारी (API, ROM, HWUI/EGL) और फ़िल्टर किए गए ElKingDiag/LSPosed लॉग बिना निजी डेटा के एकत्र होंगे।",
                "वैकल्पिक: बताएं कि क्या विफल हुआ (पैनल, वॉल्यूम, नोटिफ़, स्टूडियो)...",
                "एकत्र करें और रिपोर्ट करें",
                "डायग्नोस्टिक रिपोर्ट एकत्र की जा रही है...",
                "रिपोर्ट GitHub पर भेजी गई: %s",
                "बग रिपोर्ट GitHub Issues पर भेज दी गई।",
                "तकनीकी रिपोर्ट क्लिपबोर्ड पर कॉपी की गई। GitHub Issues खोल रहे हैं...",
                "ब्राउज़र नहीं खुल सका; रिपोर्ट क्लिपबोर्ड में सुरक्षित है।",
                "iOS स्टेटस बार",
                "iOS 26 / iOS 27 आइकन (वैकल्पिक, SystemUI रीस्टार्ट ज़रूरी)",
                "iOS स्टेटस बार चालू करें",
                "चालू या बंद करने के बाद \"SystemUI रीस्टार्ट करें (Root)\" दबाएं",
                "आइकन स्टाइल",
                "iOS सेलुलर सिग्नल",
                "नए सिग्नल बार (डुअल SIM और एयरप्लेन सपोर्ट)",
                "iOS Wi-Fi आइकन",
                "बिना इंटरनेट संकेतक वाले iOS आर्क",
                "iOS बैटरी",
                "डायनामिक कैप्सूल, चार्जिंग, सेवर और प्रतिशत",
                "त्वरित प्रीसेट",
                "शुद्ध iOS",
                "हाइब्रिड",
                "कस्टम",
                "iOS 26 बैटरी प्रतिशत",
                "बिना %",
                "अंदर",
                "बगल",
                "Bluetooth आइकन",
                "मूल",
                "छिपाएं",
                "कनेक्ट",
                "नेटवर्क गति छिपाएं",
                "केवल ऊपर बार में KB/S छिपाएं",
                "नोटिफ़िकेशन (संक्षिप्त बार)",
                "मूल",
                "छिपाएं",
                "अधि. 3",
                "iOS स्टाइल घड़ी",
                "आकार, tnum और अंतर (स्थिर SF Pro वज़न अनदेखा)",
                "घड़ी का आकार",
                "अक्षर अंतर (x0.01)",
                "घड़ी का वज़न",
                "स्टेटस बार रीसेट करें",
                "स्टेटस बार रीसेट हुआ (SystemUI रीस्टार्ट के बिना)",
                "केवल घड़ी रीसेट करें",
                "अतिरिक्त आइकन छिपाएं",
                "अलार्म",
                "साइलेंट",
                "DND",
                "लोकेशन",
                "VPN",
                "NFC",
                "Hotspot",
                "सेवर/रोट.",
                "4G/5G व VoLTE छिपाएं",
                "केवल ऊपरी बार (QS में नेटवर्क नाम रहेगा)",
                "डेटा तीर छिपाएं",
                "सिग्नल और Wi-Fi से अप/डाउन तीर हटाएं",
                "iOS गोपनीयता बिंदु",
                "कैमरा/माइक चिप को छोटे बिंदुओं में बदलें",
                "बार और लॉक स्क्रीन ज्यामिति",
                "साइड मार्जिन",
                "आइकन स्केल",
                "ज्यामिति रीसेट करें",
                "स्पष्ट पृष्ठभूमि पूर्वावलोकन",
                "पृष्ठभूमि ब्लर",
                "पृष्ठभूमि डार्कनेस",
                "स्पष्ट पृष्ठभूमि रीसेट करें",
                "कंट्रोल",
                "ElKing BlurUI",
                "स्पष्ट पृष्ठभूमि पर सूचना",
                "नोटिफ़िकेशन अपारदर्शिता",
                "नोटिफ़िकेशन रीसेट करें"
        };

        // 7: العربية (ar) — tokens técnicos y rangos aislados en LTR (\u2066...\u2069)
        TABLE[IDX_AR] = new String[]{
                "اللغة",
                "النظام / تلقائي",
                "إغلاق",
                "إلغاء",
                "تفعيل " + ltr("ElKing BlurUI"),
                "تنزيل التحديث",
                "تنزيل " + ltr("APK"),
                "استوديو " + ltr("Liquid Glass") + " المباشر",
                "اسحب عدسة الزجاج لاختبار الانكسار والتمويه مباشرة",
                "محايد",
                "شفاف",
                "شفاف",
                "مسار الرسوميات " + ltr("AGSL") + " (تلقائي: " + ltr("API 33–35") + " مباشر • " + ltr("API 36+ RenderNode") + ")",
                "تلقائي",
                "المسار " + ltr("A"),
                "المسار " + ltr("B"),
                "معاينة حوار " + ltr("Liquid Glass"),
                "حالة النظام",
                ltr("Scope") + " في " + ltr("LSPosed / Vector") + ": " + ltr("SystemUI (com.android.systemui)") + " + المشغّل + التطبيقات.",
                "● " + ltr("LSPosed / Vector") + " مفعّل (" + ltr("XSharedPreferences") + " جاهز)",
                "● فعّل " + ltr("ElKing BlurUI") + " داخل " + ltr("LSPosed / Vector"),
                "✔ تمويه أصلي + " + ltr("GPU RenderEffect") + " + " + ltr("AGSL") + " نشطة",
                "✔ تمويه أصلي + " + ltr("GPU RenderEffect") + " نشطة",
                "✔ " + ltr("GPU RenderEffect") + " + انكسار " + ltr("AGSL") + " نشطة (" + ltr("Android 13–16") + ")",
                "✔ " + ltr("GPU RenderEffect") + " نشط (" + ltr("Android 13–16") + ")",
                "النظام المكتشف: ",
                "مركز التحكم و " + ltr("QS"),
                "الأزرار والبطاقات",
                "لمعان وانكسار وحافة زجاجية لأزرار " + ltr("QS"),
                "أشرطة السطوع والصوت",
                "حافة زجاجية مضيئة للأشرطة العمودية",
                "مشغّل الوسائط",
                "تطبيق تصميم " + ltr("Liquid Glass") + " على بطاقة الوسائط",
                "مركز تحكم " + ltr("iOS") + " متعدد الصفحات",
                "اسحب أو استخدم الشريط الجانبي للموسيقى والأوضاع",
                "القوائم الموسّعة (ضغط مطوّل " + ltr("iOS") + ")",
                "اضغط مطولاً على السطوع أو الصوت أو الكشاف",
                "الصوت والإشعارات والتطبيقات",
                "كبسولة الصوت العائمة",
                "كبسولة زجاجية شفافة وتمويه ديناميكي لمستوى الصوت",
                "بطاقات الإشعارات",
                "بطاقات إشعارات " + ltr("Liquid Glass") + " شفافة فوق التمويه",
                "خلفية واضحة للوحة والإشعارات",
                "إبقاء الخلفية حادة خلف اللوحة (مناسب للوضع الشفاف)",
                "نوافذ وحوارات التطبيقات (" + ltr("RenderEffect") + ")",
                "تمويه خلف الحوارات متوافق مع " + ltr("MediaTek/Transsion"),
                "فتح واجهة " + ltr("Blur API") + " (" + ltr("AOSP") + " / التطبيقات)",
                "تفعيل " + ltr("BlurUtils") + " و " + ltr("isCrossWindowBlurEnabled()") + " ضمن " + ltr("Scope"),
                "الإعدادات البصرية",
                "نصف قطر التمويه",
                "الانكسار البصري",
                "الانعكاس الضوئي",
                "حافة الزجاج (" + ltr("Rim") + ")",
                "الظل والتباين",
                "مخفض",
                "مرتفع",
                "متوسط",
                "مثالي",
                "حمل حراري مرتفع • " + ltr("Blur %s • %d%% • %s"),
                "حمل حراري متوسط • " + ltr("Blur %s • %d%% • %s"),
                "للقراءة فقط • " + ltr("Blur %s • %d%% • %s") + " • المستشعر %s",
                "نشط",
                "متوقف",
                ltr("ROOT") + " و " + ltr("SYSTEMUI"),
                "إعادة تشغيل " + ltr("SystemUI") + " (" + ltr("Root") + ")",
                "إعادة التعيين إلى الافتراضي",
                "تمت استعادة الإعدادات الافتراضية",
                "تُطبّق التعديلات خلال " + ltr("~2s") + ". بعد تحديث الوحدة أو تغيير خلفية اللوحة اضغط «إعادة تشغيل " + ltr("SystemUI") + "».",
                "دعم " + ltr("ElKing Tech Solutions"),
                "التحقق من التحديثات",
                "الإبلاغ عن خطأ",
                "قناة " + ltr("Telegram"),
                "☕ تبرع",
                "هل تحتاج دعماً أو لديك فكرة مشروع؟",
                "تطبيقات مخصصة • وحدات " + ltr("Android") + " • إصلاح " + ltr("AMT") + " عن بُعد",
                "تواصل معنا ‹",
                "جارٍ التحقق من التحديثات على " + ltr("GitHub") + "...",
                "غير متصل أو تم بلوغ حد " + ltr("GitHub") + " (%s)",
                "يتوفر تحديث جديد: " + ltr("%s%s"),
                "اضغط أدناه لتنزيل أحدث " + ltr("APK") + " من " + ltr("GitHub") + ".",
                "لديك أحدث إصدار (" + ltr("v%s") + ")",
                "تحديث متاح • " + ltr("%s"),
                "يتوفر إصدار جديد على " + ltr("GitHub Releases") + ".",
                "معاينة بصرية (" + ltr("Blur: %dpx • Ref: %d%% • Rim: %d%%") + ").\nلاحظ التمويه السلس خلف نافذة " + ltr("Liquid Glass") + ".",
                "جارٍ إعادة تشغيل " + ltr("SystemUI") + "...",
                "تم رفض صلاحية " + ltr("Root") + " في " + ltr("KernelSU Next / Magisk") + ". أعد تحميل " + ltr("SystemUI") + " من " + ltr("Vector") + ".",
                "الإبلاغ عن خطأ • تشخيص تقني",
                "سيتم جمع معلومات الجهاز (" + ltr("API, ROM, HWUI/EGL") + ") وسجلات " + ltr("ElKingDiag/LSPosed") + " المفلترة دون بيانات شخصية.",
                "اختياري: صِف المشكلة (مركز التحكم، الصوت، الإشعارات، الاستوديو)...",
                "جمع وإرسال التقرير",
                "جارٍ جمع التقرير التقني...",
                "تم إرسال التقرير إلى " + ltr("GitHub") + ": " + ltr("%s"),
                "تم إرسال تقرير الخطأ إلى " + ltr("GitHub Issues") + ".",
                "تم نسخ التقرير التقني إلى الحافظة. جارٍ فتح " + ltr("GitHub Issues") + "...",
                "تعذّر فتح المتصفح؛ بقي التقرير في الحافظة.",
                "شريط حالة " + ltr("iOS"),
                "أيقونات " + ltr("iOS 26 / iOS 27") + " (اختياري، يتطلب إعادة تشغيل " + ltr("SystemUI") + ")",
                "تفعيل شريط حالة " + ltr("iOS"),
                "بعد التفعيل أو الإيقاف، اضغط «إعادة تشغيل " + ltr("SystemUI") + " (" + ltr("Root") + ")»",
                "نمط الأيقونات",
                "إشارة الشبكة " + ltr("iOS"),
                "أشرطة إشارة معاد تصميمها (" + ltr("Dual SIM") + " ووضع الطيران)",
                "أيقونة " + ltr("Wi-Fi") + " " + ltr("iOS"),
                "أقواس " + ltr("iOS") + " مع مؤشر عدم توفر الإنترنت",
                "بطارية " + ltr("iOS"),
                "كبسولة ديناميكية، شحن، توفير طاقة ونسبة مئوية",
                "إعداد سريع",
                ltr("iOS") + " صافي",
                "هجين",
                "مخصّص",
                "نسبة بطارية " + ltr("iOS 26"),
                "بدون %",
                "بالداخل",
                "بجانبها",
                "أيقونة " + ltr("Bluetooth"),
                "أصلي",
                "مخفي",
                "متصل",
                "إخفاء سرعة الشبكة",
                "يخفي " + ltr("KB/S") + " في الشريط العلوي فقط",
                "الإشعارات (الشريط المطوي)",
                "أصلية",
                "مخفية",
                "حد 3",
                "ساعة بنمط " + ltr("iOS"),
                "الحجم و " + ltr("tnum") + " والتباعد (" + ltr("SF Pro") + " الثابت يتجاهل الوزن)",
                "حجم الساعة",
                "تباعد الأحرف (" + ltr("x0.01") + ")",
                "وزن الساعة",
                "إعادة تعيين شريط الحالة",
                "تمت إعادة تعيين شريط الحالة (دون إعادة تشغيل " + ltr("SystemUI") + ")",
                "إعادة تعيين الساعة فقط",
                "إخفاء الأيقونات الثانوية",
                "المنبه",
                "صامت",
                "عدم إزعاج",
                "الموقع",
                ltr("VPN"),
                ltr("NFC"),
                ltr("Hotspot"),
                "توفير/تدوير",
                "إخفاء " + ltr("4G/5G") + " و " + ltr("VoLTE"),
                "في الشريط العلوي فقط (يبقي اسم الشبكة في " + ltr("QS") + ")",
                "إخفاء أسهم النشاط",
                "يزيل أسهم البيانات على الإشارة و " + ltr("Wi-Fi"),
                "نقطة الخصوصية بنمط " + ltr("iOS"),
                "تحويل مؤشر الكاميرا والميكروفون إلى نقاط صغيرة",
                "هندسة الشريط وشاشة القفل",
                "الهامش الجانبي",
                "حجم الأيقونات",
                "إعادة تعيين الهندسة",
                "معاينة الخلفية الواضحة",
                "تمويه الخلفية",
                "تعتيم الخلفية",
                "إعادة تعيين الخلفية الواضحة",
                "تحكم",
                ltr("ElKing BlurUI"),
                "إشعار على خلفية واضحة",
                "عتامة الإشعارات",
                "إعادة تعيين الإشعارات"
        };
    }

    private UiStrings() {}

    /** Aísla tokens técnicos/numéricos en dirección LTR para evitar inversiones BiDi en árabe. */
    public static String ltr(String s) {
        return "\u2066" + s + "\u2069";
    }

    /**
     * Resuelve el código efectivo de idioma ("es","en","id","pt-BR","ru","zh-CN","hi","ar").
     * - "auto"/null -> inspecciona Locale.getDefault().
     * - "id" e "in" -> "id".
     * - "pt" (cualquier región) -> "pt-BR".
     * - "zh": Hans/CN/SG -> "zh-CN"; Hant/TW/HK/MO -> "en".
     * - Resto -> "en".
     */
    public static String resolveEffectiveLang(String langPref) {
        if (langPref == null || langPref.trim().isEmpty() || LANG_AUTO.equalsIgnoreCase(langPref.trim())) {
            return resolveFromLocale(Locale.getDefault());
        }
        String p = langPref.trim().toLowerCase(Locale.US);
        if ("es".equals(p) || p.startsWith("es-") || p.startsWith("es_")) return LANG_ES;
        if ("en".equals(p) || p.startsWith("en-") || p.startsWith("en_")) return LANG_EN;
        if ("id".equals(p) || "in".equals(p) || p.startsWith("id-") || p.startsWith("in-")) return LANG_ID;
        if ("pt".equals(p) || p.startsWith("pt-") || p.startsWith("pt_")) return LANG_PT_BR;
        if ("ru".equals(p) || p.startsWith("ru-") || p.startsWith("ru_")) return LANG_RU;
        if ("hi".equals(p) || p.startsWith("hi-") || p.startsWith("hi_")) return LANG_HI;
        if ("ar".equals(p) || p.startsWith("ar-") || p.startsWith("ar_")) return LANG_AR;
        if ("zh".equals(p) || p.startsWith("zh-") || p.startsWith("zh_")) {
            if (p.contains("hant") || p.contains("tw") || p.contains("hk") || p.contains("mo")) {
                return LANG_EN;
            }
            return LANG_ZH_CN;
        }
        return LANG_EN;
    }

    private static String resolveFromLocale(Locale loc) {
        if (loc == null) return LANG_EN;
        String lang = loc.getLanguage().toLowerCase(Locale.US);
        if ("es".equals(lang)) return LANG_ES;
        if ("en".equals(lang)) return LANG_EN;
        if ("id".equals(lang) || "in".equals(lang)) return LANG_ID;
        if ("pt".equals(lang)) return LANG_PT_BR;
        if ("ru".equals(lang)) return LANG_RU;
        if ("hi".equals(lang)) return LANG_HI;
        if ("ar".equals(lang)) return LANG_AR;
        if ("zh".equals(lang)) {
            String script = loc.getScript();
            String country = loc.getCountry().toUpperCase(Locale.US);
            if ("Hant".equalsIgnoreCase(script)
                    || "TW".equals(country) || "HK".equals(country) || "MO".equals(country)) {
                return LANG_EN;
            }
            return LANG_ZH_CN;
        }
        return LANG_EN;
    }

    public static int indexOf(String effectiveLang) {
        if (LANG_ES.equals(effectiveLang)) return IDX_ES;
        if (LANG_ID.equals(effectiveLang)) return IDX_ID;
        if (LANG_PT_BR.equals(effectiveLang)) return IDX_PT_BR;
        if (LANG_RU.equals(effectiveLang)) return IDX_RU;
        if (LANG_ZH_CN.equals(effectiveLang)) return IDX_ZH_CN;
        if (LANG_HI.equals(effectiveLang)) return IDX_HI;
        if (LANG_AR.equals(effectiveLang)) return IDX_AR;
        return IDX_EN;
    }

    public static String get(String langCode, int key) {
        return get(indexOf(resolveEffectiveLang(langCode)), key);
    }

    public static String get(int langIdx, int key) {
        int safeLang = (langIdx >= 0 && langIdx < LANG_COUNT) ? langIdx : IDX_EN;
        if (key < 0 || key >= KEY_COUNT) return "";
        String val = TABLE[safeLang][key];
        return (val != null && !val.isEmpty()) ? val : TABLE[IDX_EN][key];
    }

    public static String fmt(String langCode, int key, Object... args) {
        return String.format(Locale.US, get(langCode, key), args);
    }

    public static String badgeCode(String langPref) {
        if (langPref == null || LANG_AUTO.equalsIgnoreCase(langPref.trim())) {
            return resolveEffectiveLang(LANG_AUTO).toUpperCase(Locale.US);
        }
        return resolveEffectiveLang(langPref).toUpperCase(Locale.US);
    }
}
