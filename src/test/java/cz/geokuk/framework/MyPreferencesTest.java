package cz.geokuk.framework;

import static com.google.common.truth.Truth.assertThat;
import static org.junit.Assert.assertThrows;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Point;
import java.io.File;
import java.util.*;
import java.util.prefs.AbstractPreferences;
import java.util.prefs.BackingStoreException;

import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.JUnit4;

import com.google.common.base.Strings;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableSet;

import cz.geokuk.core.coordinates.Mou;
import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.kesoid.genetika.QualAlelaNames;
import cz.geokuk.plugins.kesoid.mapicon.ASada;
import cz.geokuk.util.file.Filex;

/**
 * Unit tests for {@link MyPreferences}.
 *
 * TODO : add more tests
 */
@RunWith(JUnit4.class)
public class MyPreferencesTest {

	class MockPreferences extends AbstractPreferences {

		private final Map<String, String> storage = new HashMap<>();

		protected MockPreferences(final AbstractPreferences parent, final String name) {
			super(parent, name);
		}

		@Override
		protected void flushSpi() throws BackingStoreException {

		}

		@Override
		protected String getSpi(final String key) {
			return storage.get(key);
		}

		@Override
		protected String[] childrenNamesSpi() throws BackingStoreException {
			return new String[0];
		}

		@Override
		protected AbstractPreferences childSpi(final String name) {
			return null;
		}

		@Override
		protected String[] keysSpi() throws BackingStoreException {
			return new String[0];
		}

		@Override
		protected void putSpi(final String key, final String value) {
			storage.put(key, value);
		}

		@Override
		protected void removeNodeSpi() throws BackingStoreException {

		}

		@Override
		protected void removeSpi(final String key) {
			storage.remove(key);
		}

		@Override
		protected void syncSpi() throws BackingStoreException {

		}
	}

	private MyPreferences preferences;

	@Before
	public void setUp() {
		preferences = new MyPreferences(new MockPreferences(null, ""));
	}

	@Test
	public void cestaVeSlozceProgramuPreziePresun() {
		final File stary = new File("/tmp/stary/GeoKuk").getAbsoluteFile();
		final File novy = new File("/tmp/novy/GeoKuk").getAbsoluteFile();
		final String ulozeno = MyPreferences.cestaDoNastaveni(new File(stary, "data/gpx"), stary);
		assertThat(ulozeno).isEqualTo("${GeoKuk}/data/gpx");
		assertThat(MyPreferences.cestaZNastaveni(ulozeno, novy)).isEqualTo(new File(novy, "data/gpx"));
	}

	/** Značku složky GeoKuk jde napsat i se zpětným lomítkem jako ve Windows. */
	@Test
	public void znackaSeZpetnymLomitkem() {
		final File koren = new File("/tmp/GeoKuk").getAbsoluteFile();
		assertThat(MyPreferences.cestaZNastaveni("${GeoKuk}\\data\\gpx", koren).getAbsoluteFile().toPath().normalize().startsWith(koren.toPath())).isTrue();
		assertThat(MyPreferences.cestaZNastaveni("${GeoKuk}/data/gpx", koren)).isEqualTo(new File(koren, "data/gpx"));
	}

	@Test
	public void cestaMimoSlozkuProgramuZustaneAbsolutni() {
		final File koren = new File("/tmp/GeoKuk").getAbsoluteFile();
		final File venku = new File("/tmp/geoget/data").getAbsoluteFile();
		assertThat(MyPreferences.cestaDoNastaveni(venku, koren)).isEqualTo(venku.getPath());
		assertThat(MyPreferences.cestaDoNastaveni(new File("/tmp/GeoKuk2/data").getAbsoluteFile(), koren)).isEqualTo(new File("/tmp/GeoKuk2/data").getAbsolutePath());
		assertThat(MyPreferences.cestaDoNastaveni(new File("data/relativni"), koren)).isEqualTo(new File("data/relativni").getPath());
		assertThat(MyPreferences.cestaZNastaveni(venku.getPath(), koren)).isEqualTo(venku);
	}

	@Test
	public void souboryVeSlozceProgramuSeUkladajiRelativne() {
		final File soubor = new File(cz.geokuk.core.program.FConst.KOREN, "data/gpx/a.gpx");
		preferences.putFile("f", soubor);
		assertThat(preferences.get("f", null)).isEqualTo("${GeoKuk}/data/gpx/a.gpx");
		assertThat(preferences.getFile("f", null)).isEqualTo(new File(cz.geokuk.core.program.FConst.KOREN.getAbsoluteFile(), "data/gpx/a.gpx"));
		preferences.putFileCollection("c", Collections.singleton(soubor));
		assertThat(preferences.get("c", null)).contains("${GeoKuk}/data/gpx/a.gpx");
		assertThat((Iterable<File>) preferences.getFileCollection("c", null)).containsExactly(new File(cz.geokuk.core.program.FConst.KOREN.getAbsoluteFile(), "data/gpx/a.gpx"));
	}

	/** Relativní cesta zadaná v Umístění souborů se uloží tak, aby po dalším startu mířila na stejné místo. */
	@Test
	public void relativniCestaSeUloziPrenosne() {
		final Filex zadana = new Filex(new File("data/gpx"), false, true);
		preferences.putFilex("kesDir", zadana);
		assertThat(preferences.get("kesDir", null)).isEqualTo("${GeoKuk}/data/gpx");
		assertThat(preferences.getFilex("kesDir", null).getEffectiveFile()).isEqualTo(zadana.getEffectiveFile());
	}

	@Test
	public void vychoziCestaSeNemeni() {
		final Filex vychozi = new Filex(new File("data/gpx"), false, true);
		assertThat(preferences.getFilex("kesDir", vychozi)).isEqualTo(vychozi);
	}

	@Test
	public void test_longStringStorage() {
		final String storingString = Strings.repeat("FOOBAR@;", 3000);
		preferences.put("@jhka", storingString);
		assertThat(preferences.get("@jhka", null)).isEqualTo(storingString);
	}

	@Test
	public void kratkaHodnotaPoDlouheNemaPrilepky() {
		preferences.put("klic", Strings.repeat("x", 20000));
		preferences.put("klic", "kratka");
		assertThat(preferences.get("klic", null)).isEqualTo("kratka");
	}

	@Test
	public void kratsiDlouhaHodnotaPoDelsi() {
		preferences.put("klic", Strings.repeat("x", 30000));
		final String kratsi = Strings.repeat("y", 10000);
		preferences.put("klic", kratsi);
		assertThat(preferences.get("klic", null)).isEqualTo(kratsi);
	}

	@Test
	public void odstraneniDlouheHodnoty() {
		preferences.put("klic", Strings.repeat("x", 20000));
		preferences.remove("klic");
		assertThat(preferences.get("klic", "vychozi")).isEqualTo("vychozi");
		preferences.put("klic", "nova");
		assertThat(preferences.get("klic", null)).isEqualTo("nova");
	}

	@Test
	public void nullHodnota() {
		preferences.put("klic", null);
		assertThat(preferences.get("klic", "vychozi")).isNull();
	}

	@Test(expected = IllegalArgumentException.class)
	public void vyhrazenyKlic() {
		preferences.put("klic;cont0", "x");
	}

	@Test
	public void seznamSeZnakyOddelovace() {
		final List<String> toStore = ImmutableList.of("a;b", "c\\d", ";", "\\", "");
		preferences.putStringList("seznam", toStore);
		assertThat(preferences.getStringList("seznam", null)).isEqualTo(toStore);
	}

	@Test
	public void nesmyslneHodnotySeNahradiVychozimi() {
		final Mou vychoziMou = new Mou(1, 2);
		preferences.put("mou", "123");
		assertThat(preferences.getMou("mou", vychoziMou)).isEqualTo(vychoziMou);
		preferences.put("mou", "abc,def");
		assertThat(preferences.getMou("mou", vychoziMou)).isEqualTo(vychoziMou);

		final Point vychoziBod = new Point(3, 4);
		preferences.put("bod", "5");
		assertThat(preferences.getPoint("bod", vychoziBod)).isEqualTo(vychoziBod);

		final Dimension vychoziRozmer = new Dimension(800, 600);
		preferences.put("rozmer", "prazdno");
		assertThat(preferences.getDimension("rozmer", vychoziRozmer)).isEqualTo(vychoziRozmer);

		final Wgs vychoziWgs = new Wgs(50, 14);
		preferences.put("wgs", "50.1");
		assertThat(preferences.getWgs("wgs", vychoziWgs)).isEqualTo(vychoziWgs);
		preferences.put("wgs", "NaN,NaN");
		assertThat(preferences.getWgs("wgs", vychoziWgs)).isEqualTo(vychoziWgs);
	}

	@Test
	public void test_putAtom() {
		final Atom toStore = Atom.valueOf(ASada.class, "Standard");
		preferences.putAtom("jhka", toStore);
		assertThat(preferences.getAtom("jhka", null, ASada.class)).isEqualTo(toStore);
	}

	@Test
	public void test_putFile() {
		final File toStore = new File("/tmp/foobar");
		preferences.putFile("jhka", toStore);
		assertThat(preferences.getFile("jhka", null)).isEqualTo(toStore);
	}

	@Test
	public void test_putStringList() {
		final List<String> toStore = ImmutableList.of("qwert", "asdfgh", "yxcvb", "12345", "@{}^<");
		preferences.putStringList("jhka", toStore);
		assertThat(preferences.getStringList("jhka", null)).isEqualTo(toStore);
	}

	@Test
	public void test_putStringSet() {
		final Set<String> toStore = ImmutableSet.of("12345", "qwert", "asdfgh", "yxcvb", "@{}^<");
		preferences.putStringSet("jhka", toStore);
		assertThat((Iterable<String>) preferences.getStringSet("jhka", null)).isEqualTo(toStore);
	}

	@Test
	public void test_shortStringStorage() {
		preferences.put("@jhka", "FOOBAR@;\"");
		assertThat(preferences.get("@jhka", null)).isEqualTo("FOOBAR@;\"");
	}

	public enum Smer { SEVER, JIH, VYCHOD }

	@Preferenceble
	public static class Struktura {
		private int pocet = 5;
		private boolean zapnuto = true;
		private Smer smer = Smer.SEVER;
		private String text = "výchozí";
		private String docasne = "výchozí";

		public int getPocet() {
			return pocet;
		}

		public void setPocet(final int pocet) {
			this.pocet = pocet;
		}

		public boolean isZapnuto() {
			return zapnuto;
		}

		public void setZapnuto(final boolean zapnuto) {
			this.zapnuto = zapnuto;
		}

		public Smer getSmer() {
			return smer;
		}

		public void setSmer(final Smer smer) {
			this.smer = smer;
		}

		@PreferencebleProperty(name = "jinyNazev")
		public String getText() {
			return text;
		}

		@PreferencebleProperty(name = "jinyNazev")
		public void setText(final String text) {
			this.text = text;
		}

		@PreferencebleIgnore
		public String getDocasne() {
			return docasne;
		}

		@PreferencebleIgnore
		public void setDocasne(final String docasne) {
			this.docasne = docasne;
		}
	}

	public static class BezAnotace {}

	@Test
	public void strukturaSeUloziACteZpet() {
		preferences = new MyPreferences(SouborovePreferences.vPameti());
		final Struktura s = new Struktura();
		s.setPocet(7);
		s.setZapnuto(false);
		s.setSmer(Smer.JIH);
		s.setText("uložený");
		s.setDocasne("neukládá se");
		preferences.putStructure("s", s);
		final MyPreferences uzel = preferences.node("s");
		assertThat(uzel.get("jinyNazev", null)).isEqualTo("uložený");
		assertThat(uzel.get("text", null)).isNull();
		assertThat(uzel.get("docasne", null)).isNull();

		final Struktura zpet = preferences.getStructure("s", new Struktura());
		assertThat(zpet.getPocet()).isEqualTo(7);
		assertThat(zpet.isZapnuto()).isFalse();
		assertThat(zpet.getSmer()).isEqualTo(Smer.JIH);
		assertThat(zpet.getText()).isEqualTo("uložený");
		assertThat(zpet.getDocasne()).isEqualTo("výchozí");
	}

	/** Nastavení ze starší verze nemá novější vlastnosti a může mít konstantu výčtu, která už neexistuje. */
	@Test
	public void strukturaZeStarsiVerzeDoplniVychozi() {
		preferences = new MyPreferences(SouborovePreferences.vPameti());
		preferences.node("s").putInt("pocet", 9);
		preferences.node("s").put("smer", "ZAPAD");
		final Struktura vychozi = new Struktura();
		vychozi.setSmer(Smer.VYCHOD);
		final Struktura s = preferences.getStructure("s", vychozi);
		assertThat(s.getPocet()).isEqualTo(9);
		assertThat(s.isZapnuto()).isTrue();
		assertThat(s.getSmer()).isEqualTo(Smer.VYCHOD);
		assertThat(s.getText()).isEqualTo("výchozí");
		assertThat(preferences.node("s").get("smer", null)).isNull();
	}

	@Test
	public void strukturaBezAnotaceNejde() {
		assertThrows(RuntimeException.class, () -> preferences.putStructure("s", new BezAnotace()));
		assertThrows(RuntimeException.class, () -> preferences.getStructure("s", new BezAnotace()));
		assertThrows(RuntimeException.class, () -> preferences.getAnyElement("s", null, BezAnotace.class));
	}

	@Test
	public void vycet() {
		assertThat(preferences.getEnum("smer", Smer.JIH, Smer.class)).isEqualTo(Smer.JIH);
		assertThat(preferences.getEnum("smer", null, Smer.class)).isNull();
		preferences.putEnum("smer", Smer.VYCHOD);
		assertThat(preferences.get("smer", null)).isEqualTo("VYCHOD");
		assertThat(preferences.getEnum("smer", Smer.JIH, Smer.class)).isEqualTo(Smer.VYCHOD);
		preferences.put("smer", "ZAPAD");
		assertThat(preferences.getEnum("smer", Smer.JIH, Smer.class)).isEqualTo(Smer.JIH);
	}

	@Test
	public void mnozinaVyctu() {
		final EnumSet<Smer> vychozi = EnumSet.of(Smer.JIH);
		assertThat((Iterable<Smer>) preferences.getEnumSet("smery", vychozi, Smer.class)).isEqualTo(vychozi);
		preferences.putEnumSet("smery", EnumSet.of(Smer.SEVER, Smer.VYCHOD));
		assertThat((Iterable<Smer>) preferences.getEnumSet("smery", vychozi, Smer.class)).containsExactly(Smer.SEVER, Smer.VYCHOD);
		preferences.putEnumSet("smery", EnumSet.noneOf(Smer.class));
		assertThat((Iterable<Smer>) preferences.getEnumSet("smery", vychozi, Smer.class)).isEmpty();
		preferences.put("smery", "SEVER;ZAPAD;");
		assertThat((Iterable<Smer>) preferences.getEnumSet("smery", vychozi, Smer.class)).isEqualTo(vychozi);
		assertThat(preferences.get("smery", null)).isNull();
	}

	@Test
	public void bodyRozmeryASouradnice() {
		preferences.putPoint("bod", new Point(-3, 4));
		assertThat(preferences.get("bod", null)).isEqualTo("-3,4");
		assertThat(preferences.getPoint("bod", null)).isEqualTo(new Point(-3, 4));
		preferences.putDimension("rozmer", new Dimension(800, 600));
		assertThat(preferences.get("rozmer", null)).isEqualTo("800,600");
		assertThat(preferences.getDimension("rozmer", null)).isEqualTo(new Dimension(800, 600));
		preferences.putMou("mou", new Mou(10, -20));
		assertThat(preferences.get("mou", null)).isEqualTo("10,-20");
		assertThat(preferences.getMou("mou", null)).isEqualTo(new Mou(10, -20));
		preferences.putWgs("wgs", new Wgs(50.125, -14.5));
		assertThat(preferences.get("wgs", null)).isEqualTo("50.125,-14.5");
		final Wgs wgs = preferences.getWgs("wgs", null);
		assertThat(wgs.lat).isEqualTo(50.125);
		assertThat(wgs.lon).isEqualTo(-14.5);
	}

	@Test
	public void chybejiciHodnotaVratiVychozi() {
		assertThat(preferences.getPoint("bod", new Point(1, 2))).isEqualTo(new Point(1, 2));
		assertThat(preferences.getPoint("bod", null)).isNull();
		assertThat(preferences.getDimension("rozmer", new Dimension(1, 2))).isEqualTo(new Dimension(1, 2));
		assertThat(preferences.getDimension("rozmer", null)).isNull();
		assertThat(preferences.getMou("mou", null)).isNull();
		assertThat(preferences.getWgs("wgs", null)).isNull();
		assertThat((Iterable<String>) preferences.getStringSet("mnozina", null)).isNull();
		assertThat((Iterable<String>) preferences.getStringSet("mnozina", ImmutableList.of("a"))).containsExactly("a");
		assertThat(preferences.getFilex("slozka", null)).isNull();
	}

	@Test
	public void pismo() {
		for (final int styl : new int[] { Font.PLAIN, Font.BOLD, Font.ITALIC, Font.BOLD | Font.ITALIC }) {
			final Font f = new Font(Font.DIALOG, styl, 17);
			preferences.putFont("pismo", f);
			assertThat(preferences.getFont("pismo", new Font(Font.SERIF, Font.PLAIN, 9))).isEqualTo(f);
		}
		final Font vychozi = new Font(Font.MONOSPACED, Font.BOLD, 11);
		assertThat(preferences.getFont("jine", vychozi)).isEqualTo(vychozi);
	}

	/** Mapa se čte jen v rozsahu výchozí mapy, podle ní se pozná i typ hodnot. */
	@Test
	public void mapa() {
		preferences = new MyPreferences(SouborovePreferences.vPameti());
		preferences.putMap("m", Collections.singletonMap("a", "pět"));
		preferences.node("m").put("neznamy", "x");
		final Map<String, String> vychozi = new HashMap<>();
		vychozi.put("a", "jedna");
		vychozi.put("b", "dva");
		final Map<String, String> ocekavana = new HashMap<>();
		ocekavana.put("a", "pět");
		ocekavana.put("b", "dva");
		assertThat(preferences.getMap("m", vychozi)).isEqualTo(ocekavana);
	}

	/** Vadná hodnota se z nastavení smaže, aby se nehlásila při každém startu. */
	@Test
	public void vadnaHodnotaSeSmaze() {
		for (final String klic : new String[] { "bod", "rozmer", "mou", "wgs" }) {
			preferences.put(klic, "nesmysl");
		}
		preferences.getPoint("bod", null);
		preferences.getDimension("rozmer", null);
		preferences.getMou("mou", null);
		preferences.getWgs("wgs", null);
		for (final String klic : new String[] { "bod", "rozmer", "mou", "wgs" }) {
			assertThat(preferences.get(klic, null)).isNull();
		}
	}

	@Test
	public void barvaVcetnePruhlednosti() {
		final Color barva = new Color(10, 20, 30, 40);
		preferences.putColor("barva", barva);
		assertThat(preferences.getColor("barva", Color.RED)).isEqualTo(barva);
		assertThat(preferences.getColor("jina", Color.RED)).isEqualTo(Color.RED);
	}

	@Test
	public void slozkaSiPamatujeZapnuti() {
		final File slozka = new File("jinde").getAbsoluteFile();
		preferences.putFilex("slozka", new Filex(slozka, false, true));
		assertThat(preferences.getFilex("slozka", new Filex(slozka, true, false))).isEqualTo(new Filex(slozka, false, true));
		preferences.putFilex("slozka", new Filex(slozka, true, false));
		assertThat(preferences.getFilex("slozka", new Filex(slozka, false, true))).isEqualTo(new Filex(slozka, true, false));
	}

	@Test
	public void seznamSouboru() {
		final List<File> soubory = Arrays.asList(new File("/tmp/a;b").getAbsoluteFile(), new File("/tmp/c").getAbsoluteFile());
		preferences.putFileCollection("soubory", soubory);
		assertThat((Iterable<File>) preferences.getFileCollection("soubory", null)).containsExactlyElementsIn(soubory).inOrder();
		assertThat((Iterable<File>) preferences.getFileCollection("jine", soubory)).isEqualTo(soubory);
	}

	/** Neplatná cesta (ručně upravené nastavení) převod do nastavení neshodí a uloží se, jak je. */
	@Test
	public void neplatnaCestaSeUloziJakJe() {
		final File neplatna = new File(new File("/tmp").getAbsoluteFile(), "a\0b");
		assertThat(MyPreferences.cestaSouboruDoNastaveni(neplatna)).isEqualTo(neplatna.getPath());
		assertThat(MyPreferences.cestaDoNastaveni(neplatna, new File("/tmp"))).isEqualTo(neplatna.getPath());
		assertThat(MyPreferences.cestaSouboruDoNastaveni(new File("/tmp/x/../c").getAbsoluteFile())).isEqualTo(new File("/tmp/c").getAbsolutePath());
	}

	/** Ve Windows neplatná cesta (třeba s otazníkem) jde uložit i přečíst zpět beze změny, složka i seznam. */
	@Test
	public void neplatnaCestaVeWindowsSeUloziAPrecte() {
		Assume.assumeTrue(System.getProperty("os.name", "").startsWith("Windows"));
		final File neplatna = new File(new File("C:\\fotky"), "a?b");
		preferences.putFileCollection("soubory", List.of(neplatna));
		preferences.putFilex("slozka", new Filex(neplatna, false, true));
		assertThat((Iterable<File>) preferences.getFileCollection("soubory", null)).containsExactly(neplatna);
		assertThat(preferences.getFilex("slozka", null).getFile()).isEqualTo(neplatna);
	}

	@Test
	public void jmenaAlel() {
		final QualAlelaNames jmena = new QualAlelaNames(ImmutableSet.of("fnd:vztah", "own:vztah"));
		assertThat(preferences.getQualAlelaNames("alely", null)).isNull();
		assertThat((Iterable<String>) preferences.getQualAlelaNames("alely", jmena).getQualNames()).isEqualTo(jmena.getQualNames());
		preferences.putQualAlelaNames("alely", jmena);
		assertThat((Iterable<String>) preferences.getQualAlelaNames("alely", null).getQualNames()).isEqualTo(jmena.getQualNames());
	}

	@Test
	public void cisla() {
		preferences.putLong("long", Long.MAX_VALUE);
		preferences.putDouble("double", -0.1);
		preferences.putFloat("float", 1.5f);
		assertThat(preferences.getLong("long", 0)).isEqualTo(Long.MAX_VALUE);
		assertThat(preferences.getDouble("double", 0)).isEqualTo(-0.1);
		assertThat(preferences.getFloat("float", 0)).isEqualTo(1.5f);
	}
}
