#!/bin/bash
# ================================================
#  COMPILAR KVN AIMBOT EN TERMUX
#  Ejecutar: sh /sdcard/KvnAimbot/compilar.sh
# ================================================

echo "╔══════════════════════════════════════════╗"
echo "║   💀 COMPILANDO KVN AIMBOT 💀            ║"
echo "╚══════════════════════════════════════════╝"
echo ""

# Copiar proyecto al home de Termux
cp -r /sdcard/KvnAimbot ~/KvnAimbot
cd ~/KvnAimbot

echo "[*] Compilando con Gradle..."
gradle assembleDebug

if [ $? -eq 0 ]; then
    echo ""
    echo "[✓] APK compilado exitosamente!"
    cp app/build/outputs/apk/debug/app-debug.apk /sdcard/KvnAimbot.apk
    echo "[✓] APK guardado en: /sdcard/KvnAimbot.apk"
    echo "[*] Instálalo desde el explorador de archivos"
else
    echo "[❌] Error al compilar"
fi
