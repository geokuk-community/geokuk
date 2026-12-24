package cz.geokuk.plugins.vylety;

import static org.junit.Assert.*;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.stream.Collectors;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

/** Seznam výletů upravený ručně, neúplné složky a neznámá čísla výletů nesmí připravit uživatele o uložené výlety. */
public class VyletyUloziskoKrajniPripadyTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private File slozka;
	private File ano;
	private File ne;
	private VyletyUlozisko u;

	@Before
	public void setUp() {
		slozka = tmp.getRoot().getAbsoluteFile();
		ano = new File(slozka, "lovim.ggt");
		ne = new File(slozka, "tedne.ggt");
		u = new VyletyUlozisko(ano, ne);
	}

	private static void zapis(final File f, final String... radky) throws IOException {
		Files.createDirectories(f.getParentFile().toPath());
		Files.write(f.toPath(), Arrays.asList(radky), StandardCharsets.UTF_8);
	}

	private File ulozeny(final String id, final String soubor) {
		return new File(slozka, "ulozene/" + id + "/" + soubor);
	}

	private String seznam() throws IOException {
		return u.seznam().stream().map(v -> v.getId() + (v.isAktivni() ? "*" : "") + "=" + v.getJmeno() + ":" + v.getPocetLovim() + "/" + v.getPocetTedne())
				.collect(Collectors.joining(", "));
	}

	private String[] odlozene() {
		return slozka.list((d, n) -> n.startsWith("vylety-poskozeny-"));
	}

	private interface Operace {
		void proved() throws IOException;
	}

	private void odmitne(final String text, final Operace operace) throws IOException {
		final String pred = seznam();
		try {
			operace.proved();
			fail(text);
		} catch (final IllegalArgumentException e) {
			assertTrue(e.getMessage(), e.getMessage().contains(text));
		}
		assertEquals("odmítnutá operace nic nezmění", pred, seznam());
	}

	@Test
	public void neznamyVyletSeOdmitne() throws IOException {
		zapis(ano, "GC1");
		u.novy("Druhý");
		odmitne("v9 neexistuje", () -> u.aktivuj("v9"));
		odmitne("v9 neexistuje", () -> u.prejmenuj("v9", "Jiný"));
		odmitne("v9 neexistuje", () -> u.smaz("v9"));
		odmitne("nejde smazat", () -> u.smaz(VyletyUlozisko.VYCHOZI_ID));
	}

	@Test
	public void aktivaceAktivnihoNicNeprepise() throws IOException {
		zapis(ano, "GC1");
		final String id = u.novy("Druhý");
		zapis(ano, "GC1", "GC2");
		u.aktivuj(VyletyUlozisko.VYCHOZI_ID);
		assertEquals("v1*=Výchozí:2/0, " + id + "=Druhý:0/0", seznam());
	}

	@Test
	public void smazaniNeaktivnihoNechaOstatni() throws IOException {
		zapis(ano, "GC1");
		final String druhy = u.novy("Druhý");
		final String treti = u.novy("Třetí");
		u.smaz(druhy);
		assertEquals("v1*=Výchozí:1/0, " + treti + "=Třetí:0/0", seznam());
		assertFalse(ulozeny(druhy, "lovim.ggt").getParentFile().exists());
		assertEquals("číslo posledního výletu se nepoužije dvakrát", "v4", u.novy("Čtvrtý"));
	}

	/** Kód zapsaný dvakrát je jedna keš, prázdné řádky se nepočítají. */
	@Test
	public void pocetKesi() throws IOException {
		zapis(ano, "GC1", " GC1 ", "", "  ", "GC2");
		zapis(ne, "GC3");
		assertEquals("v1*=Výchozí:2/1", seznam());
	}

	/** Položka seznamu bez jména nebo s cestou místo čísla se vynechá, ostatní platí. */
	@Test
	public void vadnaPolozkaSeznamuSeVynecha() throws IOException {
		zapis(new File(slozka, "vylety.txt"), "aktivni=v1", "poradi=v1, v2,v3,../v4,v5", "jmeno.v1=Doma", "jmeno.v2= Hory ", "jmeno.v3= ", "jmeno.../v4=Ven");
		zapis(ulozeny("v2", "lovim.ggt"), "GC5");
		assertEquals("v1*=Doma:0/0, v2=Hory:1/0", seznam());
		assertEquals(0, odlozene().length);
	}

	/** Seznam bez výletu Výchozí se sestaví znovu ze složek; Výchozí se doplní prázdný a cizí složky se vynechají. */
	@Test
	public void obnovaBezSlozkyVychozihoVyletu() throws IOException {
		zapis(ano, "GC7");
		zapis(ne);
		zapis(new File(slozka, "vylety.txt"), "aktivni=v7", "poradi=v7", "jmeno.v7=Sedm");
		zapis(ulozeny("v10", "lovim.ggt"), "GC10");
		zapis(ulozeny("v7", "lovim.ggt"), "GC7");
		zapis(ulozeny("v7", "tedne.ggt"));
		zapis(ulozeny("zaloha", "lovim.ggt"), "GC8");
		assertEquals("v1=Výchozí:0/0, v7*=Výlet 7:1/0, v10=Výlet 10:1/0", seznam());
		assertEquals(1, odlozene().length);
		assertEquals("obnovený seznam je zapsaný", "v7", new VyletyUlozisko(ano, ne).aktivniId());
		assertEquals(1, odlozene().length);
		assertTrue(ulozeny("zaloha", "lovim.ggt").isFile());
	}

	/** Bez uložených výletů není co obnovit, zůstane jediný výlet v lovim.ggt. */
	@Test
	public void obnovaBezUlozenychVyletu() throws IOException {
		zapis(ano, "GC1");
		zapis(new File(slozka, "vylety.txt"), "");
		assertEquals("v1*=Výchozí:1/0", seznam());
		assertFalse(new File(slozka, "vylety.txt").exists());
		assertEquals(1, odlozene().length);
		assertEquals(Collections.singletonList("GC1"), Files.readAllLines(ano.toPath()));
	}

	/** Přerušené přepnutí na výlet, který není v seznamu nebo nemá složku, se zahodí. */
	@Test
	public void preruseneprepnutiNaNeznamyVyletSeZahodi() throws IOException {
		zapis(ano, "GC1");
		final String id = u.novy("Druhý");
		Files.delete(ulozeny(id, "lovim.ggt").toPath());
		Files.delete(ulozeny(id, "tedne.ggt").toPath());
		Files.delete(ulozeny(id, "tedne.ggt").getParentFile().toPath());
		for (final String zapsane : new String[] { "", "v9", id }) {
			zapis(new File(slozka, "aktivace.txt"), zapsane);
			u.zotav();
			assertFalse(zapsane, new File(slozka, "aktivace.txt").exists());
			assertEquals(zapsane, "v1", u.aktivniId());
			assertEquals(zapsane, Collections.singletonList("GC1"), Files.readAllLines(ano.toPath()));
		}
	}

	@Test
	public void jmenoVyletu() throws IOException {
		u.novy("Šumava");
		assertNull(u.validujJmeno(" Říp ", null));
		assertNotNull(u.validujJmeno(null, null));
		assertNotNull(u.validujJmeno("a\tb", null));
		assertNull(u.validujJmeno(String.join("", Collections.nCopies(VyletyUlozisko.NEJVETSI_DELKA_JMENA, "x")), null));
		assertNotNull(u.validujJmeno(String.join("", Collections.nCopies(VyletyUlozisko.NEJVETSI_DELKA_JMENA + 1, "x")), null));
		assertNotNull("velikost písmen nerozhoduje", u.validujJmeno("šUMAVA", null));
		assertNull("vlastní jméno nevadí", u.validujJmeno("šUMAVA", "v2"));
	}
}
