package cz.geokuk.plugins.kesoid.kind.znamka;

import static com.google.common.truth.Truth.assertThat;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.util.net.ConditionalGet;

/** Kdy se feed známek stahuje, kdy maže a co se zapisuje do stavu. */
public class SpravaFeeduZnamekTest {

	private static final Instant T0 = Instant.parse("2026-12-15T10:00:00Z");

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private Path slozka;
	private final List<String> poslaneEtagy = new ArrayList<>();
	/** Co vrátí náhradní stahovač: null = 304, jinak obsah feedu a ETag. */
	private String obsah = "<feed/>";
	private String etag = "\"v1\"";
	private IOException chyba;
	private SpravaFeeduZnamek sprava;

	@Before
	public void setUp() throws IOException {
		slozka = tmp.getRoot().toPath().resolve("znamky");
		sprava = new SpravaFeeduZnamek(slozka, this::stahni);
	}

	private ConditionalGet.Result stahni(final URI uri, final String poslanyEtag, final Path cil) throws IOException {
		assertThat(uri).isEqualTo(SpravaFeeduZnamek.URL_FEEDU);
		poslaneEtagy.add(poslanyEtag);
		if (chyba != null) {
			throw chyba;
		}
		if (obsah == null) {
			return new ConditionalGet.NotModified();
		}
		final boolean zmena = !Files.exists(cil) || !obsah.equals(Files.readString(cil));
		if (zmena) {
			Files.writeString(cil, obsah);
		}
		return new ConditionalGet.Downloaded(etag, zmena);
	}

	@Test
	public void bezSbirkyNicNezaklada() {
		assertThat(sprava.hlaseni(false, T0)).isFalse();
		assertThat(Files.exists(slozka)).isFalse();
	}

	@Test
	public void seSbirkouBezFeeduStahne() throws Exception {
		assertThat(sprava.hlaseni(true, T0)).isTrue();
		assertThat(sprava.stahni(T0)).isTrue();
		assertThat(Files.readString(sprava.feed())).isEqualTo("<feed/>");
		assertThat(poslaneEtagy).containsExactly((String) null);
		// Hned potom už kontrola není potřeba, za den ano.
		assertThat(sprava.hlaseni(true, T0.plusSeconds(60))).isFalse();
		assertThat(sprava.potrebaKontroly(T0.plus(Duration.ofHours(23)))).isFalse();
		assertThat(sprava.potrebaKontroly(T0.plus(Duration.ofHours(24)))).isTrue();
	}

	@Test
	public void nezmenenyFeedSeNesahne() throws Exception {
		sprava.hlaseni(true, T0);
		sprava.stahni(T0);
		final FileTime cas = FileTime.from(T0.minusSeconds(3600));
		Files.setLastModifiedTime(sprava.feed(), cas);
		obsah = null; // 304
		assertThat(sprava.stahni(T0.plus(Duration.ofDays(1)))).isFalse();
		assertThat(poslaneEtagy).containsExactly(null, "\"v1\"").inOrder();
		assertThat(Files.getLastModifiedTime(sprava.feed())).isEqualTo(cas);
		assertThat(sprava.potrebaKontroly(T0.plus(Duration.ofDays(1)).plusSeconds(60))).isFalse();
	}

	/** Smazaný feed se zbylým ETagem ve stavu se stáhne bez If-None-Match, jinak by server vrátil 304 a feed by se nedoplnil. */
	@Test
	public void smazanyFeedSeStahneBezEtagu() throws Exception {
		sprava.hlaseni(true, T0);
		sprava.stahni(T0);
		Files.delete(sprava.feed());
		assertThat(sprava.potrebaKontroly(T0.plusSeconds(60))).isTrue();
		sprava.stahni(T0.plusSeconds(60));
		assertThat(poslaneEtagy).containsExactly(null, null);
		assertThat(Files.exists(sprava.feed())).isTrue();
	}

	@Test
	public void chybaNechaFeedAKontroluZopakuje() throws Exception {
		sprava.hlaseni(true, T0);
		sprava.stahni(T0);
		chyba = new IOException("síť");
		Assert.assertThrows(IOException.class, () -> sprava.stahni(T0.plus(Duration.ofDays(1))));
		assertThat(Files.readString(sprava.feed())).isEqualTo("<feed/>");
		assertThat(sprava.potrebaKontroly(T0.plus(Duration.ofDays(1)).plusSeconds(60))).isTrue();
	}

	@Test
	public void bezSbirkySeFeedSmazeAzPoLhute() throws Exception {
		sprava.hlaseni(true, T0);
		sprava.stahni(T0);
		assertThat(sprava.hlaseni(false, T0.plus(Duration.ofDays(29)))).isFalse();
		assertThat(Files.exists(sprava.feed())).isTrue();
		sprava.hlaseni(false, T0.plus(Duration.ofDays(31)));
		assertThat(Files.exists(sprava.feed())).isFalse();
		assertThat(Files.exists(slozka.resolve(SpravaFeeduZnamek.JMENO_STAVU))).isFalse();
	}

	/** Návrat sbírky před koncem lhůty lhůtu obnoví. */
	@Test
	public void sbirkaLhutuObnovi() throws Exception {
		sprava.hlaseni(true, T0);
		sprava.stahni(T0);
		sprava.hlaseni(false, T0.plus(Duration.ofDays(20)));
		sprava.hlaseni(true, T0.plus(Duration.ofDays(25)));
		sprava.hlaseni(false, T0.plus(Duration.ofDays(40)));
		assertThat(Files.exists(sprava.feed())).isTrue();
	}

	/** Feed bez stavu (stav smazaný): lhůta začne běžet od prvního hlášení bez sbírky. */
	@Test
	public void feedBezStavuMaLhutuOdTed() throws Exception {
		Files.createDirectories(slozka);
		Files.writeString(sprava.feed(), "<feed/>");
		sprava.hlaseni(false, T0);
		sprava.hlaseni(false, T0.plus(Duration.ofDays(29)));
		assertThat(Files.exists(sprava.feed())).isTrue();
		sprava.hlaseni(false, T0.plus(Duration.ofDays(31)));
		assertThat(Files.exists(sprava.feed())).isFalse();
	}

	@Test
	public void poskozenyStavNevadi() throws Exception {
		Files.createDirectories(slozka);
		Files.writeString(slozka.resolve(SpravaFeeduZnamek.JMENO_STAVU), "kontrola=nesmysl\nsbirka=\\u00zz\n");
		assertThat(sprava.hlaseni(true, T0)).isTrue();
	}
}
