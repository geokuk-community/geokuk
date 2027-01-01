package cz.geokuk.plugins.kesoid.importek;

import java.io.*;
import java.nio.charset.Charset;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.stream.Collectors;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import cz.geokuk.core.napoveda.Diagnostika;
import cz.geokuk.framework.ProgressModel;
import cz.geokuk.framework.Progressor;
import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.mvc.GccomNick;
import cz.geokuk.plugins.kesoid.mvc.GsakParametryNacitani;
import cz.geokuk.plugins.kesoid.mvc.KesoidModel;
import cz.geokuk.plugins.kesoid.mvc.KesoidUmisteniSouboru;
import cz.geokuk.plugins.kesoid.sestaveni.Nalez;
import cz.geokuk.util.exception.EExceptionSeverity;
import cz.geokuk.util.exception.FExceptionDumper;
import cz.geokuk.util.file.*;
import lombok.extern.slf4j.Slf4j;

/**
 * @author Martin Veverka
 */
@Slf4j
public class MultiNacitac {


	// TODO: Doporučuji přejmenovat na GEOKUK_ROOTDIR_DEF resp. GEOGET_ROOTDIR_DEF. Už dávno nejde jen o jméno souboru/složky. [2016-04-09, Bohusz]
	/** Jména souborů, které se načítají ze složky GPX. */
	static final Pattern SOUBORY_VE_SLOZCE_GPX = Pattern.compile("(?i).*\\.(gpx|zip|csv|txt|" + String.join("|", NacitacImageMetadata.PRIPONY_VE_SLOZCE_GPX) + ")");
	/** Soubory csv a txt jen jako export sbírky turistických známek: jiné (třeba výlety v datové složce) nesmí být zdroji ani spouštět načítání. */
	static final Root.Def FILE_NAME_REGEX_GEOKUK_DIR = new Root.Def(Integer.MAX_VALUE, SOUBORY_VE_SLOZCE_GPX, null, true,
			f -> !RozpoznaniSbirkyZnamek.maPriponu(f.getName()) || RozpoznaniSbirkyZnamek.jeSbirka(f));
	/** Stažený feed turistických známek. */
	static final Root.Def ZNAMKY_ROOTDIR_DEF = new Root.Def(1, Pattern.compile(Pattern.quote(NacitacFeeduZnamek.JMENO_SOUBORU)), null, true);
	static final Root.Def FILE_NAME_REGEX_GEOGET_DIR = new Root.Def(1, Pattern.compile("(?i).*\\.db3"), Pattern.compile("(?i).*\\.[0-9]{8}\\.db3"), DatabazeJinehoProgramu::otisk);
	static final Root.Def GSAK_ROOTDIR_DEF = new Root.Def(2, Pattern.compile("sqlite.db3"), null, DatabazeJinehoProgramu::otisk);
	static final Root.Def OPENSAK_ROOTDIR_DEF = new Root.Def(1, Pattern.compile("(?i).*\\.db"), null, DatabazeJinehoProgramu::otisk);

	private final DirScanner ds;
	private final RegistrStavuZdroju registr;
	/** Vzájemně se ovlivňující zdroje z posledního dokončeného načtení, každý člen ukazuje na svou skupinu. */
	private Map<File, SkupinyZdroju.Skupina> cacheSkupin = Collections.emptyMap();
	/** Klíče zdrojů z jejich posledního přečtení, i vypnutých. */
	private final Map<File, SkupinyZdroju.ZnamyZdroj> znameZdroje = new HashMap<>();
	/** Záznamy zdrojů ze skupin s databází; po změně jedné databáze se ostatní členové skupiny přehrají z paměti. */
	ZaznamyZdroju zaznamyZdroju = new ZaznamyZdroju();
	private final CasyDatZdroju casyDat;
	/** Časy dat naposledy zapsané do nastavení; null = ještě nenačtené. */
	private Set<String> ulozeneCasy;
	private volatile Set<File> posledniPrectene = Collections.emptySet();
	private volatile int posledniPocetCteni;
	private volatile List<String> posledniRozpusteni = Collections.emptyList();

	/** Jak dlouho se fotky nesmí měnit, než se načtou. */
	static final long KLID_FOTEK_MS = 5_000;
	/** Nejdéle tak dlouho fotky čekají, i když pořád přibývají. */
	static final long NEJDELSI_ODKLAD_FOTEK_MS = 60_000;

	private volatile File geogetDir;
	private volatile File gsakDir;
	private volatile File opensakDir;
	/** Kořeny posledního nastavení složek, pro sken bez složek fotek. */
	private volatile List<Root> koreny = List.of();
	/** Příští načítání vynechá složky zdrojů fotek, aby se keše po startu nenačítaly až po průchodu všech fotek. */
	private final AtomicBoolean bezFotek = new AtomicBoolean();
	/** Příští načítání vynechá zdroje fotek bez záznamu po přečtení, ostatní zdroje načte jako obvykle. */
	private final AtomicBoolean bezNovychFotek = new AtomicBoolean();
	/** Načetly se keše bez fotek, hned se má načítat znovu i s nimi. */
	private volatile boolean cekajiFotky;
	/** Běžící načítání vynechalo složky zdrojů fotek. */
	private boolean jenKese;
	/** Nečitelné složky ze skenu bez složek fotek. */
	private Set<File> nedostupneBezFotek = Set.of();
	/** Zdroje fotek v pořadí, i vypnuté. */
	private volatile List<ZdrojFotek> zdrojeFotek = List.of();
	/** Kořeny už jednou nastavené; další nastavení je změna za běhu. */
	private boolean korenyNastaveny;
	/** Fotky zdrojů fotek z posledního skenu; zdroj bez fotek v něm není. */
	private volatile List<SlozkaFotek> slozkyFotek = List.of();
	/** Fotky skenu {@link #posledniSken}; sken bez složek fotek je zahodí, načítání bez skenu je vrátí. */
	private List<SlozkaFotek> slozkySkenu = List.of();
	/** Zapnuté zdroje fotek posledního skenu; u nich {@link #slozkySkenu} říká, které mají fotky. */
	private Set<File> zdrojeSkenu = Set.of();
	/** Naposledy vrácený výsledek obsahoval i složky zdrojů fotek. */
	private volatile boolean fotkyZobrazene;
	private final Set<File> ohlasenePrazdne = Collections.synchronizedSet(new HashSet<>());
	/** Kam jde zpráva o špatně zadaných datových složkách; okno se neukazuje, stav složky patří do přehledu zdrojů. */
	Consumer<String> ohlasovac = zprava -> log.warn(zprava);
	/** Zdroje fotek s neplatnou cestou, které už jsou ohlášené; znovu se ohlásí až po změně zdrojů. */
	private List<ZdrojFotek> ohlaseneNeplatne = List.of();
	/** Složky GPX a zdrojů fotek pro úklid indexu fotek; null = ještě nenastavené. */
	private volatile OblastUklidu oblastUklidu;

	/** Databáze, které při posledním načítání zamykal jiný program; znovu se načítá, až je pustí. */
	private volatile Set<File> zamcene = Collections.emptySet();
	private List<KeFile> posledniSeznam;
	/** Generace běhu, který právě čte; zapisuje se jen ve vlákně načítání ({@link #nacti} je synchronized). */
	private int generaceCteni;
	/** Zapnuté zdroje a kontext běhu, který naposledy zjistil zamčené databáze; jejich změna se načte, i když zámek trvá. */
	private Set<File> posledniZapnute = Collections.emptySet();
	private Object posledniKontext;
	/** Zdroje, jejichž keše jsou v naposledy vráceném (zobrazeném) výsledku. */
	private Set<File> zobrazene = Collections.emptySet();
	/**
	 * Databáze, které jiný program v tomto běhu zamkl, s otiskem souboru z jejich posledního načtení. Import může běžet v několika transakcích a mezi nimi se mohla načíst
	 * rozpracovaná.
	 */
	private final Map<File, String> sledovane = new HashMap<>();
	/** Čas prvního zápisu série do změněné databáze, zjištěný během odkladu. */
	private final Map<File, Long> prvniZapisSerie = new HashMap<>();
	/** Změněné a nové fotky z odloženého načítání s otiskem, kdy se naposledy změnily a kdy změny začaly. Kopie si drží čas původní fotky, rozhoduje proto čas zjištění. */
	private Map<File, String> cekajiciFotky = Collections.emptyMap();
	private long posledniZmenaFotek;
	private long prvniZmenaFotek;
	/** Načítání se v tomto běhu odložilo kvůli zápisu; čekající změny v přehledu zdrojů zůstanou. */
	private boolean odlozeno;
	/** Uživatel chce změny načíst hned, bez okna po zápisu. */
	private final AtomicBoolean nacistHned = new AtomicBoolean();
	/** Změnily se jen zapnuté zdroje: další načítání vezme soubory z posledního skenu, změny na disku najde pravidelná kontrola. */
	private final AtomicBoolean bezSkenu = new AtomicBoolean();
	/** Soubory z posledního skenu, který něco našel; čte a píše jen načítání. */
	private List<KeFile> posledniSken;
	/** Zvýší se při Přenačíst a změně složek; sken starších kořenů se při přepnutí zdroje nepoužije. */
	private final AtomicLong verzeKorenu = new AtomicLong();
	/** Verze kořenů, pro které proběhl poslední sken. */
	private long verzeSkenu = -1;
	/** Fotky zapnutých zdrojů, které nejsou v indexu a jsou jen v cloudu; nečtou se, čtení by je stáhlo. */
	private volatile Set<File> fotkyJenVCloudu = Set.of();
	/** Fotky složky z posledního skenu, které nebyly v indexu; s novým skenem se zjistí znovu. */
	private SlozkaFotek slozkaMimoIndex;
	private List<KeFile> mimoIndex = List.of();
	/** Hodiny pro okno po zápisu; testy je nahradí. */
	LongSupplier hodiny = System::currentTimeMillis;
	/** Otisky zapnutých zdrojů z posledního dokončeného načtení. */
	private volatile Map<File, String> posledniOtisky = Collections.emptyMap();
	/** Waypointy zobrazených databází; keše databáze, kterou jiný program zamkne, se z nich převezmou do dalšího výsledku. */
	private Map<File, List<Wpt>> zobrazeneWpty = Collections.emptyMap();
	private Map<File, Map<String, Nalez>> zobrazeneNalezy = Collections.emptyMap();
	/** Ohlášené souvislosti zobrazených zdrojů; převezmou se se zamčeným zdrojem. */
	private Map<File, List<OhlasenaSouvislost>> zobrazeneSouvislosti = Collections.emptyMap();
	private InformaceOZdrojich zobrazeneInformace;
	/** Genom, nick a parametry, se kterými se načetly zobrazené keše; keše zamčeného zdroje se převezmou jen při stejném kontextu. */
	private Object zobrazenyKontext;
	/**
	 * Popis chyby ze zdrojů, které se při posledním čtení nepřečetly celé. Platí, dokud se zdroj nepřečte znovu; zdroj převzatý bez čtení (ze skupiny) tak
	 * zůstane v přehledu zdrojů chybný.
	 */
	private final Map<File, String> chybyCteni = new ConcurrentHashMap<>();
	/** Chyba zdroje fotek, po které se zdroj už jednou zkusil přečíst znovu; trvale vadná fotka se tak nečte při každé kontrole změn. */
	private final Map<File, String> docitaneFotky = new ConcurrentHashMap<>();
	/** Zdroje fotek, které se při příštím načtení čtou znovu, i když se nezměnily. */
	private volatile Set<File> kDocteni = Set.of();
	/** Nečitelné fotky zdrojů fotek z posledního čtení; nezměněná fotka se za běhu programu znovu nečte. */
	private final Map<File, Map<File, NecitelnaFotka>> necitelneFotky = new ConcurrentHashMap<>();
	/** Zdroje fotek, které při příštím čtení zkusí přečíst i nezměněné nečitelné fotky (krátký výpadek disku). */
	private final Set<File> zkusitNecitelne = ConcurrentHashMap.newKeySet();
	/** Fotky jen v cloudu u zdrojů fotek, které je při posledním čtení přeskočily. */
	private final Map<File, List<File>> fotkyVClouduZdroju = new ConcurrentHashMap<>();

	private final List<Nacitac0> nacitace = new ArrayList<>();
	private final KesoidModel kesoidModel;
	StahovaniZCloudu cloud = new StahovaniZCloudu();

	// private static final String CACHE_SUFFIX = ".cache.serialized";

	/**
	 * Checks whether the given file is a ZIP file. Copied from http://www.java2s.com/Code/Java/File-Input-Output/DeterminewhetherafileisaZIPFile.htm
	 */
	private static boolean isZipFile(final File fileToTest) {
		if (fileToTest.isDirectory()) {
			return false;
		}
		if (fileToTest.length() < 4) {
			return false;
		}
		try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(fileToTest)))) {
			final int test = in.readInt();
			return test == 0x504b0304;
		} catch (final IOException e) {
			throw new UncheckedIOException("Soubor nejde přečíst", e);
		}
	}

	public MultiNacitac(final KesoidModel kesoidModel) {
		this(kesoidModel, new DirScanner());
	}

	MultiNacitac(final KesoidModel kesoidModel, final DirScanner ds) {
		this(kesoidModel, ds, new RegistrStavuZdroju());
	}

	/** Registr si může předat model, který stav zdrojů rozesílá. */
	MultiNacitac(final KesoidModel kesoidModel, final DirScanner ds, final RegistrStavuZdroju registr) {
		this(kesoidModel, ds, registr, new CasyDatZdroju());
	}

	/** Časy dat zdrojů může sdílet víc načítačů (test shody s plným načtením). */
	MultiNacitac(final KesoidModel kesoidModel, final CasyDatZdroju casyDat) {
		this(kesoidModel, new DirScanner(), new RegistrStavuZdroju(), casyDat);
	}

	private MultiNacitac(final KesoidModel kesoidModel, final DirScanner ds, final RegistrStavuZdroju registr, final CasyDatZdroju casyDat) {
		this.casyDat = casyDat;
		this.registr = registr;
		this.kesoidModel = kesoidModel;
		this.ds = ds;
		nacitace.add(new NacitacGpx());
		nacitace.add(new NacitacImageMetadata(new IndexFotek(KesoidUmisteniSouboru.INDEX_FOTEK)));
		nacitace.add(new GeogetLoader());
		nacitace.add(new GsakDbLoader(kesoidModel::getGsakParametryNacitani));
		nacitace.add(new OpensakDbLoader());
		nacitace.add(new NacitacFeeduZnamek());
		nacitace.add(new NacitacSbirkyZnamek());
	}

	public RegistrStavuZdroju getRegistr() {
		return registr;
	}

	static TypZdroje typ(final KeFile f) {
		final Root.Def def = f.root.def;
		if (def instanceof SlozkaFotek.Def) {
			return TypZdroje.FOTKY;
		}
		if (GSAK_ROOTDIR_DEF.equals(def)) {
			return TypZdroje.GSAK;
		}
		if (OPENSAK_ROOTDIR_DEF.equals(def)) {
			return TypZdroje.OPENSAK;
		}
		return FILE_NAME_REGEX_GEOGET_DIR.equals(def) ? TypZdroje.GEOGET : TypZdroje.GPX;
	}

	/** Krátký popis zdroje fotek pro průběh: typ a název zdroje z nastavení, bez názvu jméno jeho složky. */
	static String popisPrubehu(final SlozkaFotek slozka) {
		return TypZdroje.FOTKY.getNazev() + File.separatorChar + slozka.zdrojFotek.popis();
	}

	/** Krátký popis zdroje pro průběh ve stavovém řádku: typ zdroje a cesta v jeho datové složce, u ZIPu i cesta v archivu. */
	static String popisPrubehu(final KeFile f, final ZipEntry entry) {
		Path cesta;
		try {
			cesta = f.getRelativePath();
		} catch (final KeFile.XRelativizeDubleDot e) {
			cesta = null;
		}
		final StringBuilder sb = new StringBuilder(typ(f).getNazev()).append(File.separatorChar);
		sb.append(cesta == null || cesta.toString().isEmpty() ? f.getFile().getName() : cesta.toString());
		if (entry != null) {
			sb.append(File.separatorChar).append(entry.getName().replace('/', File.separatorChar));
		}
		return sb.toString();
	}

	/** Soubory zdrojů, když se od minula něco změnilo, jinak null; každý zdroj fotek je v nich jedna položka. */
	private List<KeFile> sken() {
		final long verze = verzeKorenu.get();
		final List<KeFile> list = ds.coMamNacist();
		if (list == null) {
			return null;
		}
		final List<SlozkaFotek> slozky = SlozkaFotek.oddel(list, zdrojeFotek);
		slozky.forEach(s -> list.add(s.zdroj));
		slozkyFotek = slozky;
		slozkySkenu = slozky;
		zdrojeSkenu = identityZdrojuFotek();
		posledniSken = List.copyOf(list);
		verzeSkenu = verze;
		nacitacFotek().setKlicZeSkenu(f -> {
			for (final SlozkaFotek s : slozky) {
				final IndexFotek.Klic klic = s.klic(f);
				if (klic != null) {
					return klic;
				}
			}
			return null;
		});
		return list;
	}

	/** Soubory zdrojů mimo složky zdrojů fotek; poslední sken se nemění, takže další kontrola projde i fotky. */
	private List<KeFile> skenBezFotek() {
		final Set<KeFile> soubory = new LinkedHashSet<>();
		final Set<File> nedostupne = new HashSet<>();
		for (final Root r : koreny) {
			if (!(r.def instanceof SlozkaFotek.Def)) {
				soubory.addAll(ds.scan(r, nedostupne));
			}
		}
		nedostupneBezFotek = nedostupne;
		final List<KeFile> list = new ArrayList<>(soubory);
		// Fotky, které ve složce zdroje fotek našla složka GPX, patří zdroji fotek a načtou se s ním.
		SlozkaFotek.oddel(list, zdrojeFotek);
		slozkyFotek = List.of();
		return list;
	}

	/** Příští načítání vynechá složky zdrojů fotek; další po něm je načte. */
	public void nejdrivBezFotek() {
		bezFotek.set(true);
	}

	/** Poslední načítání vynechalo složky zdrojů fotek, má se načítat znovu i s nimi. */
	public boolean isCekajiFotky() {
		return cekajiFotky;
	}

	/** Soubory, které čtení zdroje otevře; u složky fotek fotky, které nejsou v indexu. */
	private Collection<File> souboryKeCteni(final File zdroj) {
		final SlozkaFotek s = slozkaFotek(zdroj);
		if (s == null) {
			return List.of(zdroj);
		}
		final NacitacImageMetadata nacitac = nacitacFotek();
		// Čas a velikost ze skenu ušetří dotaz na disk u každé fotky; při neshodě se fotka jen navíc zkontroluje v cloudu, přečte se z indexu.
		final List<KeFile> kontrolovat = s == slozkaMimoIndex ? mimoIndex : s.polozky;
		mimoIndex = kontrolovat.stream().filter(f -> !nacitac.jeVIndexu(new IndexFotek.Klic(f.getFile().getPath(), f.getLastModified(), f.getVelikost()))).toList();
		slozkaMimoIndex = s;
		return mimoIndex.stream().map(KeFile::getFile).toList();
	}

	private NacitacImageMetadata nacitacFotek() {
		return nacitace.stream().filter(NacitacImageMetadata.class::isInstance).map(NacitacImageMetadata.class::cast).findFirst().orElseThrow();
	}

	/** Fotky zdrojů fotek z posledního skenu. */
	List<SlozkaFotek> getSlozkyFotek() {
		return slozkyFotek;
	}

	/** Fotky zdroje fotek se souborem zdroje {@code zdroj}, null u jiného zdroje. */
	private SlozkaFotek slozkaFotek(final File zdroj) {
		for (final SlozkaFotek s : slozkyFotek) {
			if (s.zdroj.getFile().equals(zdroj)) {
				return s;
			}
		}
		return null;
	}

	/** Velikost souboru i jeho WAL, kde se databáze zapisuje; u složky fotek všech fotek. */
	private long velikostNaDisku(final File soubor) {
		final SlozkaFotek s = slozkaFotek(soubor);
		if (s != null) {
			return s.velikost;
		}
		return soubor.length() + new File(soubor.getPath() + "-wal").length();
	}

	private int prepisRegistr(final List<KeFile> list) {
		final Map<File, KeFile> poSouboru = new LinkedHashMap<>();
		for (final KeFile f : list) {
			poSouboru.put(f.getFile(), f);
		}
		return registr.prepis(new ArrayList<>(poSouboru.keySet()), f -> typ(poSouboru.get(f)), f -> nazevPolozky(poSouboru.get(f)), kesoidModel::jeZdrojZapnut, kesoidModel::isTypVypnut, this::velikostNaDisku);
	}

	private static String nazevPolozky(final KeFile f) {
		if (f.root.def instanceof final SlozkaFotek.Def d && d.zdroje.size() == 1 && !d.zdroje.get(0).nazev().isBlank()) {
			return d.zdroje.get(0).nazev() + " (" + f.root.dir + ")";
		}
		final String relativni = f.getRelativePath().toString();
		return relativni.isEmpty() ? f.getFile().toString() : relativni;
	}

	public boolean jeZamcena(final File databaze) {
		return zamcene.contains(databaze);
	}

	/** Synchronizované: zrušené načítání může ještě doběhnout, když už začíná další. */
	public synchronized KesBag nacti(final Future<?> future, final Genom genom) throws IOException {
		DatabazeJinehoProgramu.setNacitani(future);
		zaznamyZdroju.obnov();
		odlozeno = false;
		// Přání z doby před tímto během platí jen pro něj; klik během běhu zůstane pro další.
		final boolean hned = nacistHned.getAndSet(false);
		try {
			KesBag vysledek;
			try {
				vysledek = nactiZmeny(future, genom, hned);
			} catch (final OutOfMemoryError e) {
				if (!zaznamyZdroju.vypni()) {
					throw e;
				}
				log.warn("Na záznamy zdrojů nestačí paměť, načítá se bez nich", e);
				Diagnostika.zaznamenej("Na záznamy zdrojů nestačí paměť, načítá se bez nich");
				ds.nulujLastScaned();
				vysledek = nactiZmeny(future, genom, hned);
			}
			// Bez složky fotek by úklid indexu zkoumal každou fotku na disku.
			if (vysledek != null && !jenKese) {
				final List<File> soubory = posledniSeznam.stream().map(KeFile::getFile).collect(Collectors.toList());
				slozkyFotek.forEach(s -> soubory.addAll(s.fotky));
				final OblastUklidu oblast = oblastUklidu;
				nacitace.forEach(n -> n.uklid(soubory, ds.getNedostupne(), oblast));
			}
			return vysledek;
		} finally {
			DatabazeJinehoProgramu.setNacitani(null);
			nacitace.forEach(Nacitac0::poNacteni);
			// Kontrola změny skončila načtením, nebo se nic číst nemuselo.
			if (!odlozeno) {
				registr.setZmeny(Collections.<File, Long>emptyMap());
			}
		}
	}

	/** Sekundy od {@code start} zaokrouhlené dolů na desetiny. */
	private static double desetinySekund(final long start) {
		final long desetiny = (System.currentTimeMillis() - start) / 100;
		return desetiny / 10.0;
	}

	private KesBag nactiZmeny(final Future<?> future, final Genom genom, final boolean hned) throws IOException {
		final List<KeFile> minulySken = verzeSkenu == verzeKorenu.get() ? posledniSken : null;
		jenKese = zdrojeFotek.stream().anyMatch(ZdrojFotek::jeZapnuty) && bezFotek.getAndSet(false);
		cekajiFotky = jenKese;
		List<KeFile> list;
		if (jenKese) {
			list = skenBezFotek();
		} else if (bezSkenu.getAndSet(false) && minulySken != null) {
			list = new ArrayList<>(minulySken);
			slozkyFotek = slozkySkenu;
		} else {
			list = sken();
		}
		if (!jenKese && bezNovychFotek.getAndSet(false) && list != null) {
			final Set<File> nove = noveZdrojeFotek();
			if (!nove.isEmpty()) {
				list = new ArrayList<>(list);
				list.removeIf(f -> nove.contains(f.getFile()));
				cekajiFotky = true;
				// Další načítání vezme celý tento sken i s novými zdroji.
				bezSkenu.set(true);
			}
		}
		boolean oknoUplynulo = false;
		if (!zamcene.isEmpty()) {
			if (!zamcene.stream().allMatch(f -> cloud.sleduje(f) ? cloud.poradCeka(f) : DatabazeJinehoProgramu.jeZamcena(f))) {
				ds.nulujLastScaned();
				list = sken();
			} else if (list != null && bezZamcenych(list).equals(bezZamcenych(posledniSeznam)) && zapnute(list).equals(posledniZapnute) && kontext(genom).equals(posledniKontext)) {
				final List<KeFile> zmenene = zmeneneNezamcene(list);
				if (zmenene.isEmpty()) {
					return null; // změnila se jen zamčená databáze, jiný program do ní pořád zapisuje
				}
				if (zmenene.stream().allMatch(f -> typ(f).jeDatabaze()) && odlozitKvuliZapisu(zmenene, hned)) {
					ds.nulujLastScaned();
					return null;
				}
				prvniZapisSerie.clear();
				oknoUplynulo = true;
			}
		}
		if (list == null && (zmenilaSeSledovana() || docistFotky())) {
			ds.nulujLastScaned();
			list = sken();
		}
		if (list == null) {
			return null;
		}
		// Sken velké složky trvá; zrušené načítání (vypnutý zdroj) nemá zdržovat další ještě kontrolou fotek a cloudu.
		if (future != null && future.isCancelled()) {
			ds.nulujLastScaned();
			return null;
		}
		if (odlozitKvuliFotkam(list, kontext(genom), hned)) {
			ds.nulujLastScaned();
			return null;
		}
		final List<KeFile> zmeneneDatabaze = jenZmeneneDatabaze(list, kontext(genom));
		if (!oknoUplynulo && odlozitKvuliZapisu(zmeneneDatabaze, hned)) {
			// Sken změnu ohlásí znovu, načte se v klidu najednou.
			ds.nulujLastScaned();
			return null;
		}
		zaznamyZdroju.zacni(kontext(genom));
		// Zdroje, které se v tomto běhu četly ze souboru.
		final Set<File> cteneZeSouboru = new HashSet<>();
		if (zmeneneDatabaze != null && obsahBezeZmeny(zmeneneDatabaze, genom, future, cteneZeSouboru)) {
			return null;
		}
		posledniSeznam = list;
		final Map<TypZdroje, String> problemySlozek = ohlasPrazdneSlozky(list);
		final File gsak = gsakDir;
		// Platí čitelnost z doby skenu, pozdější kontrola by mohla vidět složku, která se mezitím vrátila.
		final Set<File> nedostupne = jenKese ? nedostupneBezFotek : ds.getNedostupne();
		kesoidModel.setNedostupnePriNacitani(nedostupne);
		// Dočasně nedostupná složka (síť, USB) neznamená, že databáze zmizely; známé zůstanou známé.
		if (gsak == null || !nedostupne.contains(gsak)) {
			kesoidModel.zaradGsakDatabaze(databaze(list, GSAK_ROOTDIR_DEF), nedostupne);
		}
		final File geoget = geogetDir;
		if (geoget == null || !nedostupne.contains(geoget)) {
			kesoidModel.zaradGeogetDatabaze(databaze(list, FILE_NAME_REGEX_GEOGET_DIR), nedostupne);
		}
		final File opensak = opensakDir;
		if (opensak == null || !nedostupne.contains(opensak)) {
			kesoidModel.zaradOpensakDatabaze(databaze(list, OPENSAK_ROOTDIR_DEF), nedostupne);
		}
		// Až po zařazení nových databází, ty mohou být vypnuté („Načítat až po vybrání“).
		final int generace = prepisRegistr(list);
		generaceCteni = generace;
		registr.setProblemySlozek(generace, problemySlozek);
		if (kesoidModel.getVsechnyKesoidy() == null) {
			kesoidModel.setNacitaneZdroje(predbezneZdroje(list));
		}
		if (ulozeneCasy == null) {
			ulozeneCasy = kesoidModel.getCasyDatZdroju();
			casyDat.nacti(ulozeneCasy);
		}
		final Object kontext = kontext(genom);
		final Map<File, KeFile> poSouboru = new HashMap<>();
		final Map<File, String> otiskyTed = new HashMap<>();
		final Map<File, Long> poradi = new HashMap<>();
		for (final KeFile f : list) {
			final File soubor = f.getFile();
			poSouboru.put(soubor, f);
			if (kesoidModel.maSeNacist(soubor)) {
				otiskyTed.put(soubor, otisk(soubor));
				// Předpoklad: nezměněný soubor má stejná data, změněný nová; jiné pořadí se ukáže po přečtení a běh se případně zopakuje.
				final CasyDatZdroju.Polozka z = casyDat.get(soubor);
				final SkupinyZdroju.ZnamyZdroj znamy = znameZdroje.get(soubor);
				final boolean zmeneny = znamy != null && !znamy.otisk.equals(otiskyTed.get(soubor));
				poradi.put(soubor, z != null && !zmeneny ? z.cas : CasyDatZdroju.casZmeny(soubor));
			}
		}
		// Složka zdroje fotek na stažení nečeká: fotky jen v cloudu se nestahují, načte se, co je na disku.
		final Set<File> vCloudu = cloud.jenVCloudu(otiskyTed.keySet(), z -> slozkaFotek(z) == null ? List.of(z) : List.of());
		fotkyJenVCloudu = cloud.souboryJenVCloudu(otiskyTed.keySet().stream().filter(z -> slozkaFotek(z) != null).flatMap(z -> souboryKeCteni(z).stream()).toList());
		final Set<SkupinyZdroju.Skupina> prevzate = platneSkupiny(poSouboru, otiskyTed, kontext, vCloudu, kDocteni);
		kDocteni = Set.of();
		final Set<File> kCteni = new HashSet<>(otiskyTed.keySet());
		for (final SkupinyZdroju.Skupina g : prevzate) {
			kCteni.removeAll(g.otisky.keySet());
		}
		// Zdroj, jehož klíče známe z dřívějška (vypnutý a znovu zapnutý), se s převzatou skupinou čte rovnou spolu.
		final Map<File, KliceZdroje> znameKlice = new HashMap<>();
		for (final File f : kCteni) {
			final SkupinyZdroju.ZnamyZdroj z = znameZdroje.get(f);
			if (z != null) {
				znameKlice.put(f, z.klice);
			}
		}
		// Databáze s neznámými klíči (od startu vypnutá): stačí kódy, jinak by se překryv ukázal až po čtení a běh by se opakoval.
		if (!prevzate.isEmpty()) {
			for (final File f : kCteni) {
				if (!znameKlice.containsKey(f) && !vCloudu.contains(f)) {
					final KliceZdroje predem = klicePredem(poSouboru.get(f));
					if (predem != null) {
						znameKlice.put(f, predem);
					}
				}
			}
		}
		posledniRozpusteni = new ArrayList<>();
		rozpustPrekryte(znameKlice, prevzate, kCteni, poSouboru);
		final long start = System.currentTimeMillis();
		Diagnostika.zaznamenej("Načítání keší: " + popisSouboru(list) + (kCteni.size() < otiskyTed.size() ? ", beze čtení " + (otiskyTed.size() - kCteni.size()) : ""));
		final Map<File, String> otiskyPredCtenim = new HashMap<>();
		for (final KeFile f : list) {
			if (sledovane.containsKey(f.getFile())) {
				otiskyPredCtenim.put(f.getFile(), otisk(f.getFile()));
			}
		}
		// Samotný zdroj nemá s kým být ve skupině a skupina bez databáze se čte celá.
		final boolean pamatovat = otiskyTed.size() > 1 && otiskyTed.keySet().stream().anyMatch(f -> typ(poSouboru.get(f)).jeDatabaze());
		Cteni cteni;
		Map<File, KliceZdroje> klice;
		final Map<File, Long> casyPoCteni = new HashMap<>();
		int pocetCteni = cteneZeSouboru.size();
		int pokus = 0;
		boolean posledniPokus = false;
		while (true) {
			cteni = new Cteni(new KesoidImportBuilder(genom, kesoidModel.getGccomNick(), kesoidModel.getProgressModel(), kesoidModel.getKesopidPluginManager()), pamatovat);
			precti(serazene(list, poradi, pocetFotekNovychZdroju(poradi.keySet())), kCteni, prevzate, cteni, future, kontext, generace, vCloudu);
			pocetCteni += cteni.zkouseno.size() - cteni.prehrane.size();
			for (final File f : cteni.zkouseno) {
				if (!cteni.prehrane.contains(f)) {
					cteneZeSouboru.add(f);
				}
			}
			if (future != null && future.isCancelled()) {
				ds.nulujLastScaned();
				return null;
			}
			klice = cteni.builder.getKliceZdroju();
			casyPoCteni.clear();
			for (final File f : cteni.precteno) {
				casyPoCteni.put(f, casyDat.casPoPrecteni(f, klice.getOrDefault(f, KliceZdroje.PRAZDNE).otiskObsahu, cteni.casyZmeny.get(f)));
			}
			if (posledniPokus || !opakovat(cteni, klice, casyPoCteni, poradi, prevzate, kCteni, poSouboru)) {
				break;
			}
			poradi.putAll(casyPoCteni);
			// Zdroj, který jiný program pořád přepisuje, by se četl dokola; naposledy se čte vše bez převzatých skupin, aby keš nebyla v bagu dvakrát.
			if (++pokus >= 3) {
				posledniPokus = true;
				prevzate.clear();
				kCteni.addAll(otiskyTed.keySet());
			}
		}
		final KesoidImportBuilder builder = cteni.builder;
		final long startDone = System.currentTimeMillis();
		builder.done();
		final KesBag bag = builder.getKesBag();
		final Set<File> zamceneTed = cteni.zamceneTed;
		Diagnostika.zaznamenej("Načteno " + bag.getKesoidy().size() + " kešoidů, " + bag.getWpts().size() + " waypointů za " + desetinySekund(start) + " s"
				+ " (čteno " + pocetCteni + (pokus > 0 ? " v " + (pokus + 1) + " pokusech" : "") + (cteni.prehrane.isEmpty() ? "" : ", z paměti " + cteni.prehrane.size()) + ", párování a index " + desetinySekund(startDone) + " s)"
				+ popisSouvislosti(builder.getVysledekSouvislosti()) + (cteni.vadne.isEmpty() ? "" : ", chyba v souborech " + cteni.vadne)
				+ (zamceneTed.isEmpty() ? "" : ", zamčené " + jmena(zamceneTed)));
		zamcene = zamceneTed;
		posledniZapnute = otiskyTed.keySet();
		posledniOtisky = otiskyTed;
		posledniKontext = kontext;
		final Set<File> rozepsane = cteni.rozepsane;
		kesoidModel.setZamceneDatabaze(jmena(zamceneTed.stream().filter(f -> !rozepsane.contains(f)).collect(Collectors.toSet())));
		for (final Map.Entry<File, String> e : otiskyPredCtenim.entrySet()) {
			sledovane.put(e.getKey(), e.getValue());
		}
		// Zamčená databáze se načte po uvolnění zámku, otisk se jí zapíše až po přečtení.
		for (final File f : zamceneTed) {
			sledovane.put(f, "");
		}
		// Keše ze zamčené databáze, které nešly převzít, zůstanou zobrazené se vším ostatním, dokud ji jiný program nepustí.
		if (cteni.nelzePrevzit && kesoidModel.getVsechnyKesoidy() != null) {
			return null;
		}
		ulozCache(poSouboru, cteni, klice, casyPoCteni, otiskyTed, prevzate, kontext);
		// Zdroj v dočasně nedostupné složce (síť, USB) si čas dat nechá.
		// Běh bez fotek zdroje fotek nečetl, jejich záznamy platí dál.
		final Set<File> zdrojeFotekBezCteni = jenKese ? identityZdrojuFotek() : Set.of();
		final Set<String> casy = casyDat.ponechej(f -> poSouboru.containsKey(f) || zdrojeFotekBezCteni.contains(f) || nedostupne.stream().anyMatch(d -> f.toPath().startsWith(d.toPath())));
		if (!casy.equals(ulozeneCasy)) {
			kesoidModel.setCasyDatZdroju(casy);
			ulozeneCasy = casy;
		}
		posledniPrectene = cteneZeSouboru;
		posledniPocetCteni = pocetCteni;
		final Set<File> nactene = new HashSet<>();
		for (final KeFile f : list) {
			if (!zamceneTed.contains(f.getFile()) || cteni.prevzateZamcene.contains(f.getFile())) {
				nactene.add(f.getFile());
			}
		}
		zobrazene = nactene;
		zobrazeneWpty = builder.getWptyPodleZdroje();
		zobrazeneNalezy = builder.getNalezyPodleZdroje();
		zobrazeneSouvislosti = builder.getSouvislostiPodleZdroje();
		zobrazeneInformace = bag.getInformaceOZdrojich();
		zobrazenyKontext = kontext;
		fotkyZobrazene = !jenKese;
		bag.setNedocteneZdrojeFotek(nedocteneZdrojeFotek());
		return bag;
	}

	/** Zapnuté zdroje fotek, které se mají načíst a nemají záznam po přečtení. */
	private Set<File> noveZdrojeFotek() {
		final Set<File> vysledek = new HashSet<>();
		for (final File identita : identityZdrojuFotek()) {
			if (kesoidModel.maSeNacist(identita) && casyDat.get(identita) == null) {
				vysledek.add(identita);
			}
		}
		return vysledek;
	}

	private Set<File> identityZdrojuFotek() {
		final Set<File> vysledek = new HashSet<>();
		for (final ZdrojFotek z : zdrojeFotek) {
			if (z.jeZapnuty()) {
				vysledek.add(ZdrojFotek.identita(z, zdrojeFotek));
			}
		}
		return vysledek;
	}

	/**
	 * Složky zapnutých zdrojů fotek, které se ještě nikdy celé nepřečetly (nemají záznam po přečtení), a mají fotky; zdroj, který poslední sken neznal, i bez
	 * zjištěných fotek.
	 */
	private List<File> nedocteneZdrojeFotek() {
		final Set<File> sFotkami = new HashSet<>();
		slozkySkenu.forEach(s -> sFotkami.add(s.zdroj.getFile()));
		final List<File> vysledek = new ArrayList<>();
		for (final ZdrojFotek z : zdrojeFotek) {
			if (!z.jeZapnuty()) {
				continue;
			}
			final File identita = ZdrojFotek.identita(z, zdrojeFotek);
			if (kesoidModel.maSeNacist(identita) && casyDat.get(identita) == null && (!zdrojeSkenu.contains(identita) || sFotkami.contains(identita))) {
				vysledek.add(z.koren());
			}
		}
		return vysledek;
	}

	/** Jeden průchod zdroji; při opakování běhu se zahodí celý. */
	private static final class Cteni {
		final KesoidImportBuilder builder;
		/** Pamatovat záznamy čtených zdrojů. */
		final boolean pamatovat;
		/** Zdroje, jejichž záznamy se místo čtení přehrály z paměti; jsou i mezi {@link #zkouseno}. */
		final Set<File> prehrane = new HashSet<>();
		/** Zdroje, které se začaly číst. */
		final Set<File> zkouseno = new LinkedHashSet<>();
		/** Zdroje přečtené celé a bez chyby. */
		final Set<File> precteno = new HashSet<>();
		final Map<File, Long> casyZmeny = new HashMap<>();
		final Map<File, int[]> pocty = new HashMap<>();
		final List<String> vadne = new ArrayList<>();
		final Set<File> zamceneTed = new HashSet<>();
		/** Zamčené zdroje, které jsou ve skutečnosti čerstvě zapisované soubory (GPX), ne databáze. */
		final Set<File> rozepsane = new HashSet<>();
		final Set<File> prevzateZamcene = new HashSet<>();
		/** Pořadí členů převzatých skupin, ve kterém šly do bagu. */
		final Map<SkupinyZdroju.Skupina, List<File>> poradiCasti = new HashMap<>();
		boolean nelzePrevzit;

		Cteni(final KesoidImportBuilder builder, final boolean pamatovat) {
			this.builder = builder;
			this.pamatovat = pamatovat;
			builder.init();
			builder.setSledovaneZdroje(f -> true);
		}
	}

	/**
	 * Zapnuté zdroje od nejnovějších dat (při shodě podle cesty), první vyhrává duplicitu; vypnuté na konci, jen do přehledu zdrojů. Zdroje fotek, které se ještě nikdy
	 * celé nepřečetly, jdou mezi zapnutými poslední, od nejmenšího počtu fotek: první čtení velkého zdroje trvá hodiny a ostatní na něj nečekají. Fotky patří
	 * jen svému zdroji, s jinými zdroji duplicitu netvoří.
	 *
	 * @param noveFotky
	 *            počet fotek u zdrojů fotek bez záznamu po přečtení
	 */
	static List<KeFile> serazene(final List<KeFile> list, final Map<File, Long> poradi, final Map<File, Integer> noveFotky) {
		final List<KeFile> vysledek = new ArrayList<>(list);
		vysledek.sort(Comparator.<KeFile, Boolean> comparing(f -> !poradi.containsKey(f.getFile()))
				.thenComparing(f -> noveFotky.getOrDefault(f.getFile(), -1))
				.thenComparing(f -> -poradi.getOrDefault(f.getFile(), 0L))
				.thenComparing(f -> f.getFile().getPath()));
		return vysledek;
	}

	/** Zdroje fotek mezi zapnutými, které nemají záznam po přečtení, s počtem fotek. */
	private Map<File, Integer> pocetFotekNovychZdroju(final Set<File> zapnute) {
		final Map<File, Integer> vysledek = new HashMap<>();
		for (final SlozkaFotek s : slozkyFotek) {
			final File f = s.zdroj.getFile();
			if (zapnute.contains(f) && casyDat.get(f) == null) {
				vysledek.put(f, s.fotky.size());
			}
		}
		return vysledek;
	}

	private void precti(final List<KeFile> serazene, final Set<File> kCteni, final Set<SkupinyZdroju.Skupina> prevzate, final Cteni cteni, final Future<?> future,
			final Object kontext, final int generace, final Set<File> vCloudu) {
		final Map<File, SkupinyZdroju.Skupina> skupinaClena = new HashMap<>();
		for (final SkupinyZdroju.Skupina g : prevzate) {
			for (final File clen : g.otisky.keySet()) {
				skupinaClena.put(clen, g);
			}
		}
		final KesoidImportBuilder builder = cteni.builder;
		for (final KeFile file : serazene) {
			if (future != null && future.isCancelled()) {
				break;
			}
			final File soubor = file.getFile();
			final SkupinyZdroju.Skupina skupina = skupinaClena.get(soubor);
			if (skupina != null) {
				if (!cteni.poradiCasti.containsKey(skupina)) {
					final List<File> poradiClenu = new ArrayList<>();
					for (final KeFile f : serazene) {
						if (skupinaClena.get(f.getFile()) == skupina) {
							poradiClenu.add(f.getFile());
						}
					}
					cteni.poradiCasti.put(skupina, poradiClenu);
				}
				final KesBag.Cast hotova = cteni.poradiCasti.get(skupina).equals(skupina.poradiCasti) ? skupina.cast : null;
				final int[] pocty = skupina.pocty.get(soubor);
				builder.prevezmiZeSkupiny(file, skupina.wpty.getOrDefault(soubor, Collections.<Wpt> emptyList()),
						skupina.souvislosti.getOrDefault(soubor, Collections.<OhlasenaSouvislost> emptyList()), pocty[0], pocty[1], skupina, hotova);
				builder.prevezmiNalezy(soubor, zobrazeneNalezy.get(soubor), false);
				hotovoNeboChyba(generace, soubor, pocty[0], pocty[1]);
				continue;
			}
			log.debug("Nacitam: " + file);
			final boolean cist = kCteni.contains(soubor);
			try {
				if (cist) {
					cteni.zkouseno.add(soubor);
					cteni.casyZmeny.put(soubor, CasyDatZdroju.casZmeny(soubor));
					registr.zacina(generace, soubor);
					ProgressModel.setSledovacPostupu(procent -> registr.postup(generace, soubor, procent));
				}
				if (cist && vCloudu.contains(soubor)) {
					throw cloud.stahni(soubor);
				}
				final ZabaleneZaznamy zaznamy = cist ? zaznamyKPrehrani(file) : null;
				final List<String> chyby;
				if (zaznamy != null) {
					cteni.prehrane.add(soubor);
					builder.prehraj(file, zaznamy, future);
					chyby = Collections.emptyList();
				} else {
					chyby = prectiSeZaznamy(file, builder, future, cist && cteni.pamatovat);
				}
				if (cist && !(future != null && future.isCancelled())) {
					final int[] pocty = builder.getPoctyCurrent();
					cteni.pocty.put(soubor, pocty);
					cteni.precteno.add(soubor);
					// Co se do chyby přečetlo, zůstane načtené; soubor se znovu zkusí, až se změní.
					if (chyby.isEmpty()) {
						chybyCteni.remove(soubor);
					} else {
						chybyCteni.put(soubor, String.join("; ", chyby));
						cteni.vadne.add(jmenoVLogu(soubor));
					}
					hotovoNeboChyba(generace, soubor, pocty[0], pocty[1]);
				}
			} catch (final DatabazeJinehoProgramu.Zamcena e) {
				if (!(e instanceof StahovaniZCloudu.JenVCloudu)) {
					registr.cekaNaZapis(generace, soubor);
				} else if (((StahovaniZCloudu.JenVCloudu) e).nestahujeSe) {
					registr.chyba(generace, soubor, StahovaniZCloudu.NESTAHUJE_SE);
				} else {
					registr.stahujeSe(generace, soubor);
				}
				log.info(e.getMessage());
				cteni.zamceneTed.add(soubor);
				if (e instanceof RozepsanySoubor.Rozepsany || e instanceof StahovaniZCloudu.JenVCloudu) {
					cteni.rozepsane.add(soubor);
				}
				if (zobrazene.contains(soubor)) {
					// Zamčená uprostřed čtení by měla v builderu část nových keší, ty se se starými míchat nesmí.
					if (kontext.equals(zobrazenyKontext) && !builder.maWaypointyZe(soubor)) {
						builder.prevezmi(file, zobrazeneWpty.getOrDefault(soubor, Collections.<Wpt> emptyList()),
								zobrazeneSouvislosti.getOrDefault(soubor, Collections.<OhlasenaSouvislost> emptyList()), zobrazeneInformace == null ? null : zobrazeneInformace.get(file));
						builder.prevezmiNalezy(soubor, zobrazeneNalezy.get(soubor), true);
						cteni.prevzateZamcene.add(soubor);
					} else {
						cteni.nelzePrevzit = true;
					}
				}
			} catch (final Exception e) {
				// znovu se zkusí, až se soubory změní; jinak by se chyba opakovala každých pár vteřin
				// Okno se neotevírá: chybu s důvodem ukáže přehled zdrojů a ikona zdroje ve stavovém řádku.
				FExceptionDumper.dump(e, EExceptionSeverity.CATCHE, "Problém při čtení souboru " + file);
				cteni.vadne.add(jmenoVLogu(soubor));
				final String popis = Nacitac0.popisChyby(e);
				if (cist && !(future != null && future.isCancelled())) {
					chybyCteni.put(soubor, popis);
				}
				registr.chyba(generace, soubor, popis);
			} finally {
				ProgressModel.setSledovacPostupu(null);
			}
		}
	}

	/** Záznamy nezměněného zdroje z paměti; null, když se má číst soubor. Zamčená databáze se čte, aby se zámek ohlásil. */
	private ZabaleneZaznamy zaznamyKPrehrani(final KeFile f) {
		final ZabaleneZaznamy zaznamy = zaznamyZdroju.get(f.getFile(), otisk(f.getFile()));
		return zaznamy == null || typ(f).jeDatabaze() && DatabazeJinehoProgramu.jeZamcena(f.getFile()) ? null : zaznamy;
	}

	/** Přečte zdroj a zapamatuje si jeho záznamy, když se přečetl celý, bez chyby a bez vygenerovaných jmen (ta platí jen pro jedno načtení). */
	private List<String> prectiSeZaznamy(final KeFile f, final KesoidImportBuilder builder, final Future<?> future, final boolean pamatovat) throws IOException {
		final File soubor = f.getFile();
		final ZaznamyZdroju.Sber sber = pamatovat ? zaznamyZdroju.sbirej(soubor, otisk(soubor)) : null;
		builder.setSberZaznamu(sber);
		final List<String> chyby;
		try {
			chyby = zpracujJedenFile(f, builder, future);
		} finally {
			builder.setSberZaznamu(null);
		}
		if (sber != null && chyby.isEmpty() && !(future != null && future.isCancelled()) && !builder.maBezejmenne(soubor)) {
			sber.hotovo();
		}
		return chyby;
	}

	/** Klíče zdroje, který se nepřečetl celý: co se z něj stihlo přečíst, a co se o něm ví z dřívějška. */
	private KliceZdroje kliceNeprecteneho(final File f, final Map<File, KliceZdroje> klice) {
		final SkupinyZdroju.ZnamyZdroj z = znameZdroje.get(f);
		return KliceZdroje.slouc(Arrays.asList(klice.getOrDefault(f, KliceZdroje.PRAZDNE), z == null ? KliceZdroje.PRAZDNE : z.klice));
	}

	/**
	 * Po přečtení: převzatá skupina, která sdílí klíč se čteným zdrojem, by dala jiný výsledek než plné načtení, a čtený zdroj, jehož čas dat vyšel jinak, než se čekalo, se četl
	 * ve špatném pořadí vůči zdrojům, se kterými se překrývá. Pak se běh opakuje se skupinou mezi čtenými a se správným pořadím.
	 */
	private boolean opakovat(final Cteni cteni, final Map<File, KliceZdroje> klice, final Map<File, Long> casyPoCteni, final Map<File, Long> poradi, final Set<SkupinyZdroju.Skupina> prevzate,
			final Set<File> kCteni, final Map<File, KeFile> poSouboru) {
		final Map<File, KliceZdroje> ctene = new HashMap<>();
		for (final File f : cteni.zkouseno) {
			ctene.put(f, cteni.precteno.contains(f) ? klice.getOrDefault(f, KliceZdroje.PRAZDNE) : kliceNeprecteneho(f, klice));
		}
		final List<File> soubory = new ArrayList<>(ctene.keySet());
		final List<SkupinyZdroju.Skupina> skupiny = new ArrayList<>(prevzate);
		final List<KliceZdroje> jednotky = new ArrayList<>();
		for (final File f : soubory) {
			jednotky.add(ctene.get(f));
		}
		for (final SkupinyZdroju.Skupina g : skupiny) {
			jednotky.add(g.klice);
		}
		final int[] komponenta = SkupinyZdroju.komponenty(jednotky);
		final Map<Integer, Integer> velikost = new HashMap<>();
		for (final int k : komponenta) {
			velikost.merge(k, 1, Integer::sum);
		}
		final Set<Integer> sCtenym = new HashSet<>();
		for (int i = 0; i < soubory.size(); i++) {
			sCtenym.add(komponenta[i]);
		}
		boolean opakovat = false;
		for (int i = 0; i < skupiny.size(); i++) {
			if (sCtenym.contains(komponenta[soubory.size() + i])) {
				zaznamenejRozpusteni(skupiny.get(i), ctene, poSouboru, "zjištěno po čtení");
				prevzate.remove(skupiny.get(i));
				kCteni.addAll(skupiny.get(i).otisky.keySet());
				opakovat = true;
			}
		}
		// Vadí jen jiné pořadí zdrojů, které se překrývají; čas dat sám o sobě výsledek nemění.
		final Map<Integer, List<File>> clenove = new HashMap<>();
		for (int i = 0; i < soubory.size(); i++) {
			if (velikost.get(komponenta[i]) > 1) {
				clenove.computeIfAbsent(komponenta[i], k -> new ArrayList<>()).add(soubory.get(i));
			}
		}
		final Map<File, Long> poCteni = new HashMap<>(poradi);
		poCteni.putAll(casyPoCteni);
		for (final List<File> c : clenove.values()) {
			if (!poradiPodle(c, poradi).equals(poradiPodle(c, poCteni))) {
				opakovat = true;
			}
		}
		return opakovat;
	}

	/** Soubory v pořadí čtení podle {@link #serazene}: od nejnovějších dat, při shodě podle cesty. */
	private static List<File> poradiPodle(final List<File> soubory, final Map<File, Long> casy) {
		final List<File> vysledek = new ArrayList<>(soubory);
		vysledek.sort(Comparator.<File, Long> comparing(f -> -casy.getOrDefault(f, 0L)).thenComparing(File::getPath));
		return vysledek;
	}

	/** Převzaté skupiny, které sdílejí klíč se zdrojem ke čtení, se přečtou s ním. */
	private void rozpustPrekryte(final Map<File, KliceZdroje> ctene, final Set<SkupinyZdroju.Skupina> prevzate, final Set<File> kCteni, final Map<File, KeFile> poSouboru) {
		if (ctene.isEmpty() || prevzate.isEmpty()) {
			return;
		}
		final List<KliceZdroje> jednotky = new ArrayList<>(ctene.values());
		final List<SkupinyZdroju.Skupina> skupiny = new ArrayList<>(prevzate);
		for (final SkupinyZdroju.Skupina g : skupiny) {
			jednotky.add(g.klice);
		}
		final int[] komponenta = SkupinyZdroju.komponenty(jednotky);
		final Set<Integer> sCtenym = new HashSet<>();
		for (int i = 0; i < ctene.size(); i++) {
			sCtenym.add(komponenta[i]);
		}
		for (int i = 0; i < skupiny.size(); i++) {
			if (sCtenym.contains(komponenta[ctene.size() + i])) {
				zaznamenejRozpusteni(skupiny.get(i), ctene, poSouboru, "zjištěno předem");
				prevzate.remove(skupiny.get(i));
				kCteni.addAll(skupiny.get(i).otisky.keySet());
			}
		}
	}

	/** Klíče databáze z jejích kódů, bez čtení ostatních údajů; null u GPX, zamčené nebo nečitelné. */
	private KliceZdroje klicePredem(final KeFile f) {
		final TypZdroje t = typ(f);
		final Class<? extends Nacitac0> trida = t == TypZdroje.GEOGET ? GeogetLoader.class : t == TypZdroje.GSAK ? GsakDbLoader.class : t == TypZdroje.OPENSAK ? OpensakDbLoader.class : null;
		if (trida == null || DatabazeJinehoProgramu.jeZamcena(f.getFile())) {
			return null;
		}
		for (final Nacitac0 n : nacitace) {
			if (n.getClass() == trida) {
				try {
					final Collection<String> jmena = n.jmenaPredem(f.getFile());
					if (jmena == null) {
						return null;
					}
					final KliceZdroje.Sberac s = new KliceZdroje.Sberac();
					for (final String jmeno : jmena) {
						s.pridej(KliceZdroje.klicJmena(jmeno));
					}
					return s.hotovo();
				} catch (final Exception e) {
					log.debug("Kódy zdroje {} předem nejdou zjistit: {}", f, e.toString());
					return null;
				}
			}
		}
		return null;
	}

	/** Počty souvislostí do záznamu o načtení, bez kódů; prázdné bez ohlášení. */
	static String popisSouvislosti(final SestaveniSouvislosti.Vysledek v) {
		if (v == null) {
			return "";
		}
		return ", souvislostí " + v.souvislosti().pocet() + (v.nevyresenych() == 0 ? "" : ", nevyřešených " + v.nevyresenych())
				+ (v.samaNaSebe() == 0 ? "" : ", samých na sebe " + v.samaNaSebe());
	}

	/** Do Diagnostiky (bez jmen souborů): kterou skupinu je třeba číst znovu a kvůli kterým zdrojům. */
	private void zaznamenejRozpusteni(final SkupinyZdroju.Skupina g, final Map<File, KliceZdroje> ctene, final Map<File, KeFile> poSouboru, final String kdy) {
		int wpt = 0;
		for (final int[] p : g.pocty.values()) {
			wpt += p[0];
		}
		final List<String> kvuli = new ArrayList<>();
		for (final Map.Entry<File, KliceZdroje> e : ctene.entrySet()) {
			final int spolecnych = e.getValue().spolecnych(g.klice);
			if (spolecnych > 0) {
				final KeFile kf = poSouboru.get(e.getKey());
				kvuli.add((kf == null ? "?" : typ(kf).getNazev()) + " " + spolecnych + " klíčů");
			}
		}
		final String zaznam = "Znovu se čte skupina " + g.otisky.size() + " zdrojů (" + wpt + " wpt), překryv: " + (kvuli.isEmpty() ? "přes jiný čtený zdroj" : String.join(", ", kvuli)) + ", " + kdy;
		posledniRozpusteni.add(zaznam);
		Diagnostika.zaznamenej(zaznam);
	}

	/** Záznamy o znovu čtených skupinách z posledního načtení (testy). */
	List<String> getPosledniRozpusteni() {
		return posledniRozpusteni;
	}

	/** Co ovlivňuje obsah načtených keší kromě souborů samotných. */
	private Object kontext(final Genom genom) {
		final GccomNick nick = kesoidModel.getGccomNick();
		final GsakParametryNacitani gsak = kesoidModel.getGsakParametryNacitani();
		final List<String> pluginy = new ArrayList<>();
		if (kesoidModel.getKesopidPluginManager() != null) {
			for (final Object p : kesoidModel.getKesopidPluginManager().getPlugins()) {
				pluginy.add(p.getClass().getName());
			}
		}
		return Arrays.asList(genom, nick == null ? null : nick.name, nick == null ? null : nick.id, gsak == null ? null : gsak.getCasNalezu(), pluginy);
	}

	/** Skupiny z minulého dokončeného načtení, jejichž členům se nic nezměnilo: zapnuté, stejný soubor, nezamčené, stejný kontext. */
	private Set<SkupinyZdroju.Skupina> platneSkupiny(final Map<File, KeFile> soubory, final Map<File, String> otiskyZapnutych, final Object kontext,
			final Set<File> vCloudu, final Set<File> docist) {
		final Set<SkupinyZdroju.Skupina> vysledek = new LinkedHashSet<>();
		for (final SkupinyZdroju.Skupina skupina : new LinkedHashSet<>(cacheSkupin.values())) {
			if (!skupina.kontext.equals(kontext)) {
				continue;
			}
			boolean beze = true;
			for (final Map.Entry<File, String> e : skupina.otisky.entrySet()) {
				final File clen = e.getKey();
				// Přečtený zdroj, který se mezitím uvolnil z disku do cloudu, platí dál; zkouška zámku by ho stáhla.
				// Databázi, kterou jiný program právě zamkl, je třeba zkusit číst, aby se zamčení ohlásilo a převzalo se z minula.
				if (!e.getValue().equals(otiskyZapnutych.get(clen)) || zamcene.contains(clen) || docist.contains(clen) || typ(soubory.get(clen)).jeDatabaze() && !vCloudu.contains(clen) && DatabazeJinehoProgramu.jeZamcena(clen)) {
					beze = false;
					break;
				}
			}
			if (beze) {
				vysledek.add(skupina);
			}
		}
		return vysledek;
	}

	/**
	 * Uloží z dokončeného načtení, co je o zdrojích známo, a skupiny vzájemně se ovlivňujících zdrojů pro příští navázání. Skupina se zdrojem nepřečteným celým (zámek,
	 * chyba) nebo s bezejmennými waypointy se neukládá.
	 */
	private void ulozCache(final Map<File, KeFile> poSouboru, final Cteni cteni, final Map<File, KliceZdroje> klice, final Map<File, Long> casyPoCteni, final Map<File, String> otisky,
			final Set<SkupinyZdroju.Skupina> prevzate, final Object kontext) {
		znameZdroje.keySet().retainAll(poSouboru.keySet());
		chybyCteni.keySet().retainAll(poSouboru.keySet());
		necitelneFotky.keySet().retainAll(poSouboru.keySet());
		fotkyVClouduZdroju.keySet().retainAll(poSouboru.keySet());
		for (final File f : cteni.precteno) {
			final KliceZdroje k = klice.getOrDefault(f, KliceZdroje.PRAZDNE);
			znameZdroje.put(f, new SkupinyZdroju.ZnamyZdroj(otisky.get(f), k));
			casyDat.put(f, new CasyDatZdroju.Polozka(k.otiskObsahu, casyPoCteni.get(f)));
		}
		final List<File> soubory = new ArrayList<>();
		final List<KliceZdroje> jednotky = new ArrayList<>();
		final Set<Integer> nepouzitelne = new HashSet<>();
		for (final File f : cteni.zkouseno) {
			soubory.add(f);
			jednotky.add(cteni.precteno.contains(f) ? klice.getOrDefault(f, KliceZdroje.PRAZDNE) : kliceNeprecteneho(f, klice));
		}
		for (final File f : cteni.prevzateZamcene) {
			if (!cteni.zkouseno.contains(f)) {
				soubory.add(f);
				jednotky.add(kliceNeprecteneho(f, klice));
			}
		}
		final int[] komponenta = SkupinyZdroju.komponenty(jednotky);
		for (int i = 0; i < soubory.size(); i++) {
			if (!cteni.precteno.contains(soubory.get(i)) || jednotky.get(i).bezejmenne) {
				nepouzitelne.add(komponenta[i]);
			}
		}
		final Map<Integer, List<File>> souboryKomponent = new HashMap<>();
		for (int i = 0; i < soubory.size(); i++) {
			souboryKomponent.computeIfAbsent(komponenta[i], k -> new ArrayList<>()).add(soubory.get(i));
		}
		final Set<File> prehratelne = new HashSet<>();
		for (final List<File> k : souboryKomponent.values()) {
			pridejPrehratelne(k, poSouboru, prehratelne);
		}
		for (final SkupinyZdroju.Skupina g : prevzate) {
			pridejPrehratelne(g.otisky.keySet(), poSouboru, prehratelne);
		}
		zaznamyZdroju.ponech(prehratelne::contains);
		final Map<Object, KesBag.Cast> casti = cteni.builder.getCastiSkupin();
		final Map<File, SkupinyZdroju.Skupina> nova = new HashMap<>();
		for (final SkupinyZdroju.Skupina g : prevzate) {
			for (final File clen : g.otisky.keySet()) {
				nova.put(clen, g);
			}
			if (casti.containsKey(g)) {
				g.cast = casti.get(g);
				g.poradiCasti = cteni.poradiCasti.get(g);
			}
		}
		final Map<Integer, List<Integer>> clenove = new HashMap<>();
		for (int i = 0; i < soubory.size(); i++) {
			if (!nepouzitelne.contains(komponenta[i])) {
				clenove.computeIfAbsent(komponenta[i], k -> new ArrayList<>()).add(i);
			}
		}
		for (final List<Integer> komp : clenove.values()) {
			final SkupinyZdroju.Skupina skupina = new SkupinyZdroju.Skupina(kontext);
			final List<KliceZdroje> kliceSkupiny = new ArrayList<>();
			for (final int i : komp) {
				final File f = soubory.get(i);
				skupina.otisky.put(f, otisky.get(f));
				skupina.wpty.put(f, cteni.builder.getWptyPodleZdroje().getOrDefault(f, Collections.<Wpt> emptyList()));
				skupina.pocty.put(f, cteni.pocty.get(f));
				final List<OhlasenaSouvislost> souvislosti = cteni.builder.getSouvislostiPodleZdroje().get(f);
				if (souvislosti != null) {
					skupina.souvislosti.put(f, List.copyOf(souvislosti));
				}
				kliceSkupiny.add(jednotky.get(i));
				nova.put(f, skupina);
			}
			skupina.klice = KliceZdroje.slouc(kliceSkupiny);
		}
		cacheSkupin = nova;
	}

	/** Záznamy se drží jen pro skupinu víc zdrojů, ve které je databáze: jiná se po změně databáze znovu neskládá. */
	private static void pridejPrehratelne(final Collection<File> skupina, final Map<File, KeFile> poSouboru, final Set<File> prehratelne) {
		if (skupina.size() > 1 && skupina.stream().anyMatch(f -> typ(poSouboru.get(f)).jeDatabaze())) {
			prehratelne.addAll(skupina);
		}
	}

	/** Zdroje, které se při posledním načtení opravdu četly; ostatní se převzaly z minulého načtení. */
	Set<File> getPosledniPrectene() {
		return posledniPrectene;
	}

	/** Kolikrát se při posledním načtení četl nějaký zdroj, včetně opakování běhu. */
	int getPosledniPocetCteni() {
		return posledniPocetCteni;
	}

	/** Když se od posledního načtení změnily jen fotky, počká se, až se {@link #KLID_FOTEK_MS} nic nezmění; kopírování celé karty by jinak načítalo po každé dávce. */
	private boolean odlozitKvuliFotkam(final List<KeFile> list, final Object kontext, final boolean hned) {
		final Map<File, String> zmenene = hned ? Collections.emptyMap() : jenZmeneneFotky(list, kontext);
		if (zmenene.isEmpty()) {
			cekajiciFotky = Collections.emptyMap();
			return false;
		}
		final long ted = hodiny.getAsLong();
		if (cekajiciFotky.isEmpty()) {
			prvniZmenaFotek = ted;
		}
		if (!zmenene.equals(cekajiciFotky)) {
			cekajiciFotky = zmenene;
			posledniZmenaFotek = ted;
		}
		final long nacteSe = Math.min(posledniZmenaFotek + KLID_FOTEK_MS, prvniZmenaFotek + NEJDELSI_ODKLAD_FOTEK_MS);
		if (ted < nacteSe) {
			// Podle složek: přehled zdrojů by u řádku fotky psal o změně databáze.
			registr.setZmeny(zmenene.keySet().stream().map(f -> Objects.requireNonNullElse(f.getParentFile(), f)).distinct().collect(Collectors.toMap(f -> f, f -> nacteSe)));
			odlozeno = true;
			return true;
		}
		cekajiciFotky = Collections.emptyMap();
		return false;
	}

	/** Nové, přepsané a smazané fotky s otiskem (smazané s prázdným), když se nic jiného nezměnilo; jinak prázdné. */
	private Map<File, String> jenZmeneneFotky(final List<KeFile> list, final Object kontext) {
		if (posledniSeznam == null || !kontext.equals(posledniKontext)) {
			return Collections.emptyMap();
		}
		// Jiné pořadí zdrojů fotek rozdělí fotky jinak i u zdroje bez fotek; zadal to uživatel, proto se nečeká.
		if (!zdrojeFotekVSeznamu(list).equals(zdrojeFotekVSeznamu(posledniSeznam))) {
			return Collections.emptyMap();
		}
		final Map<File, String> zmenene = new HashMap<>();
		final Set<File> chybejici = new HashSet<>();
		posledniSeznam.forEach(f -> chybejici.add(f.getFile()));
		final Set<File> zapnuteTed = zapnute(list);
		for (final KeFile f : list) {
			final File soubor = f.getFile();
			final boolean slozka = typ(f) == TypZdroje.FOTKY;
			if (slozka && posledniSeznam.stream().noneMatch(m -> m.equals(f) && m.root.def.equals(f.root.def))) {
				return Collections.emptyMap(); // uživatel právě zadal složku nebo přípony
			}
			final boolean fotka = slozka || NacitacImageMetadata.jeFotka(soubor);
			final boolean znamy = chybejici.remove(soubor);
			final String minule = posledniOtisky.get(soubor);
			if (znamy && zapnuteTed.contains(soubor) != (minule != null)) {
				return Collections.emptyMap();
			}
			final String otisk = fotka && !slozka ? f.getLastModified() + ":" + f.getVelikost() : otisk(soubor);
			if (znamy && (minule == null || minule.equals(otisk))) {
				continue;
			}
			if (!fotka) {
				return Collections.emptyMap();
			}
			zmenene.put(soubor, otisk);
		}
		for (final File f : chybejici) {
			if (!NacitacImageMetadata.jeFotka(f)) {
				return Collections.emptyMap();
			}
			zmenene.put(f, "");
		}
		return zmenene;
	}

	private List<Root.Def> zdrojeFotekVSeznamu(final List<KeFile> list) {
		return list.stream().filter(f -> typ(f) == TypZdroje.FOTKY).map(f -> f.root.def).toList();
	}

	/** Zobrazené databáze změněné od posledního načtení, když se nic jiného nezměnilo (ostatní zdroje, zapnutí, kontext); jinak null. */
	private List<KeFile> jenZmeneneDatabaze(final List<KeFile> list, final Object kontext) {
		final Set<File> zapnuteTed = zapnute(list);
		if (!zapnuteTed.equals(posledniOtisky.keySet()) || !kontext.equals(posledniKontext)) {
			return null;
		}
		final List<KeFile> zmenene = new ArrayList<>();
		for (final KeFile f : list) {
			final File soubor = f.getFile();
			if (!zapnuteTed.contains(soubor) || otisk(soubor).equals(posledniOtisky.get(soubor))) {
				continue;
			}
			if (!zobrazene.contains(soubor) || !typ(f).jeDatabaze() || zamcene.contains(soubor)) {
				return null;
			}
			zmenene.add(f);
		}
		return zmenene.isEmpty() ? null : zmenene;
	}

	/**
	 * Od posledního zápisu do některé změněné databáze ještě neuplynulo okno ({@link DatabazeJinehoProgramu.OknoZapisu}), nebo do ní jiný program právě zapisuje;
	 * načítání počká. S {@code hned} se nečeká.
	 */
	private boolean odlozitKvuliZapisu(final List<KeFile> zmenene, final boolean hned) {
		final long ted = hodiny.getAsLong();
		long nacteSe = 0;
		final Map<File, Long> zmeny = new HashMap<>();
		if (zmenene != null && !hned) {
			for (final KeFile f : zmenene) {
				final long kdy = nacteSeV(f.getFile(), ted);
				zmeny.put(f.getFile(), kdy);
				nacteSe = Math.max(nacteSe, kdy);
			}
		}
		if (ted < nacteSe) {
			registr.setZmeny(zmeny);
			odlozeno = true;
			return true;
		}
		prvniZapisSerie.clear();
		return false;
	}

	/** Kdy se změněná databáze načte; {@link Long#MAX_VALUE}, dokud do ní jiný program zapisuje. */
	private long nacteSeV(final File databaze, final long ted) {
		if (DatabazeJinehoProgramu.probihaZapis(databaze, ted)) {
			return Long.MAX_VALUE;
		}
		final long zapis = DatabazeJinehoProgramu.posledniZapis(databaze);
		// Čas v budoucnosti (jiné hodiny síťového disku) načítání nezdrží.
		if (zapis > ted) {
			return ted;
		}
		final long prvni = prvniZapisSerie.computeIfAbsent(databaze, k -> zapis);
		final long okno = zapis - prvni > DatabazeJinehoProgramu.OknoZapisu.dlouhaSerieMs ? DatabazeJinehoProgramu.OknoZapisu.poDlouheSeriiMs
				: DatabazeJinehoProgramu.OknoZapisu.zakladniMs;
		return zapis + okno;
	}

	/** Otisk zapnutého zdroje z posledního dokončeného načtení; null, když se ještě nenačetl, a u složky fotek, která má otisk obsahu, ne souboru. */
	String getPosledniOtisk(final File soubor) {
		return slozkaFotek(soubor) != null ? null : posledniOtisky.get(soubor);
	}

	/**
	 * Změnily se jen zapnuté zdroje; další načítání neprochází znovu disk. Dokud se fotky nezobrazily poprvé, načtou se nejdřív keše bez nich, aby změna nečekala
	 * na přečtení všech fotek.
	 */
	public void zmenaZapnuti() {
		bezSkenu.set(true);
		if (!fotkyZobrazene) {
			bezFotek.set(true);
		}
	}

	/** Načíst změněné databáze hned, bez čekání na konec okna po zápisu. */
	public void nactiHned() {
		nacistHned.set(true);
	}

	/**
	 * Přečte jen změněné databáze a porovná otisk načtených údajů s minulým; když se nezměnil (jiný program jen otevřel databázi), převezme nové otisky souborů a
	 * nic dalšího se nečte. Jinak, i při chybě nebo zámku, se načítá jako obvykle; přečtené záznamy se přitom přehrají z paměti.
	 *
	 * @param prectene
	 *            sem přidá databáze, jejichž záznamy už se nemusí číst znovu
	 */
	private boolean obsahBezeZmeny(final List<KeFile> zmenene, final Genom genom, final Future<?> future, final Set<File> prectene) {
		final Map<File, Long> kontrola = new HashMap<>();
		for (final KeFile f : zmenene) {
			kontrola.put(f.getFile(), StavZdroju.ZMENA_KONTROLA);
		}
		// Do skutečného čtení skupiny ukazuje změněná databáze kontrolu, ne „Načteno“.
		registr.setZmeny(kontrola);
		final Map<File, String> noveOtisky = new HashMap<>();
		for (final KeFile f : zmenene) {
			final File soubor = f.getFile();
			final SkupinyZdroju.ZnamyZdroj znamy = znameZdroje.get(soubor);
			if (znamy == null) {
				return false;
			}
			final String otiskPred = otisk(soubor);
			final KesoidImportBuilder builder = new KesoidImportBuilder(genom, kesoidModel.getGccomNick(), kesoidModel.getProgressModel(), kesoidModel.getKesopidPluginManager());
			builder.init();
			builder.setSledovaneZdroje(z -> true);
			try {
				if (!prectiSeZaznamy(f, builder, future, true).isEmpty() || future != null && future.isCancelled()) {
					return false;
				}
			} catch (final Exception e) {
				log.debug("Obsah {} se nepodařilo ověřit: {}", soubor, e.toString());
				return false;
			}
			if (zaznamyZdroju.soubory().contains(soubor)) {
				prectene.add(soubor);
			}
			final KliceZdroje klice = builder.getKliceZdroju().get(soubor);
			if (klice == null || klice.otiskObsahu != znamy.klice.otiskObsahu) {
				return false;
			}
			noveOtisky.put(soubor, otiskPred);
		}
		final Map<File, String> otisky = new HashMap<>(posledniOtisky);
		for (final Map.Entry<File, String> e : noveOtisky.entrySet()) {
			final File soubor = e.getKey();
			otisky.put(soubor, e.getValue());
			znameZdroje.put(soubor, new SkupinyZdroju.ZnamyZdroj(e.getValue(), znameZdroje.get(soubor).klice));
			final SkupinyZdroju.Skupina skupina = cacheSkupin.get(soubor);
			if (skupina != null && skupina.otisky.containsKey(soubor)) {
				skupina.otisky.put(soubor, e.getValue());
			}
			if (sledovane.containsKey(soubor)) {
				sledovane.put(soubor, e.getValue());
			}
			// Hint a výška se čtou až při zobrazení a do otisku nejdou.
			for (final Wpt wpt : zobrazeneWpty.getOrDefault(soubor, Collections.<Wpt> emptyList())) {
				wpt.getKesoid().zapomenDotazeneUdaje();
			}
		}
		zaznamyZdroju.ponech(f -> {
			final SkupinyZdroju.Skupina skupina = cacheSkupin.get(f);
			return !noveOtisky.containsKey(f) || skupina != null && skupina.otisky.size() > 1;
		});
		posledniOtisky = otisky;
		posledniPrectene = new HashSet<>(noveOtisky.keySet());
		posledniPocetCteni = noveOtisky.size();
		Diagnostika.zaznamenej("Změna databáze bez změny načítaných údajů, nic dalšího se nečte: " + jmena(noveOtisky.keySet()));
		return true;
	}

	/**
	 * Zdroj fotek má z posledního čtení nepřečtené fotky a po téhle chybě se ještě znovu nečetl. Krátký výpadek disku sken nepozná (soubory mají stejné jméno,
	 * velikost i čas), fotky se tak dočtou při další kontrole změn.
	 */
	private boolean docistFotky() {
		docitaneFotky.keySet().retainAll(chybyCteni.keySet());
		final Set<File> docist = new HashSet<>();
		for (final Map.Entry<File, String> e : chybyCteni.entrySet()) {
			if (slozkaFotek(e.getKey()) != null && !e.getValue().equals(docitaneFotky.put(e.getKey(), e.getValue()))) {
				docist.add(e.getKey());
				zkusitNecitelne.add(e.getKey());
			}
		}
		kDocteni = docist;
		return !docist.isEmpty();
	}

	/** Sledovaná databáze se od načtení změnila a jiný program ji už nedrží. */
	private boolean zmenilaSeSledovana() {
		final Set<File> naposledyNactene = new HashSet<>();
		if (posledniSeznam != null) {
			for (final KeFile f : posledniSeznam) {
				naposledyNactene.add(f.getFile());
			}
		}
		// Databáze, která už není ve zdrojích, se nesleduje; chybějící zůstává, až se vrátí.
		sledovane.keySet().removeIf(f -> !naposledyNactene.contains(f) && f.exists());
		for (final Map.Entry<File, String> e : sledovane.entrySet()) {
			// Chybějící databázi (odpojený disk) najde sken, až se vrátí, a sledování pokračuje.
			if (e.getKey().exists() && !zamcene.contains(e.getKey()) && !otisk(e.getKey()).equals(e.getValue()) && !DatabazeJinehoProgramu.jeZamcena(e.getKey())) {
				return true;
			}
		}
		return false;
	}

	private String otisk(final File zdroj) {
		final SlozkaFotek s = slozkaFotek(zdroj);
		return s != null ? s.otisk : DatabazeJinehoProgramu.otisk(zdroj);
	}

	/** Zdroje, které se právě načítají, aby šly v Přehledu zdrojů vypnout dřív, než se načtou. */
	private static InformaceOZdrojich predbezneZdroje(final List<KeFile> list) {
		final InformaceOZdrojich.Builder zdroje = InformaceOZdrojich.builder();
		for (final KeFile f : list) {
			zdroje.add(f, true);
		}
		return zdroje.done();
	}

	private static Set<File> databaze(final List<KeFile> list, final Root.Def def) {
		return list.stream().filter(f -> def.equals(f.root.def)).map(KeFile::getFile).collect(Collectors.toSet());
	}

	/**
	 * Aktivní složka GeoGetu, GSAKu nebo OpenSAKu bez databáze je skoro jistě špatně zadaná, uživatel by jinak jen koukal na prázdnou mapu. Do logu jednou za běh, důvod
	 * pro stav zdrojů při každém skenu.
	 */
	private Map<TypZdroje, String> ohlasPrazdneSlozky(final List<KeFile> list) {
		final Map<File, Object[]> slozky = new LinkedHashMap<>();
		if (geogetDir != null) {
			slozky.put(geogetDir, new Object[] { "GeoGetu", ".db3", TypZdroje.GEOGET });
		}
		if (gsakDir != null) {
			slozky.put(gsakDir, new Object[] { "GSAKu", ".db3", TypZdroje.GSAK });
		}
		if (opensakDir != null) {
			slozky.put(opensakDir, new Object[] { "OpenSAKu", ".db", TypZdroje.OPENSAK });
		}
		final List<File> slozkyZdrojuFotek = ZdrojeFotekVNastaveni.zapnuteSlozky(zdrojeFotek);
		for (final KeFile f : list) {
			slozky.remove(f.root.dir);
		}
		final Map<TypZdroje, String> problemy = new EnumMap<>(TypZdroje.class);
		final StringBuilder zprava = new StringBuilder();
		for (final Map.Entry<File, Object[]> e : slozky.entrySet()) {
			final String pripona = (String) e.getValue()[1];
			problemy.put((TypZdroje) e.getValue()[2], duvodPrazdneSlozky(e.getKey(), pripona));
			if (ohlasenePrazdne.add(e.getKey())) {
				zprava.append(popisPrazdneSlozky(e.getKey(), (String) e.getValue()[0], pripona)).append('\n');
			}
		}
		if (!slozkyZdrojuFotek.isEmpty() && slozkyFotek.stream().allMatch(s -> s.fotky.isEmpty()) && !jenKese) {
			final File slozka = slozkyZdrojuFotek.get(0);
			problemy.put(TypZdroje.FOTKY, jeCitelnaSlozka(slozka) ? "Ve složkách zdrojů nejsou žádné fotky, které by zdroje přijaly." : duvodPrazdneSlozky(slozka, ""));
		}
		if (zprava.length() > 0) {
			zprava.append("Zkontrolujte složky v Soubor > Umístění souborů.");
			ohlasovac.accept(zprava.toString());
		}
		return problemy;
	}

	/** Krátký důvod pro stav zdroje, bez cesty. */
	static String duvodPrazdneSlozky(final File slozka, final String pripona) {
		if (!slozka.exists()) {
			return "Složka není dostupná.";
		}
		if (!jeCitelnaSlozka(slozka)) {
			return "Složka není čitelná.";
		}
		return "Ve složce nejsou databáze " + pripona + ".";
	}

	static String popisPrazdneSlozky(final File slozka, final String program, final String pripona) {
		if (!slozka.exists()) {
			return "Datová složka " + program + " \"" + slozka + "\" neexistuje nebo není dostupná.";
		}
		if (!jeCitelnaSlozka(slozka)) {
			return "Datová složka " + program + " \"" + slozka + "\" není čitelná složka.";
		}
		return "V datové složce " + program + " \"" + slozka + "\" nejsou žádné databáze (" + pripona + ").";
	}

	/** Zdroj s chybou z posledního čtení zůstane chybný, i když se tentokrát jen převzal. */
	private void hotovoNeboChyba(final int generace, final File soubor, final int celkem, final int brano) {
		final String chyba = chybyCteni.get(soubor);
		final List<File> vCloudu = fotkyVClouduZdroju.getOrDefault(soubor, List.of());
		if (chyba != null) {
			registr.chybaPoNacteni(generace, soubor, celkem, brano, vCloudu.isEmpty() ? chyba : chyba + "; " + popisFotekVCloudu(vCloudu.size()), vCloudu);
		} else if (!vCloudu.isEmpty()) {
			registr.castJenVCloudu(generace, soubor, celkem, brano, popisFotekVCloudu(vCloudu.size()), vCloudu);
		} else {
			registr.hotovo(generace, soubor, celkem, brano);
		}
	}

	private Set<File> zapnute(final List<KeFile> seznam) {
		final Set<File> vysledek = new HashSet<>();
		for (final KeFile f : seznam) {
			if (kesoidModel.maSeNacist(f.getFile())) {
				vysledek.add(f.getFile());
			}
		}
		return vysledek;
	}

	/** Zapnuté zdroje, které jiný program nedrží a které se od posledního načtení změnily. */
	private List<KeFile> zmeneneNezamcene(final List<KeFile> list) {
		final List<KeFile> vysledek = new ArrayList<>();
		for (final KeFile f : bezZamcenych(list)) {
			final String minule = posledniOtisky.get(f.getFile());
			if (minule != null && !otisk(f.getFile()).equals(minule)) {
				vysledek.add(f);
			}
		}
		return vysledek;
	}

	private List<KeFile> bezZamcenych(final List<KeFile> seznam) {
		if (seznam == null) {
			return null;
		}
		final List<KeFile> vysledek = new ArrayList<>();
		for (final KeFile f : seznam) {
			if (!zamcene.contains(f.getFile())) {
				vysledek.add(f);
			}
		}
		Collections.sort(vysledek, Comparator.comparing(f -> f.getFile().getPath()));
		return vysledek;
	}

	/** Jméno souboru zdroje pro log; zdroj fotek na kořeni disku ({@code H:\}) jméno nemá, proto celá cesta. */
	static String jmenoVLogu(final File soubor) {
		return soubor.getName().isEmpty() ? soubor.getPath() : soubor.getName();
	}

	private static List<String> jmena(final Set<File> soubory) {
		final List<String> vysledek = new ArrayList<>();
		for (final File f : soubory) {
			vysledek.add(DatabazeJinehoProgramu.jmeno(f));
		}
		Collections.sort(vysledek);
		return vysledek;
	}

	public static boolean jeCitelnaSlozka(final File slozka) {
		return slozka.isDirectory() && slozka.list() != null;
	}

	/** Počet souborů podle přípony, bez cest (hlášení je veřejné). */
	private static String popisSouboru(final List<KeFile> soubory) {
		final Map<String, Integer> podlePripony = new TreeMap<>();
		for (final KeFile f : soubory) {
			if (typ(f) == TypZdroje.FOTKY) {
				podlePripony.merge("složka fotek", 1, Integer::sum);
				continue;
			}
			final String jmeno = f.getFile().getName().toLowerCase(Locale.ROOT);
			podlePripony.merge(jmeno.contains(".") ? jmeno.substring(jmeno.lastIndexOf('.') + 1) : "bez přípony", 1, Integer::sum);
		}
		return soubory.size() + " souborů " + podlePripony;
	}

	// TODO Proč jsou tu ty File parametry, když máme k dispozici kesoidModel, odkud se jejich hodnoty vždy berou? [2016-04-09, Bohusz]
	public void setRootDirs(final boolean prenacti, final File kesDir, final File geogetDir, final File gsakDir, final Set<File> vynechane) {
		setRootDirs(prenacti, kesDir, geogetDir, gsakDir, null, vynechane);
	}

	public void setRootDirs(final boolean prenacti, final File kesDir, final File geogetDir, final File gsakDir, final File opensakDir, final Set<File> vynechane) {
		setRootDirs(prenacti, kesDir, geogetDir, gsakDir, opensakDir, null, vynechane);
	}

	public void setRootDirs(final boolean prenacti, final File kesDir, final File geogetDir, final File gsakDir, final File opensakDir, final File znamkyDir,
			final Set<File> vynechane) {
		setRootDirs(prenacti, kesDir, geogetDir, gsakDir, opensakDir, znamkyDir, null, PriponyFotek.VYCHOZI, vynechane);
	}

	/**
	 * @param znamkyDir
	 *            složka staženého feedu turistických známek, null bez známek
	 * @param fotkyDir
	 *            složka zdroje Fotky, null bez něj
	 */
	public void setRootDirs(final boolean prenacti, final File kesDir, final File geogetDir, final File gsakDir, final File opensakDir, final File znamkyDir,
			final File fotkyDir, final Set<String> priponyFotek, final Set<File> vynechane) {
		final List<ZdrojFotek> zdroje = fotkyDir == null ? List.of()
				: List.of(new ZdrojFotek("f1", "", new Filex(fotkyDir, false, true), priponyFotek, "", "", List.of(), true, null));
		setRootDirs(prenacti, kesDir, geogetDir, gsakDir, opensakDir, znamkyDir, zdroje, vynechane);
	}

	/**
	 * @param znamkyDir
	 *            složka staženého feedu turistických známek, null bez známek
	 * @param zdroje
	 *            zdroje fotek v pořadí; skenuje se každá složka zapnutých zdrojů jednou
	 */
	public void setRootDirs(final boolean prenacti, final File kesDir, final File geogetDir, final File gsakDir, final File opensakDir, final File znamkyDir,
			final List<ZdrojFotek> zdroje, final Set<File> vynechane) {
		this.geogetDir = geogetDir;
		this.gsakDir = gsakDir;
		this.opensakDir = opensakDir;
		final List<Root> roots = new ArrayList<>();
		if (kesDir != null) {
			roots.add(new Root(kesDir, FILE_NAME_REGEX_GEOKUK_DIR, vynechane));
		}
		if (geogetDir != null) {
			roots.add(new Root(geogetDir, FILE_NAME_REGEX_GEOGET_DIR));
		}
		if (gsakDir != null) {
			roots.add(new Root(gsakDir, GSAK_ROOTDIR_DEF));
		}
		if (opensakDir != null) {
			roots.add(new Root(opensakDir, OPENSAK_ROOTDIR_DEF));
		}
		if (znamkyDir != null) {
			roots.add(new Root(znamkyDir, ZNAMKY_ROOTDIR_DEF));
		}
		final Map<File, List<ZdrojFotek>> poSlozkach = new LinkedHashMap<>();
		final List<ZdrojFotek> platne = new ArrayList<>();
		final List<ZdrojFotek> neplatne = zdroje.stream().filter(z -> !z.maPlatnouCestu()).toList();
		if (!neplatne.equals(ohlaseneNeplatne)) {
			neplatne.forEach(z -> ohlasovac.accept("Zdroj fotek " + z.id() + " má neplatnou cestu složky v nastavení, nenačte se: " + z.koren() + " " + z.vynechaneSlozky()));
			ohlaseneNeplatne = neplatne;
		}
		for (final ZdrojFotek z : zdroje) {
			if (neplatne.contains(z)) {
				continue;
			}
			platne.add(z);
			if (z.jeZapnuty()) {
				poSlozkach.computeIfAbsent(z.koren(), k -> new ArrayList<>()).add(z);
			}
		}
		poSlozkach.forEach((slozka, zdrojeSlozky) -> roots.add(new Root(slozka, new SlozkaFotek.Def(slozka, zdrojeSlozky))));
		final List<File> skenovane = new ArrayList<>(poSlozkach.keySet());
		if (kesDir != null) {
			skenovane.add(kesDir);
		}
		oblastUklidu = OblastUklidu.z(skenovane, platne.stream().filter(z -> !z.jeZapnuty()).map(ZdrojFotek::koren).toList());
		final boolean zmena = prenacti || !roots.equals(koreny) || !platne.equals(zdrojeFotek);
		final Set<File> drivejsi = identityZdrojuFotek();
		final boolean zaBehu = korenyNastaveny;
		korenyNastaveny = true;
		zdrojeFotek = List.copyOf(platne);
		// Zdroj přidaný za běhu bez záznamu se čte dlouho; keše a ostatní zdroje se nejdřív načtou bez něj (noveZdrojeFotek).
		if (zaBehu && !drivejsi.containsAll(identityZdrojuFotek())) {
			bezNovychFotek.set(true);
		}
		koreny = List.copyOf(roots);
		ds.seRootDirs(prenacti, roots.toArray(new Root[roots.size()]));
		if (zmena) {
			verzeKorenu.incrementAndGet();
		}
	}

	/** Cizí soubor s naší příponou jen přeskočíme, není to chyba uživatele. Databázi, kterou nejde přečíst, ale ohlásíme. */
	private boolean umiNacist(final Nacitac0 nacitac, final File file) {
		try {
			return nacitac.umiNacist(file);
		} catch (final Exception e) {
			if (DatabazeJinehoProgramu.jeZamcena(e)) {
				throw new DatabazeJinehoProgramu.Zamcena(file, e);
			}
			final String popis = DatabazeJinehoProgramu.popisChyby(file, e);
			if (popis != null) {
				throw new RuntimeException(popis, e);
			}
			log.warn("Soubor {} nelze rozpoznat, přeskakuji: {}", file, e.toString());
			return false;
		}
	}

	/** Zip, který se ještě kopíruje, nejde otevřít; načte se, až se dopíše, stejně jako ostatní rozepsané soubory. */
	private static ZipFile otevriZip(final File file) throws IOException {
		try {
			return new ZipFile(file);
		} catch (final IOException e) {
			// Zip z Windows bez příznaku UTF-8 má jména v cp852.
			try {
				return new ZipFile(file, Charset.forName("IBM852"));
			} catch (final IOException e852) {
				e.addSuppressed(e852);
			}
			if (Nacitac0.jeDrzenyJinymProgramem(e, file)) {
				throw new DatabazeJinehoProgramu.Zamcena(file, e);
			}
			if (RozepsanySoubor.jeRozepsany(file)) {
				throw new RozepsanySoubor.Rozepsany(file, e);
			}
			throw e;
		}
	}

	/** Databáze, kterou drží jiný program bez sdílení, se načte, až ji pustí, stejně jako zamčená. */
	private boolean jeZip(final KeFile kefile) {
		final File file = kefile.getFile();
		try {
			return isZipFile(file);
		} catch (final UncheckedIOException e) {
			if (typ(kefile).jeDatabaze() && kesoidModel.maSeNacist(kefile) && DatabazeJinehoProgramu.drziJinyProces(file)) {
				throw new DatabazeJinehoProgramu.Zamcena(file, e);
			}
			throw e;
		}
	}

	/** @return popisy chyb ze souborů a položek zipu, které se nepřečetly celé; prázdný, když se přečetlo vše */
	private List<String> zpracujJedenFile(final KeFile kefile, final KesoidImportBuilder builder, final Future<?> future) throws IOException {
		if (typ(kefile) == TypZdroje.FOTKY) {
			return zpracujSlozkuFotek(kefile, builder, future);
		}
		final List<String> chyby = new ArrayList<>();
		final File file = kefile.getFile();
		if (kesoidModel.maSeNacist(kefile) && jeZip(kefile)) {
			try (ZipFile zipFile = otevriZip(file)) {
				Nacitac0.prectenCely(file);
				final boolean nacitat = kesoidModel.maSeNacist(kefile);
				for (final Enumeration<? extends ZipEntry> en = zipFile.entries(); en.hasMoreElements();) {
					final ZipEntry entry = en.nextElement();
					for (final Nacitac0 nacitac : nacitace) {
						builder.setCurrentlyLoading(kefile, nacitat);
						if (nacitat && nacitac.umiNacist(entry)) {
							Nacitac0.setPopisPrubehu(popisPrubehu(kefile, entry));
							try {
								pridej(chyby, nacitac.nactiBezVyjimky(zipFile, entry, builder, future, kesoidModel.getProgressModel()));
							} finally {
								Nacitac0.setPopisPrubehu(null);
							}
						}
					}
				}
			}
		} else {
			for (final Nacitac0 nacitac : nacitace) {
				final boolean nacitat = kesoidModel.maSeNacist(kefile);
				builder.setCurrentlyLoading(kefile, nacitat);
				if (nacitat && umiNacist(nacitac, file)) {
					Nacitac0.setPopisPrubehu(popisPrubehu(kefile, null));
					try {
						pridej(chyby, nacitac.nactiBezVyjimky(file, builder, future, kesoidModel.getProgressModel()));
					} finally {
						Nacitac0.setPopisPrubehu(null);
					}
				}
			}
		}
		return chyby;
	}

	/** Jak často se v přehledu zdrojů obnoví počet přečtených fotek; po každé fotce by se přehled překresloval tisíckrát. */
	static final long OHLASENI_POCTU_FOTEK_MS = 250;

	private static Set<File> fotkyVIndexu(final SlozkaFotek slozka, final NacitacImageMetadata nacitac) {
		final Set<File> vysledek = new HashSet<>();
		for (final File f : slozka.fotky) {
			if (nacitac.jeVIndexu(slozka.klic(f))) {
				vysledek.add(f);
			}
		}
		return vysledek;
	}

	/** Kolik jmen fotek, které nejde přečíst, se vypíše do stavu zdroje. */
	private static final int VYPSAT_FOTEK = 5;

	/** Důvod u fotky v neznámém formátu v popisu nepřečtených fotek. */
	static final String NEZNAMY_FORMAT = "neznámý formát";

	/**
	 * Fotka, kterou se nepodařilo přečíst, ve stavu ze skenu.
	 *
	 * @param duvod
	 *            krátký důvod do popisu nepřečtených fotek, null bez něj
	 */
	record NecitelnaFotka(IndexFotek.Klic klic, String duvod) {
		String popis(final File fotka) {
			return duvod == null ? fotka.getName() : fotka.getName() + " (" + duvod + ")";
		}
	}

	private List<String> zpracujSlozkuFotek(final KeFile kefile, final KesoidImportBuilder builder, final Future<?> future) {
		final boolean nacitat = kesoidModel.maSeNacist(kefile);
		builder.setCurrentlyLoading(kefile, nacitat);
		final SlozkaFotek slozka = slozkaFotek(kefile.getFile());
		if (!nacitat || slozka == null) {
			return Collections.emptyList();
		}
		final NacitacImageMetadata nacitac = nacitacFotek();
		// Zdroj, který se čte poprvé, ukazuje počet přečtených fotek; procento by po přerušení začalo od nuly, i když fotky přečtené předtím jsou v indexu.
		final Set<File> vIndexu = casyDat.get(kefile.getFile()) == null ? fotkyVIndexu(slozka, nacitac) : null;
		int precteno = vIndexu == null ? 0 : vIndexu.size();
		long ohlaseno = hodiny.getAsLong();
		if (vIndexu != null) {
			registr.postupFotek(generaceCteni, kefile.getFile(), precteno, slozka.fotky.size());
		}
		final List<String> neprectene = new ArrayList<>();
		final boolean zkusitZnovu = zkusitNecitelne.remove(kefile.getFile());
		final Map<File, NecitelnaFotka> drive = necitelneFotky.getOrDefault(kefile.getFile(), Map.of());
		final Map<File, NecitelnaFotka> necitelne = new HashMap<>();
		// Nečitelná fotka bez klíče ze skenu se nepamatuje, hlásí se vždy.
		boolean bezKlice = false;
		final List<File> vCloudu = new ArrayList<>();
		final Set<File> jenVCloudu = fotkyJenVCloudu;
		final String popis = popisPrubehu(slozka);
		final Progressor prubeh = kesoidModel.getProgressModel().start(slozka.fotky.size(), popis, slozka.koren().getPath());
		// Postup zdroje je počet fotek, čtení jedné velké fotky ho nesmí přepsat.
		ProgressModel.setSledovacPostupu(null);
		Nacitac0.setPopisPrubehu(popis);
		// Při výpadku disku selžou tisíce fotek; do logu a do informací pro hlášení chyby jde jeden souhrn.
		final List<Throwable> chybyFotek = new ArrayList<>();
		Nacitac0.sbirejChyby(chybyFotek);
		try {
			for (final File fotka : slozka.fotky) {
				if (future != null && future.isCancelled()) {
					break;
				}
				if (jenVCloudu.contains(fotka)) {
					vCloudu.add(fotka);
					prubeh.incProgress();
					continue;
				}
				final IndexFotek.Klic klic = slozka.klic(fotka);
				final NecitelnaFotka znama = drive.get(fotka);
				if (!zkusitZnovu && znama != null && znama.klic().equals(klic)) {
					necitelne.put(fotka, znama);
					neprectene.add(znama.popis(fotka));
				} else {
					try {
						final int chybDrive = chybyFotek.size();
						// Bez modelu průběhu: fotka nezakládá vlastní pruh vedle pruhu zdroje.
						final String chyba = nacitac.nactiBezVyjimky(fotka, builder, future, null);
						if (chyba != null) {
							final boolean neznamyFormat = chybyFotek.size() > chybDrive && NacitacImageMetadata.NeznamyFormat.je(chybyFotek.get(chybyFotek.size() - 1));
							final NecitelnaFotka nova = new NecitelnaFotka(klic, neznamyFormat ? NEZNAMY_FORMAT : null);
							if (klic != null) {
								necitelne.put(fotka, nova);
							} else {
								bezKlice = true;
							}
							neprectene.add(nova.popis(fotka));
							if (!nova.equals(znama)) {
								log.info("Fotku {} nejde přečíst: {}", fotka, chyba);
							}
						}
					} catch (final DatabazeJinehoProgramu.Zamcena e) {
						// Dopsaná fotka změní otisk složky a složka se načte znovu; ostatní fotky na ni nečekají.
						log.info(e.getMessage());
						neprectene.add(fotka.getName());
					}
				}
				if (vIndexu != null && !vIndexu.contains(fotka)) {
					precteno++;
					final long ted = hodiny.getAsLong();
					if (ted - ohlaseno >= OHLASENI_POCTU_FOTEK_MS) {
						ohlaseno = ted;
						registr.postupFotek(generaceCteni, kefile.getFile(), precteno, slozka.fotky.size());
					}
				}
				prubeh.incProgress();
			}
		} finally {
			Nacitac0.sbirejChyby(null);
			Nacitac0.setPopisPrubehu(null);
			prubeh.finish();
		}
		if (!(future != null && future.isCancelled())) {
			// Nečitelné fotky se do logu hlásí, jen když se jejich seznam změnil.
			if (!chybyFotek.isEmpty() && (bezKlice || !necitelne.equals(drive))) {
				final String okolnost = "Zdroj fotek " + slozka.koren() + ": " + popisNeprectenych(neprectene) + ", ostatní fotky se načtou";
				final Optional<Throwable> sZasobnikem = chybyFotek.stream().filter(t -> !NacitacImageMetadata.NeznamyFormat.je(t)).findFirst();
				if (sZasobnikem.isPresent()) {
					FExceptionDumper.dump(sZasobnikem.get(), EExceptionSeverity.CATCHE, okolnost);
				} else {
					log.warn(okolnost);
				}
			}
			if (necitelne.isEmpty()) {
				necitelneFotky.remove(kefile.getFile());
			} else {
				necitelneFotky.put(kefile.getFile(), necitelne);
			}
		}
		if (vCloudu.isEmpty()) {
			fotkyVClouduZdroju.remove(kefile.getFile());
		} else {
			fotkyVClouduZdroju.put(kefile.getFile(), List.copyOf(vCloudu));
		}
		return neprectene.isEmpty() ? Collections.emptyList() : Collections.singletonList(popisNeprectenych(neprectene));
	}

	static String popisFotekVCloudu(final int pocet) {
		return "Fotky jen v cloudu: " + pocet + ". Nestahují se, načtou se při dalším čtení zdroje, až budou na disku";
	}

	static String popisNeprectenych(final List<String> fotky) {
		return "Nepřečtené fotky (" + fotky.size() + "): " + fotky.stream().limit(VYPSAT_FOTEK).collect(Collectors.joining(", ")) + (fotky.size() > VYPSAT_FOTEK ? "…" : "");
	}

	private static void pridej(final List<String> chyby, final String chyba) {
		if (chyba != null && !chyby.contains(chyba)) {
			chyby.add(chyba);
		}
	}
}
