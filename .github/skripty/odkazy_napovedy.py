#!/usr/bin/env python3
"""Zkontroluje, že odkazy nápovědy vedou na existující stránku a nadpis wiki, a vypíše zprávu v Markdownu.

Použití: odkazy_napovedy.py <NapovedaWiki.java> <složka s naklonovanou wiki>
Návratový kód 1, když některý odkaz nikam nevede. Kód 2 je chyba běhu (chybějící vstup, tabulka odkazů v jiném tvaru): kontrola nic neřekla.
"""
import re
import sys
import unicodedata
from pathlib import Path

VOLANI = re.compile(r'^\s*stranka\(', re.M)
ODKAZ = re.compile(r'^\s*stranka\("([^"]+)", "([^"]+)", (?:"([^"]+)"|null)\);', re.M)


def kotvy(text):
    """Kotvy nadpisů stránky, jak je tvoří GitHub: malá písmena, bez interpunkce, mezery jako pomlčky, opakovaný nadpis s číslem."""
    pocty = {}
    vysledek = set()
    v_kodu = False
    for radek in text.splitlines():
        if radek.lstrip().startswith("```"):
            v_kodu = not v_kodu
        nadpis = None if v_kodu else re.match(r"#{1,6}\s+(.*?)\s*#*\s*$", radek)
        if not nadpis:
            continue
        obsah = re.sub(r"!?\[([^\]]*)\]\([^)]*\)", r"\1", nadpis.group(1))
        kotva = re.sub(r"[^\w\- ]", "", obsah.lower()).replace(" ", "-")
        poradi = pocty.get(kotva, 0)
        pocty[kotva] = poradi + 1
        vysledek.add("%s-%d" % (kotva, poradi) if poradi else kotva)
    return vysledek


def nacti(zdroj, wiki):
    java = Path(zdroj).read_text(encoding="utf-8")
    odkazy = ODKAZ.findall(java)
    if not odkazy or len(odkazy) != len(VOLANI.findall(java)):
        raise ValueError("tabulka odkazů v %s má jiný tvar, než kontrola čte" % zdroj)
    stranky = {unicodedata.normalize("NFC", s.stem): s for s in Path(wiki).glob("*.md")}
    if not stranky:
        raise ValueError("ve složce %s nejsou stránky wiki" % wiki)
    return odkazy, {jmeno: kotvy(unicodedata.normalize("NFC", s.read_text(encoding="utf-8"))) for jmeno, s in stranky.items()}


def main():
    # Na Windows je výstup do roury ve výchozí znakové sadě systému, zpráva má diakritiku.
    sys.stdout.reconfigure(encoding="utf-8")
    sys.stderr.reconfigure(encoding="utf-8")
    if len(sys.argv) != 3:
        print(__doc__, file=sys.stderr)
        sys.exit(2)
    try:
        odkazy, stranky = nacti(sys.argv[1], sys.argv[2])
    except (OSError, ValueError) as e:
        print("Chyba kontroly: %s" % e, file=sys.stderr)
        sys.exit(2)
    chyby = []
    for tema, stranka, kotva in odkazy:
        if stranka not in stranky:
            chyby.append("- `%s`: stránka „%s“ ve wiki není" % (tema, stranka))
        elif kotva and kotva not in stranky[stranka]:
            chyby.append("- `%s`: na stránce „%s“ není nadpis s kotvou `#%s`" % (tema, stranka, kotva))
    if chyby:
        print("**Odkazy nápovědy, které nikam nevedou:**\n")
        print("\n".join(chyby) + "\n")
    print("Zkontrolováno odkazů: %d." % len(odkazy))
    sys.exit(1 if chyby else 0)


if __name__ == "__main__":
    main()
