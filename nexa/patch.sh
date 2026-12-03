#!/bin/bash
# Troca nome, ícone e cor do Termux. Não mexe no nome interno (com.termux), então tudo continua funcionando.
set -e
T="$1"; M="$T/app/src/main/AndroidManifest.xml"; R="$T/app/src/main/res"
cp -r "$(dirname "$0")/res/." "$R/"
sed -i -E 's#android:icon="[^"]*"#android:icon="@mipmap/nexa_launcher"#g; s#android:roundIcon="[^"]*"#android:roundIcon="@mipmap/nexa_launcher"#g' "$M"
sed -i -E 's#android:label="[^"]*"#android:label="@string/nexa_nome"#g' "$M"
grep -q 'nexa_launcher' "$M" && grep -q 'nexa_nome' "$M"
# nexa-terminal-2: layout novo (abas embaixo, painel do Nexi, Nexi flutuante)
A="$T/app/src/main/java/com/termux/app/TermuxActivity.java"
cp "$(dirname "$0")/java/NexaUi.java" "$T/app/src/main/java/com/termux/app/NexaUi.java"
grep -q 'setContentView(R.layout.activity_termux);' "$A"
sed -i 's#setContentView(R.layout.activity_termux);#setContentView(R.layout.activity_termux); getWindow().getDecorView().post(() -> NexaUi.attach(this));#' "$A"
grep -q 'NexaUi.attach' "$A"
echo "Manifesto vestido:"; grep -nE 'android:(icon|label|roundIcon)' "$M" | head
