#!/usr/bin/env bash
# Prove di MG4 Energia che girano senza Android (Java semplice). Uso: cd MG4Energia && test/prove.sh
# Si compilano solo le classi senza Android (ReteScelta) e le prove.
set -euo pipefail
cd "$(dirname "$0")/.."
OUT=build/prove
rm -rf "$OUT" && mkdir -p "$OUT"
javac -nowarn -encoding UTF-8 --release 8 -d "$OUT" \
  app/java/com/mg4/energia/ReteScelta.java test/com/mg4/energia/ReteSceltaTest.java
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "$OUT" com.mg4.energia.ReteSceltaTest
