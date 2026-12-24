# Oddělení jádra od Swingu

Analýza k issue [#1187](https://github.com/geokuk-community/geokuk/issues/1187), nahrazuje v něm plánovanou kapitolu v `doc/ZAVISLOSTI.md`. Popisuje stav `main` k commitu `f5a5e25a` (12/2026) a navrhuje postup. Kód nemění.

## 1. Závěry

1. **Jádro už dnes bez displeje běží.** `Inicializator` se všemi modely, akcemi a pluginy se s `-Djava.awt.headless=true` sestaví, načte keše a přidá keš do výletu. Žádný test v tomto režimu nespadne, kvůli displeji se přeskočí jen testy komponent.
2. **Z kroků, které jsme zkoušeli, selhala jen schránka.** `Model0.getSystemClipboard()` si pro ni sahá do hlavního okna. Kvůli tomu závisí na `JFrame` každý model. Selžou i dialogy (`Dlg`), které otevírají pracovní třídy.
3. **Vlákno Swingu (EDT) není překážka běhu, ale testování.** `invokeLater`, `SwingWorker` i `javax.swing.Timer` fungují i bez displeje. Test modelu ale musí na EDT čekat.
4. **Doporučené pořadí** se proto liší od issue: nejdřív pojistka proti zhoršení, pak schránka, dialogy a teprve potom vlákno. Workery a časovače nahrazovat jen tam, kde to pomůže konkrétnímu testu.
5. **Neoddělovat** geometrii, barvy a obrázky AWT ani `java.util.prefs`. Na displeji nezávisejí a jejich výměna by ohrozila uložená data.

## 2. Jak se měřilo

- **Závislosti:** `jdeps -verbose:class` nad přeloženými třídami. Vnořené třídy se počítají k vnější třídě.
- **Pohled a jádro:** pohled je vnější třída, která je komponentou, akcí nebo jiným potomkem či implementací typu ze Swingu nebo AWT (renderer, posluchač, ikona). Modely a workery se počítají k jádru, i když `SwingWorker` je také typ ze Swingu. Všechno ostatní je tady „jádro“. Je to dělení podle typu, ne podle balíku, takže do jádra spadnou i pomocné třídy rozhraní, například `Menu` nebo `PopupNadBlokem`.
- **Běh bez displeje:** testy s `-Djava.awt.headless=true` a pokusný program, který zavolal `Inicializator.inicializace()`, počkal na načtení keší a zkusil výlet a schránku. Běželo to na macOS s Javou 21. Kdo bude pokus opakovat: nová datová složka nestačí, program do ní převezme nastavení starší verze z Java Preferences a načte skutečné databáze GeoGetu.

`jdeps` nevidí volání přes reflexi. `BeanBag` a `EventManager` přes ni volají `inject` a `onEvent`, typy v podpisech těchto metod ale `jdeps` zachytí.

## 3. Současný stav

Z 1003 vnějších tříd je 304 pohled a 699 jádro. V jádru je 548 tříd bez jakékoli sledované závislosti a 57 jich používá jen geometrii a obraz. **Zbývá 94 tříd**, které stojí za pozornost.

| Kategorie | Co to je | Tříd jádra | Bez displeje |
|---|---|---:|---|
| A | geometrie, barva, písmo, obrázky, ImageIO | 83 | funguje |
| B | vlákno a čas: `SwingUtilities`, `EventQueue`, `SwingWorker`, `Timer` | 39 | funguje |
| C | komponenty, okna, vstupní události | 53 | okna a dialogy selžou |
| D | služby desktopu: schránka, `Toolkit`, `Desktop`, tisk, obrazovky | 21 | většinou selže |
| E | `Action`, `Icon`, `KeyStroke` | 32 | funguje |
| F | `java.beans` | 2 | funguje |
| G | `java.util.prefs` | 6 | funguje |

Kromě toho vede z 31 tříd jádra 283 vazeb přímo na třídy pohledu. Většina je v `Akce` a `Menu`, kam patří. Mimo skládání aplikace jde hlavně o vykreslování (`Rendrovadlo` → `JSingleSlide0`), panely detailu v pluginech a `PametProgramuAction.jakZvysitPamet()`, což je jen text.

Třída může být ve více kategoriích. `ActionEvent` u časovače se počítá do C, i když žádné okno neznamená.

```mermaid
flowchart LR
    modely["Modely"] --> model0["Model0"]
    model0 --> holder["MainFrameHolder"] --> frame["JFrame"]
    frame --> schranka["Schránka"]
    modely --> em["EventManager"]
    em --> edt["EDT"]
    modely --> edt
    workery["Workery"] --> dlg["Dlg"] --> frame
    workery --> edt
```

### 3.1 Framework

| Třída | Vazba | Hodnocení |
|---|---|---|
| `EventManager` | `fire` mimo EDT vyhodí výjimku | jediné místo, kde se pravidlo vynucuje |
| `Model0` | `MainFrameHolder` → `JFrame` → schránka | okno nepotřebuje k ničemu jinému, vazba jde odstranit celá |
| `MySwingWorker0` | dědí ze `SwingWorker` | 11 přímých potomků, 13 konkrétních workerů; vhodné místo pro případnou výměnu |
| `ProgressModel` | `invokeLater` | jeden řádek |
| `MyPreferences` | `Preferences`, `PropertyDescriptor`, `Color`, `Font`, `Point`, `Dimension` | bez displeje funguje, formát se měnit nesmí |
| `Dlg` | statické modální dialogy | volá je 14 souborů mimo komponenty a akce |
| `BeanBag`, `Event0`, `Prefe`, `Atom` | žádná | v pořádku |

Vazbu mají i `FKurzory`, `MySlideListener`, `NabidkyPoStartu` a `RozmisteniPrekryvu`. Jsou to pomocné třídy rozhraní a zůstanou.

### 3.2 Modely

Swing nebo AWT používá přímo 14 z 26 modelů (`Model0` se nepočítá). Přes `Model0` závisejí na `JFrame` všechny.

| Model | Vlákno a čas | Schránka | Jiné |
|---|---|---|---|
| `KesoidModel` | `invokeLater` | ano | |
| `CestyModel` | `SwingWorker` | ano | |
| `VyletModel` | `invokeLater`, `SwingWorker` | ano | mimo EDT změnu tiše neohlásí, viz kapitola 7 |
| `PoziceModel` | | ano | `Point` |
| `ZnamkyModel` | `invokeLater`, `SwingWorker`, `Timer` | | |
| `ChallengeModel` | `isEventDispatchThread`, `invokeLater` | | `Preferences` |
| `KachleModel` | `invokeLater` | | měřítko obrazovky, bez displeje vrací 1 |
| `SpravaMapModel` | `invokeLater` (vyměnitelný `odpalovac`) | | |
| `RefbodyModel` | `invokeLater` | | vytváří `NaKonkretniBodAction` |
| `NapovedaModel`, `ProgressModel` | `invokeLater` | | |
| `OknoModel` | | | konstanty `Frame.NORMAL`, `Frame.ICONIFIED` |
| `VyrezModel`, `RenderModel` | | | jen geometrie |

`SpravaMapModel.odpalovac` je zárodek řešení: vlákno je v něm už teď vyměnitelná závislost.

### 3.3 Ostatní jádro

- **Načítání:** `MultiNacitacLoaderManager` používá `Timer` a `RidnutiVNecinnosti`, která se ptá na aktivní okno. Stav aktivity i hodiny jsou v ní vyměnitelné.
- **Vlákno mimo modely:** `PlanovacChallenge`, `TvarCache` a `TrasyUseku`. `KachleDBManager` ho potřebuje jen kvůli dialogu, `IkonNacitacManager` má jen `Timer`.
- **Vykreslování do souboru:** `core/render` kreslí přes komponenty a volá `factory.init(...)` z vlákna na pozadí. Odběratel se tak registruje a dostane poslední události mimo EDT. Kroky níže to neřeší.
- **Doména vrací typy rozhraní:** `Kesoid.getUrlIcon()` vrací `Icon` (8 druhů kešoidů), `EKaType` drží `KeyStroke`, `RefbodyModel` dává seznam akcí.
- **Pluginy druhů:** `KesoidPlugin` odkazuje na `JKesoidDetail0`, protože druh dodává i panel detailu. To je záměr, ne chyba.
- **Skládání aplikace:** `Akce`, `Menu`, `Inicializator` a `GeokukMain` na pohledu záviset mají.

### 3.4 Testy

| | Počet |
|---|---:|
| Testů celkem | 4521 |
| Neúspěšných bez displeje | 0 |
| Přeskočených bez displeje | 269 |
| z toho kvůli displeji | asi 258 |
| Souborů s `invokeAndWait` | 100 |
| z toho nevytvářejí komponentu | asi 34 |

- Job `build` v CI běží na Ubuntu bez `xvfb`, tedy už teď bez displeje. Displej potřebují testy komponent, smoke, mutační testy a velká data.
- Oddělení jádra počet přeskočených testů téměř nezmění, protože testují komponenty.
- Přínos se týká zhruba 34 souborů, které na EDT čekají kvůli modelu nebo službě. Nejvíc výskytů mají `ChallengeAkceTest` (62), `PlanovacChallengeTest` (24) a `IkonNacitacManagerTest` (19). Počet je horní odhad podle textu testu, některé (`HlidacEdtTest`) EDT testují záměrně.

## 4. Co zlepšení přinese

| Cíl z issue | Skutečný stav | Co zbývá |
|---|---|---|
| Testy bez displeje | testy modelů bez něj běží | zbavit je čekání na EDT |
| Běh bez rozhraní | jádro se sestaví a načte data | schránka, dialogy a vlastní vstupní bod (dnes start vždy vytváří `JMainFrame`) |
| Čistší vrstvy | 94 tříd jádra s vazbou B až G | odstranit vazby podle kapitoly 5, zbytek přijmout |

Samotný režim bez okna je nová funkce a patří do vlastního issue. Tato práce pro něj jen připraví půdu.

## 5. Navržený postup

Kroky 2, 3, 4 a 6 na sobě nezávisejí, číslo je doporučené pořadí. Každý krok je jeden nebo více malých pull requestů beze změny chování, pokud není uvedeno jinak.

```mermaid
flowchart LR
    k1["1 Pojistka"] --> k2["2 Schránka"]
    k1 --> k3["3 Dialogy"]
    k1 --> k4["4 Vlákno"] --> k5["5 Časovače a workery"]
    k1 --> k6["6 Drobné vazby"]
```

### Krok 1: pojistka

Test, který porovná závislosti jádra se seznamem dnešních výjimek. Nová vazba test shodí, seznam se smí jen zkracovat.

- **Nečíst importy ze zdrojáků.** Hvězdičkové importy a plně kvalifikovaná jména by daly jiný výsledek a dělení na jádro a pohled z nich nejde poznat.
- Druh třídy určit z `target/classes` přes `Class.forName` bez inicializace, závislosti přes `jdeps` z JDK (`ToolProvider`). Knihovna navíc není potřeba.
- Výjimky vést jako dvojice *třída jádra, cizí typ*. Se samotným jménem třídy by třída, která už na seznamu je, mohla nabírat další vazby.
- Hlídat i vazby jádra na třídy pohledu, model by jinak mohl otevřít vlastní dialog bez jediného typu ze Swingu.
- Kategorii A nehlídat.

**Rozsah:** jeden test a dva seznamy výjimek. Není to drobnost, ale ostatní kroky se o něj opírají.

### Krok 2: schránka

Rozhraní ve frameworku s jednou metodou pro vložení textu, implementace nad systémovou schránkou, registrace v `Inicializator`. Metoda se bude volat i z vlákna na pozadí, stejně jako dnes.

- Z `Model0` zmizí `MainFrameHolder`, `JFrame`, `Toolkit` i `Clipboard`, ze čtyř modelů `java.awt.datatransfer`.
- `CestyModel` a `VyletModel` mají stejnou vnořenou třídu `Worker`, která posílá odkazy do schránky po 100 ms. Lze z ní udělat jednu společnou třídu, každý model ale musí mít vlastní instanci. Jinak by dávka z cest rušila dávku z výletu.
- **Zachovat:** pauzu 100 ms (schránku mezitím čte GeoGet), zrušení předchozí dávky a rozdílné ošetření `IllegalStateException` při obsazené schránce.
- Upravit bude potřeba `CestyModelTest` a `VyletModelTest`, které dnes schránku obcházejí přes `MainFrameHolder` nebo `getSystemClipboard()`.

**Rozsah:** asi 7 souborů programu. Nejlepší poměr přínosu a rizika.

### Krok 3: dialogy z pracovních tříd

Rozhraní pro hlášení uživateli (chyba, informace, upozornění, ano/ne) místo statického `Dlg` v jádru. Komponenty a akce mohou `Dlg` volat dál.

- **Převést 6 souborů:** `RenderModel`, `Rendrovadlo`, `GoogleEarthRenderSwingWorker`, `OziExplorerRenderSwingWorker`, `MultiNacitacSwingWorker` a `KachleDBManager`.
- **Ponechat zbylých 8** z oblasti startu, aktualizace a otevírání oken (`GeokukMain`, `Inicializator`, `KontrolaUmisteni`, `Restart`, `StahnoutAktualizaciSwingWorker`, `ZkontrolovatAktualizaceSwingWorker`, `BrowserOpener`, `PripominkaOptimalizace`). Bez okna nemají smysl a některé si z `Dlg` berou jen rodičovské okno.
- **Zachovat blokování:** `Dlg.error`, `info` a `anone` čekají na uživatele, `upozorneni` ne.
- **Nález 1:** `GoogleEarthRenderSwingWorker` a `OziExplorerRenderSwingWorker` volají `Dlg.prepsatSoubor` z `doInBackground()`, tedy otevírají dialog mimo EDT. Stejně tak `Rendrovadlo.createImage` při nedostatku paměti. Oprava mění chování, patří do vlastního pull requestu a měla by předcházet zbytku kroku.
- **Nález 2:** `MyExceptionHandler` volá při nedostatku paměti `JOptionPane` přímo. Bez displeje tam vznikne další výjimka a program se neukončí přes `System.exit(1)`. Stačí podmínka na `isHeadless()`.
- Bez displeje dnes `Dlg` skončí výjimkou `HeadlessException` už při hledání rodičovského okna.

### Krok 4: vlákno za rozhraním

Rozhraní s dotazem „jsem na hlavním vlákně“ a s odložením úlohy. Dostane ho `EventManager` a přes `Model0` i modely.

- Pravidlo „události jen z hlavního vlákna“ zůstává včetně výjimky při porušení.
- **Výchozí implementace nad Swingem** je samostatná třída frameworku. `Model0` a `EventManager` ji použijí, dokud nedostanou jinou. Modely, kterých se krok týká, skládá ručně 124 testovacích souborů. Bez výchozí hodnoty by se musely upravit a kolidovaly by s prací na #829.
- **V testech nepoužívat přímé volání, ale frontu**, kterou test vyprázdní sám. Issue navrhuje přímé volání, to by ale změnilo pořadí: úloha odložená přes `invokeLater` dnes běží až po dokončení té současné. Přímé volání by schovalo chyby pořadí a u slučovaných událostí (`KesoidModel.naplanujUdalostStavuZdroju`) dalo jiný výsledek.
- **Fronta nepomůže všude.** `SwingWorker.done()` a `javax.swing.Timer` běží dál na skutečném EDT, které by `EventManager` s testovací frontou odmítl.

| Frontu v testech lze použít hned | Fronta v testech až po kroku 5 |
|---|---|
| `ChallengeModel`, `ProgressModel`, `SpravaMapModel`, `KachleModel`, `RefbodyModel` | `KesoidModel`, `VyletModel`, `CestyModel`, `ZnamkyModel`, `NapovedaModel` |

Na rozhraní se v tomto kroku převedou všechny modely z tabulky, i když ho testy pravého sloupce zatím nevyužijí. Úlohy do fronty přicházejí i z vláken na pozadí, musí proto snést více vláken a na jejich dokončení bude test čekat dál.

- **Pomocné třídy:** `TrasyUseku` vytváří `CestyModel` a `PlanovacChallenge` vytváří `PlanovacChallengeSluzba`, obě dostanou vlákno v konstruktoru. `TvarCache` je statická a volá ji pohled, může zůstat.
- Postupovat po jednom modelu. Začít `EventManager` a `ProgressModel`, pak `ChallengeModel` s plánovačem, kde na EDT čeká nejvíc testů.
- Po dokončení upravit `AGENTS.md` a skill `geokuk-review`, jak žádá issue.

**Rozsah:** `EventManager`, `Model0`, 9 modelů, které volají `SwingUtilities`, `CestyModel` kvůli `TrasyUseku` a 2 pomocné třídy.

### Krok 5: časovače a workery, jen kde to pomůže

Obojí bez displeje funguje, plošná výměna se proto nevyplatí. `SwingWorker` má navíc chování, které by náhrada musela zachovat nebo vědomě změnit:

- `done()` běží na EDT a po zrušení se může zavolat dřív, než skončí `doInBackground()`,
- všechny workery sdílejí omezený počet vláken, vlastní fond by změnil souběh načítání, filtrování a hledání.

Když bude výměna potřeba, udělat ji uvnitř `MySwingWorker0`. Předtím na něj převést přímé potomky `SwingWorker` v modelech: `ZnamkyModel` a dávku do schránky z kroku 2. Není to mechanická úprava, `done()` je v `MySwingWorker0` finální a chybu hlásí jinak. Kandidáti na výměnu časovače jsou `TrasyUseku` (odklad výpočtu), `ZnamkyModel` a `IkonNacitacManager`.

### Krok 6: drobné vazby

Nezávislé, lze je dělat kdykoli:

- `RefbodyModel` ať vrací body, akce z nich vytvoří pohled,
- text `PametProgramuAction.jakZvysitPamet()` přesunout z akce do pomocné třídy,
- `Kesoid.getUrlIcon()` ať vrací jméno obrázku,
- `OknoModel` ať má vlastní konstanty se **stejnými hodnotami**, stav okna se ukládá do nastavení.

Větší samostatná úprava jsou **klávesové zkratky podkladů**. `EKaType` by držel zkratku jako text a `KeyStroke` by vytvořila `MapyAction0`. Dotkne se to ale i `UzivatelskeMapy`, která zkratky čte ze souborů `.mapa` a hlídá jejich kolize. Přínos je malý, doporučujeme nechat na konec.

## 6. Co nechat být

| Co | Proč |
|---|---|
| `Point`, `Dimension`, `AffineTransform`, `Color`, `BufferedImage` | na displeji nezávisejí, mapa se jimi kreslí; platí i pro barvu v `Cesta` a `Bousek0`, kterou issue zmiňuje |
| `java.util.prefs` v `MyPreferences` a `SouborovePreferences` | jen rozhraní, data už jsou v `data/nastaveni.xml`; výměna by ohrozila nastavení uživatelů |
| `PropertyDescriptor` v `MyPreferences` | určuje názvy uložených vlastností |
| `Diagnostika`, `Vykon`, `LafSupport`, `DalkoveOvladani` | sledují nebo ovládají samo rozhraní |
| `util/gui` | je to knihovna pro rozhraní |
| panel detailu v `KesoidPlugin` | záměr pluginů |

Závislosti `framework` → `core` a cykly mezi moduly jsou jiný problém. Krok 2 z nich odstraní jen `Model0` → `core.program.MainFrameHolder`.

## 7. Rizika

| Riziko | Opatření |
|---|---|
| Změna pořadí událostí | ve Swingu dál `invokeLater`, v testech fronta (krok 4) |
| Událost z vlákna na pozadí | výjimka v `EventManager` zůstává |
| Tiché zahození změny výletu | `VyletModel.onChange` se mimo EDT vrátí bez události. V kroku 4 chování zachovat, případnou opravu udělat zvlášť |
| Přestane fungovat předání do GeoGetu | ručně ověřit schránku ve Windows (krok 2) |
| Poškození nastavení | klíče, hodnoty ani formát se nemění, `java.util.prefs` zůstává |
| Kolize s rozpracovanými větvemi | malé kroky, nepřesouvat balíky |

## 8. Jak poznat hotovo

- `Model0` a `EventManager` neimportují nic z `javax.swing` ani `java.awt`. Výchozí implementace vlákna je ve vlastní třídě.
- Modely nepoužívají `java.awt.datatransfer` ani `SwingUtilities`.
- Ze seznamu výjimek zmizely vazby z kroků 2 až 4. Počet 94 tříd klesne jen částečně, většina zbylých patří k rozhraní nebo je v kapitole 6.
- Testy plánovače challenge nečekají na skutečné EDT.
- Všechny testy projdou s displejem i bez něj a smoke test projde beze změny.

Kroky 1 a 2 mají smysl samy o sobě. Po kroku 4 je vhodné zhodnotit, zda se vyplatí krok 5.
