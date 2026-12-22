package cz.geokuk.plugins.kesoid.importek;

import static com.google.common.truth.Truth.assertThat;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.framework.ProgressModel;

/** Export sbírky turistických známek: rozpoznání podle záhlaví, kódování, volitelné sloupce. */
public class NacitacSbirkyZnamekTest {

	private static final File DATA = new File("testData/znamky");

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private ProgressModel progress;

	@Before
	public void setUp() {
		progress = new ProgressModel();
		progress.inject(udalost -> {});
		RozpoznaniSbirkyZnamek.zapomen();
	}

	private ZaznamyNacitace nacti(final File soubor) throws Exception {
		final ZaznamyNacitace z = new ZaznamyNacitace(soubor);
		final NacitacSbirkyZnamek n = new NacitacSbirkyZnamek();
		assertThat(n.umiNacist(soubor)).isTrue();
		n.nacti(soubor, z, new CompletableFuture<Void>(), progress);
		return z;
	}

	@Test
	public void csvSeVsemiSloupci() throws Exception {
		final ZaznamyNacitace z = nacti(new File(DATA, "Turisticke znamky - Ceska Republika.csv"));
		final List<ZnamkaZeSbirky> radky = z.typu(ZnamkaZeSbirky.class);
		// Řádek 2 nemá nic ve sbírce ani „byl jsem zde“, nevydá se.
		assertThat(radky.stream().map(ZnamkaZeSbirky::cislo).toList()).containsExactly(1, 3).inOrder();
		final ZnamkaZeSbirky vrch = radky.get(0);
		assertThat(vrch.nazev()).isEqualTo("Vrch Ukázkový");
		assertThat(vrch.zeme()).isEqualTo("Česká Republika");
		assertThat(vrch.typ()).isEqualTo("Turistická známka");
		assertThat(vrch.pocetPodob()).isEqualTo(2);
		assertThat(vrch.bylJsemZde()).isFalse();
		assertThat(vrch.bezPolohy()).isTrue();
		assertThat(vrch.bod().wgs()).isNull();
		assertThat(vrch.bod().zdroj()).isSameAs(z.zdroj);
		final List<SouborSbirkyZnamek> soubor = z.typu(SouborSbirkyZnamek.class);
		assertThat(soubor).hasSize(1);
		assertThat(soubor.get(0).pocetRadku()).isEqualTo(2);
	}

	@Test
	public void txtSTabulatoremDaTotez() throws Exception {
		final List<ZnamkaZeSbirky> csv = nacti(new File(DATA, "Turisticke znamky - Ceska Republika.csv")).typu(ZnamkaZeSbirky.class);
		final List<ZnamkaZeSbirky> txt = nacti(new File(DATA, "Turisticke znamky - Ceska Republika.txt")).typu(ZnamkaZeSbirky.class);
		assertThat(txt.stream().map(r -> r.cislo() + r.nazev() + r.pocetPodob()).toList())
				.isEqualTo(csv.stream().map(r -> r.cislo() + r.nazev() + r.pocetPodob()).toList());
	}

	@Test
	public void minimalniSloupceVeWindows1250() throws Exception {
		final ZaznamyNacitace z = nacti(new File(DATA, "sbirka-minimalni-cp1250.csv"));
		final List<ZnamkaZeSbirky> radky = z.typu(ZnamkaZeSbirky.class);
		assertThat(radky).hasSize(2);
		assertThat(radky.get(0).nazev()).isEqualTo("Chata Vymyslená");
		assertThat(radky.get(0).pocetPodob()).isEqualTo(0);
		assertThat(radky.get(0).bylJsemZde()).isTrue();
		assertThat(radky.get(0).zeme()).isNull();
		assertThat(radky.get(0).typ()).isNull();
		assertThat(radky.get(1).cislo()).isEqualTo(2);
		assertThat(radky.get(1).pocetPodob()).isEqualTo(1);
	}

	@Test
	public void prazdnaSbirkaVydaJenSoubor() throws Exception {
		final ZaznamyNacitace z = nacti(new File(DATA, "prazdna-sbirka.csv"));
		assertThat(z.typu(ZnamkaZeSbirky.class)).isEmpty();
		assertThat(z.typu(SouborSbirkyZnamek.class)).hasSize(1);
	}

	@Test
	public void ciziCsvNeniSbirka() {
		assertThat(RozpoznaniSbirkyZnamek.jeSbirka(new File(DATA, "cizi.csv"))).isFalse();
		assertThat(RozpoznaniSbirkyZnamek.jeSbirka(new File(DATA, "tourist-stamps.xml"))).isFalse();
		assertThat(RozpoznaniSbirkyZnamek.jeSbirka(new File(tmp.getRoot(), "neexistuje.csv"))).isFalse();
	}

	@Test
	public void prazdnySouborNeniSbirka() throws Exception {
		assertThat(RozpoznaniSbirkyZnamek.jeSbirka(tmp.newFile("prazdny.txt"))).isFalse();
	}

	/** Dlouhý soubor s vícebajtovým znakem na hranici čtených bajtů se pozná podle prvního řádku. */
	@Test
	public void dlouhySouborSeZnakemNaHranici() throws Exception {
		final File f = new File(tmp.getRoot(), "dlouhy.csv");
		final StringBuilder sb = new StringBuilder("\"Číslo\";\"Název\";\"Mám ve sbírce\"\n");
		while (sb.toString().getBytes(StandardCharsets.UTF_8).length < 64 * 1024 - 1) {
			sb.append('a');
		}
		sb.append("ččč\n");
		Files.write(f.toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
		assertThat(RozpoznaniSbirkyZnamek.jeSbirka(f)).isTrue();
	}

	/** Výsledek se pamatuje podle času a velikosti; změna souboru se pozná. */
	@Test
	public void cachePodleCasuAVelikosti() throws Exception {
		final File f = new File(tmp.getRoot(), "s.csv");
		Files.writeString(f.toPath(), "Jméno;Příjmení\n");
		assertThat(RozpoznaniSbirkyZnamek.jeSbirka(f)).isFalse();
		Files.writeString(f.toPath(), "Číslo;Název;Mám ve sbírce\n");
		assertThat(f.setLastModified(f.lastModified() + 10_000)).isTrue();
		assertThat(RozpoznaniSbirkyZnamek.jeSbirka(f)).isTrue();
	}
}
