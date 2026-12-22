#!/usr/bin/env bash
# Měření výkonu: stará verze proti nové na stejných syntetických datech.
#
#   vykon/mer.sh [STARA_REF] [NOVA_REF]      výchozí origin/main a HEAD
#
# Proměnné:
#   CO        části: db (načtení databází GeoGetu a GSAKu), hint, kresleni, program (spuštěný program),
#             start (čas do otevření okna, medián ze START_BEHU střídavých běhů; končí chybou, když je nová verze
#             o víc než START_PRAH procent pomalejší; ve výchozích není),
#             kesoidy (kreslení ikon a teček pro počty v IKONY a TECKY, jen nová verze; ve výchozích není),
#             paralelne (obě databáze naráz v 1 a 2 vláknech, jen nová verze; ve výchozích není),
#             offline (vykreslování offline mapy .map, jen nová verze; ve výchozích není),
#             výchozí db hint kresleni program
#   N, POPIS  keší v databázích a délka popisu (100000, 20000)
#   MAPY, TEMA, MISTO, ZOOMY, VLAKNA  offline mapa: složka s .map (výchozí syntetická testovací mapa), téma,
#             místo lat,lon, zoomy a počty vláken (výchozí 50.003,14.405, 13,15,17 a 1,2)
#   PRACOVNI  složka pro worktree a databáze (výchozí target/vykon)
#   VYSTUP    soubor s výsledkem (výchozí PRACOVNI/<stroj>-<datum>.txt)
set -euo pipefail

SADA="$(cd "$(dirname "$0")" && pwd)"
REPO="$(cd "$SADA/.." && pwd)"
STARA="${1:-origin/main}"
NOVA="${2:-HEAD}"
CO="${CO:-db hint kresleni program}"
N="${N:-100000}"
POPIS="${POPIS:-20000}"
PRACOVNI="${PRACOVNI:-$REPO/target/vykon}"
mkdir -p "$PRACOVNI"
VYSTUP="${VYSTUP:-$PRACOVNI/$(hostname)-$(date +%Y-%m-%d-%H%M).txt}"
PY="$(command -v python3 || command -v python)"
SEP=":"
nativni() { echo "$1"; }
case "$(uname -s)" in
	MINGW* | MSYS* | CYGWIN*)
		SEP=";"
		nativni() { cygpath -w "$1"; }
		;;
esac
LINUX=""
[ "$(uname -s)" = Linux ] && LINUX=1

# Sestaví verzi do worktree a vypíše classpath s harnessem (třídy + závislosti).
priprav() {
	local jmeno="$1" ref="$2" wt="$PRACOVNI/$1"
	git -C "$REPO" worktree remove --force "$wt" >/dev/null 2>&1 || rm -rf "$wt"
	git -C "$REPO" worktree add -q --detach "$wt" "$ref" >&2
	(cd "$wt" && ./mvnw -B -q package -DskipTests >&2 && ./mvnw -B -q dependency:build-classpath -Dmdep.outputFile=cp.txt >&2)
	mkdir -p "$wt/mer"
	local cp
	cp="$(nativni "$wt/target/classes")$SEP$(cat "$wt/cp.txt")"
	# Harness, který verze neumí (třeba hint z databáze ve staré), se přeskočí.
	local f
	for f in $(cd "$wt/vykon/src" && find . -name '*.java'); do
		javac -nowarn -encoding UTF-8 -d "$(nativni "$wt/mer")" -cp "$cp" "$(nativni "$wt/vykon/src/$f")" 2>/dev/null || echo "  ($jmeno: $f nejde přeložit, přeskočeno)" >&2
	done
	echo "$(nativni "$wt/mer")$SEP$cp"
}

java_() { java -Xmx3g -Djava.awt.headless=true -Dstdout.encoding=UTF-8 "$@" 2>/dev/null; }

# Vyhodí soubor z cache operačního systému (jen Linux).
studena() { "$PY" -c "import os,sys;fd=os.open(sys.argv[1],os.O_RDONLY);os.posix_fadvise(fd,0,0,os.POSIX_FADV_DONTNEED)" "$1" 2>/dev/null || true; }

KOL="${KOL:-5}"
# Kola se střídají ABBA, aby pořadí nezvýhodnilo žádnou verzi: vypíše dvojice "kolo verze".
stridave() {
	local i
	for ((i = 1; i <= $1; i++)); do
		if ((i % 2)); then echo "$i stara"; echo "$i nova"; else echo "$i nova"; echo "$i stara"; fi
	done
}
cp_verze() { if [ "$1" = nova ]; then echo "$CP_NOVA"; else echo "$CP_STARA"; fi; }

# Smoke testy s velkými daty ve worktree verze: program se spustí celý, s oknem.
program() {
	local wt="$PRACOVNI/$1" displej=()
	if [ -n "$LINUX" ] && [ -z "${DISPLAY:-}" ]; then
		displej=(xvfb-run -a -s "-screen 0 1400x900x24")
	fi
	rm -rf "$wt/target/smoke"
	(cd "$wt" && "${displej[@]}" ./mvnw -B -q -P smoke verify -Dspotbugs.skip=true -Dtest=Zadny -Dsurefire.failIfNoSpecifiedTests=false \
		-Dsmoke.velka.kesi="${GPX_KESI:-100000}" -Dsmoke.db.kesi="${DB_KESI:-200000}" -Dsmoke.db.wpt="${DB_WPT:-200000}" -Dsmoke.xmx=3g \
		-Dit.test='SmokeIT#velkaData+velkaDatabazeGeogetu+velkaDatabazeGsaku' >"$wt/smoke.log" 2>&1 </dev/null) || { echo "  (smoke testy skončily chybou)"; grep -m5 -E "ERROR|FAIL" "$wt/smoke.log" || true; }
	local beh zprava
	for beh in velka geoget gsak; do
		zprava="$wt/target/smoke/$beh/$beh.properties"
		if [ -f "$zprava" ]; then
			echo "program;$2;$1;$beh;okno=$(hodnota "$zprava" start.oknoMs);kese=$(hodnota "$zprava" start.keseMs);pamet=$(hodnota "$zprava" pamet.mb);spicka=$(hodnota "$zprava" pamet.spickaMb);edtstart=$(hodnota "$zprava" edt.startMs);edt=$(hodnota "$zprava" edt.nejdelsiMs);wpt=$(hodnota "$zprava" kese.wpt)"
		else
			echo "program;$2;$1;$beh;bez výsledku"
		fi
	done
}

hodnota() { grep -m1 "^$2=" "$1" | cut -d= -f2- | tr -d '\r'; }

{
	echo "# Měření $(date '+%Y-%m-%d %H:%M'), $(hostname), $(uname -s), $(nproc 2>/dev/null || echo ?) CPU, $(java -version 2>&1 | grep -v JAVA_TOOL | head -1)"
	echo "stará: $STARA ($(git -C "$REPO" rev-parse --short "$STARA")), nová: $NOVA ($(git -C "$REPO" rev-parse --short "$NOVA")), N=$N, popis=$POPIS"
} | tee "$VYSTUP"

CP_STARA="$(priprav stara "$STARA")"
CP_NOVA="$(priprav nova "$NOVA")"
DB="$PRACOVNI/db"

if [[ "$CO" == *db* || "$CO" == *hint* || "$CO" == *paralelne* ]] && [ ! -f "$DB/geoget.db3" ]; then
	echo "Generuji databáze do $DB ..." >&2
	"$PY" "$(nativni "$SADA/gen.py")" "$(nativni "$DB")" "$N" "$POPIS"
fi

{
	if [[ "$CO" == *db* ]]; then
		echo "## Načtení databáze (v cache systému)"
		for db in geoget gsak; do
			for v in stara nova; do java_ -cp "$(cp_verze "$v")" cz.geokuk.plugins.kesoid.importek.MerDb "$db" "$(nativni "$DB/$db.db3")" >/dev/null </dev/null || true; done
			stridave 6 | while read -r k v; do
				echo "db;$k;$v;$db;$(java_ -cp "$(cp_verze "$v")" cz.geokuk.plugins.kesoid.importek.MerDb "$db" "$(nativni "$DB/$db.db3")" </dev/null | grep 'ms,' || echo chyba)"
			done
		done
	fi
	if [[ "$CO" == *hint* ]]; then
		echo "## Hint z databáze (nová verze)"
		for db in geoget gsak; do
			java_ -cp "$CP_NOVA" cz.geokuk.plugins.kesoid.importek.MerHint "$(nativni "$DB/$db.db3")" "$db" || echo "$db: verze hint z databáze neumí"
		done
	fi
	if [[ "$CO" == *kresleni* ]]; then
		echo "## Kreslení cest, kruhů a obsazenosti"
		stridave "$KOL" | while read -r k v; do
			java_ -cp "$(cp_verze "$v")" cz.geokuk.plugins.cesty.MerKresleni </dev/null | sed "s/^/kresleni;$k;$v;/" || true
		done
	fi
	if [[ "$CO" == *kesoidy* ]]; then
		echo "## Kreslení kešoidů"
		stridave "$KOL" | while read -r k v; do
			java_ -cp "$(cp_verze "$v")" cz.geokuk.plugins.kesoid.importek.MerKesoidy ikony "${IKONY:-30000,90000}" tecky "${TECKY:-100000,600000}" </dev/null | grep "N=" | sed "s/^/kesoidy;$k;$v;/" || true
		done
	fi
	if [[ "$CO" == *paralelne* ]]; then
		echo "## Databáze naráz, každá ve vlastním vlákně (nová verze, prázdný builder)"
		java_ -cp "$CP_NOVA" cz.geokuk.plugins.kesoid.importek.MerRozpad geoget="$(nativni "$DB/geoget.db3")" gsak="$(nativni "$DB/gsak.db3")" kola=3 vlakna=1,2 | grep -E "^(zdroj|kolo)"
	fi
	if [[ "$CO" == *offline* ]]; then
		echo "## Offline mapa"
		stridave 10 | while read -r k v; do
			for i in 1 2; do
				java_ -cp "$(cp_verze "$v")" cz.geokuk.plugins.mapy.kachle.podklady.MerOffline slozka="$(nativni "$REPO/src/test/resources/offline-mapy")" tema= \
					symboly="$(nativni "$PRACOVNI/offline-symboly-$v")" lat=50.003 lon=14.405 zoomy="${ZOOMY:-13,15,17}" vlakna="${VLAKNA:-1,2}" </dev/null | grep -v -E " (INFO|DEBUG) " | sed "s/^/offline$i;$k;$v;/" || true
			done
		done
	fi
	if [[ "$CO" == *start* ]]; then
		echo "## Start programu (okno otevřeno, medián ze ${START_BEHU:-7} střídavých běhů, prázdná data)"
		jar_stara="$(ls "$PRACOVNI"/stara/target/geokuk-[0-9]*.jar | head -1)"
		jar_nova="$(ls "$PRACOVNI"/nova/target/geokuk-[0-9]*.jar | head -1)"
		displej=()
		if [ -n "$LINUX" ] && [ -z "${DISPLAY:-}" ]; then
			displej=(xvfb-run -a -s "-screen 0 1400x900x24")
		fi
		"${displej[@]}" "$PY" "$(nativni "$SADA/start.py")" "${START_BEHU:-25}" "${START_PRAH:-1000}" "$(nativni "$jar_stara")" "$(nativni "$jar_nova")" || touch "$PRACOVNI/start-kod-$?"
	fi
	if [[ "$CO" == *program* ]]; then
		echo "## Spuštěný program (smoke testy s velkými daty)"
		stridave "$KOL" | while read -r k v; do program "$v" "$k"; done
	fi
} 2>&1 | tee -a "$VYSTUP"

for v in stara nova; do git -C "$REPO" worktree remove --force "$PRACOVNI/$v" >/dev/null 2>&1 || true; done
echo "Výsledek: $VYSTUP"
# Start programu: 3 = nová verze je pomalejší než práh, 2 = okno se neotevřelo, jiný kód = chyba skriptu.
for soubor in "$PRACOVNI"/start-kod-*; do
	if [ -e "$soubor" ]; then
		kod="${soubor##*start-kod-}"
		rm -f "$PRACOVNI"/start-kod-*
		exit "$kod"
	fi
done
