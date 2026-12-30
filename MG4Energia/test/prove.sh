#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright © 2026 ernestomicco2026-cell e gli autori dei contributi
# Prove di MG4 Energia che girano senza Android (Java semplice). Uso: cd MG4Energia && test/prove.sh
# Si compilano solo le classi senza Android (ReteScelta; 0.2.2: Orari, Stato, Backend, ChargePackLogic; 0.2.3: Consumo;
# 0.2.4: ConsumoGrezzo e Tasti) e le prove; in fondo la prova Python delle righe di licenza SPDX.
set -euo pipefail
cd "$(dirname "$0")/.."
OUT=build/prove
rm -rf "$OUT" && mkdir -p "$OUT"
javac -nowarn -encoding UTF-8 --release 8 -d "$OUT" \
  app/java/com/mg4/energia/ReteScelta.java test/com/mg4/energia/ReteSceltaTest.java \
  app/java/com/mg4/energia/Orari.java app/java/com/mg4/energia/Stato.java app/java/com/mg4/energia/Backend.java \
  test/com/mg4/energia/OrariTest.java \
  app/java/com/mg4/energia/ChargePackLogic.java test/com/mg4/energia/ChargePackLogicTest.java \
  app/java/com/mg4/energia/Consumo.java test/com/mg4/energia/ConsumoTest.java \
  app/java/com/mg4/energia/ConsumoGrezzo.java test/com/mg4/energia/ConsumoGrezzoTest.java \
  app/java/com/mg4/energia/Tasti.java test/com/mg4/energia/TastiTest.java \
  app/java/com/mg4/energia/Abrp.java test/com/mg4/energia/AbrpTest.java \
  app/java/com/mg4/energia/StimaRicarica.java app/java/com/mg4/energia/Officina.java \
  test/com/mg4/energia/StimaOfficinaTest.java \
  app/java/com/mg4/energia/Viaggi.java test/com/mg4/energia/ViaggiTest.java \
  app/java/com/mg4/energia/TemaLauncher.java app/java/com/mg4/energia/Salta.java test/com/mg4/energia/RegoleComuniTest.java \
  app/java/com/mg4/energia/Unita.java app/java/com/mg4/energia/AvvioCoda.java test/com/mg4/energia/UnitaAvvioTest.java
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "$OUT" com.mg4.energia.ReteSceltaTest
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "$OUT" com.mg4.energia.OrariTest
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "$OUT" com.mg4.energia.ChargePackLogicTest
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "$OUT" com.mg4.energia.ConsumoTest
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "$OUT" com.mg4.energia.ConsumoGrezzoTest
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "$OUT" com.mg4.energia.TastiTest
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "$OUT" com.mg4.energia.AbrpTest
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "$OUT" com.mg4.energia.StimaOfficinaTest
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "$OUT" com.mg4.energia.ViaggiTest
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "$OUT" com.mg4.energia.RegoleComuniTest
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "$OUT" com.mg4.energia.UnitaAvvioTest
python3 test/prova_spdx.py
