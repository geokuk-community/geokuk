# GeoKuk

[![Build](https://github.com/geokuk-community/geokuk/actions/workflows/build.yml/badge.svg?branch=main)](https://github.com/geokuk-community/geokuk/actions/workflows/build.yml)
[![Licence: GPL v3](https://img.shields.io/badge/licence-GPL%20v3-blue.svg)](LICENSE)

**Plánování geovýletů na českých mapách.**

* podpora pro geocaching
* desktopový platformově nezávislý program (Java)
* online i offline režim

## In English

GeoKuk is a free, open-source (GPL-3.0) desktop application for planning
geocaching trips, first released in 2009. It runs on Windows, macOS and
Linux. Windows and macOS packages include Java; on Linux it needs Java 21
or newer.

* loads geocaches and other points from GPX files, GeoGet, GSAK and
  OpenSAK databases and geotagged photos,
* shows them on online and offline maps (Czech map sources and
  OpenStreetMap-based offline maps),
* filters caches, collects them into trips, draws routes and helps plan
  challenges (360° and difficulty/terrain matrix),
* exports maps as images, KMZ, OziExplorer maps or prints them.

The user interface and documentation are in Czech. Downloads are in
[Releases](https://github.com/geokuk-community/geokuk/releases); bug
reports and suggestions are welcome in
[Issues](https://github.com/geokuk-community/geokuk/issues).

## Co je nového ve verzi 6.6

- **Fotky:** až 10 zdrojů fotek se složkou a maskou jmen podle vašeho výběru, formáty
  HEIC, AVIF a RAW, náhled a čas pořízení v bublině a v detailu, filtr podle
  data a složek, barva a vzor fotek podle zdroje.
  Podrobnosti jsou v oddílu [Fotky](#fotky).
- **Plánovač challenge:** směry 360° jde uložit do CSV, viz
  [Plánovač challenge](#plánovač-challenge).
- **Databáze keší:** po změně databáze GeoGetu, GSAKu nebo OpenSAKu se
  přečte jen ta změněná.
- **GPX z geocaching.com:** datum nálezu se načte z vašeho logu, pokud
  v souboru je.
- **Hledání keší:** sloupec Stav ukazuje nedostupné a archivované keše,
  výsledky jde řadit kliknutím na záhlaví sloupce.

Všechny změny jsou v [CHANGELOGu](CHANGELOG.md).

## Stažení

Aktuální verze je v [Releases](https://github.com/geokuk-community/geokuk/releases).
GeoKuk se neinstaluje: rozbalí se do složky (na Macu se přetáhne) a spouští se z ní. Všechno,
co si program ukládá, je ve složce `data` vedle něj, takže rozhoduje jen to,
odkud ho spustíte. Složku s programem můžete přesunout nebo zkopírovat
i s daty a nastavením.

### Požadavky

| Systém | Co je potřeba | Soubor ke stažení |
|---|---|---|
| Windows | 64bitový systém, Java je přibalená | `GeoKuk-windows.zip` |
| macOS | macOS 11 nebo novější, Apple Silicon i Intel, Java je přibalená | `GeoKuk-macos.dmg` |
| Linux | Java 21 nebo novější | `geokuk.jar` |

Internet je potřeba pro online mapy, stažení offline map a hledání adresy.

### Windows

Stáhněte `GeoKuk-windows.zip` a rozbalte ho třeba do `C:\`. Zip obsahuje
složku `GeoKuk`, vznikne tedy `C:\GeoKuk`. Je v ní i Java, žádnou jinou není potřeba instalovat. Nerozbalujte ho do
`Program Files` (tam program nesmí zapisovat) ani do složky, kterou
synchronizuje OneDrive, Dropbox nebo Google Disk (pozor, OneDrive často
zálohuje i Plochu a Dokumenty).

Poprvé spusťte `GeoKuk-prvni-spusteni.cmd`. Windows se zeptají, jestli
soubor od neznámého vydavatele spustit; zvolte Spustit. Dotazu se
vyhnete, když před rozbalením ve vlastnostech staženého zipu zaškrtnete
Odblokovat. GeoKuk pak vedle vytvoří zástupce `GeoKuk.lnk`; dál
spouštějte jeho, klidně ho zkopírujte na plochu nebo připněte na hlavní
panel. Do nabídky Start ho přidá Soubor > Vytvořit zástupce. Když
složku přesunete, spusťte nejdřív znovu `GeoKuk-prvni-spusteni.cmd`,
zástupce ve složce i jeho kopie na ploše a v nabídce Start se opraví.
Do té doby zástupce hlásí chybu „Unable to access jarfile“.

Když GeoKuk najde novou verzi, nabídne ji. Po volbě Aktualizovat
ji stáhne a nabídne restart; jinak se nainstaluje při příštím
spuštění. Javu aktualizuje nový zip. Rozbalte ho
tam, kam ten první (třeba do `C:\`), přes stávající složku `GeoKuk`;
data a nastavení zůstanou.

Zástupce připnutý na hlavním panelu ve verzi starší než 6.3.0 se po
aktualizaci s oknem GeoKuku nespojí a okno má na panelu druhou ikonu.
Odepněte ho a připněte znovu zástupce `GeoKuk.lnk` ze složky programu
nebo z nabídky Start.

### macOS

Stáhněte `GeoKuk-macos.dmg`, otevřete ho a přetáhněte `GeoKuk.app`.
Jeden balík funguje na Macích s Apple Silicon (M1 a novějších) i
s procesorem Intel, potřeba je macOS 11 nebo novější. Java je
přibalená, žádnou jinou není potřeba instalovat.

- Do složky Aplikace: data budou ve složce `GeoKuk` v domovské složce
  (`~/GeoKuk/data`).
- Do vlastní složky, třeba `~/GeoKuk` (přenosná verze): data budou ve
  složce `data` vedle `GeoKuk.app` a celou složku jde přesunout i
  s daty, stejně jako ve Windows.

Přímo z dmg se GeoKuk nespustí, nejdřív ho přetáhněte. Složku
s programem ani data nedávejte na iCloud Drive (ani do Plochy
a Dokumentů, když je iCloud synchronizuje), Dropbox, OneDrive nebo
Google Disk.

GeoKuk není podepsaný u Applu. Při prvním spuštění macOS ohlásí, že
aplikaci nelze ověřit; zavřete hlášení, v Nastavení systému > Soukromí
a zabezpečení zvolte u GeoKuku Přesto otevřít a potvrďte. Na macOS 14
a starších stačí na `GeoKuk.app` kliknout se stisknutou klávesou
Control a zvolit Otevřít.

Aktualizace funguje jako ve Windows: po volbě Aktualizovat GeoKuk novou
verzi stáhne a nabídne restart. Když do aplikace nesmíte zapisovat
(GeoKuk v Aplikacích u uživatele bez práv správce), otevře se stránka
ke stažení. Javu aktualizuje nový dmg: `GeoKuk.app` z něj přetáhněte
přes stávající aplikaci, data a nastavení zůstanou.

### Linux

Stáhněte `geokuk.jar` do vlastní složky a spusťte ho `java -jar geokuk.jar`
(potřeba je Java 21 nebo novější). Funguje tak i na macOS s vlastní Javou.
Když GeoKuk najde novou verzi,
nabídne ji. Po volbě Aktualizovat nahradí `geokuk.jar`
(předchozí zůstane jako `geokuk.jar.bak`) a nová verze se spustí při
příštím spuštění. Paměť programu a restart po aktualizaci jsou jen
v balících pro Windows a macOS; paměť jde zadat parametrem Javy, třeba
`java -Xmx2g -jar geokuk.jar`. Když může GeoKuk použít jen málo paměti, po
startu na to jednou upozorní.

### Složka s programem

```
GeoKuk
├── GeoKuk-prvni-spusteni.cmd    první spuštění ve Windows
├── GeoKuk.lnk                   zástupce, vytvoří ho GeoKuk
├── CTIMNE.txt
├── licence                      licence GeoKuku, knihoven a mapových podkladů
├── program
│   ├── geokuk.jar               program
│   ├── start.jar                spouštěč
│   ├── geokuk.ico
│   └── runtime                  Java
└── data                         všechno, co si GeoKuk ukládá
    ├── nastaveni.xml
    ├── mapy                     uživatelské mapy, co mapa to soubor *.mapa
    ├── mapy-priklady            ukázky uživatelských map
    ├── cache                    dlaždice map a údaje z fotek, lze smazat
    ├── offline-mapy             mapy .map pro podklad Offline mapa
    ├── gpx                      výchozí složka pro keše z GPX
    ├── cesty
    ├── ikony                    vlastní ikony (moje) a od jiných (ostatni)
    ├── vylety                   lovim.ggt a tedne.ggt
    ├── znamky                   seznam turistických známek, jen se sbírkou
    ├── render
    └── log                      log a chybová hlášení
```

Na Macu je místo `GeoKuk-prvni-spusteni.cmd` a podsložky `program`
aplikace `GeoKuk.app` (program a Java pro Apple Silicon i Intel jsou
v `GeoKuk.app/Contents/Resources/program`). Složka `data` je vedle ní,
u aplikace ve složce Aplikace v `~/GeoKuk/data`.

Keše načte GeoKuk ze souborů GPX a zip ve složce `data\gpx`;
načítání z databáze GeoGetu, GSAKu nebo OpenSAKu a jinou složku s kešemi
zapnete v Soubor > Umístění souborů. Při prvním spuštění GeoKuk sám
najde datovou složku GeoGetu (podle `geogetboot.ini` v `C:\GeoGet`
nebo v `Program Files`, jinak `%APPDATA%\GeoGet`), GSAKu
(`%APPDATA%\gsak\data`) a OpenSAKu a zapne v ní jen databázi, se kterou
program naposledy pracoval (když ji nejde zjistit, nezapne žádnou);
další databáze zapnete v přehledu zdrojů
(Soubor > Přehled zdrojů). Cesta uvnitř složky GeoKuk se tam ukazuje
jako `${GeoKuk}/data/gpx` a při přesunu nebo přejmenování složky se
posune s ní, pod polem je výsledná cesta. Cesta mimo složku GeoKuk
zůstává pevná.

Fotky s GPS ukáže GeoKuk na mapě ze složky `data\gpx` a ze složky, kterou
nastavíte v Soubor > Umístění souborů na záložce Fotky, i s podsložkami.
Kešoidy > Filtr fotek je omezí podle data pořízení a složek.

Paměť pro program zvolí spouštěč podle počítače (polovina paměti, 1 až
3 GB, od 16 GB paměti počítače 4 GB), změnit ji jde v Soubor > Paměť programu.
Když paměť přesto dojde, GeoKuk před ukončením zapíše neuložené změny v cestách
do souboru `zachrana-cest-….gpx` ve složce cest a při příštím spuštění je nabídne
k otevření.

### Přechod ze starší verze

Nastavení se při prvním spuštění převezme samo, včetně složek GeoGetu
a GSAKu (složka, která neexistuje nebo je prázdná, se nepřevezme
a GeoKuk datovou složku hledá sám jako při nové instalaci). Výlety `lovim.ggt`
a `tedne.ggt` se zkopírují do `data\vylety` (výlety na síťové cestě je
potřeba zkopírovat ručně). Ostatní složky se
nepřebírají: keše se čtou ze složky `data\gpx` a výstupy rendru jdou do
`data\render`. Data starší verze zůstanou beze změny ve složce
`%USERPROFILE%\geokuk` (na Linuxu a macOS `~/geokuk`), GeoKuk je odtud
nečte. Co chcete dál používat, zkopírujte do složky `data`:

- keše z GPX uložené přímo v `%USERPROFILE%\geokuk` (výchozí složka
  starší verze) do `data\gpx`, nebo jejich složku nastavte v Soubor >
  Umístění souborů (relativní cesta, třeba `data\gpx`, se počítá od
  složky GeoKuk),
- cesty ze složky `cesty` do `data\cesty`,
- vlastní ikony z `imagesMy` do `data\ikony\moje` a ikony od jiných
  z `images3rdParty` do `data\ikony\ostatni`,
- dlaždice map z `prchave\kachle` do `data\cache`, jen z verze 5.1
  a starší. Z verze 5.2.0 dlaždice nekopírujte: pod stejným názvem mapy
  jsou v ní jiné dlaždice a v mapě by se smíchaly. Dlaždice se znovu
  stáhnou podle potřeby.

Ve Windows se verze 6.0.0 na novou verzi aktualizuje sama, ale jen
samotný program ve stávající složce, bez přibalené Javy. Další
aktualizace pak už sama nenainstaluje. Pro automatické aktualizace
a přibalenou Javu stáhněte `GeoKuk-windows.zip` a data přeneste podle
postupu výše.

## Fotky

Fotky, které mají v sobě uloženou polohu (GPS), ukáže GeoKuk na mapě.
Dejte je do složky `data\gpx`, nebo v Soubor > Umístění souborů na záložce
Fotky přidejte zdroj fotek (nejvýš 10) a vyberte jeho složku; načtou se
i podsložky kromě skrytých (začínají tečkou) a složek náhledů jiných programů
(`@eaDir`, `thumbnails.exfoto`). U každého zdroje jde vybrat přípony, masky
jmen souborů, které se načtou (Jen soubory) a které ne (Kromě souborů), a
podsložky, které se vynechají i se svými podsložkami. Fotky foťáku a mobilu
v jedné složce tak mohou být dva zdroje: první s maskou Kromě souborů `PXL_*`,
druhý s maskou Jen soubory `PXL_*`. Fotku, kterou přijme víc zdrojů, má první
zapnutý zdroj v pořadí tabulky. Každý zdroj jde zvlášť zapnout a vypnout.

| Formát | Přípony | Náhled |
|---|---|---|
| JPG, TIFF | `jpg`, `jpeg`, `tif`, `tiff` | ano |
| RAW z fotoaparátů | `cr2`, `cr3`, `nef`, `arw`, `dng` a další | většinou |
| HEIC, AVIF | `heic`, `heif`, `avif` | ne |

Bublina na mapě a detail ukazují čas pořízení a náhled. Přidanou nebo
smazanou fotku GeoKuk pozná do 5 sekund, i když je na pozadí. Když fotek
kopírujete víc, načtou se najednou, až přestanou přibývat, nejpozději po
minutě.

Kešoidy > Filtr fotek zobrazí jen fotky z vybraných složek nebo pořízené
v zadaném období. Fotky mají na mapě barvu a vzor svého zdroje, které jde zvolit
na záložce Fotky; RAW a JPG téhož snímku jsou jedna fotka.

Kešoidy > Časový filtr ukáže pod lištou posuvník času: na mapě zůstanou
fotky pořízené a keše nalezené v okně kolem zvoleného času (± 15 minut až
5 let, volí se tlačítky nebo kolečkem myši nad posuvníkem). Šipky posouvají
o šířku okna, se Shiftem o desetinu. Nenalezené keše filtr nechává být.

Nalezená keš, ke které patří fotky pořízené kolem nálezu (poblíž keše, nebo
bez polohy v den nálezu), má na mapě u ikony odznak s počtem fotek z nálezu.
Najetí na odznak ukáže náhledy, klik otevře okénko fotek z nálezu; stejné
okénko otevře řádek Fotky z nálezu v detailu keše. V okénku jde fotky
listovat, dočasně otočit a zvětšit, zobrazit v mřížce náhledů a přepínačem
Zúžit jednorázově zúžit výběr. Kolik hodin kolem času nálezu se bere, nebo jen
den nálezu, se volí v Soubor > Umístění souborů na záložce Fotky, odznak se
vypíná v Kešoidy > Odznak fotek z nálezu. Údaje přečtené z fotek si GeoKuk
pamatuje v `data\cache\fotky.sqlite`, nezměněné fotky proto znovu nečte.

Zipy čte GeoKuk jen ve složce `data\gpx`: z fotek v nich načte `jpg`,
`tif` a `raw`, bez náhledu.

## Turistické známky

GeoKuk ukáže na mapě turistické známky z turisticke-znamky.cz a vyznačí,
které máte ve sbírce a kde jste byli. Stačí mu export vaší sbírky:

1. Na turisticke-znamky.cz se přihlaste a otevřete seznam známek jedné
   země (například Turistické známky · Česká Republika).
2. Ve filtru zvolte **Mám ve sbírce** (stačí i bez filtru, soubor pak
   bude větší).
3. Klikněte na **Export** a nastavte:
   - Co se exportuje: **Výsledky filtrování**,
   - záložka **Rozšířený**, sloupce **Číslo**, **Název**, **Země**,
     **Typ**, **Mám ve sbírce** a **Byl jsem zde** (ostatní sloupce
     GeoKuk nepotřebuje),
   - Formát **CSV** nebo **TXT**, kódování libovolné (UTF-8 i Windows-1250).
4. Uložený soubor (například `Turisticke znamky - Ceska Republika - Mam
   ve sbirce.csv`) dejte do složky s kešemi (`data\gpx`). Má-li známky
   z více zemí, exportujte každou zemi zvlášť a dejte tam všechny
   soubory.

GeoKuk soubor pozná podle záhlaví se sloupci „Číslo“ a „Mám ve sbírce“.
Sloupce „Země“ a „Typ“ nejsou povinné, ale bez nich se známka páruje
podle čísla a názvu a přejmenovaná známka se ze staršího exportu
nespáruje. Veřejný seznam známek (`tz_<datum>.csv` a `.txt`, sloupce
„No.“, „Název“, GPS…) sbírku neobsahuje a GeoKuk ho nečte.

Po nalezení sbírky GeoKuk stáhne veřejný seznam všech známek do
`data\znamky` (jednou denně, jen v online režimu) a na mapě ukáže
všechny známky: koupené zeleně, navštívené bez známky („Byl jsem zde“)
oranžově, ostatní hnědě. Kdo sbírku nemá, tomu GeoKuk nic nestahuje; po
odebrání sbírky se seznam smaže za 30 dní. Po koupi nové známky export
zopakujte a starý soubor přepište.

Na mapě jsou i prodejní místa známek (modrý čtvereček se stánkem, šedý,
když tam máte všechny prodávané známky). Na začátku jsou zhasnutá,
zapnete je přepínačem se stánkem na nástrojové liště nebo v Kešoidy >
Filtr. Karta místa ukazuje web a seznam prodávaných známek s tím, zda je
máte. Místa bez souřadnic a upozornění typu „Prodej dočasně pozastaven“
na mapě nejsou, zůstávají v kartě známky. Karty známek i míst ukazují jen
odkazy na webové stránky (http a https), jiné odkazy z feedu vynechají.

Najdi najde prodejní místo podle kódu (`TZP` a číslo) nebo názvu i tehdy,
když jsou místa zhasnutá, pokud není zaškrtnuté „Jen v zobrazených
keších“. Centruj pak mapu vystředí a otevře kartu místa, i když jeho ikona
není vidět.

## Plánovač challenge

Kešoidy > Plánovač challenge ukáže, co vám chybí do challenge 360° (nález
v každém směru od středu) nebo do matice D/T, a na mapě zvýrazní keše,
které to doplní.

U 360° jde v nastavení plánovače tlačítkem Export CSV pro GeoGet… uložit
směr od středu ke každé načtené keši v oblasti challenge. V souboru je na
každém řádku kód keše a směr ve stupních (`000` až `359`).

## Uživatelské mapy

Vlastní mapové podklady se zadávají ve složce `data/mapy`, každá mapa
v samostatném souboru `<označení>.mapa`, a v menu Mapy jsou ve skupině
„Uživatelské mapy“. Popis a příklady jsou v [`priklady/mapy`](priklady/mapy);
GeoKuk je při každém startu uloží do složky `data/mapy-priklady`
a upravené ukázky tam přepíše. Mapu začnete používat zkopírováním jejího
souboru do `data/mapy` a upravujte ji až tam.

## Offline mapy

Podklad Mapy > Offline mapa (klávesa V) kreslí mapu v počítači
z vektorových map ve formátu mapsforge (soubory `.map`), bez internetu.

Mapy zemí a regionů Evropy a k nim turistické trasy, vrstevnice a stínování
terénu stáhnete přímo v GeoKuku: v menu Mapy > Správce offline map… nebo
v bloku Mapy vpravo dole ve stavovém řádku. Při první instalaci se otevře
Soubor > Průvodce nastavením map, který vybere podklad a vrstvy a stáhne, co
chybí. Mapy ke stažení jsou z [download.mapsforge.org](https://download.mapsforge.org/).

Seznam vrstev (trasy, vrstevnice, stínování) si program stahuje z projektu
[geokuk-maps](https://github.com/geokuk-community/geokuk-maps) na GitHubu,
nejvýš jednou za hodinu; dotaz nese jen verzi programu, ne nick ani jiné osobní údaje.

Vlastní soubory `.map` dejte do složky `data/offline-mapy` (program ji při
startu založí; jinou složku lze nastavit v Soubor > Umístění souborů na kartě
Mapy). Více map ve složce, třeba Česko a Slovensko, se kreslí naráz;
mapu zkopírovanou do složky za běhu program sám načte. Mapy lze získat
i z [osm.paws.cz](https://osm.paws.cz/) (česká a slovenská mapa
s turistickým značením) nebo z [OpenAndroMaps](https://www.openandromaps.org/)
(mapy jsou jen pro soukromé použití).

Data map jsou z OpenStreetMap, © přispěvatelé OpenStreetMap, licence
[ODbL](https://www.openstreetmap.org/copyright); atribuci program kreslí
v rohu mapy.

Vykreslené dlaždice si program ukládá do složky `data/cache`, odděleně od
dlaždic stažených z internetu. Když jich je hodně, při startu smaže
nejstarší a podle potřeby je vykreslí znovu.

Program má v sobě přehledovou mapu světa `prehled-svet-ne.map` (pevnina,
moře, státní hranice a české názvy států), takže offline mapa ukáže celý
svět i bez stažených map. Je vytvořená z dat Natural Earth, která jsou
volným dílem (public domain); Made with Natural Earth,
[naturalearthdata.com](https://www.naturalearthdata.com/). Ve Windows (zip)
a v `GeoKuk.app` pro macOS ji program při startu sám přidá do výchozí
složky `data/offline-mapy` a s novou verzí programu ji aktualizuje. Při
spuštění samotného `geokuk.jar` a ve vlastní složce offline map ji nemáte;
soubor `prehled-svet-ne.map` lze zkopírovat ze zipu. Smazat ji můžete,
program funguje i bez ní a znovu ji nepřidá.

Vzhled mapy se volí v Mapy > Téma offline mapy. Vestavěná témata jsou
součástí programu. Jiné téma (soubor `.zip` nebo `.xml`, například paws
z osm.paws.cz) si stáhněte sami a dejte ho do složky offline map
neupravené, se souborem licence od jeho autora. Některá témata mají
nekomerční licenci (například CC BY-NC-SA); taková se smějí používat
a šířit jen v souladu s ní; GeoKuk je s programem nedodává.

### Vzhled offline map

Snímky ukazují offline mapu z dat OpenStreetMap (mapsforge) s vlastními
vrstvami GeoKuku (turistické a cyklotrasy, vrstevnice, stínování terénu)
a vlastním vzhledem, tématem GeoKuk: trasy v barvách značení, keše jako
ikony, v menším měřítku jako barevné tečky. Trasu výletu jde vést po
cestách, panel cesty ukazuje její délku a body.

![Přehled kraje s keškami jako tečkami](docs/geokuk-z12.png)

![Detail s ikonami keší a cestou po cestách](docs/geokuk-z14.png)

Mapová data © přispěvatelé OpenStreetMap ([ODbL](https://www.openstreetmap.org/copyright)),
Made with Natural Earth, vrstevnice Copernicus DEM GLO-30 © DLR/Airbus, ESA;
letecký snímek v rohu © Seznam.cz.

## Dálkové ovládání

Soubor > Dálkové ovládání (nebo parametr `--ovladani[=port]`, výchozí port
48321) povolí jiným programům na tomto počítači ovládat GeoKuk přes HTTP:

```
GET  http://127.0.0.1:48321/stav
POST http://127.0.0.1:48321/pozice?lat=50.08&lon=14.42&meritko=15
POST http://127.0.0.1:48321/kes?kod=GC12345
POST http://127.0.0.1:48321/popredi
POST http://127.0.0.1:48321/podklad?jmeno=TURIST_M
POST http://127.0.0.1:48321/prenacti
```

Příkaz `kes` vystředí mapu na kešoid a otevře jeho detail; kód může být i odkaz nebo
text s kódem (`https://coord.info/GC12345`). Okno programu se přitom přenese do popředí,
`&focus=ne` to vypne. Příkaz `popredi` přenese okno do popředí a vyžádá mu focus; Windows
programu na pozadí focus dát nemusí, pak okno jen bliká na hlavním panelu.

Požadavky z webových stránek program odmítá.

## Původ

GeoKuk napsal Martin Veverka se spoluautory. Toto repo navazuje na jeho
práci a přebírá opravy z dalších forků:

* [marvertin/geokuk](https://github.com/marvertin/geokuk): původní projekt,
  základem je větev `master` (commit `e4a5cbf`, 2020).
* [JiriBilek/geokuk](https://github.com/JiriBilek/geokuk): úpravy map
  Jiřího Bílka, větev `zmena_map_5.1` (verze 5.1.1c).

Převzaté commity mají původního autora a v popisu odkaz na zdrojový commit
(`cherry picked from commit …`). Z Bílkovy větve nejsou převzaté jen
sestavené jary v `releases/`. Co je nového oproti 5.1.1c, popisuje
[CHANGELOG](CHANGELOG.md).

GeoKuk je upravená verze od 2026, GeoKuk community; původní dílo © Martin
Veverka a spoluautoři.

## Poděkování

Martinu Veverkovi za GeoKuk, Danielu Stahrovi za spoluautorství, Jiřímu
Bílkovi za udržování map v chodu a všem dalším přispěvatelům z historie
projektu, mimo jiné Bohuslavu Roztočilovi, Petru Pitkovi a Petru
Schönmannovi.

Autorům aplikace aDrake pro Android za inspiraci: zobrazení keší na
oddálené mapě jako barevných teček podle typu vychází z ní. Jsou to
[LudekV](https://www.geocaching.com/p/?u=LudekV) (původní autor),
[Karas0911](https://www.geocaching.com/p/?u=Karas0911) (Trnkáči, sada ikon) a
[lnavrat](https://www.geocaching.com/p/?u=lnavrat), který pokračuje
ve vývoji.

## Build

```sh
./mvnw -B clean package
```

Stačí JDK 21, výsledek je v `target/`. Zip pro Windows s přibalenou Javou
staví workflow Build na Windows runneru, dmg pro macOS na macOS runneru.
U pull requestu se dmg staví, jen když se mění balení (`distribuce/`,
`pom.xml`, spouštěč a další cesty vyjmenované v `build.yml`), jinak je job
`macos` přeskočený. Po sloučení do `main` a při vydání běží vždy.

Na Macu jde dmg sestavit i ručně z `geokuk.jar` a `start.jar` (přejmenovaných
z `target/`) a z JDK 21 Temurin pro arm64 a x64, x64 potřebuje Rosettu. Okno
dmg rozmístí `dmgbuild` 1.6.7 (`pip install dmgbuild==1.6.7`):

```sh
.github/skripty/sestav-dmg.sh <složka s jary> <JDK arm64> <JDK x64> GeoKuk-macos.dmg
.github/skripty/test-dmg.sh GeoKuk-macos.dmg
```

Smoke test celého programu nad falešným mapovým serverem (projde mapu,
menu a otevřené dialogy) potřebuje displej, na Linuxu třeba přes xvfb:

```sh
xvfb-run -a -s "-screen 0 1400x900x24" ./mvnw -B -P smoke verify
```

Na GitHubu běží workflow Smoke na Linuxu každou noc, po sloučení změny
kódu do `main` a u pull requestů, které mění závislosti nebo smoke testy.
Ruční běh zkouší Linux, Windows i macOS.

Když Build nebo Smoke po sloučení do `main` neprojde, založí workflow
Hlídač main issue „… na main je červený“ a po nápravě ho zavře.

### Vydání

Vydání se spouští jen ručním během workflow Build. Push tagu `v*` vydání
nezaloží.

1. Ruční běh workflow Smoke na větvi, ze které se vydává, doběhne zeleně.
2. Ruční běh workflow Build na stejné větvi s vyplněnou `verze`
   (beta `X.Y.Z-beta.N`, stabilní verze `X.Y.Z`). Vydávat jde z `main`,
   z `release/X.Y.x` jen verzi řady té větve.
3. Job `kontrola-vydani` před schválením ověří, že tag ani vydání s touto
   verzí ještě neexistují, že Smoke prošel na stejném commitu na Linuxu,
   Windows i macOS, že `CHANGELOG.md` má neprázdný oddíl `## X.Y.Z`
   (popis vydání) a `pom.xml` verzi `X.Y.Z` a že commit leží na větvi
   běhu. Výsledek je v souhrnu běhu. Když kontrola selže, vydání se ke
   schválení nedostane.
4. Správce schválí prostředí `release` (Review deployments). Job `release`
   podepíše `SHA256SUMS` se součty souborů vydání (`SHA256SUMS.sig`),
   založí tag na sestaveném commitu a vydání se soubory ke stažení.
   Aktualizace z programu ověřují podpis klíčem, který program zná.
5. Ověření vydání: soubory, kontrolní součty, popis a příznak předběžné
   verze.

Prostředí `release` má v nastavení repozitáře povinné schválení
a Deployment branches jen `main` a `release/**`, takže vydání poběží jen
z kódu chráněných větví.

## Licence

[GNU GPL v3](LICENSE). Použité knihovny a jejich licence jsou
v [licence/THIRD-PARTY.txt](licence/THIRD-PARTY.txt), mapové podklady, jejich
licence a atribuce v [licence/MAPOVE-PODKLADY.txt](licence/MAPOVE-PODKLADY.txt).
