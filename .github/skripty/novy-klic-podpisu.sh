#!/usr/bin/env bash
# Vygeneruje nový pár klíčů pro podpis vydání (ECDSA P-256).
# Soukromý klíč zapíše jen do souboru mimo repozitář a nikdy ho nevypisuje.
# Použití: .github/skripty/novy-klic-podpisu.sh <id> [složka pro soukromý klíč, výchozí ~]
set -euo pipefail

ID="${1:-}"
if ! [[ $ID =~ ^[a-z0-9-]+$ ]]; then
  echo "Použití: $0 <id> [složka]; id jen z malých písmen, číslic a pomlčky, např. geokuk-2026" >&2
  exit 1
fi
REPO=$(git -C "$(dirname "$0")" rev-parse --show-toplevel)
SLOZKA=$(cd "${2:-$HOME}" && pwd)
SOUKROMY="$SLOZKA/geokuk-podpis-$ID.pem"
VEREJNY="$REPO/src/main/resources/cz/geokuk/core/napoveda/podpis/$ID.pem"

if git -C "$SLOZKA" rev-parse --is-inside-work-tree > /dev/null 2>&1; then
  echo "Složka $SLOZKA je v gitovém repozitáři. Soukromý klíč do gitu nepatří, zvol jinou složku." >&2
  exit 1
fi
if [ -e "$SOUKROMY" ] || [ -e "$VEREJNY" ]; then
  echo "Klíč s ID $ID už existuje ($SOUKROMY nebo $VEREJNY)." >&2
  exit 1
fi

(umask 077; openssl ecparam -name prime256v1 -genkey -noout -out "$SOUKROMY")
openssl ec -in "$SOUKROMY" -pubout -out "$VEREJNY" 2> /dev/null

cat << KONEC
Soukromý klíč: $SOUKROMY
  Nepatří do gitu, do chatu, do issue ani do logu. Ulož si ho bezpečně (správce hesel, šifrovaná záloha).
Veřejný klíč: $VEREJNY

Další kroky:
1. Do PodpisVydani.ZNAME_KLICE přidej "$ID" a veřejný klíč commitni.
2. Až vyjde verze, která nový klíč zná, nastav prostředí release:
     gh secret set PODPIS_VYDANI_KLIC --env release < "$SOUKROMY"
     gh variable set PODPIS_VYDANI_ID --env release --body "$ID"
KONEC
