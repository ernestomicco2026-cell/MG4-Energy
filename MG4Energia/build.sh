#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
# Compila MG4 Energia (app unica per SWI68, SWI69, SWI132 e SWI133) senza Gradle: aapt2 -> javac -> D8 -> firma (v1+v2).
# Uso: ./build.sh            (versione da version.properties)
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
T="$ROOT/../tools"
APP="$ROOT/app"
OUT="$ROOT/build"
ANDROID_JAR="$T/android.jar"
KEYSTORE="${KEYSTORE:-$ROOT/../keys/platform.p12}"
KEY_PASS="${KEY_PASS:-android}"
KEY_ALIAS="${KEY_ALIAS:-platform}"
# 0.2.2: la chiave di firma NON sta più nel repository (decisione del 16/12): si prende dall'Occorrente.
# Mai generarne una nuova: con una firma diversa l'app non si aggiorna più sulle auto.
KEYSTORE_SHA256="aba9e0b85fc8a87c50d0d37df6dd18eebbabd0764273337f435b99b783f7c18c"
if [ ! -f "$KEYSTORE" ]; then
  echo "ERRORE: manca la chiave di firma $KEYSTORE" >&2
  echo "  Copiala da ProgettiMG4/Launcher/SWI68/Occorrente/segreti/platform.p12" >&2
  echo "  (o da ProgettiMG4/Energia/Occorrente/segreti/platform.p12) in keys/platform.p12 nella radice del repository." >&2
  echo "  Non generarne una nuova: con una firma diversa l'app non si aggiorna più sulle auto." >&2
  exit 1
fi
KEYSTORE_GOT="$( (sha256sum "$KEYSTORE" 2>/dev/null || shasum -a 256 "$KEYSTORE") | cut -c1-64)"
if [ "$KEYSTORE_GOT" != "$KEYSTORE_SHA256" ]; then
  echo "ERRORE: $KEYSTORE non è la chiave giusta (SHA-256 diverso). Prendi quella dell'Occorrente (vedi sopra)." >&2
  exit 1
fi

source "$ROOT/version.properties"   # VERSION_CODE, VERSION_NAME
OUT_NAME="MG4Energia-$VERSION_NAME.apk"

# --- strumenti esterni (esclusi da git): se mancano li scarico dalle fonti ufficiali Google ---
# Versioni fissate e hash SHA-256 controllati (gli stessi del repository Mg4-Launcher-SWI68).
PLATFORM_URL="https://dl.google.com/android/repository/platform-28_r06.zip"
PLATFORM_SHA256="8452dbbf9668a428abb243c4f02a943b7aa83af3cca627629a15c4c09f28e7bd"
ANDROID_JAR_SHA256="d20853d289a5161d9cf1c1268d7923076487d4fa68c970b0733e2d5a0ccfc3c5"
R8_VERSION="8.5.35"
R8_URL="https://dl.google.com/dl/android/maven2/com/android/tools/r8/$R8_VERSION/r8-$R8_VERSION.jar"
R8_SHA256="4733945987ee0a840fafc34080b135259e01678412e07212b23f706334290294"
# libreria di firma (serve solo se d8.jar non la contiene già)
APKSIG_VERSION="8.5.2"
APKSIG_URL="https://dl.google.com/dl/android/maven2/com/android/tools/build/apksig/$APKSIG_VERSION/apksig-$APKSIG_VERSION.jar"
APKSIG_SHA256="c4f6fdf2148490296f422a7eb37647ea11d1c3b02f1f2349c33ce257f3c29b1f"

manca_strumento() {  # $1 = file da allegare, $2 = descrizione
  echo
  echo "ERRORE: non riesco a procurarmi tools/$1."
  echo "  Allega il file tools/$1 ($2) e rilancia: cd MG4Energia && ./build.sh"
  exit 1
}

hash_ok() {  # $1 = file, $2 = sha256 atteso
  [ "$(sha256sum "$1" | cut -d' ' -f1)" = "$2" ]
}

TMP_DL="$(mktemp -d)"
trap 'rm -rf "$TMP_DL"; rm -f "$ROOT/build/gen/com/mg4/energia/LogConfig.java" "$ROOT/build/gen/com/mg4/energia/AbrpConfig.java"' EXIT

if [ ! -f "$T/android.jar" ]; then
  echo "==> tools/android.jar mancante: scarico la piattaforma Android API 28 (platform-28_r06)"
  if curl -fsSL --retry 3 -o "$TMP_DL/platform.zip" "$PLATFORM_URL" \
     && hash_ok "$TMP_DL/platform.zip" "$PLATFORM_SHA256" \
     && unzip -q -o "$TMP_DL/platform.zip" android-9/android.jar -d "$TMP_DL" \
     && hash_ok "$TMP_DL/android-9/android.jar" "$ANDROID_JAR_SHA256"; then
    mv "$TMP_DL/android-9/android.jar" "$T/android.jar"
    echo "    android.jar scaricato e verificato"
  else
    manca_strumento "android.jar" "android.jar della piattaforma Android API 28, dall'Android SDK"
  fi
fi

if [ ! -f "$T/d8.jar" ]; then
  echo "==> tools/d8.jar mancante: scarico R8/D8 $R8_VERSION da Google Maven"
  if curl -fsSL --retry 3 -o "$TMP_DL/r8.jar" "$R8_URL" \
     && hash_ok "$TMP_DL/r8.jar" "$R8_SHA256"; then
    mv "$TMP_DL/r8.jar" "$T/d8.jar"
    echo "    d8.jar scaricato e verificato"
  else
    manca_strumento "d8.jar" "D8/R8 $R8_VERSION, com.android.tools:r8 da Google Maven"
  fi
fi

SIGN_CP="$T/d8.jar"
if ! unzip -l "$T/d8.jar" 'com/android/apksig/ApkSigner.class' >/dev/null 2>&1; then
  if [ ! -f "$T/apksig.jar" ]; then
    echo "==> tools/apksig.jar mancante: scarico apksig $APKSIG_VERSION da Google Maven"
    if curl -fsSL --retry 3 -o "$TMP_DL/apksig.jar" "$APKSIG_URL" \
       && hash_ok "$TMP_DL/apksig.jar" "$APKSIG_SHA256"; then
      mv "$TMP_DL/apksig.jar" "$T/apksig.jar"
      echo "    apksig.jar scaricato e verificato"
    else
      manca_strumento "apksig.jar" "libreria di firma com.android.tools.build:apksig da Google Maven"
    fi
  fi
  SIGN_CP="$T/d8.jar:$T/apksig.jar"
fi

rm -rf "$OUT"
mkdir -p "$OUT/res" "$OUT/gen" "$OUT/classes" "$OUT/dex" "$OUT/tools"

SRC="$APP/java"
MANIFEST="$APP/AndroidManifest.xml"
RENAME=()
# file dentro l'APK (assets): app/assets se c'è e, dalla 0.2.4, il testo completo della licenza (LICENSE della radice)
mkdir -p "$OUT/assets"
if [ -d "$APP/assets" ]; then cp -R "$APP/assets/." "$OUT/assets/"; fi
if [ ! -s "$ROOT/../LICENSE" ]; then echo "ERRORE: manca il file LICENSE nella radice del repository" >&2; exit 1; fi
cp "$ROOT/../LICENSE" "$OUT/assets/LICENSE"
ASSETS=(-A "$OUT/assets")

echo "==> risorse (aapt2)"
"$T/aapt2" compile --dir "$APP/res" -o "$OUT/res/compiled.zip"
"$T/aapt2" link \
  -I "$ANDROID_JAR" \
  --manifest "$MANIFEST" "${RENAME[@]}" "${ASSETS[@]}" \
  --min-sdk-version 26 --target-sdk-version 28 \
  --version-code "$VERSION_CODE" --version-name "$VERSION_NAME" \
  --java "$OUT/gen" \
  -o "$OUT/base.apk" \
  "$OUT/res/compiled.zip"

echo "==> configurazione invio log"
# Come MG4 Launcher 1.0.7: i log passano dal ponte Cloudflare (Worker "mg4-log-ponte"), non da api.github.com.
# Chiave del ponte (APP_KEY): tools/log-token.txt oppure la variabile MG4_LOG_TOKEN.
# Indirizzo del ponte: tools/log-relay.txt oppure la variabile MG4_LOG_RELAY.
# Nessuno dei due è nel repository e nessuno dei due viene stampato. Diventano una classe generata in build/
# (esclusa da git), offuscata con XOR solo per non lasciarli in chiaro nell'APK.
python3 - "$T/log-token.txt" "$T/log-relay.txt" "$OUT/gen/com/mg4/energia/LogConfig.java" <<'PY'
import os, random, re, sys
src, rsrc, dst = sys.argv[1], sys.argv[2], sys.argv[3]
def leggi(path, env):
    if os.path.exists(path):
        return open(path).read().strip(), os.path.relpath(path)
    return os.environ.get(env, "").strip(), "variabile " + env
tok, fonte = leggi(src, "MG4_LOG_TOKEN")
relay, rfonte = leggi(rsrc, "MG4_LOG_RELAY")
tok = re.sub(r"[^A-Za-z0-9_\-]", "", tok)
relay = relay.rstrip("/")
if relay and not re.fullmatch(r"https://[A-Za-z0-9.\-]+(/[A-Za-z0-9._\-/]*)?", relay):
    print("    ATTENZIONE: indirizzo del ponte non valido (deve iniziare con https://): non usato.")
    relay = ""
if tok.startswith(("ghp_", "github_pat_", "gho_", "ghs_")):
    print("    ERRORE: tools/log-token.txt contiene un token GitHub, non la chiave del ponte. Mai token GitHub nell'APK.")
    sys.exit(1)
def enc(txt):
    key = [random.randrange(1, 255) for _ in txt] or [0]
    return [ord(ch) ^ key[i] for i, ch in enumerate(txt)], key[:len(txt)]
ta, tb = enc(tok)
ra, rb = enc(relay)
os.makedirs(os.path.dirname(dst), exist_ok=True)
j = lambda v: ",".join(map(str, v))
open(dst, "w").write(
    "package com.mg4.energia;\n\n/** Generato da build.sh: non modificare, non salvare in git. */\n"
    "final class LogConfig {\n    private LogConfig() {}\n"
    "    private static final int[] A = {%s};\n    private static final int[] B = {%s};\n"
    "    private static final int[] C = {%s};\n    private static final int[] D = {%s};\n"
    "    private static String dec(int[] x, int[] y) {\n        char[] c = new char[x.length];\n"
    "        for (int i = 0; i < x.length; i++) c[i] = (char) (x[i] ^ y[i]);\n        return new String(c);\n    }\n"
    "    /** Chiave del ponte dei log (APP_KEY). */\n    static String token() {\n        return dec(A, B);\n    }\n"
    "    /** Indirizzo base del ponte dei log (https://…), senza / finale. */\n    static String relay() {\n        return dec(C, D);\n    }\n}\n"
    % (j(ta), j(tb), j(ra), j(rb)))
print("    chiave del ponte: " + ("presente (da %s)" % fonte if tok else "ASSENTE"))
print("    indirizzo del ponte: " + ("presente (da %s)" % rfonte if relay else "ASSENTE"))
if not tok or not relay:
    print("    Compilo lo stesso, ma questo APK NON invierà i log.")
PY

# 0.2.6: chiave dell'app per ABRP (Telemetry API di Iternio): tools/abrp-key.txt oppure la variabile MG4_ABRP_KEY.
# Segreta come la chiave dei log: mai nel repository, mai stampata. Diventa una classe generata in build/, cancellata
# subito dopo la compilazione. Se manca, l'APK si compila lo stesso e la voce ABRP resta nascosta.
python3 - "$T/abrp-key.txt" "$OUT/gen/com/mg4/energia/AbrpConfig.java" <<'PY'
import os, random, re, sys
src, dst = sys.argv[1], sys.argv[2]
if os.path.exists(src):
    key, fonte = open(src).read().strip(), os.path.relpath(src)
else:
    key, fonte = os.environ.get("MG4_ABRP_KEY", "").strip(), "variabile MG4_ABRP_KEY"
key = re.sub(r"[^A-Za-z0-9_\-]", "", key)
if key.startswith(("ghp_", "github_pat_", "gho_", "ghs_")):
    print("    ERRORE: tools/abrp-key.txt contiene un token GitHub, non la chiave di ABRP.")
    sys.exit(1)
k = [random.randrange(1, 255) for _ in key]
a = [ord(ch) ^ k[i] for i, ch in enumerate(key)]
os.makedirs(os.path.dirname(dst), exist_ok=True)
j = lambda v: ",".join(map(str, v))
open(dst, "w").write(
    "package com.mg4.energia;\n\n/** Generato da build.sh: non modificare, non salvare in git. */\n"
    "final class AbrpConfig {\n    private AbrpConfig() {}\n"
    "    private static final int[] A = {%s};\n    private static final int[] B = {%s};\n"
    "    /** Chiave dell'app per la Telemetry API di Iternio (\"\" = assente). */\n    static String key() {\n"
    "        char[] c = new char[A.length];\n        for (int i = 0; i < A.length; i++) c[i] = (char) (A[i] ^ B[i]);\n"
    "        return new String(c);\n    }\n}\n" % (j(a), j(k)))
print("    chiave ABRP: " + ("presente (da %s)" % fonte if key else "ASSENTE: compilo lo stesso, la voce ABRP resta nascosta"))
PY

echo "==> java (javac, bytecode 8)"
find "$SRC" "$OUT/gen" -name '*.java' > "$OUT/sources.txt"
# API Java 8 dal JDK (lambda), API Android da android.jar
if ! javac -nowarn -encoding UTF-8 --release 8 -classpath "$ANDROID_JAR" \
     -d "$OUT/classes" @"$OUT/sources.txt" > "$OUT/javac.log" 2>&1; then
  grep -v 'Picked up JAVA_TOOL_OPTIONS' "$OUT/javac.log"
  rm -f "$OUT/gen/com/mg4/energia/LogConfig.java" "$OUT/gen/com/mg4/energia/AbrpConfig.java"
  echo "compilazione fallita"; exit 1
fi
rm -f "$OUT/gen/com/mg4/energia/LogConfig.java" "$OUT/gen/com/mg4/energia/AbrpConfig.java"   # non lascio in giro i sorgenti con le chiavi
grep -v -E '^(Picked up JAVA_TOOL_OPTIONS|Note: )' "$OUT/javac.log" || true

echo "==> dex (D8)"
find "$OUT/classes" -name '*.class' > "$OUT/classes.txt"
java -cp "$T/d8.jar" com.android.tools.r8.D8 --release --min-api 26 \
  --lib "$ANDROID_JAR" --output "$OUT/dex" @"$OUT/classes.txt" 2>&1 | grep -v 'Picked up JAVA_TOOL_OPTIONS' || true
test -f "$OUT/dex/classes.dex" || { echo "D8 fallito"; exit 1; }

echo "==> pacchetto"
cp "$OUT/base.apk" "$OUT/unsigned.apk"
(cd "$OUT/dex" && zip -q -X "$OUT/unsigned.apk" classes*.dex)

echo "==> firma"
javac -nowarn -d "$OUT/tools" -cp "$SIGN_CP" "$T/src/Sign.java" 2>&1 | grep -v 'Picked up' || true
java -cp "$OUT/tools:$SIGN_CP" Sign "$KEYSTORE" "$KEY_PASS" "$KEY_ALIAS" \
  "$OUT/unsigned.apk" "$OUT/$OUT_NAME" 2>&1 | grep -v 'Picked up' || true
test -f "$OUT/$OUT_NAME"
ls -la "$OUT/$OUT_NAME"
