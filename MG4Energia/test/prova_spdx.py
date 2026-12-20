#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright © 2026 Ernesto Micco e gli autori dei contributi
"""0.2.4: ogni file di codice del progetto ha la riga di licenza SPDX in cima (regola comune GPL-3.0 o successive).

File di codice: .java, .kt, .py, .sh (anche build.sh, gli script in tools/ e le prove). Si guardano le prime righe:
dopo la riga #! se c'è, la prima riga dev'essere «SPDX-License-Identifier: GPL-3.0-or-later» e la seconda il
copyright. Esclusi: i file di terzi e i file generati, elencati qui sotto, e le cartelle di build.
Uso: python3 test/prova_spdx.py   (dalla cartella MG4Energia o dalla radice). Esce con errore se manca una riga.
"""
import os
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
ESTENSIONI = (".java", ".kt", ".py", ".sh")
# File di terzi (tengono la loro intestazione e la loro licenza) e file generati: per ora MG4 Energia non ne ha nel
# repository. LogConfig.java è generato da build.sh in build/ e cancellato subito dopo la compilazione.
ESCLUSI = {
}
CARTELLE_ESCLUSE = {".git", "build", "__pycache__", "keys"}
SPDX = "SPDX-License-Identifier: GPL-3.0-or-later"
COPY = "Copyright © 2026 Ernesto Micco e gli autori dei contributi"


def righe_attese(path):
    c = "#" if path.endswith((".py", ".sh")) else "//"
    return c + " " + SPDX, c + " " + COPY


def controlla(path):
    with open(path, encoding="utf-8") as f:
        righe = f.read().splitlines()[:4]
    if righe and righe[0].startswith("#!"):
        righe = righe[1:]
    a, b = righe_attese(path)
    if len(righe) < 2 or righe[0] != a:
        return "manca la riga SPDX in cima"
    if righe[1] != b:
        return "manca la riga del copyright sotto SPDX"
    return None


def main():
    errori, visti = [], 0
    for base, dirs, files in os.walk(ROOT):
        dirs[:] = [d for d in dirs if d not in CARTELLE_ESCLUSE]
        for n in sorted(files):
            if not n.endswith(ESTENSIONI):
                continue
            rel = os.path.relpath(os.path.join(base, n), ROOT)
            if rel in ESCLUSI:
                continue
            visti += 1
            e = controlla(os.path.join(base, n))
            if e:
                errori.append("%s: %s" % (rel, e))
    for e in errori:
        print("✗ " + e)
    if errori:
        print("%d file su %d senza la riga di licenza" % (len(errori), visti))
        sys.exit(1)
    print("✓ riga SPDX in tutti i %d file di codice" % visti)


if __name__ == "__main__":
    main()
