---
name: geokuk-pr
description: Postup vývojáře GeoKuku při přípravě PR (větev, test, verify, verze a CHANGELOG, veřejné části, bezpečný refaktoring, draft PR). Použij vždy, když začínáš měnit kód, testy nebo workflow pro veřejné repo geokuk-community/geokuk, nebo když připravuješ jeho PR.
---

# GeoKuk – příprava PR (vývojář)

Doplňuje `AGENTS.md` a `CONTRIBUTING.md`; při rozporu mají přednost ony.

## Postup
1. Větev ve vlastním worktree od aktuálního `origin/main` (`git fetch origin main`, `git worktree add -b <větev> ../geokuk-<něco> origin/main`), v hlavní složce nic neměň. V cloud session stačí vlastní větev. Měň jen to, co úkol vyžaduje.
2. Oprava = test, který bez opravy padá a hlídá skutečný mechanismus chyby. Ověř to a napiš do PR.
3. Před pushem `./mvnw -B clean verify` (ne jen `test`): Xlint `failOnWarning`, SpotBugs (jen nové nálezy proti `spotbugs/zaklad.xml`), nezachycené výjimky v testech. Ignorovaný návrat `File.delete()` apod. shodí CI.
4. Verze: zapiš, zda jde o funkci, nebo opravu; zkontroluj verzi v `pom.xml` a nadpis v `CHANGELOG.md`. Nesoulad ohlas před sloučením. V PR uveď typ změny a návrh řádku do CHANGELOGu; řádek ke své změně píše autor PR do oddílu verze z `pom.xml`.
5. Push větve a **draft** PR proti `geokuk-community/geokuk`. Popis: co, proč, jak ověřeno, typ změny, návrh řádku CHANGELOGu. Atribuce AI asistenta v commitu a PR zůstává. PR, který cílí na větev jiného PR (stack), nemá CI na PR; spusť Smoke ručně na jeho větvi.
6. Po sloučení jiného PR mergni `origin/main` do svého otevřeného PR (jen pro aktuální verzi). PR s novým CodeQL Warning/Error nebo nevyřešeným komentářem Code quality nejde sloučit; oprav před předáním ke kontrole.
7. Hotový PR ohlas správci (nebo tomu, kdo práci řídí) jednou zprávou: číslo a stav CI.

## Veřejné části (kód, komentáře, texty v GUI, README, CHANGELOG, workflow, commity, PR)
- Bez historie změn („dříve“, „změněno na“, „opraveno“), slepých uliček, výsledků vyšetřování a odkazů na testy jako zdůvodnění.
- Komentář v kódu, který varuje před pastí (třeba „nevolat z EDT, protože spouští proces“), je v pořádku: popisuje kód, jak je, ne jeho historii.
- Bez srovnání s jinými mapami. Piš „vylepšení vzhledu map“. Názvy podkladů v menu, atribuce a licence se uvádějí normálně.
- Bez cest z počítače, osobních údajů a adres soukromých serverů; nic ze soukromých poznámek.
- `@zmínky` lidí jen na výslovný pokyn správce.
- Komentář jen tam, kde „proč“ není vidět z kódu: jedna věta, česky s diakritikou.
- Zrychlení jen změřené (skill `geokuk-mereni`).

## Nikdy
- Nesluč PR, nevydávej, netaguj a nespouštěj Build s verzí bez výslovného pokynu správce.
- Nemaž uživatelská data (cache, klíče, soubory) bez druhého, důkladného review.
- Nepřeskakuj test ani nepřidávej retry, aby CI zezelenalo.

## Start, cache a vedlejší práce
- Nová funkce, která při startu nebo otevření map něco čte či počítá, má v PR čas startu před a po (`CO=start`, medián střídavých běhů); co jde líně nebo na pozadí, dělej líně.
- Výsledek drahého výpočtu, který se při stejném vstupu nemění (raster, obrys, katalog, kanonická cesta), si pamatuj; opakovaný výpočet zdůvodni v PR.
- Údržba cache (průchod, mazání, přepočet) nikdy za chodu pod sdíleným zámkem: po dávkách s novým spojením, nebo v Optimalizaci.
- Vedlejší práce (předvykreslení, údržba, úklid) nesmí sdílet frontu, zámek ani metriku s tím, co vidí uživatel.

## Pasti v testech
- **Windows:** otevřený soubor nejde smazat ani přepsat (SQLite spojení, stream); na Linuxu/macOS jde, takže chyba se ukáže až ve Smoke na Windows. Zavři spojení před smazáním, nebo test podmiň `Assume` jen tam, kde je to vlastnost platformy (vzory `NastaveniTest`, `AppUserModelIdTest`).
- **Čas:** čekej na podmínku (polling s limitem), ne pevný `sleep`. Pevné sleepy a fokus/myš oken jsou zdroj nestabilních testů. Souběh testuj deterministicky háčkem (vstřikovaný `Executor` `Runnable::run`, nahraditelná podmínka), ne načasováním.
- Zápornou podmínku („nic dalšího nepřijde“) jde ověřit jen krátkým pozorováním; zdokumentuj ji.
- Test, který přepíná globální stav (`PrvniNacitaniMapy`, nastavení, `System.setProperty`), ho vrací ve `finally`/`@After`.
- Hlídač testů `ZabranaZaseknuti` ukončí JVM po 900 s (`-Dgeokuk.testy.limitSekund`).
- Nepoužívej `pgrep -f`/`pkill -f` ve vlastním shellu.
- GUI bez displeje: `xvfb-run -a ./mvnw ...`.
- Test nesmí vyžadovat displej (`new JFrame` → `HeadlessException` v CI). Nové testy pusť i bez xvfb (`env -u DISPLAY ./mvnw ...`); rozložení ověřuj na panelu s nastavenou velikostí, nebo test podmiň `Assume.assumeFalse(GraphicsEnvironment.isHeadless())`.

## Bezpečný refaktoring
- Kód bez testů nejdřív zajisti testem současného chování (charakterizační test), teprve pak měň.
- Malé kroky, po každém `./mvnw -B clean verify`; jeden druh změny na PR (přesun, přejmenování, nebo změna chování).
- U souběžného a EDT kódu neměň pořadí zámků ani vlákno volání mimo záměr PR. Úklid mimo zadání nedělej.
- Zdroj se překládá s `<release>21</release>`: jazyk a API Javy 21 (`var`, recordy, `switch` výrazy) používat lze, novější ne.
