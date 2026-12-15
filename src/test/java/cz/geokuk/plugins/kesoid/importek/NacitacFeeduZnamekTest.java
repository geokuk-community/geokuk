package cz.geokuk.plugins.kesoid.importek;

import static com.google.common.truth.Truth.assertThat;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import org.junit.*;

import cz.geokuk.framework.ProgressModel;

/** Feed turistických známek: známky se souřadnicemi, prodejní místa, neznámé elementy a verze. */
public class NacitacFeeduZnamekTest {

	private static final File FEED = new File("testData/znamky/tourist-stamps.xml");

	private ProgressModel progress;

	@Before
	public void setUp() {
		progress = new ProgressModel();
		progress.inject(udalost -> {});
	}

	private static List<ZnamkaZFeedu> nacti(final String xml) throws Exception {
		final ZaznamyNacitace z = new ZaznamyNacitace(FEED);
		new NacitacFeeduZnamek().nacti(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)), "feed", z, null);
		return z.typu(ZnamkaZFeedu.class);
	}

	@Test
	public void znamkySeSouradnicemi() throws Exception {
		final ZaznamyNacitace z = new ZaznamyNacitace(FEED);
		new NacitacFeeduZnamek().nacti(FEED, z, new CompletableFuture<Void>(), progress);
		final List<ZnamkaZFeedu> znamky = z.typu(ZnamkaZFeedu.class);
		assertThat(znamky.stream().map(ZnamkaZFeedu::id).toList()).containsExactly(101L, 102L, 201L).inOrder();

		final ZnamkaZFeedu vrch = znamky.get(0);
		assertThat(vrch.bod().jmeno()).isEqualTo("TZ101");
		assertThat(vrch.bod().nazev()).isEqualTo("Vrch Ukázkový");
		assertThat(vrch.bod().wgs().lat).isEqualTo(50.1);
		assertThat(vrch.bod().wgs().lon).isEqualTo(17.2);
		assertThat(vrch.bod().zdroj()).isSameAs(z.zdroj);
		assertThat(vrch.cislo()).isEqualTo(1);
		assertThat(vrch.kodZeme()).isEqualTo("CZ");
		assertThat(vrch.nazevZeme()).isEqualTo("Czech Republic");
		assertThat(vrch.popis()).isEqualTo("Vymyšlená známka na vymyšleném vrchu.");
		assertThat(vrch.odkazDetail()).isEqualTo("https://example.test/items/101");
		assertThat(vrch.odkazWeb()).isEqualTo("https://example.test/vrch");
		assertThat(vrch.odkazWikipedie()).isNull();
		assertThat(vrch.obrazek()).isEqualTo("https://example.test/obrazek.png");
		assertThat(vrch.klicJmena()).isFalse();
		assertThat(vrch.bezPolohy()).isFalse();

		assertThat(vrch.prodejniMista()).hasSize(3);
		final ZnamkaZFeedu.ProdejniMisto chata = vrch.prodejniMista().get(0);
		assertThat(chata.id()).isEqualTo(11);
		assertThat(chata.nazev()).isEqualTo("Chata na vrchu");
		assertThat(chata.wgs().lat).isEqualTo(50.11);
		assertThat(chata.web()).isEqualTo("https://example.test/chata");
		assertThat(chata.systemove()).isFalse();
		assertThat(vrch.prodejniMista().get(1).wgs()).isNull();
		assertThat(vrch.prodejniMista().get(2).systemove()).isTrue();

		final ZnamkaZFeedu hrad = znamky.get(1);
		assertThat(hrad.popis()).isNull();
		assertThat(hrad.prodejniMista()).isEmpty();
	}

	@Test
	public void jinaVerzeSeNecteANehazi() throws Exception {
		assertThat(nacti("<tourist_stamp_feed schema_version=\"2\"><tourist_stamps><tourist_stamp id=\"1\"><name>x</name>"
				+ "<location><latitude>50</latitude><longitude>14</longitude></location></tourist_stamp></tourist_stamps></tourist_stamp_feed>")).isEmpty();
	}

	@Test
	public void jinyKorenSeNecte() throws Exception {
		assertThat(nacti("<gpx/>")).isEmpty();
	}

	@Test
	public void dtdSeOdmitne() {
		Assert.assertThrows(java.io.IOException.class, () -> nacti("<?xml version=\"1.0\"?><!DOCTYPE x [<!ENTITY e SYSTEM \"file:///etc/passwd\">]>"
				+ "<tourist_stamp_feed schema_version=\"1\"><tourist_stamps><tourist_stamp id=\"1\"><name>&e;</name></tourist_stamp></tourist_stamps></tourist_stamp_feed>"));
	}

	@Test
	public void umiJenSouborFeedu() {
		assertThat(new NacitacFeeduZnamek().umiNacist(FEED)).isTrue();
		assertThat(new NacitacFeeduZnamek().umiNacist(new File("jiny.xml"))).isFalse();
		assertThat(new NacitacFeeduZnamek().umiNacist(new java.util.zip.ZipEntry("tourist-stamps.xml"))).isFalse();
	}
}
