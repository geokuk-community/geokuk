---
name: geokuk-mereni
description: Měření výkonu GeoKuku (workflow Výkon, Velká data, PIT, postup změř–změň–změř, zásady a zápis výsledků). Použij vždy, když se má zjišťovat, zda je něco rychlejší či pomalejší, nebo se chystáš psát zrychlení do PR, CHANGELOGu či zprávy.
---

# GeoKuk – měření výkonu

## Nástroje
- **Výkon** (`vykon.yml`): vstupy `stara` (výchozí `origin/main`), `nova` (`HEAD`), `co` (`db hint kresleni program`), `n` (keší v databázích, výchozí 100000). Linux i Windows; výsledek v souhrnu běhu a v artefaktu `vykon-<OS>`. Lokálně `vykon/mer.sh [STARA] [NOVA]` (asi 20 min); další části přes `CO=` (`start` – medián střídavých běhů, `kesoidy`, `paralelne`, `offline`), popis v hlavičce skriptu.
- **Velká data** (`velka-data.yml`, Linux + Windows): vstupy `gpx_kesi`, `db_kesi`, `db_wpt`, `xmx`, `dlazdic` (0 = krok Postahovat dlaždice přeskočit). Kroky SmokeIT (velká data GPX, GeoGet, GSAK) a `StahovaniVelkyObjemTest`.
- **Hlídač zaseknutých testů** (`ZabranaZaseknuti`) po 900 s vypíše vlákna a ukončí JVM (`geokuk.testy.limitSekund`); dlouhé scénáře mají v workflow vyšší limit.
- **PIT** (`mutace.yml`): mutační testy po balíčcích, souhrn v Job Summary, report v artefaktu `pit-report`. Není brána.

## Zásady
- Stejný runner pro starou i novou verzi, **obě pořadí** (stará→nová i nová→stará), opakovat.
- Rozptyl mezi runnery a pořadími bývá desítky procent; jeden běh není závěr.
- Zrychlení psát jen změřené, s čísly stará × nová; neměřené výslovně označit. Do CHANGELOGu jen opakovatelná čísla.
- Číslo z jednoho běhu nebo ze snímkové metriky se nepíše jako přínos; napiš „jeden běh, nepotvrzeno“.
- Zámek SQLite při průchodu tabulkou cache: měř model nad souborem ≥ 1 GB (několik čtecích vláken + zápis dávek), sleduj maximum latence čtení a zápisu během průchodu. Průchod po krátkých dávkách s novým spojením drží latenci v setinách sekundy, jeden velký dotaz ji drží v sekundách.
- Výkon offline map měř na reálné mapě velké země a na pomalejším hardwaru (Windows s HDD), ne jen na syntetice, malé mapě a rychlém cloudu; ty dávají opačné závěry.
- Změna výchozí hodnoty knihovny (velikost cache, stránka DB, počet vláken, algoritmus) se měří na cílovém hardwaru; „výchozí“ neznamená „vyladěné“.
- Výsledky a rozbory do veřejného repa nepatří (patří do soukromých poznámek autora). Nový druh měření: harness do `vykon/src/`, část do `mer.sh`.

## Postup „změř, pak měň“
1. Zachyť výchozí stav (stejná data, stejný runner, více opakování) a ulož ho.
2. Najdi, kde se čas nebo paměť opravdu tráví, ne podle odhadu: JFR (`-XX:StartFlightRecording`, `jfr print`/`jfr summary`), `jstack` opakovaně při záseku (EDT, zámky), `jcmd`/`jmap -histo` u paměti. JMH jen pro malou izolovanou metodu.
3. Formuluj hypotézu, změň jednu věc.
4. Změř totéž stejným postupem, obě pořadí. Bez rozdílu mimo rozptyl se přínos netvrdí.
