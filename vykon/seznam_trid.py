#!/usr/bin/env python3
"""Vyrobí src/main/resources/start-tridy.txt: třídy, které se načtou do otevření okna (viz NacteniTrid).

    python3 vykon/seznam_trid.py target/geokuk-6.5.0.jar      (chce displej, na serveru přes xvfb-run)

Spustí jar dvakrát s prázdnými daty a vezme třídy, které se načetly v obou bězích, v pořadí načtení.
Vynechá třídy závislé na systému, lambdy a třídy, které má Java ve vlastním archivu.
"""
import os
import re
import subprocess
import sys
import tempfile

VYSTUP = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "start-tridy.txt")
# Načte se hned po zobrazení okna, je to tedy hranice seznamu.
KONEC = "cz.geokuk.core.program.KontrolaUmisteni"
VYNECHAT = re.compile(r"0x|Lambda|\$Proxy|\$\$|X11|Unix|Linux|Gtk|GTK|FontConfig|Fc[A-Z]|\.NacteniTrid$|\.GeokukMain$")


def tridy(jar):
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as slozka:
        log = os.path.join(slozka, "tridy.log")
        # Dálkové ovládání potlačí průvodce prvním spuštěním.
        p = subprocess.Popen(["java", "-Xmx1g", "-Xlog:class+load:file=" + log, "-Dgeokuk.data=" + os.path.join(slozka, "data"),
                              "-Duser.home=" + slozka, "-Dgeokuk.bezNacteniTrid=true", "-jar", jar, "--ovladani=0"],
                             stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        try:
            p.wait(8)
        except subprocess.TimeoutExpired:
            p.kill()
            p.wait()
        vysledek = []
        with open(log, encoding="utf-8", errors="replace") as f:
            for radek in f:
                m = re.search(r"\] (\S+) source: (.*)", radek)
                if not m:
                    continue
                if m[1] == KONEC:
                    return vysledek
                if "shared objects" not in m[2] and not VYNECHAT.search(m[1]):
                    vysledek.append(m[1])
        sys.exit("Okno se neotevřelo, třída %s se nenačetla." % KONEC)


def main():
    prvni, druhy = tridy(sys.argv[1]), set(tridy(sys.argv[1]))
    spolecne = [t for t in dict.fromkeys(prvni) if t in druhy]
    with open(VYSTUP, "w", encoding="ascii", newline="\n") as f:
        f.write("\n".join(spolecne) + "\n")
    print("%d tříd" % len(spolecne))


if __name__ == "__main__":
    main()
