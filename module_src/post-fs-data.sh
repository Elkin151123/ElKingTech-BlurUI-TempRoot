#!/system/bin/sh
# ==============================================================================
# Marca: ElKing Tech Solutions
# Eslogan: Rey absoluto del sistema de tu equipo.
# Desarrollador: Elkin Wilson Alejandro Dominguez (ELKIN)
# Origen: Santa Elena, Ecuador
# Canal Oficial: https://t.me/ElKingTechSolutions
# ==============================================================================
# post-fs-data.sh - Sobrescritura en RAM (no persistente) de flags SurfaceFlinger

set_ram_prop() {
  key="$1"
  val="$2"
  if command -v resetprop >/dev/null 2>&1; then
    resetprop -n "$key" "$val" >/dev/null 2>&1 || resetprop "$key" "$val" >/dev/null 2>&1 || setprop "$key" "$val" >/dev/null 2>&1
  else
    setprop "$key" "$val" >/dev/null 2>&1
  fi
}

set_ram_prop ro.surface_flinger.supports_background_blur 1
set_ram_prop ro.sf.blurs_are_expensive 0
set_ram_prop ro.launcher.blur.appLaunch 1
set_ram_prop debug.sf.latch_unsignaled 1
set_ram_prop debug.sf.enable_gl_backpressure 1
