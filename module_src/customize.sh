#!/system/bin/sh
# ==============================================================================
# Marca: ElKing Tech Solutions
# Eslogan: Rey absoluto del sistema de tu equipo.
# Desarrollador: Elkin Wilson Alejandro Dominguez (ELKIN)
# Origen: Santa Elena, Ecuador
# Canal Oficial: https://t.me/ElKingTechSolutions
# ==============================================================================

ui_print "**************************************************"
ui_print "              ELKING TECH SOLUTIONS               "
ui_print "      Rey absoluto del sistema de tu equipo.      "
ui_print "**************************************************"
ui_print " "
ui_print "- Autor: ELKIN (Santa Elena, Ecuador)"
ui_print "- Módulo: Blur & UI Smoothness (Temp Root Safe)"
ui_print " "

HW_SOC="$(getprop ro.hardware 2>/dev/null)"
[ -z "$HW_SOC" ] && HW_SOC="$(getprop ro.board.platform 2>/dev/null)"
ui_print "- Plataforma detectada: ${HW_SOC:-Android}"

case "$(echo "$HW_SOC" | tr 'A-Z' 'a-z')" in
  *mt*|*mediatek*|*helio*|*dimensity*)
    ui_print "! Nota MediaTek/Transsion: realiza tu primera prueba con"
    ui_print "  'Start at Boot / Autorun' DESACTIVADO por seguridad."
    ;;
esac

set_perm "$MODPATH/post-fs-data.sh" 0 0 0755
set_perm "$MODPATH/action.sh" 0 0 0755
set_perm "$MODPATH/system.prop" 0 0 0644

ui_print " "
ui_print "- Paso clave tras el Soft Reboot:"
ui_print "  Opciones de Desarrollador -> Activa"
ui_print "  'Permitir desenfoques a nivel de ventana' (Allow window-level blurs)."
ui_print "- Usa el botón de acción (▶) en tu gestor para alternar Blur ON/OFF."
ui_print "- Abriendo canal oficial: https://t.me/ElKingTechSolutions"

if [ "$BOOTMODE" = "true" ] && command -v am >/dev/null 2>&1; then
  sleep 1
  am start -a android.intent.action.VIEW -d "https://t.me/ElKingTechSolutions" >/dev/null 2>&1 || true
fi
