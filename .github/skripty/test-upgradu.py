#!/usr/bin/env python3
"""Zkouška přechodu ze starší verze: stará verze si vytvoří profil a cache, pak ji nahradí kandidát stejně jako aktualizace z programu.

  test-upgradu.py KOREN --stary geokuk.jar start.jar --novy geokuk.jar start.jar [--java java] [--runtime SLOZKA] [--mapy SLOZKA]

KOREN je prázdná složka, ve které vznikne GeoKuk/{program,data}. Postup:
1. program/ dostane starý geokuk.jar a start.jar (a případně přibalenou Javu --runtime), data/ nastavení bez kontroly aktualizací a offline mapu;
2. spustí se stará verze přes start.jar, přepne se na offline mapu (vznikne cache dlaždic), nastaví se poloha a program se ukončí přes menu;
3. nahradí se jako při aktualizaci: nový jar jako geokuk.jar.new, nový start.jar;
4. spustí se kandidát nad stejnými daty, ověří se nastavení, soubory v cache a log, ukončí se a spustí se ještě jednou.
S --aktualizace krok 3 udělá sama stará verze: Nápověda > Zkontrolovat aktualizace proti místní náhražce GitHubu (falesny_github.py), stažení a restart. Před tím se
(s --java-stara) ověří, že na starší Javě novou verzi odmítne a program nezmění. Profil má téma, cestu, zdroje a výlet uživatele a po přechodu musí zůstat stejný.
Výsledek jde do výstupu a do souhrnu běhu; končí kódem 1, když se něco nepovedlo.
"""
import argparse
import contextlib
import json
import os
import re
import shutil
import socket
import subprocess
import sys
import time
import urllib.parse
import urllib.request
import xml.etree.ElementTree as ET
import zipfile

from falesny_github import KATALOG, FalesnyGithub

OKNO = "Otevřeno okno: GeoKuk"
NASTAVENI = ('<?xml version="1.0" encoding="UTF-8" standalone="no"?>'
             '<!DOCTYPE preferences SYSTEM "http://java.sun.com/dtd/preferences.dtd">'
             '<preferences EXTERNAL_XML_VERSION="1.0"><root type="user"><map/><node name="geokuk"><map/><node name="current"><map/>'
             '<node name="vseobecne"><map><entry key="nextUpdateCheckTimestamp" value="9223372036854775807"/></map></node></node></node></root></preferences>')

# Profil uživatele pro --aktualizace, klíče a hodnoty tak, jak je ukládá 6.4.3.
PROFIL = {
    "": {"offlineMapaTema": "${GeoKuk}/data/offline-mapy/moje.xml", "offlineMapaPismo": "120", "offlineMapyDir": "${GeoKuk}/data/offline-mapy", "offlineMapyDir_active": "true"},
    "vseobecne": {"nextUpdateCheckTimestamp": "9223372036854775807", "dalkoveOvladani": "true"},
    "umisteniSouboru": {"kesDir": "${GeoKuk}/data/moje-kese", "kesDir_active": "true"},
    "kesoid": {"blokovaneZdroje": "${GeoKuk}/data/moje-kese/vypnute.gpx;", "vypnuteTypyZdroju": "GSAK;"},
    "vylet": {"aktualniSoubor": "${GeoKuk}/data/cesty/vikend.gpx", "jeOtevrenyVylet": "true"},
    "kteremapy": {"mapovePodklady": "OFFLINE_MF"},
    "domacisouradnice": {"hc": "50.1,14.4"},
}
# Kešoidy zapnutého a vypnutého zdroje.
KESE, VYPNUTE_KESE = 3, 4
VYLET = "GC0001\n"
# Poloha okna a mapy a otisky, které si program počítá sám; casNenalezu nová verze záměrně odstraňuje.
SMI_SE_ZMENIT = r"^(okno|uvodnisouradnice)/|^vseobecne/(nextUpdateCheckTimestamp|prehledovaMapaOtisk)$|^gsak/casNenalezu$|^kesoid/casyDatZdroju$"
OVLADANI_PORT = 48321

problemy = []
souhrn = []


def ocekavej(plati, popis):
    print(("OK: " if plati else "CHYBA: ") + popis, flush=True)
    if not plati:
        problemy.append(popis)


def info(radek):
    print(radek, flush=True)
    souhrn.append(radek)


def verze_jaru(jar):
    with zipfile.ZipFile(jar) as z:
        for r in z.read("META-INF/MANIFEST.MF").decode("utf-8", "replace").splitlines():
            if r.startswith("Geokuk-Version:"):
                return r.split(":", 1)[1].strip()
    return "?"


class Beh:
    """Jeden běh programu přes start.jar s dálkovým ovládáním."""

    def __init__(self, koren, java, nazev, env=None):
        self.koren, self.nazev = koren, nazev
        self.data = os.path.join(koren, "data")
        self.log = os.path.join(self.data, "log", "geokuk.log")
        self.ovladani = os.path.join(self.data, "ovladani.properties")
        with contextlib.suppress(OSError):
            os.remove(self.ovladani)
        self.zacatek = time.perf_counter()
        with open(os.path.join(koren, nazev + ".out"), "wb") as vystup:
            self.proces = subprocess.Popen([java, "-XX:-UsePerfData", "-jar", os.path.join(koren, "program", "start.jar"), "--ovladani=0", "--ovladani-devel"], cwd=koren,
                                           stdout=vystup, stderr=subprocess.STDOUT, env=env)
        self.port = self.token = None

    def pocet_oken_v_logu(self):
        try:
            with open(self.log, encoding="utf-8", errors="replace") as f:
                return f.read().count(OKNO)
        except OSError:
            return 0

    def cekej_na_okno(self, predtim, limit=120):
        konec = time.time() + limit
        while time.time() < konec:
            # Spouštěč start.jar program spustí a sám skončí, proto jeho konec nic neznamená; chyba spouštěče je nenulový kód.
            if self.proces.poll() not in (None, 0):
                return None
            if self.pocet_oken_v_logu() > predtim:
                self.start_ms = int((time.perf_counter() - self.zacatek) * 1000)
                return self.start_ms
            time.sleep(0.2)
        return None

    def pripoj_ovladani(self):
        konec = time.time() + 60
        while time.time() < konec:
            try:
                with open(self.ovladani, encoding="utf-8") as f:
                    p = dict(r.split("=", 1) for r in f.read().splitlines() if "=" in r and not r.startswith("#"))
                self.port, self.token = p["port"], p["token"]
                return True
            except (OSError, KeyError):
                time.sleep(0.2)
        return False

    def volej(self, metoda, adresa, **parametry):
        url = "http://127.0.0.1:%s%s" % (self.port, adresa)
        if parametry:
            url += "?" + urllib.parse.urlencode(parametry)
        pozadavek = urllib.request.Request(url, method=metoda, headers={"Authorization": "Bearer " + self.token} if self.token else {})
        with urllib.request.build_opener(urllib.request.ProxyHandler({})).open(pozadavek, timeout=60) as odpoved:
            text = odpoved.read().decode("utf-8", "replace")
        try:
            return json.loads(text)
        except ValueError:
            return text

    def bezi(self):
        try:
            socket.create_connection(("127.0.0.1", int(self.port)), timeout=2).close()
            return True
        except OSError:
            return False

    def ukonci(self):
        try:
            self.volej("POST", "/menu", cesta="Soubor > Konec")
        except Exception as e:  # ovladání se může zavřít dřív, než odpoví
            print("Konec přes menu: %s" % e)
        konec = time.time() + 60
        while time.time() < konec:
            if not self.bezi():
                time.sleep(3)  # nastavení a cache se dopisují při ukončení
                return True
            time.sleep(0.5)
        print("Program se přes menu neukončil, ukončuji ho signálem.")
        print("::group::Vlákna neukončeného programu")
        vypis_vlakna(self.koren)
        print("::endgroup::", flush=True)
        ukonci_zbytky(self.koren)
        time.sleep(5)
        return False


def konec_souboru(cesta, radku=60):
    try:
        with open(cesta, encoding="utf-8", errors="replace") as f:
            return "".join(f.readlines()[-radku:])
    except OSError as e:
        return "(nejde přečíst: %s)" % e


def procesy(koren):
    """Čísla procesů spuštěných ze zkoušené složky."""
    if os.name == "nt":
        prikaz = ["powershell", "-NoProfile", "-Command",
                  "Get-CimInstance Win32_Process | Where-Object { $_.Name -like 'java*' -and $_.CommandLine -like '*%s*' } | ForEach-Object { $_.ProcessId }" % koren.replace("'", "''")]
    else:
        prikaz = ["pgrep", "-f", koren]
    return subprocess.run(prikaz, capture_output=True, text=True, timeout=60).stdout.split()


def vypis_vlakna(koren):
    """Co dělají vlákna procesů, které ještě běží: podle nich je vidět, na čem ukončení nebo start visí."""
    try:
        cisla = procesy(koren)
    except (OSError, subprocess.SubprocessError) as e:
        print("Běžící procesy nejde zjistit: %s" % e)
        return
    print("--- Běžící procesy: %s" % (", ".join(cisla) or "žádné"))
    for cislo in cisla:
        print("--- Vlákna procesu %s" % cislo, flush=True)
        try:
            v = subprocess.run(["jcmd", cislo, "Thread.print"], stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=30)
            print(v.stdout.decode("utf-8", "replace"))
        except (OSError, subprocess.SubprocessError) as e:
            print("Vlákna nejde vypsat: %s" % e)


def diagnostika(beh):
    """Při neotevřeném okně vypíše, co se stalo: kód spouštěče, výstup, konec logu a vlákna běžících procesů."""
    print("::group::Diagnostika %s (kód spouštěče %s)" % (beh.nazev, beh.proces.poll()))
    print("--- %s.out (posledních 60 řádků)" % beh.nazev)
    print(konec_souboru(os.path.join(beh.koren, beh.nazev + ".out")))
    print("--- geokuk.log (posledních 60 řádků)")
    print(konec_souboru(beh.log))
    vypis_vlakna(beh.koren)
    print("::endgroup::", flush=True)


def ukonci_zbytky(koren):
    """Zabije procesy Javy, které zůstaly viset ve zkoušené složce."""
    try:
        if os.name == "nt":
            subprocess.run(["powershell", "-NoProfile", "-Command",
                            "Get-CimInstance Win32_Process | Where-Object { $_.Name -like 'java*' -and $_.CommandLine -like '*%s*' } | ForEach-Object { Stop-Process -Id $_.ProcessId -Force }" % koren.replace("'", "''")],
                           timeout=60)
        else:
            subprocess.run(["pkill", "-f", koren], timeout=60)
    except Exception as e:
        print("Úklid procesů: %s" % e)


def pole(stav, klic):
    return str(stav.get(klic)) if isinstance(stav, dict) else "?"


def soubory(slozka):
    vysledek = {}
    for koren, _, nazvy in os.walk(slozka):
        for n in nazvy:
            cesta = os.path.join(koren, n)
            vysledek[os.path.relpath(cesta, slozka).replace(os.sep, "/")] = os.path.getsize(cesta)
    return vysledek


def radky_logu(log, vzor):
    try:
        with open(log, encoding="utf-8", errors="replace") as f:
            return [r.rstrip() for r in f if re.search(vzor, r)]
    except OSError:
        return []


def gpx(obsah):
    return '<?xml version="1.0" encoding="UTF-8"?><gpx version="1.0" creator="zkouska" xmlns="http://www.topografix.com/GPX/1/0">%s</gpx>' % obsah


def kese(prvni, pocet):
    return gpx("".join('<wpt lat="50.%03d" lon="14.4"><name>GC%04d</name><sym>Geocache</sym><type>Geocache|Traditional Cache</type></wpt>' % (i, i)
                       for i in range(prvni, prvni + pocet)))


def zaloz_profil(data):
    uzly = "".join('<node name="%s"><map>%s</map></node>' % (u, polozky(p)) for u, p in PROFIL.items() if u)
    texty = {
        "nastaveni.xml": NASTAVENI[:NASTAVENI.index("<root")] + '<root type="user"><map/><node name="geokuk"><map/><node name="current"><map>%s</map>%s</node></node></root></preferences>'
                         % (polozky(PROFIL[""]), uzly),
        "offline-mapy/moje.xml": '<?xml version="1.0" encoding="UTF-8"?><rendertheme xmlns="http://mapsforge.org/renderTheme" version="5" map-background="#ffeecc">'
                                 '<rule e="way" k="highway" v="*"><line stroke="#804000" stroke-width="1"/></rule></rendertheme>',
        "moje-kese/zapnute.gpx": kese(1, KESE),
        "moje-kese/vypnute.gpx": kese(101, VYPNUTE_KESE),
        "cesty/vikend.gpx": gpx('<trk><name>Víkend</name><trkseg><trkpt lat="50.000" lon="14.400"/><trkpt lat="50.010" lon="14.410"/></trkseg></trk>'),
        "vylety/lovim.ggt": VYLET,
    }
    for jmeno, text in texty.items():
        cesta = os.path.join(data, jmeno)
        os.makedirs(os.path.dirname(cesta), exist_ok=True)
        with open(cesta, "w", encoding="utf-8", newline="") as f:
            f.write(text)


def polozky(hodnoty):
    return "".join('<entry key="%s" value="%s"/>' % p for p in hodnoty.items())


def nastaveni(data):
    """Uložené nastavení jako {uzel/klíč: hodnota}."""
    vysledek = {}

    def projdi(uzel, cesta):
        for e in uzel.findall("map/entry"):
            vysledek[cesta + e.get("key")] = e.get("value")
        for u in uzel.findall("node"):
            projdi(u, cesta + u.get("name") + "/")
    projdi(ET.parse(os.path.join(data, "nastaveni.xml")).find("root/node[@name='geokuk']/node[@name='current']"), "")
    return vysledek


def over_profil(kdo, data, stav, pred=None):
    """Zdroje, výlet, cesta a téma uživatele; s nastavením pred i to, že se žádná jeho hodnota nezměnila."""
    ocekavej(pole(stav, "waypointu") == str(KESE), "%s: načtený je jen zapnutý zdroj, %d kešoidy (%s)" % (kdo, KESE, pole(stav, "waypointu")))
    with open(os.path.join(data, "vylety", "lovim.ggt"), encoding="utf-8") as f:
        ocekavej(f.read().split() == VYLET.split(), "%s: výlet lovim.ggt zůstal" % kdo)
    ted = nastaveni(data)
    for uzel, hodnoty in PROFIL.items():
        for klic, hodnota in hodnoty.items():
            cesta = (uzel + "/" if uzel else "") + klic
            if not re.search(SMI_SE_ZMENIT, cesta):
                ocekavej(ted.get(cesta) == hodnota, "%s: nastavení %s = %s (%s)" % (kdo, cesta, hodnota, ted.get(cesta)))
    if pred is not None:
        zmeny = ["%s: %s -> %s" % (k, h, ted.get(k)) for k, h in sorted(pred.items()) if ted.get(k) != h and not re.search(SMI_SE_ZMENIT, k)]
        ocekavej(not zmeny, "%s: hodnoty nastavení staré verze (%d) se nezměnily: %s" % (kdo, len(pred), "; ".join(zmeny) or "žádná změna"))


def over_cestu(kdo, beh):
    """Uložit cesty jako... je povolené, jen když je načtená cesta."""
    povoleno = [p["povoleno"] for p in beh.volej("GET", "/menu") if p["cesta"].startswith("Cesty > Uložit cesty (gpx) jako")]
    ocekavej(povoleno == [True], "%s: otevřená cesta z minula se načetla" % kdo)


def over_katalog(data, katalog, github):
    """Nová verze si jednou stáhne katalog vrstev, uloží ho ke složce map a z kopie ho umí načíst."""
    slozka = os.path.join(data, "offline-mapy", "layers")
    try:
        with open(os.path.join(slozka, "layers.json"), "rb") as f:
            ulozeny = f.read()
    except OSError:
        ulozeny = None
    ocekavej(ulozeny == katalog, "nová verze uložila katalog vrstev layers.json (%s B)" % (len(ulozeny) if ulozeny else "chybí, 0"))
    ocekavej(os.path.isfile(os.path.join(slozka, "layers.json.etag")), "ke katalogu vrstev je uložený ETag")
    ocekavej(github.pocet(KATALOG) == 1, "čerstvý katalog vrstev se při dalších startech nestahuje znovu (staženo %dkrát)" % github.pocet(KATALOG))
    vady = radky_logu(os.path.join(data, "log", "geokuk.log"), r"[Kk]atalog vrstev .*nejde")
    ocekavej(not vady, "katalog vrstev šel stáhnout i načíst: %s" % (" | ".join(vady[:3]) or "bez chyb"))


def nactena_temata(data):
    return radky_logu(os.path.join(data, "log", "geokuk.log"), r"Téma offline mapy .*moje\.xml načteno")


def dialog(beh, titulek, limit=60):
    """Počká na okno s titulkem a vrátí jeho popis, nebo None."""
    konec = time.time() + limit
    while time.time() < konec:
        for okno in beh.volej("GET", "/okna"):
            if okno["titulek"] == titulek:
                return okno
        time.sleep(0.5)
    return None


def nabidka_aktualizace(beh, nova_verze):
    """Najde novou verzi z menu programu a potvrdí ji; vrátí dialog s výsledkem."""
    beh.volej("POST", "/menu", cesta="Nápověda > Zkontrolovat aktualizace...")
    nabidka = dialog(beh, "Nová verze programu")
    ocekavej(nabidka is not None and nova_verze in nabidka["text"], "stará verze nabídla verzi %s" % nova_verze)
    if nabidka is None:
        return None
    beh.volej("POST", "/okna/tlacitko", titulek="Nová verze programu", text="Aktualizovat")
    vysledek = dialog(beh, "Aktualizace")
    print("Výsledek aktualizace: %s" % json.dumps(vysledek, ensure_ascii=False))
    return vysledek


def odmitnuti_na_stare_jave(koren, java, env, github, nova_verze):
    """Na Javě starší než nejnižší pro novou verzi se nic nestáhne a program zůstane, jaký byl."""
    program = os.path.join(koren, "program")
    pred = {n: verze_nebo_velikost(os.path.join(program, n)) for n in os.listdir(program)}
    beh = Beh(koren, java, "stara-java", env)
    if beh.cekej_na_okno(0) is None or not beh.pripoj_ovladani():
        ocekavej(False, "stará verze na starší Javě otevřela okno")
        diagnostika(beh)
        return
    vysledek = nabidka_aktualizace(beh, nova_verze)
    ocekavej(vysledek is not None and "potřebuje Javu" in vysledek["text"], "na starší Javě stará verze řekne, že nová potřebuje novější Javu")
    if vysledek is not None:
        info("| Odpověď na starší Javě | %s |" % vysledek["text"].split("\n")[0])
        beh.volej("POST", "/okna/zavri", titulek="Aktualizace")
    ocekavej(beh.ukonci(), "stará verze na starší Javě se ukončila sama přes menu")
    ocekavej(github.pocet(".jar") == 0, "na starší Javě se nová verze nestahovala")
    po = {n: verze_nebo_velikost(os.path.join(program, n)) for n in os.listdir(program)}
    ocekavej(po == pred, "na starší Javě se složka programu nezměnila (%s)" % po)


def verze_nebo_velikost(cesta):
    return verze_jaru(cesta) if os.path.basename(cesta) == "geokuk.jar" else os.path.getsize(cesta) if os.path.isfile(cesta) else "složka"


def aktualizuj_z_programu(beh, nova_verze):
    """Stáhne novou verzi z programu, dá Restartovat a počká, až se nová verze sama ozve."""
    okna_pred = beh.pocet_oken_v_logu()
    vysledek = nabidka_aktualizace(beh, nova_verze)
    ocekavej(vysledek is not None and "Restartovat" in vysledek["tlacitka"], "stará verze novou stáhla a nabídla restart")
    if vysledek is None or "Restartovat" not in vysledek["tlacitka"]:
        return False
    beh.volej("POST", "/okna/tlacitko", titulek="Aktualizace", text="Restartovat")
    if beh.cekej_na_okno(okna_pred) is None:
        ocekavej(False, "po restartu se otevřelo okno nové verze")
        diagnostika(beh)
        return False
    # Po restartu program běží bez parametrů, ovládání má z nastavení: pevný port a jen příkazy bez tokenu.
    nova = Beh.__new__(Beh)
    nova.port, nova.token = OVLADANI_PORT, None
    konec = time.time() + 30
    while not nova.bezi() and time.time() < konec:
        time.sleep(0.5)
    verze = pole(nova.volej("GET", "/stav"), "verze") if nova.bezi() else "neodpovídá"
    ocekavej(verze == nova_verze, "po restartu z programu běží verze %s (%s)" % (nova_verze, verze))
    time.sleep(10)
    ukonci_zbytky(beh.koren)
    time.sleep(3)
    return True


SITOVE_CHYBY = r"stahování dlaždice|UnknownHost|Connection refused|ConnectException|NoRouteToHost"


def main():
    # Windows má výchozí kódování konzole cp1252, české znaky by skript shodily.
    sys.stdout.reconfigure(encoding="utf-8")
    sys.stderr.reconfigure(encoding="utf-8")
    a = argparse.ArgumentParser()
    a.add_argument("koren")
    a.add_argument("--stary", nargs=2, metavar=("GEOKUK_JAR", "START_JAR"), help="vydaná starší verze; bez ní se zkouší jen nová verze (--jen-novy)")
    a.add_argument("--novy", nargs=2, required=True, metavar=("GEOKUK_JAR", "START_JAR"))
    a.add_argument("--jen-novy", action="store_true", help="bez staré verze: nová verze dvakrát po sobě nad čistými daty")
    a.add_argument("--java", default="java")
    a.add_argument("--runtime")
    a.add_argument("--mapy", help="složka s offline mapou (soubory .map)")
    a.add_argument("--podklad", default="OFFLINE_MF", help="podklad, který stará verze nastaví (starší řady offline mapu nemají)")
    a.add_argument("--bez-site", action="store_true", help="program nesmí na internet (dlaždice online podkladu), chyby sítě se v logu nepočítají")
    a.add_argument("--poskodit-cache", action="store_true", help="mezi starou a novou verzí poškodit tiles.sqlite a nechat zbytky .vadna a .new")
    a.add_argument("--ocekavej-cds", action="store_true", help="po 2. startu musí být v data/cds hotový archiv tříd (runtime se základním archivem)")
    a.add_argument("--aktualizace", action="store_true", help="novou verzi stáhne a spustí stará verze sama z místní náhražky GitHubu; profil s tématem, cestou a zdroji")
    a.add_argument("--java-stara", help="Java starší než nejnižší pro novou verzi: aktualizace ji musí odmítnout (jen s --aktualizace)")
    a.add_argument("--katalog", help="layers.json, který náhražka GitHubu nabídne nové verzi (jen s --aktualizace; bez něj vestavěný)")
    arg = a.parse_args()
    if not arg.jen_novy and not arg.stary:
        a.error("chybí --stary (nebo --jen-novy)")

    koren = os.path.abspath(os.path.join(arg.koren, "GeoKuk"))
    program, data = os.path.join(koren, "program"), os.path.join(koren, "data")
    os.makedirs(program)
    os.makedirs(os.path.join(data, "offline-mapy"))
    zacatecni = arg.novy if arg.jen_novy else arg.stary
    shutil.copy(zacatecni[0], os.path.join(program, "geokuk.jar"))
    shutil.copy(zacatecni[1], os.path.join(program, "start.jar"))
    java = arg.java
    if arg.runtime:
        shutil.copytree(arg.runtime, os.path.join(program, "runtime"))
        java = os.path.join(program, "runtime", "bin", "java.exe" if os.name == "nt" else "java")
    if arg.mapy:
        for f in os.listdir(arg.mapy):
            if f.endswith(".map"):
                shutil.copy(os.path.join(arg.mapy, f), os.path.join(data, "offline-mapy", f))
    with open(os.path.join(data, "nastaveni.xml"), "w", encoding="utf-8") as f:
        f.write(NASTAVENI)
    env = dict(os.environ)
    github = None
    if arg.aktualizace:
        zaloz_profil(data)
        with zipfile.ZipFile(arg.novy[0]) as z:
            vydani = {"java.properties": z.read("java.properties")}
            katalog = z.read("cz/geokuk/plugins/mapy/sprava/layers.json")
        if arg.katalog:
            with open(arg.katalog, "rb") as f:
                katalog = f.read()
        for jmeno, cesta in zip(("geokuk.jar", "start.jar"), arg.novy):
            with open(cesta, "rb") as f:
                vydani[jmeno] = f.read()
        github = FalesnyGithub(os.path.join(os.path.abspath(arg.koren), "github"), verze_jaru(arg.novy[0]), vydani, katalog)
        env["JAVA_TOOL_OPTIONS"] = (env.get("JAVA_TOOL_OPTIONS", "") + " " + github.java_prepinace()).strip()
    if arg.bez_site:
        proxy = "-Dhttp.proxyHost=127.0.0.1 -Dhttp.proxyPort=9 -Dhttps.proxyHost=127.0.0.1 -Dhttps.proxyPort=9 -Dhttp.nonProxyHosts=localhost|127.0.0.1"
        env["JAVA_TOOL_OPTIONS"] = (env.get("JAVA_TOOL_OPTIONS", "") + " " + proxy).strip()
    stara_verze = "-" if arg.jen_novy else verze_jaru(arg.stary[0])
    nova_verze = verze_jaru(arg.novy[0])
    if not arg.jen_novy:
        info("| Stará verze | %s |" % stara_verze)
    info("| Nová verze | %s |" % nova_verze)
    verze_javy = [r for r in subprocess.run([java, "-version"], capture_output=True, text=True).stderr.splitlines() if "version" in r and "Picked up" not in r]
    info("| Java | %s |" % (verze_javy[0] if verze_javy else "?"))
    info("| Základní archiv Javy (classes.jsa) | %s |" % ("je" if any(os.path.isfile(os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(java))), d, "server", n)) for d in ("bin", "lib") for n in ("classes.jsa", "classes_nocoops.jsa")) else "není"))

    pred = {}
    nastaveni_pred = None
    if not arg.jen_novy:
        if arg.java_stara:
            odmitnuti_na_stare_jave(koren, arg.java_stara, env, github, nova_verze)
        # 1. Stará verze vytvoří profil.
        stary = Beh(koren, java, "stary", env)
        ms = stary.cekej_na_okno(stary.pocet_oken_v_logu())
        ocekavej(ms is not None, "stará verze %s otevřela okno" % stara_verze)
        if ms is None:
            diagnostika(stary)
            return konec()
        ocekavej(stary.pripoj_ovladani(), "stará verze: dálkové ovládání odpovídá")
        stary.volej("POST", "/podklad", jmeno=arg.podklad)
        stary.volej("POST", "/pozice", lat="50.003", lon="14.405", meritko="15")
        time.sleep(15)
        stav_stary = stary.volej("GET", "/stav")
        print("Stav staré verze: %s" % json.dumps(stav_stary, ensure_ascii=False))
        ocekavej(pole(stav_stary, "podklad") == arg.podklad, "stará verze má podklad %s (%s)" % (arg.podklad, pole(stav_stary, "podklad")))
        if arg.aktualizace:
            over_profil("stará verze", data, stav_stary)
            over_cestu("stará verze", stary)
            nastaveni_pred = nastaveni(data)
            if not aktualizuj_z_programu(stary, nova_verze):
                return konec()
        else:
            ocekavej(stary.ukonci(), "stará verze se ukončila sama přes menu")
        cache = {k: v for k, v in soubory(data).items() if k.startswith("cache/")}
        info("| Cache po staré verzi | %s |" % (", ".join("%s %d kB" % (k, v // 1024) for k, v in sorted(cache.items())) or "žádná"))
        ocekavej(any(k.endswith("tiles.sqlite") and v > 0 for k, v in cache.items()), "stará verze založila cache dlaždic")
        ocekavej(os.path.isfile(os.path.join(data, "nastaveni.xml")), "stará verze uložila nastavení")

        if arg.poskodit_cache:
            tiles = os.path.join(data, "cache", "tiles.sqlite")
            if os.path.isfile(tiles):
                with open(tiles, "r+b") as f:
                    f.write(b"\xff" * 4096)
            for nazev, kb in (("tiles.sqlite.vadna", 3072), ("tiles.sqlite.vadna.1", 1024), ("tiles.sqlite.new", 2048)):
                with open(os.path.join(data, "cache", nazev), "wb") as f:
                    f.write(os.urandom(kb * 1024))
            info("| Před přechodem | poškozený tiles.sqlite, zbylé tiles.sqlite.vadna, .vadna.1 a .new |")

        # 2. Výměna jako při aktualizaci z programu: nový jar jako .new, nový start.jar.
        if not arg.aktualizace:
            shutil.copy(arg.novy[0], os.path.join(program, "geokuk.jar.new"))
            shutil.copy(arg.novy[1], os.path.join(program, "start.jar"))
        pred = soubory(data)

    # 3. Nová verze nad stejnými daty, dvakrát po sobě.
    for poradi in (1, 2):
        beh = Beh(koren, java, "novy%d" % poradi, env)
        okna_pred = beh.pocet_oken_v_logu()
        temat_pred = len(nactena_temata(data))
        ms = beh.cekej_na_okno(okna_pred)
        ocekavej(ms is not None, "%d. start nové verze otevřel okno" % poradi)
        if ms is None:
            diagnostika(beh)
            break
        info("| %d. start nové verze: okno za | %d ms |" % (poradi, ms))
        ocekavej(beh.pripoj_ovladani(), "%d. start: dálkové ovládání odpovídá" % poradi)
        if arg.jen_novy and poradi == 1:
            beh.volej("POST", "/podklad", jmeno=arg.podklad)
            beh.volej("POST", "/pozice", lat="50.003", lon="14.405", meritko="15")
        time.sleep(20)
        stav = beh.volej("GET", "/stav")
        print("Stav %d. startu: %s" % (poradi, json.dumps(stav, ensure_ascii=False)))
        ocekavej(pole(stav, "verze") == nova_verze, "%d. start: běží verze %s (%s)" % (poradi, nova_verze, pole(stav, "verze")))
        if not arg.jen_novy or poradi == 2:
            ocekavej(pole(stav, "podklad") == arg.podklad, "%d. start: podklad %s z nastavení zůstal (%s)" % (poradi, arg.podklad, pole(stav, "podklad")))
        if arg.aktualizace:
            over_cestu("%d. start" % poradi, beh)
            ocekavej(len(nactena_temata(data)) > temat_pred, "%d. start: offline mapa se kreslí tématem uživatele" % poradi)
        ocekavej(beh.ukonci(), "%d. start: program se ukončil sám přes menu" % poradi)
        if arg.aktualizace:
            over_profil("%d. start" % poradi, data, stav, nastaveni_pred)
        if poradi == 1 and arg.ocekavej_cds:
            # Rozepsaný archiv mladší než 30 s se nepovyšuje, další start by ho nechal být.
            time.sleep(35)

    if not arg.jen_novy:
        ocekavej(verze_jaru(os.path.join(program, "geokuk.jar")) == nova_verze, "program/geokuk.jar je nová verze")
        ocekavej(not os.path.exists(os.path.join(program, "geokuk.jar.new")), "geokuk.jar.new po výměně nezůstal")
        ocekavej(os.path.isfile(os.path.join(program, "geokuk.jar.bak")), "starý jar zůstal jako geokuk.jar.bak")

    if arg.aktualizace:
        over_katalog(data, katalog, github)

    po = soubory(data)
    zbytky = sorted(k for k in po if re.search(r"\.(vadna(\.\d+)?|new|tmp)$", k) and k not in pred)
    zustalo = sorted(k for k in pred if re.search(r"\.(vadna(\.\d+)?|new|tmp)$", k) and k in po)
    if arg.poskodit_cache:
        info("| Zbylé soubory z přípravy po přechodu | %s |" % (", ".join(zustalo) or "žádné se nezachovaly"))
        info("| Nové soubory .vadna/.new/.tmp | %s |" % (", ".join(zbytky) or "žádné"))
        tiles = os.path.join(data, "cache", "tiles.sqlite")
        hlavicka = b""
        if os.path.isfile(tiles):
            with open(tiles, "rb") as f:
                hlavicka = f.read(16)
        ocekavej(hlavicka == b"SQLite format 3\x00", "po přechodu je tiles.sqlite platná databáze (hlavička %r)" % hlavicka)
    else:
        ocekavej(not zbytky, "po přechodu nevznikly zbytky .vadna/.new/.tmp: %s" % (zbytky or "žádné"))
        info("| Zbytky .vadna/.new/.tmp | %s |" % (", ".join(zbytky) or "žádné"))
        cache_po = {k: v for k, v in po.items() if k.startswith("cache/")}
        info("| Cache po nové verzi | %s |" % (", ".join("%s %d kB" % (k, v // 1024) for k, v in sorted(cache_po.items())) or "žádná"))
        ocekavej(any(k.endswith("tiles.sqlite") and v > 0 for k, v in cache_po.items()), "cache dlaždic zůstala")
    cds = sorted(k for k in po if k.startswith("cds/"))
    info("| Archiv tříd (data/cds) | %s |" % (", ".join(cds) or "není (přibalená Java bez základního archivu, nebo první běh)"))
    if arg.ocekavej_cds:
        ocekavej(any(k.startswith("cds/geokuk-") and k.endswith(".jsa") for k in cds), "po 2. startu je v data/cds hotový archiv tříd geokuk-*.jsa")

    chyby = radky_logu(os.path.join(data, "log", "geokuk.log"), r"\bERROR\b|Exception")
    if arg.bez_site or arg.aktualizace:
        chyby = [r for r in chyby if not re.search(SITOVE_CHYBY, r)]
    else:
        chyby = [r for r in chyby if "UnknownHost" not in r]
    if arg.poskodit_cache:
        info("| Chyby v logu při poškozené cache (očekávané) | %d |" % len(chyby))
        for r in chyby[:5]:
            print("  " + r[:220])
    else:
        ocekavej(not chyby, "v logu nejsou chyby (%d): %s" % (len(chyby), " | ".join(r[:200] for r in chyby[:5])))
    return konec()


def konec():
    vystup = os.environ.get("GITHUB_STEP_SUMMARY")
    if vystup:
        with open(vystup, "a", encoding="utf-8") as f:
            f.write("### %s\n| | |\n|---|---|\n" % os.environ.get("NAZEV_ZKOUSKY", "Zkouška přechodu ze starší verze") + "\n".join(souhrn) + "\n\n")
            f.write("**%s**\n" % ("V pořádku." if not problemy else "Chyby: " + "; ".join(problemy)))
    print("\nVÝSLEDEK: %s" % ("v pořádku" if not problemy else "%d chyb" % len(problemy)))
    return 1 if problemy else 0


if __name__ == "__main__":
    try:
        kod = main()
    finally:
        if len(sys.argv) > 1:
            ukonci_zbytky(os.path.abspath(os.path.join(sys.argv[1], "GeoKuk")))
    sys.exit(kod)
