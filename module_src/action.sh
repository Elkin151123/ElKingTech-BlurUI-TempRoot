#!/system/bin/sh
# ==============================================================================
# Marca: ElKing Tech Solutions
# Eslogan: Rey absoluto del sistema de tu equipo.
# Desarrollador: Elkin Wilson Alejandro Dominguez (ELKIN)
# Origen: Santa Elena, Ecuador
# Canal Oficial: https://t.me/ElKingTechSolutions
# ==============================================================================
# action.sh - Alterna Background Blur ON/OFF en RAM con 1 toque desde tu gestor

set_ram_prop() {
  key="$1"
  val="$2"
  if command -v resetprop >/dev/null 2>&1; then
    resetprop -n "$key" "$val" >/dev/null 2>&1 || resetprop "$key" "$val" >/dev/null 2>&1 || setprop "$key" "$val" >/dev/null 2>&1
  else
    setprop "$key" "$val" >/dev/null 2>&1
  fi
}

echo "=================================================="
echo "  ELKING TECH SOLUTIONS — Blur & UI Smoothness"
echo "=================================================="

CUR_BLUR="$(getprop ro.surface_flinger.supports_background_blur 2>/dev/null)"

if [ "$CUR_BLUR" = "1" ]; then
  set_ram_prop ro.surface_flinger.supports_background_blur 0
  set_ram_prop ro.sf.blurs_are_expensive 1
  set_ram_prop ro.launcher.blur.appLaunch 0
  echo "- Estado cambiado a: BLUR DESACTIVADO (OFF)"
else
  set_ram_prop ro.surface_flinger.supports_background_blur 1
  set_ram_prop ro.sf.blurs_are_expensive 0
  set_ram_prop ro.launcher.blur.appLaunch 1
  set_ram_prop debug.sf.latch_unsignaled 1
  set_ram_prop debug.sf.enable_gl_backpressure 1
  echo "- Estado cambiado a: BLUR ACTIVADO (ON)"
fi

echo " "
echo "- Propiedades activas en RAM:"
echo "  ro.surface_flinger.supports_background_blur = $(getprop ro.surface_flinger.supports_background_blur)"
echo "  ro.sf.blurs_are_expensive = $(getprop ro.sf.blurs_are_expensive)"
echo "  ro.launcher.blur.appLaunch = $(getprop ro.launcher.blur.appLaunch)"
echo "  debug.sf.latch_unsignaled = $(getprop ro.sf.latch_unsignaled)"
echo "  debug.sf.enable_gl_backpressure = $(getprop ro.sf.enable_gl_backpressure)"
echo " "
echo "Tip: Si acabas de activarlo, revisa 'Permitir desenfoques a nivel de ventana'"
echo "en Opciones de Desarrollador o haz un Soft Reboot."
