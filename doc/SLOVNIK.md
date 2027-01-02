# Slovník pojmů a jmenné konvence Geokuku

Geokuk má vlastní terminologii. Část pojmů je převzatá z geocachingu, část vznikla při vývoji a v běžné češtině nemá ekvivalent (kešoid, kachle, sklivec, genotyp waypointu…). Tento dokument je určen **vývojářům i AI asistentům**, kteří na Geokuku pracují. Vysvětluje:

1. pravidla, podle kterých se v Geokuku pojmenovává (čeština × angličtina),
2. jmenné konvence a zkratky, na které narazíte v kódu,
3. slovník doménových pojmů s odkazy na třídy,
4. obecný technický kód,
5. balíky, jejich skutečný obsah a původní architektonický záměr,
6. místa, kde se pojmy pletou nebo kde kód pravidla nedodržuje.

Při psaní nového kódu, komentářů, issues i commitů používejte pojmy přesně v tomto významu. Když zavádíte nový pojem, doplňte ho sem.

Dokument vznikl pro GeoKuk 5.2.0 a byl upraven pro stav forku geokuk-community k commitu `c4b81fc3` (11/2026).

---

## 1. Pravidla pojmenování

### Doména česky, obecný kód anglicky

| Druh kódu | Jazyk | Příklad |
|---|---|---|
| **Doména**: vše, co se týká geocachingu, map, keší, výletů a cest | **česky** | `Kesoid`, `Cesta`, `Usek`, `Vylet`, `Kachle`, `Genotyp`, `Alela` |
| **Obecný technický kód**: tak obecný, že by šel bez úprav použít v úplně jiné aplikaci | **anglicky** | `EventManager`, `BoundingRect`, `ExceptionDumper`, `DirScanner` |
| **Cizí knihovny** | anglicky (jak jsou) | Swing, Guava, SQLite JDBC, SQLJet, mapsforge |
| **Názvy z cizího formátu nebo standardu** (GPX, Groundspeak, GeoGet, WGS84, UTM) | v originále, ale **jen ve vrstvě, která formát čte nebo zapisuje** | `GpxWpt`, `Groundspeak.difficulty`, `Wgs`, `Utm` |

Jazyk názvu tak sám říká, kam kód patří. Česká třída je doména Geokuku. Anglická třída je obecný nástroj, který o geocachingu nic neví a nesmí na doméně záviset.

Doplňující pravidla:
- **Identifikátory bez diakritiky** (`Usek`, `Ukladanec`, `obtiznost`). Komentáře, javadoc a texty UI s diakritikou.
- **Komentáře a javadoc česky.** Starší anglické javadocy pocházejí od přispěvatelů a nemusí se přepisovat.
- **Doménový model je česky i tam, kde data přicházejí z cizího formátu.** Parser GPX čte `difficulty` a `terrain`, keš je má uložené jako obtížnost a terén.
- **Jeden pojem, jeden název.** Synonyma v kódu nepoužívat. Pozor zvlášť na kachle × dlaždice (kapitola 7).
- **Nový doménový pojem** se tvoří česky. Klidně jako neologismus (kapitola 2.3), hlavně ať je jednoznačný. Pak ho doplňte do tohoto slovníku.

### Turboware (tw)

Obecnému technickému kódu se říká **turboware**, zkráceně **tw**. Je to kód nezávislý na doméně, který jde beze změny použít v jiné aplikaci. Část obecného kódu Geokuku pochází z dřívější tw knihovny, proto na ni ještě odkazují některé komentáře v `util/*` (`@see cz.tconsult.tw…`). Označení tw není závazné. Platí jen pravidlo, že obecný kód je anglicky a nezávisí na doméně.

V Geokuku je obecný kód hlavně v balících `util/*` a `framework`.

### Jak důsledně Geokuk pravidla dodržuje

Kód vznikal od roku 2009 a podílelo se na něm víc lidí, proto pravidla nejsou dodržena všude. Při úpravách je dobré nesoulad postupně odstraňovat, ne ho rozšiřovat.

| Oblast | Dodržení | Odchylky |
|---|---|---|
| `util/lang` | vysoké | žádné |
| `util/exception`, `util/process` | částečné | česky `OtevreniSlozky`. `FExceptionDumper` a `MyExceptionHandler` importují `core`, `BrowserOpener` a `JErrorDialog` `framework` |
| `util/file` | částečné | neprůhledné zkratky `KeFile`, `LamUrl`. Česky: `Soubory`, `BezpecnyZapis`, `TextovySoubor`, `Resourcy`. `Filex` importuje `core.program.FConst` |
| `util/gui` | částečné | česky: `JBarvovyDvojSlider`, `MenuStrujce`, `MouseKonecListener`, `ERoh` a většina tříd z verzí 6.x (`BublinkaHodnoty`, `PopisekNaMape`, `ZkraceniTextu`, `ZalamovaciLayout`…) |
| `util/index2d` (quadtree) | smíšené | `Ctverecnik`, `Splitenec`, `Indexator` vedle `Node`, `Sheet`, `BoundingRect` |
| `util/pocitadla` | česky | celý balík, přitom jde o obecné diagnostické metriky |
| `util/procak` | česky | `Procak`, `ProcakDispatcher`: obecný řetěz zpracovatelů |
| `framework` | smíšené | česky: `JPrekryvnik`, `JSlidePozadi`, `Onoff`, `Prefe`, `Dlg`, `FKurzory`, `SouborovePreferences`, `RozmisteniPrekryvu`. **Doména ve frameworku**: `PodkladMapSpecificModel0` (mapový podklad), `JPresCelePrekryvnik` (závisí na `core.coord` a `core.napoveda`), `JSlide0` a `MySlideListener` (závisí na `plugins.kesoid.Wpt`) |
| `api/mapicon` | vysoké | `Imagant` (česky), navíc importuje `plugins.kesoid.Repaintanger` |
| doména: cesty, výlety, kachle, genetika, mřížky, popisky | vysoké | |
| doména: kód z verzí 6.x (challenge, offline mapy, správa map, zdroje keší, dálkové ovládání) | vysoké | česky jsou i obecné pomocné třídy (`JsonCteni`, `OmezenaFronta`, `PrioritniFronta`); slovo „dlaždice“ ve významu kachle (kapitola 7) |
| doména: druhy kešoidů `plugins/kesoid/kind/*` | nízké | anglicky `Waymark`, `Munzee`, `Photo`, `SimpleWaypoint`, `CzechGeodeticPoint`; balíky `kind`, `data`, `detail`, `mvc`, `mapicon` |
| doména: render | smíšené | `RenderModel`, `RenderSettings`, `RenderParams` vedle `Rendrovadlo`, `EStavRendrovani` |
| doména: nastavení pluginů | smíšené | `KruhySettings`, `PopiskySettings`, `ObsazenostSettings` |
| doména: entita `Kesoid`, `Kes`, `Wpt` | smíšené | anglicky `author`, `hidden`, `hint`, `difficulty`, `terrain`, `size`, `status` vedle `vztah`, `hodnoceni`, `znamka`, `nazev`. Existuje `getName()` i `getNazev()` |
| doména: výčty | smíšené | `EKesSize`, `EKesStatus`, `EKesType` anglicky, `EKesVztah` česky s hodnotou `NORMAL` |

Vlastnosti keše jsou v Geokuku pojmenované dvakrát: anglicky v entitě `Kes` (z GPX) a česky v genetice (`GEN_obtiznost`, `GEN_teren`, `GEN_velikost`). Podle pravidla patří do doménového modelu česká jména.

---

## 2. Jmenné konvence v kódu

### 2.1 Prefixy a přípony tříd

| Konvence | Význam | Příklad |
|---|---|---|
| prefix `J` | Swing komponenta | `JKachlovnik`, `JKesDetail` |
| prefix `F` | statická utilita, fasáda nebo konstanty | `FConst`, `FPref`, `FGeoKonvertor` |
| prefix `E` | enum (`EKaType` už výčtem není, je to třída s vestavěnými a uživatelskými podklady) | `EKesVztah`, `EVylet` |
| prefix `I` | rozhraní (jen část rozhraní ho má) | `IAtom`, `IImportBuilder` |
| prefix `A` | **dvojznačný**: potomek `Atom` (`ASada`), nebo hodnotový typ z tw (`ATimestamp`, `AString0`) | |
| prefix `X` / `Y` | výjimka runtime / checked | `XChainRupture`, `YNejdeTo` |
| přípona `0` | abstraktní předek | `Model0`, `Action0`, `Hledac0`, `Misto0` |
| přípona `Action`, `Event`, `Model`, `SwingWorker`, `Plugin`, `PopiskyDef` | role třídy | `VyletAnoAction`, `PoziceChangedEvent` |

Kód z verzí 6.x prefixy `E`, `I`, `X` a `Y` většinou nepoužívá (`TypZdroje`, `TypUseku`, `ChallengeUloziste`, `ChallengeChyba`, `OfflineMapaChyba`). Prefix `J` a přípony `0`, `Action`, `Event` a `Model` drží.

### 2.2 Proměnné a pole

| Konvence | Význam | Příklad |
|---|---|---|
| prefix `a` | parametr metody | `aEvent` |
| prefix `i` | instanční pole (jen ve starším kódu) | `iExceptionId` |
| `xx`, `yy` | souřadnice v **Mou** (na rozdíl od pixelových `x`, `y`) | `Mou.xx` |
| `mou…`, `wgs…` | hodnota v daném souřadnicovém systému | `mouJZ`, `moustred`, `mouNaPixl` |
| `moumer` | měřítko v bitech (viz Moumer) | |
| `soord`, `roord`, `moord` | Coord slidu, renderu, výřezu | `getSoord()` |
| světové strany | rohy a směry: `sz`, `sv`, `jz`, `jv` (severozápad…) | `KaLoc` (JZ roh), `ERoh.JV` |
| `PresCele` × `DoRohu` | hlavní mapa přes celé okno × miniatura v rohu | `JKachlovnikPresCele`, `JKachlovnikDoRohu` |
| `curta` | aktuální (vybraná) cesta | `CestyModel.curta` |

Prefixy `xx`, `mou…`, `soord` jsou **Apps Hungarian**: neříkají datový typ (ten je často stejný, `int` nebo `Coord`), ale význam hodnoty. Chrání tak před chybou typu „k Mou jsem přičetl pixely“. Při psaní nového kódu je dodržujte.

### 2.3 Neologismy

Geokuk tvoří názvy tříd jako česká slova s příponami **-ec, -adlo, -ník, -ant, -er, -ovač**. Jsou nestandardní, ale konzistentní a dobře zapamatovatelné.

| Přípona | Význam | Příklady |
|---|---|---|
| **-ec** | věc, se kterou se něco děje nebo která něčím je | Uchopenec (dá se uchopit), Nalezenec (výsledek hledání), Ukládanec (čeká na uložení), Splitenec (výsledek rozdělení), Sklivec (složení skel) |
| **-adlo** | nástroj, který něco dělá | Rendrovadlo, Malovadlo |
| **-ník** | kontejner nebo skladatel | Kachlovník (skládá kachle), Překryvník (skládá vrstvy), Čtverečník (uzel quadtree), Pozicovník |
| **-ant, -er, -ovač** | aktér, zpracovatel | Imagant, Kaputer, Kanceler, Repaintanger, Zperzistentňovač |
| složeniny | slepení dvou slov | Bousek (bod + úsek), Weikoid (waypoint + kešoid), Kepodr (kešoid + poddruh), Kaputer (kachle + computer), Repaintanger (repaint + rectangle) |

### 2.4 Pozůstatky refaktoringu

Některé podivné názvy jsou jen stopy přejmenování. Autor přejmenuje třídu a pak opravuje místa, kde překladač hlásí chybu. Například koncové `q` v `Poziceq` nic neznamená. Takové názvy lze při úpravách opravit.

---

## 3. Slovník doménových pojmů

Sloupec **V kódu** odkazuje na hlavní třídy a pole. Cesty balíků jsou relativní k `src/main/java/cz/geokuk`.

### 3.1 Souřadnice a zobrazení

| Pojem | Význam | V kódu |
|---|---|---|
| **Mou** | Vnitřní celočíselné souřadnice v Mercatorově projekci. 2^32 jednotek obepne rovník (cca 1 cm). Do Mou se převádí vše ostatní. | `Mou` (`xx`, `yy`) |
| **Moud** | Rozdíl (vektor) dvou Mou. | `Moud` |
| **Moumer** | Měřítko jako počet bitů: 0 = celá Země do 256 px, maximum 24. Odpovídá úrovni zoomu. | `moumer`, `Coord.MOUMER_0_BITS` |
| **Wgs** | Zeměpisné souřadnice WGS84 (lat, lon). Standard, název se ponechává. | `Wgs` |
| **Místo** | Cokoli s polohou na zemi v libovolném souřadnicovém systému. | `Misto0`, `Mouable` |
| **Uchopenec** | Místo, které jde uchopit myší a na které se dá přilepit pozice (waypoint, bod cesty). | `Uchopenec` |
| **Coord** | Neměnný popis zobrazení: moumer, střed (moustred), velikost v px, natočení. | `Coord` |
| **Soord / Roord / Moord** | Coord slidu (vrstvy mapového okna) / renderovaného výstupu / výřezu. | `soord`, `roord`, `moord` |
| **Natočení** | Úhel otočení mapy proti severu. V Mercatoru je vždy 0. Volba renderu „Srovnat do severu“ je proto bez účinku, pravděpodobně pozůstatek map v S-JTSK. | `natoceni`, `isSrovnatDoSeveru` |
| **Výřez** | Právě zobrazená část mapy. Ukládá se, aby se po startu obnovila. | `VyrezModel` |
| **Pozice** | Uživatelem označený bod, zobrazený jako **záměrný kříž**. Může být prázdná. Přilepí se na uchopence (waypoint má prioritu 40–50, bod cesty 20–22) a pamatuje si původní Mou. Vybraný kešoid (klik, Najdi, Centruj, Přejít ze schránky, plánovač challenge) se nastavuje přímo jako objekt (`setPoziceNaObjekt`); souřadnice přes `setPozice` vybírají objekt v bodě znovu, takže ve stejném bodě by vybraly jiný. Po změně cest se pozice uchopí znovu (`refreshPozice`), objekt, který se nehnul a nikdo jiný ho neuchopí, zůstává. | `PoziceModel`, `Poziceq` |
| **Záměrný kříž** | Grafické znázornění pozice: na hlavní mapě kříž se dvěma kroužky, v detailu v rohu pevný kříž uprostřed. | `JPozicovnikSlide`, `JZamernyKriz`, `OdstranKrizAction` |
| **Referenční bod** | Odvozená hodnota: **pozice, a pokud není, střed výřezu**. Od něj se počítá vzdálenost v hledání, geocodingu a renderu. | `HlidacReferencnihoBodu`, `ReferencniBodSeZmenilEvent` |
| **Domov** | Trvale uložené domácí souřadnice („Jsem doma…“, Ctrl+D „Přesunout domů“). Od nich se počítá vzdálenost a azimut v detailu keše a může být středem challenge. | `RefbodyModel.hc`, `TadyJsemDomaAction`, `BezDomuAction` |
| **Pojmenovaný bod** | Bod ze souboru `geohome.ini` v datovém adresáři GeoGetu (řádek `lat lon název`, CP1250), skok přes Alt+1 až Alt+9. **Není to referenční bod**, i když to naznačuje název balíčku `refbody`. | `NaKonkretniBodAction`, `RefbodyModel` |
| **Mřížka** | Souřadnicová síť přes mapu: stupně (Dd, DdMm, DdMmSs) a UTM. Mřížky S-42 a JTSK nejsou dokončené: existují jen akce a modely, položky menu a slidy jsou zakomentované. | `plugins/mrizky`, `JMrizka*` |
| **Měřítkovník** | Grafické měřítko na mapě, v textech pro uživatele „měřítková lišta“. Je uprostřed dole. | `JMeritkoSlide`, `MeritkovnikAction` |

Vzdálenost a azimut se počítají ze tří různých míst:
- stavový řádek: od **pozice** k myši,
- hledání: od **referenčního bodu**,
- detail keše: od **domova**.

### 3.2 Mapové podklady a export

| Pojem | Význam | V kódu |
|---|---|---|
| **Kachle** | Čtvercový obrázek mapy (256 px, z offline mapy na displeji s měřítkem víc, při 200 % 512 px) v pevné mřížce podle moumeru: stažený z mapového serveru, nebo vykreslený z offline mapy. Získává se, ukládá do cache, zobrazuje. Podle původního slovníku **to není dlaždice**; texty UI a kód z verzí 6.x jí ale říkají „dlaždice“ (kapitola 7, bod 1). | `Ka`, `JKachle`, `plugins/mapy/kachle` |
| **Lokace kachle** | Moumer a souřadnice kachle v mřížce. | `KaLoc` |
| **Podklad** | Mapový zdroj kachlí, který uživatel volí v menu Mapy (OSM, mapy.cz, ortofoto, offline mapa…). Od 11/2019 je podklad totéž co typ kachle. Skládání vrstev (dekorace, popisky) bylo tehdy zrušeno. Podklady jsou vestavěné (konstanty v kódu) a uživatelské. | `EKaType`, `MapyModel.podklad`, `PodkladAction` |
| **Id podkladu** | Jméno podkladu (`BASE_M`, `OFFLINE_MF`…, u uživatelské mapy `user-` a označení). Je zároveň klíčem v cache dlaždic, ukládá se jako vybraný podklad a podle něj se ukládá nastavení podle podkladu, takže jeho přejmenování osiří uložené kachle i nastavení. | `EKaType.name()`, `Ka.typToString()` |
| **Uživatelská mapa** | Vlastní podklad uživatele: soubor `<označení>.mapa` ve složce `data/mapy` s vlastnostmi `nazev`, `url` (vzor s `{z}`, `{x}`, `{y}`), `zkratka`, `atribuce`, `hromadne`, `hlavicka.*`… V menu Mapy je ve skupině „Uživatelské mapy“. Ukázky jsou v `priklady/mapy`. JSON s definicemi podkladů z verze 5.2.0 fork nemá. | `UzivatelskeMapy`, `UzivatelskyUrlBuilder`, `EKaType.isUzivatelska()` |
| **Překryv** | Průhledné kachle kreslené přes podklad: „ČÚZK – Stínovaný reliéf“ (online, WMS) a „Turistické a cyklotrasy“ (z offline map). Není to podklad. | `EKaType.RELIEF_CUZK`, `EKaType.TRASY`, `JKachlovnikReliefu`, `JKachlovnikTras`, `ReliefCuzkAction`, `PrekryvTrasAction` |
| **Atribuce** | Řádek se zdroji map vpravo dole v mapě; co se nevejde, je za ikonou ⓘ. | `AtribuceMapy`, `EKaType.getAtribuce()` |
| **Offline mapa** | Podklad (klávesa V) vykreslovaný v počítači z vektorových map `.map` (mapsforge) ve složce `data/offline-mapy`, bez internetu. Všechny mapy ve složce se kreslí naráz a složka se sleduje za běhu. Vykreslené kachle se ukládají do cache dlaždic. | `EKaType.OFFLINE_MF`, `OfflineMapy`, `OfflineRenderer`, `OfflineMapaChangedEvent` |
| **Téma offline mapy** | Vzhled offline mapy (menu Mapy > Téma offline mapy): vestavěné (GeoKuk, GeoKuk – detail, Mapsforge (původní)), nebo soubor uživatele `.xml` či `.zip` ve složce offline map. | `TemaOfflineMapy`, `JTemaOfflineMapyMenu` |
| **Vrstva tématu** | Přepínatelná část tématu offline mapy; téma může mít víc stylů a v každém vrstvy (Mapy > Téma offline mapy > Vrstvy tématu). Ukládají se jen odchylky od výběru autora tématu. | `VrstvyTematu`, `VolbaVrstev` |
| **Vrstva k mapě** | Data stahovaná k offline mapě: turistické a cyklotrasy, vrstevnice, výškový model pro stínování terénu. | `KatalogovaVrstva`, `KatalogVrstev`, `SouboryVrstev`, `StinovaniTerenu` |
| **Přehledová mapa** | Hrubá mapa světa `prehled-svet-ne.map` (Natural Earth) přibalená v zipu; dává data jen tam, kde není podrobná mapa. | `PrehledovaMapa`, `SouborMapy` |
| **Správce offline map** | Popup (menu Mapy > Správce offline map…, blok Mapy ve stavovém řádku) se staženými mapami, mapami pro zobrazené místo a mapami ke stažení i s vrstvami. Obrys mapy se ukazuje v mapě. Popup jde ovládat i klávesnicí. | `plugins/mapy/sprava`, `SpravaMapModel`, `JMapyPopup`, `KlavesnicePopupu`, `JBlokMap`, `OfflineMapyAction`, `JObrysMapSlide` |
| **Katalog map** | Seznam offline map zemí a regionů ke stažení (vestavěný `katalog-map.json`) a katalog vrstev (`layers.json` z projektu geokuk-maps). | `KatalogMap`, `KatalogovaMapa`, `MatriceMap`, `StahovacMapy`, `StahovacVrstev` |
| **Průvodce nastavením map** | Dialog (Soubor > Průvodce nastavením map, při první instalaci sám): země, podklad, vrstvy, shrnutí; stáhne, co chybí. | `plugins/mapy/pruvodce`, `JPruvodceMap`, `PruvodceMapAction` |
| **Nastavení podle podkladu** | Nastavení kreseb nad mapou ukládané zvlášť pro každý podklad (např. jiné barvy popisků na letecké a turistické mapě). | `PodkladMapSpecificModel0` (potomci `KruhyModel`, `PopiskyModel`, `ObsazenostModel`) |
| **Kachlovník** | Vrstva skládající kachle do zobrazení. | `JKachlovnik*` |
| **Kaputer** | Výpočty vztahu kachlí a zobrazení (kachle + computer). | `Kaputer` |
| **Získávač kachlí** | Získání kachle z paměti, disku, sítě nebo vykreslením offline mapy. | `KachleZiskavac`, `KachloDownloader` |
| **Záznam cache kachle** | Položka paměťové cache získávače: řídí získání jedné kachle a eviduje příjemce, kteří na ni čekají. Cache má limit podle velikosti obrázků v paměti: čtvrtina paměti programu, nejvýš 1 GB. | `KachleZiskavac.Kachlice` (vnitřní třída) |
| **Cache dlaždic** | Disková cache kachlí ve složce `data/cache`: databáze `tiles.sqlite` s kachlemi online podkladů a soubory generací `tiles-offline-N.sqlite` s kachlemi offline map. Klíčem je lokace kachle a typ (id podkladu, u uživatelské mapy po změně adresy i její otisk, u offline mapy klíč z tématu, měřítka, písma a otisků souborů map). Soubor > Optimalizace cache dlaždic… ji zhutní a odstraní zastaralé kachle offline map. | `KachleDBManager`, `CacheDb`, `KliceUzivatelskychMap`, `OblastniKlic`, `UklidOfflineCache`, `OptimalizaceDatabaze` |
| **Generace cache** | Soubor kachlí offline map s číslem N, číslo aktuální generace je v `generace.txt`. Když aktuální generace přeroste 300 MB, založí se při startu další a smaže se ta před předchozí. Čte se z aktuální, předchozí a nakonec z `tiles.sqlite`. | `KachleGeneraceManager`, `RotaceGeneraci` |
| **Priorita kachle** | `KACHLE` (zobrazení na mapě) × `STAHOVANI` (offliner, render). Stahování se brzdí, dokud čekají kachle k zobrazení. Kachle se navíc získávají od středu výřezu ven. | `Priority`, `PrioritniFronta` |
| **Náhled dlaždice** | Výřez už hotové kachle z jiného moumeru, který se ukáže, dokud se kachle získává. | `NahledDlazdice` |
| **Předvykreslení** | Vykreslení kachlí offline mapy do cache předem: těsně za okrajem výřezu a v nečinnosti pro oddálená měřítka. | `PredvykresleniOkoli`, `PredvykresleniPrehledu` |
| **První načítání mapy** | Stav po spuštění, kdy je v mapě logo a kresby nad mapou se nekreslí, dokud není načteno 40 % kachlí výřezu. | `PrvniNacitaniMapy`, `LogoNacitani`, `JIndikatorNacitaniSlide` |
| **Kanceler** | Zrušení požadavku na kachli, která mezitím opustila výřez. | `Kanceler` |
| **Zástupná kachle** | Obrázek zobrazený místo chybějící kachle (offline, chyba stažení). | `KachloDownloader.EPraznyObrazek` |
| **Ukládanec** | Kachle ve frontě na uložení na disk. | `Ukladanec` |
| **Offliner** | Hromadné stažení kachlí oblasti pro offline použití (Mapy > Postahovat dlaždice…). Jde jen u podkladů, které ho mají výslovně povolené, a nikdy ze serverů, jejichž provozovatel ho zakazuje. | `JKachleOflinerDialog`, `KachleOflinerAction`, `DavkaStahovani`, `EKaType.isHromadneStahovaniPovoleno()`, `EKaType.SERVERY_BEZ_HROMADNEHO_STAHOVANI` |
| **Online/offline režim** | Zda smí aplikace na síť. Řídí stahování kachlí, geocoding i kontrolu aktualizací. S offline mapou nesouvisí. | `OnofflineModel` |
| **Render** | Export výřezu mapy do souboru: obrázek, KMZ (Google Earth), OziExplorer, tisk. | `core/render` |
| **Rendrovadlo** | Jádro renderování do obrázku. | `Rendrovadlo` |
| **Měřítko renderu** | Moumer, ve kterém se renderuje. Liší se od moumeru výřezu a určuje velikost výstupu. | `renderedMoumer` |
| **Ořezávací obdélník** | Rámeček oblasti renderu zobrazený na mapě během přípravy renderu. | `JRenderSlide` |
| **Dlaždice** | Díl, na který se rozdělí renderovaný výstup kvůli limitu velikosti (KMZ). Podle původního slovníku **to není kachle**; ve forku se tak ale běžně říká i kachli (kapitola 7, bod 1). | `DlazdicovaMetrika`, `kmzMaxDlazdiceX` |
| **Kalibrační bod** | Dvojice pixel ↔ WGS zapisovaná do `.map` souboru pro OziExplorer. | `JKalibrBoduSpinner`, `RenderSettings` |
| **Papírové měřítko** | Poměr 1:N pro tisk, z něj se počítá DPI. | `RenderSettings.papiroveMeritko` |
| **Papírová metrika** | Volba formátu papíru (A0…) a orientace pro tisk, odvozená z papírového měřítka. | `PapirovaMetrika` |

### 3.3 Kešoidy

| Pojem | Význam | V kódu |
|---|---|---|
| **Kešoid** | Zobecněná keš: cokoli, co se hledá nebo zobrazuje jako objekt s waypointy. | `Kesoid` |
| **Druh kešoidu** | Keš (`gc`), waymark (`wm`), munzee (`mz`), fotka (`pic`), český geodetický bod (`gb`, CGP), turistická známka (`tz`), prodejní místo známek (`tzp`), obecný waypoint (`wp`). Pořadí konstant `EKesoidKind` je priorita uchopení myší (`JKesoidySlide`), nový druh patří na konec. | `EKesoidKind`, `GEN_druhKesoidu`, `plugins/kesoid/kind/*` |
| **Kešoidový plugin** | Podpora jednoho druhu kešoidu: načítání, ikony, popisky, detail. Seznam pluginů je zapsaný v `KesoidPluginManager`. | `KesoidPlugin`, `KesoidPluginManager` |
| **Waypoint** | Bod s polohou patřící ke kešoidu. Mezinárodní pojem geocachingu. | `Wpt` |
| **Hlavní × první waypoint** | **První waypoint** jsou úvodní (listingové) souřadnice keše. **Hlavní waypoint** je u keše final, pokud má neprázdné souřadnice, jinak první waypoint. Ostatní waypointy jsou **vedlejší**. | `getMainWpt`, `getFirstWpt`, `Kes.setMainWpt` |
| **Ručně přidaný waypoint** | Vedlejší waypoint přidaný uživatelem v GeoGetu (podle flagu GeoGet rozšíření). V tooltipu označen „+“. | `Wpt.rucnePridany` |
| **Nutný k luštění** | Vlastnost waypointu: hlavní, otázka nebo stage multiny. Stojí na ní volba filtru „Jen do terénu“. | `Wpt.nutnyKLusteni()` |
| **Pořadí kreslení** | Pořadí vrstev waypointů: ostatní, vedlejší waypoint keše, první, final (final nahoře). Ve stejné vrstvě a bodě se dřív přidaný waypoint kreslí nahoře. Myš i připnutí bodu cesty po načtení vybírá waypoint, který je při kreslení ikon nahoře (`Indexator.locateNearestTopmost`, `Wpt.PORADI_KRESLENI`); tečky se kreslí jinak. | `Wpt.EZOrder` |
| **Weikoid** | Společný předek kešoidu a waypointu (waypoint + kešoid). | `Weikoid0` |
| **Keš** | Geocachingová keš: typ, velikost, obtížnost, terén, hodnocení, známka, favority, BestOf. | `Kes` |
| **Vztah** | Vztah uživatele ke kešoidu: nehledané, nalezené, vlastní, neexistující, captured, deployed (munzee). Alela „byl jsem zde“ (`byl`) je jen v genotypu turistické známky, `EKesVztah` ji nemá. Není to souvislost (vztah mezi kešoidy). Vlastní keš může být zároveň nalezená (adoptovaná po nálezu): vztah zůstane vlastní, nález pozná `isNalezeny()`. | `EKesVztah`, `GEN_vztah`, `Kesoid.isNalezeny` |
| **Stav** | Aktivní, deaktivovaná, archivovaná. | `EKesStatus` |
| **Hodnocení, BestOf, favority, známka** | Hodnocení z geocaching.cz a geocaching.com, přichází přes GeoGet. | `Kes`, `Gpxg` |
| **Nick** | Přezdívka uživatele na geocaching.com, určuje vlastní keše. | `GccomNick` |
| **Zdroj (zdroj keší)** | Soubor nebo databáze, odkud byly kešoidy načteny. Zobrazují se v tabulce zdrojů (stavový řádek, okno Přehled zdrojů) a dají se vypnout. Keš, která je ve více zdrojích, se zobrazí ze zdroje s nejnovějšími daty. | `InformaceOZdroji`, `KeFile`, `JTabulkaZdroju`, `InformaceoZdrojichAction`, při načítání `Zdroj` (`sestaveni`) |
| **Typ zdroje** | GPX, GeoGet, GSAK, OpenSAK, Fotky podle datové složky, ze které zdroj pochází. Typ jde celý zapnout a vypnout (Ctrl+1 až Ctrl+5, menu Kešoidy > Zdroje keší, přepínače ve stavovém řádku). | `TypZdroje`, `PrepniZdrojAction`, `JPrepinaceZdroju`, `ZkratkyZdroju` |
| **Stav zdroje** | Čeká na načtení, načítá se, čeká na zápis (databázi drží jiný program), stahuje se z cloudu, načteno, chyba čtení, vypnuto. | `StavZdroje`, `RegistrStavuZdroju`, `StavZdrojuEvent` |
| **Zdroj jen v cloudu** | Zdroj, jehož obsah má OneDrive nebo iCloud jen na serveru a na disku je po něm zástupný soubor. Přečtením se stáhne, proto se zapnutý stahuje na pozadí a načte se až potom; vypnutý se neotevírá. | `StahovaniZCloudu`, `CloudFile` |
| **Okno po zápisu** | Doba, po kterou se po posledním zápisu jiného programu čeká s načtením změněné databáze. Při více změněných databázích se čeká na poslední z nich (odpočet v přehledu zdrojů a stavovém řádku); klik na hodiny načte změny hned. Není to skupina zdrojů. | `DatabazeJinehoProgramu.OknoZapisu`, `StavZdroju.kontrolaZmenenych()` |
| **Kořen zdrojů** | Místo, odkud se zdroje skenují: složka s GPX (rekurzivně: gpx, zip, jpg…, csv a txt jen jako export sbírky známek), GeoGet (`*.db3`), GSAK (`sqlite.db3`), OpenSAK (`*.db`), složky zapnutých zdrojů fotek (rekurzivně, každá jednou, vybrané přípony) a stažený feed turistických známek (`data/znamky`). Soubor, který vyhoví vzoru, může kořen ještě odmítnout podle obsahu (predikát `Root.Def.prijmout`). | `Root`, `Root.Def`, `MultiNacitac` |
| **Zdroj fotek** | Jeden z nejvýš deseti zdrojů typu Fotky, nastavených na záložce Fotky v Umístění souborů: id (`f1`–`f10`), název, složka s podsložkami, zapnuto, přípony, masky jmen souborů zahrnout a vyloučit (`*`, `?`, bez ohledu na velikost písmen), vynechané podsložky (i s jejich podsložkami), vynechání náhledů a vzhled (barva, druhá barva a vzor, uložené jako `barva`, `druhaBarva` (text `#RRGGBB`) a `vzor`; chybí-li vzor, je barva plná, neplatná hodnota se nepoužije a zdroj má vzhled podle pořadí). Skryté složky (začínají tečkou) a složky náhledů jiných programů (`@eaDir`, `thumbnails.exfoto`) se při zapnutém vynechání náhledů neprocházejí. Fotka patří **prvnímu zapnutému zdroji v pořadí**, který ji přijme (složka, vynechané podsložky, přípona, masky); fotka ve složce některého zapnutého zdroje, kterou nepřijme žádný, se nenačte. Fotka, která leží ve zdroji fotek i ve složce GPX, patří zdroji fotek; fotky jinde ve složce GPX jsou dál samostatné zdroje typu GPX. V přehledu zdrojů je zdroj jedna položka, ať je v něm fotek kolik chce; souborem zdroje je jeho složka, a když je stejná složka ve víc zapnutých zdrojích, `složka/#id`. Jediná složka fotek ze 6.6.0-beta.1 a beta.2 (`fotkyDir`, `priponyFotek`) se při prvním čtení nastavení stane zdrojem `f1`. | `TypZdroje.FOTKY`, `ZdrojFotek`, `ZdrojeFotekVNastaveni`, `SlozkaFotek`, `PriponyFotek`, `JZdrojeFotek` |
| **Nedočtený zdroj fotek** | Zapnutý zdroj fotek (ne vypnutý zaškrtávátkem v přehledu zdrojů), který se ještě nikdy celý nepřečetl, takže nemá záznam po přečtení, a má fotky; zdroj, který poslední sken neznal, se za nedočtený bere i bez zjištěných fotek. Jeho fotky se k nálezu nepočítají (odznak, řádek Fotky z nálezu, okénko), dokud se celý nenačte. Po přidání zdroje bez záznamu za běhu se nejdřív načte vše kromě něj, aby se ohlásil jako nedočtený hned; fotky dočtených zdrojů přitom zůstanou. | `KesBag.getNedocteneZdrojeFotek`, `MultiNacitac.nedocteneZdrojeFotek`, `KatalogFotek.setSlozky` |
| **Nečitelná fotka** | Fotka zdroje fotek, kterou se nepodařilo přečíst (chyba čtení, poškozený soubor nebo neznámý formát). Je v přehledu zdrojů mezi nepřečtenými fotkami, do indexu fotek se nezapíše; za běhu programu se znovu čte, až se změní její čas nebo velikost, nebo jednou po nové chybě zdroje. | `MultiNacitac.NecitelnaFotka`, `NacitacImageMetadata.NeznamyFormat` |
| **Blokovaný zdroj** | Zdroj, který uživatel vyřadil z načítání, i s celým podstromem. | `KesoidModel.blokovaneZdroje` |
| **Hlídání změn** | Kontrola po 5 s, jestli se změnila známá databáze nebo složka s načtenou fotkou; disk se při ní neprochází, ostatní nové a zmizelé soubory najde až průchod disku. Změněné fotky se načtou, až se 5 s nic nezmění, nejpozději po minutě. | `HlidaniDatabazi`, `MultiNacitacLoaderManager`, `MultiNacitac.KLID_FOTEK_MS` |
| **Načítat až po vybrání** | Volba zdrojů GeoGet, GSAK a OpenSAK: nová databáze se nenačte, dokud ji uživatel nezapne v tabulce zdrojů. | `FPref.NOVE_DATABAZE_HNED_value` v uzlech `GSAK_node`, `OPENSAK_node`, `GEOGET_node` |
| **Detekce zdrojů** | Při prvním spuštění (složka zdroje v nastavení chybí) hledání datové složky GeoGetu, GSAKu a OpenSAKu v obvyklých umístěních a v jejich souborech nastavení; nalezený zdroj se zapne jen s poslední použitou databází a s volbou Načítat až po vybrání. | `DetekceZdroju`, `KesoidModel.detekujZdroje` |
| **Načítač** | Importér jednoho formátu: GPX, DB GeoGetu, DB GSAKu, DB OpenSAKu, metadata fotek. | `Nacitac*`, `GeogetLoader`, `GsakDbLoader`, `OpensakDbLoader` |
| **Index fotek** | Údaje z metadat fotek (poloha, čas pořízení, otočení, náhled v EXIF) uložené v `data/cache/fotky.sqlite`, i u fotek bez polohy. Klíčem je cesta, čas změny a velikost souboru, nezměněná fotka se proto znovu nečte. Údaje fotek, které už na disku nejsou, se smažou při prvním načtení po spuštění. Soubor jde smazat, naplní se znovu. **Úklid indexu** pozná podle složek zdrojů, co s fotkou, která se nenašla: ve skenovaných složkách (zapnuté zdroje fotek, složka GPX) se ověří na disku, ve složkách vypnutých zdrojů zůstane, jinde se smaže bez dotazu na disk. | `IndexFotek`, `UdajeFotky`, `OblastUklidu` |
| **Katalog fotek** | Dotazy nad indexem fotek: podle místního času pořízení, okolí bodu a k nálezu keše (den nálezu ± dny, protože čas nálezu zdroje většinou neznají). Najde i fotky bez polohy. | `KatalogFotek`, `KatalogFotek.CasoveOkno` |
| **Fotky z nálezu** | Fotky z indexu fotek, které patří k nálezu keše: s polohou do vzdálenosti podle typu keše a bez polohy, pořízené kolem času nálezu, a když ho zdroj neuvádí nebo to nastavení nechce, kolem dne nálezu (u eventu dne konání). Interval kolem času nálezu končí u předchozího a dalšího jiného času nálezu (**pořadí nálezů**, společné pro odznak i okénko; nálezy ve stejném čase mají interval společný), interval nálezu jen s datem na hranici dne s jiným nálezem; eventy se nezkracují a jiné nálezy nezkracují. Okénko u fotky, která patří i sousednímu nálezu, ukazuje řádek „Také u“. Okénko jde **jednorázově zúžit** (do sousedních nálezů, ±30 min, ±1 h, celý interval; bez času nálezu po dnech) a ukazuje **časovou osu nálezu**; nastavení ani odznak to nemění. U fotky ukazuje **čas vůči nálezu** (s časem nálezu v minutách a hodinách, bez něj ve dnech). Velkou fotku jde v okénku dočasně otočit a zvětšit, soubor se nemění; čte se na vlastním vlákně vždy jen poslední požadavek. Detail keše je ukáže řádkem, který otevře okénko fotek. | `FotkyUNalezu`, `CasVuciNalezu`, `PlatnoFotky`, `VelkeFotky`, `PravidloNalezu`, `PoradiNalezu`, `ZuzeniFotek`, `JZuzeniFotek`, `JOsaNalezu`, `NastaveniFotekKNalezu`, `JFotkyUNalezu`, `OknoFotekNalezu` |
| **Čas nálezu** | Čas, kdy uživatel keš našel, pokud ho zdroj uvádí (GeoGet `dtfoundtime`, GSAK a OpenSAK s časem, `gpxg:Found` v GPX z GeoGetu). Čas uživatelova logu v GPX čas nálezu není, bere se z něj jen den; přesně 00:00 je také „bez času“. | `DatumyKese.casNalezu` |
| **Fotky kolem fotky z mapy** | Fotky z indexu pořízené kolem času fotky (kešoidu fotky) z mapy, bez ohledu na místo, v témže okénku jako fotky z nálezu, vždy v mřížce náhledů. Otevře je dvojklik na bod fotky, Enter u vybrané fotky a tlačítko Otevřít v detailu fotky. Zúžení je do sousedních nálezů, ±30 min, ±1 h, interval z nastavení a celý den; časová osa má místo nálezu oranžovou čárku fotky a všechny nálezy v rozsahu, čas fotek a nálezů je vůči fotce z mapy. | `FotkyUNalezu.otevriFotku`, `ZuzeniFotek.kolemFotky`, `KesoidPlugin.otevreni` |
| **Odznak fotek** | Obdélníček s fotoaparátem a počtem fotek z nálezu vpravo dole u ikony nalezené keše na mapě (nad 99 „99+“), u teček od 8 px jen prstýnek. Najetí ukáže náhledy a zvýrazní fotky nálezu na mapě (`ZvyrazneniNaMape`), klik otevře okénko fotek. Nekreslí se do exportu mapy. Neplést s odznakem v liště plánovače. | `OdznakFotek`, `OdznakKesoidu`, `KresleniOdznaku`, `OdznakFotekAction` |
| **Panel detailu** | Komponenta, kterou jiný modul přidá na konec detailu kešoidu, aby detail nezávisel na modulu. Na rozdíl od doplňku detailu (jeden textový řádek) může mít libovolný obsah. | `PanelDetailuKese`, `PanelDetailuModel` |
| **Náhled fotky** | Zmenšený a podle EXIF otočený obrázek do bubliny na mapě a do detailu. Vzniká, až když je potřeba, a zůstává jen v paměti. | `NahledyFotek`, `ObrazekFotky` |
| **Filtr fotek** | Které fotky se na mapě zobrazí: den pořízení od–do (včetně) a složky, vždy i s podsložkami. Přidává se k filtru kešoidů, ostatních druhů se netýká a do nastavení se neukládá. | `FiltrFotek`, `SlozkaVeStromu`, `JFiltrFotek` |
| **Časový filtr** | Střed (místní čas) ± okno z řady 15 min, 1 h, 3 h, 12 h, 1 den, 2 dny, týden, měsíc, rok, 5 let, vše. Fotka projde podle času pořízení, nalezená keš podle dne nálezu (okno kratší než den vezme celý den), ostatní kešoidy vždy. Fotka bez času a nález bez data okno nesplní. Ukládá se do nastavení. | `plugins/casovyfiltr`, `CasovyFiltr`, `OknoCasu`, `JCasovyFiltr` |
| **Snímek (RAW a JPG)** | Soubory RAW a JPG se stejným jménem bez přípony ve stejné složce jsou jedna fotka, když se neliší čas pořízení. Kešoid je z JPG, RAW je jen v detailu. Když JPG nemá polohu, zobrazí se RAW. Fotky z nálezu počítají snímek jednou podle stejného pravidla. Se snímkem stavu zdrojů (`StavZdroju`) nesouvisí. | `PhotoGpxWptProcak`, `Photo.getRaw`, `DvojiceRawJpg`, `KatalogFotek` |
| **Mřížka náhledů** | Náhledy fotek z nálezu v řádcích v okénku fotek; s 13 a více fotkami se okénko otevře v ní. Neplést s mřížkou přes mapu (souřadnicová síť). | `JMrizkaFotek`, `JProhlizecFotekNalezu` |
| **Barva skupiny** | Barva, která na mapě odliší fotky: obarví se jí šedé plochy ikony. Je to první barva vzhledu zdroje. Při jediné složce bez zapnutého zdroje fotek zůstane ikona beze změny. Není to alela, ve filtru se neobjeví. Se skupinou zdrojů nesouvisí. | `Kesoid.getBarvaSkupiny`, `BarvySlozek`, `Imagant.obarveny` |
| **Vzhled zdroje** | Jak se v režimu teček kreslí čtvereček fotek jednoho zdroje: první barva, druhá barva a vzor (plný, úhlopříčka, svislá půlka). Paleta má 10 vzhledů: šest plných barev mimo barvy keší a čtyři vlajky ze dvou z nich; vzor je vidět od 6 px, menší čtvereček má jen první barvu. Okraj je vždy tmavý. Se zapnutým zdrojem fotek má fotka vzhled zdroje, do kterého patří (zvolený, jinak z palety podle pořadí zdroje), fotka mimo zdroje fotek vzhled nemá. Bez zapnutého zdroje fotek mají různý vzhled fotky z různých složek (paleta se opakuje). Čtvereček složky ve Filtru fotek má vzhled jejích fotek. Barvy jsou RGB čísla, barva pro kreslení vzniká až v UI; v nastavení zdroje fotek jsou jako text `#RRGGBB` (klíče `barva`, `druhaBarva`, `vzor`). | `VzhledZdroje`, `ZdrojFotek.vzhled`, `Kesoid.getVzhledSkupiny`, `Tecky.kresliCtverecek` |
| **Procák** | Část kešoidového pluginu, která v záznamu zdroje pozná svůj druh a volá sestavovač kešoidů. Procáky jsou řetězené podle pořadí pluginů, s koly pro záznamy, které zatím nejdou spárovat. Co nevezme žádný, skončí ve výlevce jako obecný waypoint. | `Procak`, `ZaznamProcak`, `*GpxWptProcak`, `ProcakDispatcher` |
| **Nativní záznam** | Jeden řádek nebo prvek zdroje s údaji tak, jak jsou ve formátu, bez výkladu: waypoint GPX, řádek databáze, fotka, známka z feedu, řádek sbírky známek. O druhu kešoidu rozhodují procáky. | `Zaznam`, `GpxWpt`, `GeogetKes`, `GeogetWpt`, `GsakKes`, `GsakWpt`, `OpensakKes`, `OpensakWpt`, `Fotka`, `ZnamkaZFeedu`, `SouborSbirkyZnamek`, `ZnamkaZeSbirky` |
| **Přehrání záznamů** | Nezměněný zdroj ze skupiny se po změně jiného zdroje nečte ze souboru, jeho nativní záznamy z paměti projdou znovu rozpoznáním duplicit a procáky. | `ZaznamyZdroju`, `ZabaleneZaznamy`, `KesoidImportBuilder.prehraj` |
| **Záznam bez polohy** | Nativní záznam, který nenese polohu, jen údaje k jinému kešoidu (řádek sbírky známek). Nejde přes kontrolu souřadnic ani rozpoznání duplicit a nemá klíč jména. | `Zaznam.bezPolohy()` |
| **Bod zdroje** | Údaje záznamu společné všem formátům: jméno (identita pro duplicity), souřadnice, název, výška, nález a zdroj. | `BodZdroje`, `Vyska`, `Nalez` |
| **Zpracování na pozadí** | U velkých databází (GeoGet, GSAK, OpenSAK) načítač čte řádky na vlákně načítání a záznamy po dávkách zpracovává pomocné vlákno. Pořadí záznamů zůstává. | `ZpracovaniNaPozadi` |
| **Rozpoznání duplicit** | Fáze mezi načítačem a procáky. Ze záznamů se stejným jménem bodu pustí dál jen první přečtený (z nejnovějšího zdroje), u ostatních si zapamatuje nález. | `RozpoznaniDuplicit` |
| **Sestavovač kešoidů** | Z volání procáků vyrábí kešoidy a waypointy, vede jejich zdroje, přiloží nálezy duplicit, postaví bag a vyřeší souvislosti. | `KesoidyBuilder`, `KesoidBuilder`, `WptBuilder`, `SestavovacKesoidu` |
| **Výlevka** | Poslední procák řetězu. Co nevezme žádný druh, udělá z toho obecný waypoint. Sym obecného waypointu z databáze je typ kešoidu ve zdroji (bez typu „Waypoint“), nález ho nemění. | `SimpleWaypointGpxWptProcak`, `KesoidPluginManager.sinkPlugin()` |
| **Vazba zdrojů** | Klíč, podle kterého se zdroje při načítání ovlivňují (stejné jméno bez prefixu, waymark u geodetického bodu z jiného souboru). Zdroje se společným klíčem se čtou a převezmou spolu. Ohlášení souvislosti vazbu nevytváří; když souvislost plyne ze záznamu jiného zdroje, než ze kterého je první bod kešoidu, musí procák oba zdroje svázat sám při prvním zpracování záznamu. | `KliceZdroje`, `KesoidyBuilder.vazba` |
| **Skupina zdrojů** | Zdroje, které se navzájem ovlivňují. Když se žádný nezměnil, převezme se skupina z minulého načtení celá, i s hotovou částí bagu a ohlášenými souvislostmi. | `SkupinyZdroju.Skupina`, `KesBag.Cast` |
| **Otisk obsahu zdroje** | Hash všeho, co ze zdroje přišlo. Nezměněný zdroj si podle něj nechá dřívější čas dat. Ukládá se do nastavení (`casyDatZdroju`). | `KliceZdroje.otiskObsahu`, `CasyDatZdroju` |
| **GeoGet rozšíření** | Data z `<gpxg:GeogetExtension>` (záznamy databází GeoGetu, GSAKu a OpenSAKu mají své údaje přímo, `GeogetKes`, `GsakKes`, `OpensakKes`): nalezení, flag ručního přidání, hodnocení, BestOf, favority, známka, výška, kraj, okres, uživatelské tagy `geokuk_*`. | `Gpxg` |
| **Kepodr** (kešoid poddruh) | Ve skutečnosti **druh popisky**: určuje šablonu a dostupné zástupky popisku na mapě. Deklaruje ho plugin. Hodnoty `kes`, `kesadwpt`, `waymark`, `munzee`, `cgp`, `photo`, `znamka`, `prodejnimisto`, `simplewaypoint` (`znamka` a `prodejnimisto` jsou dva kepodry jednoho pluginu). Popisky se kreslí jen u hlavních waypointů, takže `kesadwpt` se neuplatní a prakticky kepodr = druh kešoidu. | `Kepodr`, `KesoidPlugin.getKepodrs()`, `PopiskyPatterns` |
| **Turistická známka** | Dřevěná známka prodávaná u turistického cíle (turisticke-znamky.cz). Kešoid se jménem `TZ` a id známky ve feedu. Zobrazí se jen uživateli se sbírkou: koupené jako nalezené, navštívené bez známky s alelou „byl jsem zde“. | `Znamka`, `plugins/kesoid/kind/znamka` |
| **Feed známek** | Veřejný XML seznam všech známek se souřadnicemi a prodejními místy (`tourist-stamps.xml`). Stahuje se do `data/znamky` jen uživateli se sbírkou, nejvýš jednou denně; bez sbírky se smaže po 30 dnech. Stav stahování je v `tourist-stamps.stav`. | `NacitacFeeduZnamek`, `ZnamkyModel`, `SpravaFeeduZnamek` |
| **Sbírka známek (export sbírky)** | Soubor CSV nebo TXT stažený uživatelem z turisticke-znamky.cz do složky kešoidů. Pozná se podle záhlaví (sloupce „Číslo“ a „Mám ve sbírce“). Nalezený soubor zapne turistické známky. | `NacitacSbirkyZnamek`, `RozpoznaniSbirkyZnamek` |
| **Podoba známky** | Varianta téže známky (jiný obrázek, strana). Export sbírky ve sloupci „Mám ve sbírce“ uvádí počet podob, které uživatel má. | `Znamka.pocetPodob` |
| **Prodejní místo** | Místo, kde se známka prodává. Na mapě kešoid se jménem `TZP` a id místa, vzniká spolu se známkami (feed i sbírka), až po nich. Systémové místo a místo bez souřadnic na mapu nejdou, zůstávají jen textem v kartě známky; místa známky bez souřadnic se neznají. Vztah „nalezené“, když uživatel má všechny prodávané známky. Ve výchozím filtru zhasnuté (jednou i uživatelům s uloženým filtrem). S prodávanými známkami ho spojuje souvislost „prodej“ (první konec místo, druhý známka), ohlášená z kešoidu místa. Prodávané známky ukazuje oddíl Souvisí detailu keše, karta místa jen web a souhrn. | `ProdejniMisto`, `JProdejniMistoDetail`, `ZnamkaPlugin.PRODEJ` |
| **Místo z feedu** | Jeden výskyt prodejního místa u jedné známky ve feedu (id, systémové, název, poloha, web). Stejné místo u více známek má stejné id. | `ZnamkaZFeedu.MistoZFeedu` |
| **Sebrané místo** | Výskyty místa se stejným id sloučené při načtení do jednoho místa se seznamem známek; z něj vzniká kešoid prodejního místa. | `ProdejniMistaZnamek.SebraneMisto` |
| **Systémové prodejní místo** | Záznam místa s `system="true"`, upozornění místo místa (dnes jediné, „Prodej dočasně pozastaven“). | `ZnamkaZFeedu.MistoZFeedu.systemove` |
| **Bag** | Množina všech načtených kešoidů s prostorovým indexem. | `KesBag` |
| **Souvislost** | Vztah dvou kešoidů odvozený z načtených dat, například prodejní místo ↔ turistická známka nebo zastávka Adventure Lab ↔ dobrodružství. Může být M:N, spojuje kešoidy z různých zdrojů i druhů a nikam se neukládá. Má ji jen plný bag, filtrovaný ne. Waypoint dál patří jedinému kešoidu. V UI zatím vidět není (#934). | `Souvislost`, `Souvislosti`, `KesBag.getSouvislosti()` |
| **Typ souvislosti** | Definuje ho plugin: označení, nadpisy obou konců („Prodává“ / „Prodává se v“) a zda jsou první konce seřazené (pořadí z ohlášení), jinak se řadí přirozeně podle názvu. Jádro konkrétní typy nezná. | `TypSouvislosti` |
| **Ohlášení souvislosti** | Procák ohlásí u rozestavěného kešoidu (prvního konce) kód druhého kešoidu. Vyřeší se v sestavovači kešoidů po načtení všech zdrojů a nálezech duplicit, při každém načtení znovu, i pro převzaté zdroje. Nenalezený druhý kešoid souvislost nedá; při více kešoidech se stejným kódem vyhraje ten s nejmenším jménem prvního waypointu. Známé omezení: souvislost ohlášená ze zdroje jiného, než ze kterého je první bod kešoidu, se ztratí, dokud je jeden z obou zdrojů zamčený jiným programem a druhý se čte znovu. | `KesoidBuilder.souvisi`, `OhlasenaSouvislost`, `SestaveniSouvislosti` |
| **Kód kešoidu** | Označení kešoidu (GC…, OC…, WM…) vytažené z textu nebo odkazu (coord.info, geocaching.com, Opencaching, Waymarking). Používá ho okno Najdi keš, dálkové ovládání a volba „Přejít na kešoid ze schránky“. | `KodKesoidu`, `HledejKesAction`, `PrejdiNaKesoidZeSchrankyAction`, `SledovaniSchranky` |
| **Zobrazování kešoidů** | Vypínač F5 (Kešoidy > Zobrazovat kešoidy): skryje a ukáže kešoidy včetně kruhů a popisků. | `KesoidyOnoffAction`, `KesoidOnoffEvent` |
| **Tečky** | Kreslení keší na oddálené mapě jako barevných teček podle typu místo ikon; fotky jsou čtverečky ve vzhledu zdroje (viz Vzhled zdroje), kreslené nad tečkami keší. Volby Tečky při oddálení / Vždy ikony / Vždy tečky. | `Tecky`, `EZobrazeniKesi`, `ZobrazeniKesiAction` |
| **Limity kreslení** | Nejvyšší počet waypointů ve výřezu kreslených jako ikony a jako tečky (Kešoidy > Limity kreslení…). Nad limitem teček se nekreslí nic. | `LimityKresleni`, `JLimityKresleniDialog`, `PrekrocenLimitWaypointuVeVyrezuEvent` |

### 3.4 Genetika

Vlastnosti waypointů a jejich zobrazení popisuje Geokuk pomocí **genetické metafory**. Kdo zná základy genetiky, odvodí si vztahy mezi pojmy sám.

| Pojem | Význam | V kódu |
|---|---|---|
| **Genom** | Registr všech genů, alel a druhů. | `Genom` |
| **Gen** | Jedna vlastnost waypointu: sym (typ), postavení (hlavní × vedlejší), postavení k myši, druh, vztah, stav, výlet, cesty, velikost, obtížnost, terén… | `Gen` |
| **Alela** | Hodnota genu. Každý gen má **výchozí alelu**. Kvalifikované jméno má tvar `alela:gen` (`fnd:vztah`). | `Alela` |
| **Druh** | Určuje, které geny daný druh kešoidu má a na kterých lokusech. | `Druh` |
| **Lokus** | Pozice genu v DNA daného druhu. | `Druh.lokusy` |
| **Genotyp** | Neměnná, internovaná (sdílená) kombinace alel jednoho waypointu. | `Genotyp` |
| **DNA** | Pole alel genotypu indexované lokusem. Druh podle něj genotyp hledá. | `Genotyp.dna`, `Druh.Dna` |
| **Fenotyp** | Projev genotypu navenek, tedy ikona. **Nefenotypované alely** se na ikoně neprojeví. | `jmenaNefenotypovanychAlel`, `JFenotypIkonyDialog` |
| **Uživatelské geny** | Geny a alely vzniklé za běhu z tagů `geokuk_*` GeoGetu. | `Nacitac0.PREFIX_USERDEFINOANYCH_GENU` |
| **Gen `vylet`, gen `cesty`** | Geny, kterými se výlet a cesty promítají do ikony: `lovime`, `ignoru`, výchozí `nevime` / `nacestejsou`, výchozí `mimocesticu`. | `Genom.GEN_vylet`, `GEN_cesty` |
| **Grupa** | Skupina alel symbolového genu podle prefixu názvu souboru ikony (`gc!`, `gcawp!`). **Zastaralé** („Grupy nechceme, použijeme druhy“), přesto ji používá toolbar a dialogy výběru ikon. Pro nový kód použijte druh. | `Grupa`, `GrupaSym` |
| **Zhasnutí** | **Úplné skrytí** waypointů s danou alelou, tj. přidání alely do množiny nechtěných alel filtru. Vstupy: menu „Zhasni“, ovladače alel na toolbaru, dialog Filtr (F2). | `ZhasniKeseUrciteAlelyAction`, `jmenaNechtenychAlel`, `Gen.vypsatelnyVeZhasinaci` |
| **Ovladače alel** | Zaškrtávátka zhasnutí na toolbaru. Seznam alel je pevný. | `JToolbarOvladaceAlel` |
| **Filtr** | Nechtěné alely + prahy (hodnocení, BestOf, favority, výlet, „jen do terénu“, „jen final“). Plánovač challenge k němu přidává „jen kandidáti“. | `KesoidFilter`, `FilterDefinition` |

| Genetika | Obecný IT pojem |
|---|---|
| gen | atribut, vlastnost |
| alela | hodnota výčtu |
| druh | schéma, typ |
| lokus | index v poli |
| genotyp | internovaná n-tice hodnot (flyweight) |
| fenotyp | zobrazení dat |

### 3.5 Ikony

Ikona waypointu je fenotyp: skládá se z vrstev podle alel genotypu.

| Pojem | Význam | V kódu |
|---|---|---|
| **Sada ikon** | Pojmenovaná sada grafiky ikon (adresář s definicemi). | `Sada`, `ASada` |
| **Sklo** | Jedna vrstva, ze kterých se skládá ikona (obrysy, čtverce, typy, zešednutí…). Definice ve `skla.txt`. | `Sklo`, `skloNormal`, `skloZvyrazneni` |
| **Vrstva skla** | Vyhledávací struktura ikon jednoho skla podle alel. | `Vrstva` |
| **Icondef** | Definice obrázku pro kombinaci alel. Alely jsou v názvu souboru. | `IconDef`, `IconDefNacitac` |
| **Sklivec** | Výsledná složená ikona jednoho genotypu (obrázky přes všechna skla). Cache genotyp → sklivec. | `Sklivec` |
| **Imagant** | Obrázek s posunem vůči středu. | `Imagant` |
| **Zvýraznění** | Barevný čtverec pod ikonou keše podle pravidel z alel (Kešoidy > Zvýraznění: předvolby Terén 4,5 a 5, Obtížnost 4,5 a 5, nebo vlastní pravidla). Není to zvýrazňovací kruh (kapitola 7). | `Zvyrazneni`, `JMenuZvyrazneni`, `JZvyrazneniDialog`, `ZvyrazneniEvent` |
| **Zvětšení ikon** | Násobek velikosti ikon keší na mapě (1× až 5×, Soubor > Zobrazení programu). | `ZvetseniIkonEvent`, `FPref.ZVETSENI_IKON_value` |
| **Repaintanger** | Repaint + rectangle: **maximální** okraje, o které libovolná ikona sady přesahuje bod waypointu. Hodnota jen roste. Rozšiřuje oblast k překreslení i výběr waypointů při kreslení. | `Repaintanger` |

### 3.6 Výlet a cesty

**Výlet a cesty jsou dvě různé věci.** Výlet je dlouhodobé třídění kešoidů. Cesty jsou konkrétní trasy přes body. Ve verzi 3.0 se sloučily, verze 3.3.0 je znovu oddělila.

| Pojem | Význam | V kódu |
|---|---|---|
| **Výlet** | Rozdělení kešoidů na **ANO** (lovím), **NE** (ignoruji, vynechávám) a **NEVÍM** (nerozhodnuto, výchozí). | `Vylet`, `VyletModel` |
| **Pojmenovaný výlet** | Výletů může být víc, každý má jméno. Jeden je **aktivní**; s ním pracují akce, filtr a ikony. Seznam výletů je v popupu u jména výletu ve stavovém řádku (založit, aktivovat, přejmenovat, smazat). Bez souboru `vylety.txt` existuje jediný výlet „Výchozí“. | `VyletInfo`, `VyletyUlozisko`, `JVyletyPopup`, `JPopisekVyletu`, `VyletyZmenenyEvent` |
| **Stav ve výletu** | ANO / NE / NEVÍM jednoho kešoidu. Do ikony se promítá genem `vylet`. | `EVylet` |
| **Práh výletu** | Volba filtru: všechny / bez vynechaných / jen lovené. Používá tentýž enum `EVylet` (viz kapitola 7). | `FilterDefinition.prahVyletu` |
| **Seznam GGT** | Formát GeoGetu: prostý text, jeden kód kešoidu na řádek. | `Ggt`, `VyletPul` |
| **Půlka výletu** | Obsah jednoho souboru výletu: `lovim.ggt` = ANO, `tedne.ggt` = NE. NEVÍM se neukládá. Soubory jsou ve složce `data/vylety`; aktivní výlet je vždy v `lovim.ggt` a `tedne.ggt`, ostatní v `ulozene/<id>/`, seznam v `vylety.txt`. | `VyletPul`, `VyletyUlozisko` |
| **Cesta** | Lomená čára přes body. | `Cesta` |
| **Vybraná cesta** | Cesta, ke které se přidávají body a na kterou míří akce z menu. Může být žádná. | `CestyModel.curta` |
| **Panel cesty** | Panel vpravo nahoře v mapě s délkou vybrané cesty, počtem bodů a keší a vzdušnými úseky; přepíná se v něm vedení úseků. | `JPanelCesty`, `PanelCestyAction`, `PanelCestyEvent` |
| **Bod cesty** | Vrchol cesty. Může být navázán na waypoint. | `Bod` |
| **Připíchnutí bodu** | Navázání bodu cesty na waypoint: při kreslení přichycením, po načtení podle souřadnic. | `CestyZperzistentnovac.pripniNaWayponty` |
| **Úsek** | Spojnice dvou bodů cesty. Má typ: rovný, po cestě, nebo vzdušný. | `Usek`, `TypUseku`, `NastavTypUsekuAction` |
| **Úsek po cestě** | Úsek vedený po cestách a pěšinách z offline mapy (pěší trasa bez internetu). Kreslí se plnou čarou, rovný čárkovaně. Trasa se hledá na pozadí a do GPX se ukládá se všemi body. | `TypUseku.PO_CESTE`, `plugins/cesty/routovani`, `Routovac`, `TrasyUseku`, `Trasa` |
| **Vzdušný úsek** | Úsek, který se nepočítá do délky cesty, kreslí se tečkovaně a v GPX rozděluje cestu na samostatné `trkseg`. Představuje přesun, který se nejde. | `TypUseku.VZDUSNY`, `Usek.isVzdusny()`, `PrepniVzdusnostUseku` |
| **Segment** | Souvislá část cesty mezi vzdušnými úseky, v GPX `trkseg`. | `Bod.isNaHraniciSegmentu` |
| **Bousek** | Bod nebo úsek (bod + úsek), společný předek. | `Bousek0` |
| **Blízký bousek** | Bod nebo úsek do 7 px od kurzoru, na který míří myš a kontextové menu. | `JCestySlide.blizkyBousek` |
| **Kreslení cesty** | Přidávání bodů cesty klikáním do mapy s klávesou Ctrl, na macOS ⌘ (Ctrl s klikem tam otevírá kontextové menu). Od posledního bodu vede čára k myši. | `JCestySlide.klavesaKresleni`, `CommandKey` |
| **Krajový bod** | Počáteční nebo koncový bod cesty. | `Bod.isKrajovy` |
| **Uzavřená (kruhová) cesta** | Cesta, jejíž první a poslední bod leží na stejném místě. | `Cesta.isKruh` |
| **Startocíl** | Krajový bod uzavřené cesty, který je startem i cílem. | `Bod.isStartocil` |
| **Jednobodová cesta** | Cesta s jediným bodem. Maže se akcí „Promazat jednobodové cesty“. | `Cesta` |
| **Dokument cest** | GPX soubor se všemi cestami, výchozí složka `data/cesty`. V UI a kódu se místy nepřesně nazývá „výlet“. | `Doc` |
| **Záchrana cest** | Zápis neuložených změn dokumentu cest do samostatného GPX ve složce cest, když programu dojde paměť. Po startu se jednou nabídne; otevře se jako neuložený dokument. | `ZachranaCest`, `MyExceptionHandler` |
| **Zperzistentňovač** | Ukládání a načítání výletu a cest ze souborů. | `VyletovyZperzistentnovac`, `CestyZperzistentnovac` |

### 3.7 Mapové okno a kresby

| Pojem | Význam | V kódu |
|---|---|---|
| **Slide** | Průhledná vrstva mapového okna (kešoidy, cesty, popisky, mřížky, kachle…). | `JSlide0`, `JSingleSlide0` |
| **Překryvník** | Kontejner skládající slidy přes sebe. | `JPrekryvnik` |
| **Překryvník s rohama** | Kořen hlavního okna: mapa přes celou plochu a v rozích plovoucí panely (JZ detail v rohu, JV informace o keši, SV panel cesty). | `JSRohamaPrekryvnik`, `CornerLayoutManager` |
| **Rozmístění překryvů** | Jediné místo, kde se rozhoduje, kam na mapě smí který překryvný prvek (pruh plánovače, ukazatel výkonu, krátká zpráva, měřítko, panely v rozích). | `RozmisteniPrekryvu` |
| **Detail keše** | Panel vpravo dole s údaji kešoidu na pozici (kód, název, vzdálenost a azimut od domova, D/T…). Jiný modul do něj může doplnit řádek (doplněk detailu), plánovač 360° tak ukazuje sektor keše. Oddíl **Souvisí** vypisuje kešoidy spojené s kešoidem souvislostí, po skupinách podle typu a konce (nadpis s počtem, ikona, kód, název, stav od pluginu `KesoidPlugin.popisStavu`); kešoid skrytý filtrem (žádný jeho waypoint neprošel filtrem) je šedý, klik na něj vystředí mapu; seznam nebere fokus, aby šipky dál posouvaly mapu. Souvislosti bere z plného bagu a viditelnost z filtrovaného, obojí z `KeskyVyfiltrovanyEvent`. | `JKesoidDetailContainer`, `JKesDetail`, `DoplnekDetailuKese`, `DoplnekDetailuModel`, `JSouvisi`, `ViditelnostFiltrem`, `FormatKesoidu` |
| **Detail v rohu** | Malá mapa vlevo dole s pevným moumerem 17 a ortofotem, centrovaná na pozici. Při kreslení cest sleduje kurzor. | `JDetailPrekryvnik`, `JKachlovnikDoRohu` |
| **Myšování** | Nejvyšší průhledný slide, který chytá myš a klávesy. | `JPresCeleMysovani`, `JDetailMysovani` |
| **Popisky** | Texty u waypointů podle šablony (Ctrl+F12). | `plugins/kesoidpopisky` |
| **Kruhy** | Zvýrazňovací kruhy kolem waypointů (F8), velikost v pixelech nebo v metrech. | `plugins/kesoidkruhy`, `KruhyOnoffAction`, `JZvyraznovaciKruhySlide` |
| **Kruhy v metrech** | Kruhy s pevným poloměrem v metrech (Alt+F8), výchozí 100 m; položka menu se jmenuje podle poloměru (Kruhy 161 m). V kódu „jednotkové kruhy“. | `JednotkoveKruhyAction`, `PolomerKruhu`, `KruhySettings` |
| **Stav vrstev kruhů** | Evidence, které zapnuté vrstvy kruhů (zvýrazňovací, v metrech, obsazenost) se nekreslí a proč; ve stavovém řádku štítek „Kruhy skryté“ nebo „Kruhy omezené“. | `StavVrstevModel`, `VrstvaNadMapou`, `DuvodNekresleni` |
| **Obsazenost** | Kruhy o poloměru 161 m kolem **obsazujících waypointů** (final, stage multiny, tradiční keš, ne archivované): oblasti obsazené kešemi. | `JObsazenost`, `Wpt.obsazujeOblast()` |
| **Malovadlo** | Kreslení cest. | `Malovadlo` |
| **Úvodní obrázek** | Obrázek zobrazený při spuštění, než se otevře první okno. Na hlavním monitoru ho kreslí Java podle manifestu `geokuk.jar`. Když bylo okno naposledy na vedlejším monitoru, ukáže ho tam program sám. | `UvodniObrazek`, `Start` |
| **Stavový řádek** | Souřadnice myši, počty kešoidů, vzdálenost a azimut od pozice, jméno aktivního výletu a počty v něm, soubor a počty cest, přepínače zdrojů keší, blok Mapy, štítky kruhů a plánovače. | `JStatusBar`, `JPrepinaceZdroju`, `JBlokMap`, `JPopisekVyletu` |
| **Krátká zpráva (toast)** | Zpráva uprostřed dole nad měřítkem, která se po klávesové zkratce na chvíli ukáže s názvem akce a stavem („Kruhy v metrech – Zapnuto, 100 m“). Myš ani klávesy nezachytává. | `JToast`, `ToastModel`, `ToastEvent`, `ZpravyZkratek` |

### 3.8 Hledání a ostatní

| Pojem | Význam | V kódu |
|---|---|---|
| **Hledač, nálezenec** | Hledání (kešoidů podle textu, míst přes geocoding). Nálezenec je výsledek se vzdáleností a azimutem od referenčního bodu. | `Hledac0`, `Nalezenec0` |
| **Geocoding** | Hledání adres a míst (Jít > Adresa…, Ctrl+M) přes Nominatim nad daty OpenStreetMap. | `plugins/geocoding`, `Nominatim` |
| **Otevření místa v mapě na webu** | Položky kontextového menu mapy: Mapy.com, Google Mapy, OpenStreetMap, ČÚZK Geoprohlížeč. | `OdkazyNaMapy`, `OtevritVMapeAction` |
| **Street View** | Otevření Google Street View v prohlížeči. Třída se jmenuje zavádějícím způsobem `OpenStreetViewAction`, s projektem OpenStreetView nesouvisí. | `OpenStreetViewAction` |
| **Umístění souborů** | Nastavitelné cesty k datům jiných programů a výstupům (keše z GPX, GeoGet, GSAK, OpenSAK, zdroje fotek, render, offline mapy). Ostatní složky jsou pevně ve složce `data`. Záložku okna může dodat modul, okno zná jen rozhraní bez domény; tak má okno záložku Fotky z druhu fotek. | `*UmisteniSouboru`, `JUmisteniSouboruDialog`, `ZalozkaUmisteniSouboru`, `Filex` |
| **Profil nastavení** | Pojmenovaný podstrom nastavení vybraný parametrem `-Dprefroot`. Nedokončené. | `MyPreferences` |

### 3.9 Plánovač challenge

Plánovač pomáhá plnit challenge keše: z nálezů spočítá, co chybí, a z nenalezených keší nabídne ty, které by chybějící doplnily. Celý je v balíku `plugins/challenge`.

| Pojem | Význam | V kódu |
|---|---|---|
| **Challenge** | Definice úlohy jako data: název, typ, střed, oblast a pravidla. Zapnutá (aktivní) může být jen jedna. | `Challenge`, `ChallengeModel`, `ChallengeSeznam` |
| **Typ challenge** | **360°** (nález v každém ze 360 úhlových sektorů kolem středu), **matice D/T** (nález v každém z 81 políček obtížnost × terén), **kalendář** (nález v každém z 365 dnů roku; kandidáty jsou budoucí eventy; v UI jen se zapnutým `ChallengeModel.setKalendarVUi`). | `Challenge.Typ`, `VypocetSektoru`, `VypocetMatice`, `VypocetKalendare` |
| **Šablona** | Přednastavená definice jen ke čtení (360° od domova, GC4PCQB, GC56R49, Matice D/T, se zapnutým kalendářem i Kalendář). Vlastní challenge vzniká jako kopie. | `Sablony`, `JChallengeDialog` |
| **Katalog 360°** | Soubor `katalog-360.json` s kódem, názvem, středem a oblastí challenge 360°; z každé položky je šablona. | `Katalog360` |
| **Střed** | Bod, od kterého se u 360° měří azimut: domov, zadané souřadnice, nebo souřadnice keše podle kódu (listing; keš z katalogu 360° má střed z katalogu, i když je v načtených datech). Není to střed výřezu. | `Challenge.Stred`, `Challenge.DruhStredu` |
| **Oblast** | Území, ve kterém se počítají nálezy a kandidáti (stát, sjednocení okresů). Hranice jsou ve zdrojích programu. | `Oblast`, `OblastPolygony`, `PoskytovatelOblasti`, `FormatOblasti`, `FormatRuian` |
| **Pravidla** | Podle čeho se počítá: Project-GC (koule, bez Lab keší), nebo Stator (elipsoid WGS84, včetně Lab keší). | `Challenge.ZdrojPravidel`, `PravidlaTypu`, `Geodezie` |
| **Sektor** | Jeden stupeň azimutu od středu (0 až 359). Je splněný, chybějící, nebo **nejistý** (azimut keše leží příliš blízko hranice stupně). | `VysledekSektoru`, `GeometrieSektoru` |
| **Políčko** | Jedna kombinace obtížnosti a terénu matice D/T („D3/T4“), případně den kalendáře. | `VysledekPolicek`, `JMaticeDT` |
| **Násobnost (Kolikrát splnit)** | Kolikrát se má každé políčko matice D/T splnit (1 až 9). | `ChallengeSeznam`, `VypocetMatice` |
| **Kandidát** | Nenalezená keš, která by doplnila chybějící sektor nebo políčko; u kalendáře budoucí event v chybějícím dni. | `VysledekSektoru.Kandidati`, `KandidatPolicka`, `VybranyKandidat` |
| **Jen kandidáti** | Filtr (F4), který na mapě nechá jen kandidáty; vybraný sektor nebo políčko jejich keše jen zvýrazní. | `FiltrKandidatu`, `ChallengeJenKandidatiAction` |
| **Lišta (pruh) plánovače** | Lišta vlevo nahoře na mapě: výběr challenge, odznak s počtem chybějících, tlačítka ◀ ▶, přepínače Jen kandidáti, Sektory a Štítky. Vypnutá se smrskne na úchyt. | `JPruhPlanovace`, `StavPruhu`, `ChallengeZapnoutAction` |
| **Odznak** | Tlačítko v liště plánovače s počtem chybějících sektorů nebo políček; otevírá popup plánovače. Jiný pojem než odznak fotek. | `JPruhPlanovace`, `JPopupPlanovace` |
| **Prstenec sektorů** | Kresba na mapě u 360°: kružnice kolem středu se stavem sektorů, klín vybraného sektoru a čára ke kandidátovi. | `JPlanovacPodKeskami`, `TvarPlanovace` |
| **Štítek kandidáta** | Text u keše na mapě s číslem sektoru nebo políčkem D/T. | `StitekKese`, `JPlanovacNadKeskami`, `ZvyrazneniKese` |
| **Posun výběru, skok** | ◀ ▶ (Shift+← a Shift+→) posouvají výběr na předchozí a další chybějící sektor nebo políčko. Ctrl+Shift+šipka skočí na nejbližšího kandidáta ve směru šipky. | `PosunVyberu`, `ChallengeDalsiAction`, `ChallengePredchoziAction`, `SkokVeSmeru`, `ChallengeSkokAction` |
| **Export CSV pro GeoGet** | Soubor se sektorem každé keše oblasti (`GCkód;"NNN"`), který GeoGet importuje jako kategorii tagů. | `ExportCsvGeogetu` |
| **Předpočet** | Výpočet polohy keší vůči středu a oblasti na pozadí, uložený do souboru v podsložce `challenge` složky cache. | `Predpocet`, `SouborPredpoctu`, `StavPredpoctu`, `PlanovacChallenge` |

### 3.10 Provoz programu

| Pojem | Význam | V kódu |
|---|---|---|
| **Přenosný GeoKuk** | Program se neinstaluje. Vše, co si ukládá, je ve složce `data` vedle něj a složku jde přesunout i s daty. Zip pro Windows má program a Javu v podsložce `program`. Balík pro macOS je `GeoKuk.app` s podsložkou `Contents/Resources/program` a Javou pro Apple Silicon i Intel (`runtime-arm64`, `runtime-x64`); data jsou vedle `GeoKuk.app`, u aplikace ve složce Aplikace v `~/GeoKuk/data`. | `UmisteniProgramu`, `FConst.DATA_DIR`, `KontrolaUmisteni`, `Start.koren`, `Start.aplikaceMac` |
| **Složka data** | `nastaveni.xml`, `mapy`, `mapy-priklady`, `cache`, `offline-mapy`, `gpx`, `cesty`, `ikony` (`moje`, `ostatni`), `vylety`, `render`, `log`. Data verze 5.x ve složce `~/geokuk` program nečte. | `FConst`, `KesoidUmisteniSouboru`, `KachleUmisteniSouboru`, `RenderUmisteniSouboru` |
| **Soubor nastavení** | `data/nastaveni.xml` ve formátu exportu Java Preferences. Při prvním spuštění se jednou převezme nastavení starší verze z registru nebo ze souboru `geokuk-preferences.xml`. | `Nastaveni`, `SouborovePreferences` |
| **Značka kořene** | `${GeoKuk}` na začátku uložené cesty: cesta uvnitř složky programu, která se při přesunu složky posune s ní. | `MyPreferences.ZNACKA_KORENE`, `Filex` |
| **Spouštěč** | `start.jar`: nainstaluje staženou novou verzi, zvolí paměť a spustí `geokuk.jar`. Když nová verze při prvním startu spadne dřív, než otevře okno, vrátí předchozí. Nesmí používat žádné jiné třídy programu. | `start/Start`, `Cds`, `Restart`, `PametProgramuAction` |
| **Seznam tříd pro start** | Třídy, které potřebuje okno při startu (`start-tridy.txt`). Program je načítá na vlastním vlákně souběžně se stavbou okna. Vyrábí ho `vykon/seznam_trid.py`. | `NacteniTrid` |
| **Kontrola aktualizací** | Dotaz na GitHub Releases forku; nová verze se stáhne a nainstaluje při příštím spuštění. | `ZkontrolovatAktualizaceSwingWorker`, `StahnoutAktualizaciSwingWorker`, `FConst.LATEST_RELEASE_API_URL` |
| **Beta kanál** | Nabízení testovacích verzí (Nápověda > Nabízet testovací verze). | `BetaKanalAction` |
| **Informace pro hlášení chyby** | Text s verzí, prostředím, posledními událostmi a výkonem kreslení (Nápověda > Zadat problém); jde poslat do issue na GitHubu. V kódu „diagnostika“. | `Diagnostika`, `DiagnostikaAction`, `ZadatProblemAction`, `Vykon` |
| **Dálkové ovládání** | Ovládání běžícího programu přes HTTP jen z tohoto počítače (Soubor > Dálkové ovládání, parametr `--ovladani[=port]`, výchozí port 48321): `/stav`, `/pozice`, `/kes`, `/podklad`, `/popredi`, `/prenacti`, `/vykon`. | `core/ovladani`, `DalkoveOvladani`, `DalkoveOvladaniAction` |
| **Nápověda** | F1 a tlačítka Nápověda otevírají stránky uživatelské wiki na GitHubu. Nápověda > Co je nového ukazuje změny podle verzí. | `NapovedaAction`, `NapovedaWiki`, `CoJeNoveho` |

---

## 4. Obecný technický kód (tw)

| Třídy | Význam |
|---|---|
| `util/index2d`: `Indexator`, `Ctverecnik`, `Sheet`, `Splitenec` | Quadtree: index, vnitřní uzel se 4 potomky (jz, jv, sz, sv), list, výsledek rozdělení. |
| `util/pocitadla`: `Pocitadlo`, `PocitadloMalo`, `PocitadloNula`, `PocitadloRoste`, `PocitadloSystem` | Diagnostické metriky zobrazené v servisním okně. Varianty mají stejné chování a liší se jen skupinou: má být malé (počty objektů, únik paměti), má být nula (fronty), stále roste (kumulativní počty událostí), hodnoty JVM. |
| `util/procak`: `Procak`, `ProcakDispatcher` | Řetěz zpracovatelů s více koly. |
| `util/file`: `KeFile`, `Root`, `FileAndTime`, `DirScanner` | Soubor vztažený ke kořenu skenování (include/exclude, hloubka) s časem změny. „Ke“ pravděpodobně znamená kešoid, obsah je ale obecný. |
| `util/file`: `LamUrl`, `MultiFolder`, `KeyTree` | Last-Modified URL. Překryvný strom souborů z resources a složek na disku (ikony), přípona `.remove` položku odebere. |
| `framework/Atom` | Otevřený výčet: pojmenované hodnoty internované za běhu (`Atom.valueOf`). |
| `util/lang`: `ATimestamp`, `AString0`, `IAtom*` | Hodnotové typy převzaté z tw, v aplikaci se skoro nepoužívají. |
| `framework`: `BeanBag`, `Factory`, `BeanType`, `MultiInjection`, `AfterInjectInit`, `AfterEventReceiverRegistrationInit` | Vlastní DI kontejner nad reflexí: injekce přes metody `inject(X)`, inicializace ve čtyřech fázích. Aplikaci skládá `core/program/Inicializator`. |
| `framework`: `EventManager`, `Event0`, `Model0` | Publish/subscribe podle třídy události přes metody `onEvent(X)`. Odběratelé přes slabé reference. Nový odběratel hned dostane poslední událost. Událost se odesílá jen z EDT. |
| `framework`: `Onoff`, `OnoffEvent0`, `ToggleAction0` | Přepínač v modelu, který při změně vyšle událost. Akce se zaškrtnutím sdílená menu a tlačítkem. |
| `framework`: `MyPreferences`, `Prefe`, `@Preferenceble`, `SouborovePreferences` | Nastavení přes rozhraní Java Preferences, uložené v souboru `data/nastaveni.xml` (ne v registru Windows), struktury přes JavaBeans. Soubor otevírá `core/profile/Nastaveni`. Jména klíčů drží `core/program/FPref`. |
| `util/file`: `Filex`, `BezpecnyZapis`, `Soubory`, `TextovySoubor`, `CsvReader` | Cesta s příznakem, zda je relativní ke složce programu a zda je aktivní. Zápis souboru přes dočasný soubor a přejmenování. Čtení textu s rozpoznáním kódování. Čtení CSV s uvozovkami a víceřádkovými poli. |
| `util/net/ConditionalGet` | Podmíněné stažení souboru (ETag, 304) přes dočasný soubor; cíl se přepíše jen při jiném obsahu. |
| `framework/Dlg` | Dialogy ano/ne, chyba, info, přepsat soubor. |
| `framework/NabidkyPoStartu` | Okna, která program otevře sám (nová verze, doporučení optimalizace, průvodce map, zástupce): po jednom, až není otevřené modální ani blokující okno, a po pauze 3 s. |
| `util/gui`: `CornerLayoutManager`, `ERoh` | Layout: podklad přes celou plochu a komponenty v rozích. |
| `util/gui/CommandKey` | Klávesa držená při práci s myší podle systému: Ctrl, na macOS ⌘. |
| `util/exception`: `AExcId`, `FExceptionDumper`, `JErrorDialog` | Výjimky s identifikátorem, dump do složky `data/log/chyby`, dialog „Přehled problémů“. |
| `core/program/JServiceFrame` | Servisní okno s počítadly (menu „Servis…“). |
| `core/lookandfeel`, `LafSupport` | Volba vzhledu Swingu a tématu (menu „Skin“). |
| `plugins/mapy/sprava/JsonCteni` | Malá čtečka JSON (katalog map, popisy vydání). Knihovnu na JSON program nemá. |
| `src/test`: `cz.geokuk.testy`, `cz.geokuk.smoke` | Posluchači testů (nezachycené výjimky, zábrana zaseknutí) a smoke test celého programu nad falešným mapovým serverem. |

---

## 5. Balíky

### 5.1 Původní záměr: malé jádro a vyměnitelné pluginy

Geokuk měl být **obecná, relativně malá aplikace nad mapami**. Vše, co je v `plugins`, mělo jít přidávat a vyměňovat. Pluginem měly být i samotné keše (kešoidy), tedy jádro by o geocachingu vůbec nevědělo.

Refaktoring k tomuto cíli se **nepodařilo dotáhnout**. Názvy balíků (`core`, `plugins`, `api`) proto popisují záměr, ne skutečnost:

- **`core` závisí na pluginech.** `core/program` (hlavní okno, menu, `Inicializator`) importuje všech jedenáct modulů v `plugins`, `core/coord` čtyři, `core/render` tři, `core/ovladani` dva (`kesoid`, `mapy`) a `core/napoveda` jeden (`mapy`).
- **`plugins/kesoid` je centrum.** Závisí na něm všechny ostatní moduly kromě `mrizky` a on sám závisí na `cesty`, `vylety`, `kesoidpopisky` a `refbody`. S každým z nich tvoří cyklus. Na `mapy` už `plugins/kesoid` nezávisí (`mapy` na něm ano). Nový cyklus je mezi `mapy` a `challenge` (`JKachlovnikPresCele` čte `ChallengeModel`).
- **`framework`, `util` a `api` závisí na doméně** (`framework` 22 importy z `core` a `plugins`, `util` sedmi, `api/mapicon` na `plugins/kesoid`).

Skutečně fungující pluginy jsou jen **druhy kešoidů** v `plugins/kesoid/kind/*`. Implementují `KesoidPlugin`. Do verze 5.2.0 se hledaly reflexí; fork knihovnu Reflections odstranil a pluginy jsou vyjmenované v `KesoidPluginManager`, nový druh se tedy zapisuje tam. Je to zmenšený model toho, jak měla vypadat celá aplikace.

Záměru nejblíž je z nových modulů `plugins/challenge`: závisí na `kesoid`, `mapy`, `refbody` a jádru, jeho výpočty (`Vypocet*`, `Vstup*`) na modelu programu nezávisí a zpět na něj sahá jen `core/program` a zmíněný `JKachlovnikPresCele`.

**Ostatní obsah `plugins` jsou moduly podle funkce**, ne vyměnitelné pluginy. Nový kód by ale neměl vzdálit aplikaci od původního záměru:

- nevytvářet nové závislosti `core` → `plugins`, `framework` → doména, `util` → doména,
- nevytvářet nové cykly mezi moduly,
- novou funkci, která jde udělat jako samostatný modul nad rozhraním, tak udělat.

### 5.2 Co který balík skutečně obsahuje

Cesty jsou relativní k `src/main/java/cz/geokuk`.

| Balík | Obsah | Poznámka |
|---|---|---|
| `core/program` | hlavní okno, menu (`Menu`), akce (`Akce`), složení aplikace (`Inicializator`), konstanty (`FConst`, `FPref`), stavový řádek, umístění programu a dat (`UmisteniProgramu`, `KontrolaUmisteni`), dialog Umístění souborů, paměť a zobrazení programu | importuje všechny moduly |
| `core/coordinates` | **souřadnicové systémy**: Mou, Wgs, UTM, Mercator, převody | téměř synonymum s `coord`, obsah jiný |
| `core/coord` | **zobrazení a pohyb po mapě**: `Coord`, pozice, výřez, zoom, posun, záměrný kříž; navíc mapové akce (`OpenStreetViewAction`, `NastavMapuCeskaAction`) | |
| `core/render` | render (obrázek, KMZ, OziExplorer, tisk) | anglický název doménového balíku |
| `core/hledani` | obecný rámec hledání (`Hledac0`, `Nalezenec0`) | konkrétní hledání kešoidů je v `plugins/kesoid/hledani` se stejnými názvy tříd bez `0` |
| `core/napoveda` | nápověda (wiki), O programu, Co je nového, kontrola a stažení aktualizací, beta kanál, informace pro hlášení chyby (`Diagnostika`), měření výkonu (`Vykon`) | zprávy uživatelům jsou zrušené |
| `core/onoffline` | online/offline režim | přepínač `OnlineModeAction` je ale v `plugins/mapy/kachle` |
| `core/ovladani` | dálkové ovládání přes HTTP | závisí na `plugins/kesoid` a `plugins/mapy` |
| `core/profile`, `core/lookandfeel` | soubor nastavení (`Nastaveni`), vzhled (Skin) | název `profile` zůstal po ukládání nastavení k programu |
| `framework` | infrastruktura: DI (`BeanBag`), události (`EventManager`), modely (`Model0`), nastavení, slidy a překryvníky | obsahuje i doménu (`PodkladMapSpecificModel0`) |
| `api/mapicon` | kreslení ikon (`Imagant`, `*Drawer`) | **není API**, závisí na `plugins/kesoid` |
| `img` | javový balík s `ImageLoader`, ne složka obrázků | obrázky jsou v resources |
| `util/*` | obecný technický kód (turboware) | `util/file`, `util/gui` a `util/exception` importují `core` |
| `start` | spouštěč přenosné verze (`Start`, `Cds`), balí se zvlášť do `start.jar` | nesmí používat žádné jiné třídy programu |
| `plugins/kesoid` | kešoidy, waypointy, `KesBag`, souvislosti kešoidů (`Souvislosti`), filtr (`KesoidFilter`, `FilterDefinition`), vykreslení (`JKesoidySlide`, `Tecky`), krátké zprávy (`JToast`), stav vrstev kruhů | centrum aplikace |
| `plugins/kesoid/kind/*` | **skutečné pluginy**: druhy kešoidů (`kes`, `waymark`, `munzee`, `cgp`, `photo`, `znamka`, `simplewaypoint`) | |
| `plugins/kesoid/importek` | načítače (GPX, GeoGet, GSAK, OpenSAK, fotky), typy a stavy zdrojů, vstup načítání (`KesoidImportBuilder`), rozpoznání duplicit (`RozpoznaniDuplicit`), sestavovač kešoidů (`SestavovacKesoidu`) | **`importek`**: `import` je v Javě klíčové slovo |
| `plugins/kesoid/sestaveni` | API sestavení kešoidů pro procáky: `KesoidyBuilder`, `BodZdroje`, `Zdroj`, `Vyska`, `Nalez` | |
| `plugins/kesoid/genetika` | genom, geny, alely, genotyp | |
| `plugins/kesoid/mapicon` | sady ikon, skla, sklivce, zvýraznění | |
| `plugins/kesoid/mvc` | **odkladiště** (54 souborů, ve verzi 5.2.0 jich bylo 36): akce, události, dialogy, `KesoidModel`, nick, parametry GSAKu, přepínače a tabulka zdrojů, limity kreslení, sledování schránky | sem nic nového nepřidávat |
| `plugins/kesoid/filtr` | dialog filtru | třídy filtru samotného jsou v kořeni `plugins/kesoid` |
| `plugins/kesoid/detail` | detail kešoidu | |
| `plugins/kesoid/detailroh` | **detail v rohu** (malá mapa) a záměrný kříž | s kešoidy nesouvisí, jen tu leží |
| `plugins/kesoid/data` | jediný soubor `EKesoidKind` | |
| `plugins/kesoid/hledani` | textové hledání kešoidů, hledání souřadnic | |
| `plugins/kesoidpopisky`, `kesoidkruhy`, `kesoidobsazenost` | popisky, zvýrazňovací kruhy, obsazenost | moduly nad kešoidy, pojmenované prefixem místo vnoření |
| `plugins/mapy` | podklady (`MapyModel`), kachle (`kachle/data`, `kachle/gui`, `kachle/podklady`), offliner (`stahovac`), umístění cache a offline map (`KachleUmisteniSouboru`) | `kachle/data` obsahuje i uživatelské mapy, `kachle/podklady` i cache dlaždic a vykreslování offline map (mapsforge) |
| `plugins/mapy/sprava` | správce offline map: katalog map a vrstev, stahování, stav (`SpravaMapModel`), popup a blok ve stavovém řádku (`sprava/gui`) | |
| `plugins/mapy/pruvodce` | průvodce nastavením map | |
| `plugins/cesty` | cesty: data (`data`), akce rozdělené podle objektu (`akce/bod`, `cesta`, `usek`, `doc`, `soubor`), ukládání, panel cesty | |
| `plugins/cesty/routovani` | vedení úseků po cestách z offline mapy (`Routovac`, `TrasyUseku`) | |
| `plugins/vylety` | výlet (ANO / NE / NEVÍM), pojmenované výlety | |
| `plugins/challenge` | plánovač challenge: definice, výpočty, lišta, popup a kresba na mapě | 84 souborů v jednom balíku, bez podbalíků |
| `plugins/casovyfiltr` | časový filtr fotek a nálezů: model, řádek pod lištou nástrojů | závisí jen na jádru a `plugins/kesoid` |
| `plugins/mrizky` | souřadnicové mřížky | |
| `plugins/refbody` | **domov a pojmenované body** | ne referenční bod (ten je v `HlidacReferencnihoBodu`), viz kapitola 7 |
| `plugins/geocoding` | hledání adres (Nominatim), otevření místa v mapách na webu | |

### 5.3 Pojmenování balíků

- Doménové balíky jsou většinou česky (`cesty`, `vylety`, `mrizky`, `genetika`, `filtr`, `podklady`, `stahovac`, `detailroh`, `importek`, `sprava`, `pruvodce`, `routovani`, `ovladani`). Anglicky jsou `coord`, `coordinates`, `render`, `program`, `profile`, `geocoding`, `onoffline`, `start` a v kešoidech `kind`, `data`, `detail`, `mvc`, `mapicon`. `refbody` je napůl. `challenge` je převzatý pojem geocachingu.
- Organizace se mísí: někde podle vrstev uvnitř funkce (`cesty/akce` + `cesty/data`, `mapy/kachle/data|gui|podklady`), jinde ne.
- Pro nové balíky platí pravidla kapitoly 1: doménový balík česky, obecný anglicky.

## 6. Externí formáty a systémy

| Pojem | Význam |
|---|---|
| **GPX** | Standardní XML formát waypointů a tras. Geokuk ho čte (kešoidy) i zapisuje (dokument cest). |
| **Groundspeak** | Rozšíření GPX od geocaching.com s údaji o keši (`groundspeak:cache`). |
| **GeoGet** | Český program na správu keší. Geokuk čte jeho databázi (`*.db3`), GPX rozšíření `gpxg`, `geohome.ini`, zapisuje seznamy GGT a předává mu kešoidy přes schránku. |
| **GGT** | Seznam kódů kešoidů GeoGetu, jeden na řádek. |
| **GSAK** | Program na správu keší. Geokuk čte jeho databázi `sqlite.db3`. |
| **OpenSAK** | Program na správu keší. Geokuk čte jeho databáze `*.db` (schéma do verze 28). |
| **mapsforge** | Formát vektorových offline map (`.map`) a knihovna, která je vykresluje podle tématu (`.xml`, `.zip`). Mapy jsou z download.mapsforge.org, osm.paws.cz nebo OpenAndroMaps. |
| **Nominatim** | Služba hledání adres nad daty OpenStreetMap. |
| **WMS** | Mapová služba, ze které se bere překryv ČÚZK – Stínovaný reliéf. |
| **RÚIAN** | Registr, ze kterého jsou hranice oblastí pro challenge. |
| **Project-GC, Stator** | Dvoje pravidla počítání challenge, která plánovač umí. |
| **GitHub Releases** | Odtud se kontrolují a stahují nové verze programu. |
| **turisticke-znamky.cz** | Oficiální stránky turistických známek: feed známek a export sbírky. |
| **KMZ** | Zabalený KML pro Google Earth a navigace Garmin, výstup renderu. |
| **OziExplorer** | Program pro kalibrované mapy, výstup renderu (obrázek + `.map`). |
| **JTSK, S-42, UTM, MGRS** | Souřadnicové systémy pro zobrazení a zadávání souřadnic. |

---

## 7. Kolize a dvojznačnosti pojmů

Na tato místa si dejte pozor. Při úpravách kódu nebo textů UI je dobré je sjednocovat.

1. **Kachle × dlaždice.** V češtině synonyma, v původním slovníku Geokuku dvě různé věci: kachle je obrázek mapy ze serveru, dlaždice díl renderovaného výstupu. Kód to nedodržoval už ve verzi 5.2.0: offliner („Postahovat dlaždice…“), počítadla („Downloadlé dlaždice“) a `KachleUrlBuilder` říkají *dlaždice* ve významu **kachle**. Fork v tom pokračuje a rozdíl dnes vypadá takto:
   - **Texty pro uživatele** (menu, dialogy, CHANGELOG, README) říkají kachli vždy „dlaždice“: „Postahovat dlaždice…“, „Optimalizace cache dlaždic…“, „dlaždice map“. Slovo kachle se v textech pro uživatele prakticky nevyskytuje, zůstalo v servisních počítadlech (`KachleZiskavac`, `JKachlovnik`) a v logu.
   - **Názvy tříd a balíků z původního kódu** drží kachli: `Ka`, `KaLoc`, `JKachle`, `JKachlovnik*`, `KachleZiskavac`, `KachloDownloader`, `KachleDBManager`, `KachleModel`, `plugins/mapy/kachle`.
   - **Kód z verzí 6.x** používá „dlaždice“ ve významu kachle v komentářích i identifikátorech: `NahledDlazdice`, `ZobrazeneDlazdice`, `Vykon.Velicina.DLAZDICE_ONLINE`, `OptimalizaceDatabaze` (`stare-dlazdice.txt`), komentáře v `plugins/mapy/kachle/podklady` a `kachle/gui`, v `plugins/mapy/sprava`, `plugins/cesty/routovani` a testech (`FalesnyDlazdicovyServer`). Slovo „dlaždice“ je ve zhruba 75 souborech hlavního kódu.
   - **Dlaždice ve významu původního slovníku** (díl renderu) zůstává v `core/render`: `DlazdicovaMetrika`, `DlazdicovaMetrikaXY`, `JNastavovacVelikostiDlazdic`, `kmzMaxDlazdiceX`.
   - U mapsforge se „dlaždice“ říká i jeho vlastním dlaždicím (`Tile`), které se s kachlí kryjí.

   Která z obou podob má platit, není rozhodnuto; tento bod jen zaznamenává stav.
2. **`EVylet` má dvě role:** stav kešoidu ve výletu a práh filtru. Jeho `toString()` vrací texty filtru, takže stav NE se zobrazí jako „Všechny“. Filtr porovnává `ordinal()`, který se ukládá do nastavení, proto se pořadí konstant nesmí měnit.
3. **Výlet × dokument cest.** Dokument cest se v kódu a místy v UI nazývá „výlet“ (`FPref.VYLET_node`, „Můj výlet.gpx“). Stavový řádek už říká „cesty“. Soubor `lovim.ggt` má dvě role: výlet ANO v `data/vylety/` a výchozí cíl exportu cest v adresáři GeoGetu.
4. **Referenční bod × pojmenovaný bod.** Referenční bod je „pozice, jinak střed výřezu“. Balíček s domovem a pojmenovanými body se ale jmenuje `refbody`. Tooltip pojmenovaného bodu už říká „pojmenovaný bod“.
5. **Zhasnout** u kešoidů znamená skrýt podle alely, u mřížek (`ZhasniVsechnyMrizkyAction`) vypnout vrstvu.
6. **Prefix `A`:** potomek `Atom` × hodnotový typ.
7. **`KesoidFilter.isFiltered()`** vrací `true`, když waypoint filtrem **projde** a zůstane zobrazen.
8. **Záměrný kříž.** Kód i UI používají „záměrný“, ne „zaměřovací“.
9. **Kepodr** slibuje obecné třídění waypointů („kešoid poddruh“), ale slouží jen k výběru šablony popisku.
10. **`DEFAULTNI_DOMACI_SOURADNICE`** je ve `VyrezModel` a používá ji i `refbody` a `challenge` jako znak „domov není nastaven“. Ve `VyrezModel` slouží jako výchozí střed výřezu.
11. **`OpenStreetViewAction`** otevírá Google Street View.
12. **`EKaType`** má prefix výčtu, ale je to třída: vedle vestavěných konstant vrací `values()` i uživatelské mapy načtené za běhu.
13. **Offline.** Tři různé věci: online/offline režim (`OnofflineModel`, smí se na síť), offline mapa (podklad z map `.map`) a offliner (hromadné stažení kachlí online podkladu do cache).
14. **Vrstva.** Slide mapového okna, vrstva tématu offline mapy (`VrstvyTematu`), vrstva stahovaná k offline mapě (trasy, vrstevnice, stínování; `KatalogovaVrstva`) a vrstva kruhů nad mapou (`VrstvaNadMapou`).
15. **Zvýraznění.** Zvýrazňovací kruhy (`plugins/kesoidkruhy`), zvýraznění keše barevným čtvercem (`Zvyrazneni`), zvýraznění sektoru nebo políčka v plánovači (`VyberZvyrazneni`, `ZvyrazneniKese`) obrys mapy ve správci (`ZvyrazneniMapyEvent`) a zvýraznění fotek z nálezu na mapě (červený čtvereček na místě fotky, kroužek kolem keše za fotku bez polohy; `ZvyrazneniNaMape`, `KresleniZvyrazneni`). Kroužky kolem souvisejících kešoidů při najetí myší na kešoid nejsou zvýraznění ani zvýrazňovací kruhy, jsou to „související pod myší“ (`SouvisejiciPodMysi`), v UI se kešoidy „zakroužkují“.
16. **Zdroj.** Zdroj keší (soubor, databáze; `TypZdroje`, při načítání record `Zdroj` v `plugins/kesoid/sestaveni`), zdroje map v atribuci a v plánovači `ZdrojPravidel` a `ZdrojeNalezu`.
17. **Střed.** Střed výřezu (`moustred`) × střed challenge (`Challenge.Stred`).
18. **Téma.** Téma offline mapy (`TemaOfflineMapy`) × téma vzhledu Swingu (`core/lookandfeel`, menu Skin > Témata).
19. **Kruhy v metrech × jednotkové kruhy.** UI říká „Kruhy v metrech“ (a položku jmenuje podle poloměru), kód `JednotkoveKruhy`.
20. **Lišta × pruh plánovače.** UI a CHANGELOG říkají „lišta“, kód `JPruhPlanovace`, `StavPruhu`.
21. **Aktivní.** Aktivní výlet (`VyletModel`), aktivní (zapnutá) challenge (`ChallengeModel`) a aktivní složka v Umístění souborů (`Filex`).
22. **Vztah × vazba × souvislost.** Vztah uživatele ke kešoidu (`EKesVztah`), vazba zdrojů při načítání (`KesoidyBuilder.vazba`, `KliceZdroje`) a souvislost mezi kešoidy (`Souvislost`). V `plugins/cesty/routovani/GrafCest` znamenají „komponenty souvislosti“ souvislost grafu cest (kam se dá dojít), s kešoidy nemají nic společného.
23. **Mřížka.** Souřadnicová síť přes mapu (`plugins/mrizky`, `JMrizka*`) × mřížka náhledů v okénku fotek z nálezu (`JMrizkaFotek`).

---

## 8. Překlepy v názvech

Hodí se při hledání v kódu: když hledáte „Groundspeak“, konstanta se jmenuje `GROUNSPEAK_*`.

| Název v kódu | Správně |
|---|---|
| `SouboeCestaAction0` | SouborCestaAction0 |
| `OpenStreatMapUrlBuilder` | OpenStreetMapUrlBuilder |
| `JNastavovecMeritka` | JNastavovacMeritka |
| `InformaceoZdrojichAction` | InformaceOZdrojichAction |
| `XZaknclovanoRazeni` | XZkanclovanoRazeni |
| `XRelativizeDubleDot` | XRelativizeDoubleDot |
| `Kesoid.setVztahx`, `getVztahx` | setVztah, getVztah |
| `getFountTime` / `setFoundTime` | getFoundTime |
| `GROUNSPEAK_*` | GROUNDSPEAK_* |
| `Groundspeak.availaible` | available |
| `PreferencebleProperty` atd. | Preferenceable |
| `BeanBag.registerSigleton` | registerSingleton |
| `JKachleOflinerDialog`, `KachleOflinerAction` | Offliner |

---

## 9. Zastaralý a nedokončený kód

Na tento kód nenavazujte, nebo ho při úpravách dokončete či odstraňte.

- **Grupa** (`Grupa`, `GrupaSym`): označená jako zastaralá, má ji nahradit druh.
- **Kepodr a popisky**: přesun definic popisků do pluginů (12/2019) zůstal nedokončený. `PopiskyPatterns` má pro každý kepodr ručně psané pole a výchozí šablony pluginů se nepoužívají.
- **Mřížky S-42 a JTSK**: jen akce a modely.
- **Profily nastavení**: `PreferencesProfileChangedEvent` se nikdy nevysílá.
- **Mrtvé třídy a pole**: `Imagant.computeInsets`, `KesoidModel.jmenaAlelNaToolbaru` (ukládá se, nikdo nečte). `Gpxg.czkraj`/`czokres` se načítají, ale používají se jen do otisku zdroje (`KliceZdroje`).
- **Duplicity**: čtení formátu GGT je dvakrát (`Ggt` a `VyletPul`), předání kešoidů do GeoGetu přes schránku také dvakrát (`VyletPresClipboardDoGeogetuAction`, `CestyPresClipboardDoGeogetuAction`).
- **Challenge kalendář**: v UI je vypnutý (`ChallengeModel.KALENDAR_VE_VYCHOZIM_STAVU`). Pro vyzkoušení ho zapne vlastnost Javy `-Dgeokuk.kalendar=true`. Hodnota `ZdrojeNalezu.VSECHNY` je bez účinku a v dialogu ji nejde zvolit; uložená v definici zůstává.
- **Porušení vrstev**: `framework/PodkladMapSpecificModel0` a `JPresCelePrekryvnik` závisí na doméně, `api/mapicon/Imagant` na `plugins.kesoid`, a `KeFile`, `DirScanner`, `Root` leží v `util/file`, ačkoli je používá jen import kešoidů. Ve forku přibylo: `framework` → `core.napoveda` (`NapovedaAction`, `JPresCelePrekryvnik`) a `core.profile` (`MyPreferences`), `util/file/Filex` → `core.program.FConst`, `util/exception` → `core.napoveda.Diagnostika`, `core.program.UmisteniProgramu` a `PametProgramuAction`, `core/ovladani` a `core/napoveda` → `plugins`, `plugins/mapy` → `plugins/challenge` a `plugins.kesoid.mvc.KesoidModel`. Odkladiště `plugins/kesoid/mvc` narostlo z 36 na 54 souborů.

---

## 10. Jak slovník udržovat

- Nový doménový pojem doplňte do příslušné tabulky kapitoly 3: český název, význam z pohledu uživatele a hlavní třídy.
- Nový obecný kód (anglicky) doplňte do kapitoly 4 jen tehdy, když jeho název sám nestačí.
- Když opravíte kolizi, překlep nebo dokončíte zastaralý kód, upravte kapitoly 7 až 9.
- Význam pojmu ověřujte v kódu, ne podle názvu třídy. Několik názvů v Geokuku slibuje něco jiného, než skutečně dělá (Kepodr, `OpenStreetViewAction`, `isFiltered`).
