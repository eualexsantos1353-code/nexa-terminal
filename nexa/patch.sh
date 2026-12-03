#!/bin/bash
# Troca nome, ícone e cor do Termux. Não mexe no nome interno (com.termux), então tudo continua funcionando.
set -e
T="$1"; M="$T/app/src/main/AndroidManifest.xml"; R="$T/app/src/main/res"
cp -r "$(dirname "$0")/res/." "$R/"
sed -i -E 's#android:icon="[^"]*"#android:icon="@mipmap/nexa_launcher"#g; s#android:roundIcon="[^"]*"#android:roundIcon="@mipmap/nexa_launcher"#g' "$M"
sed -i -E 's#android:label="[^"]*"#android:label="@string/nexa_nome"#g' "$M"
grep -q 'nexa_launcher' "$M" && grep -q 'nexa_nome' "$M"
echo "Manifesto vestido:"; grep -nE 'android:(icon|label|roundIcon)' "$M" | head
