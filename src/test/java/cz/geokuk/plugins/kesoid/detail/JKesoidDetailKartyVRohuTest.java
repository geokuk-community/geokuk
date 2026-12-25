package cz.geokuk.plugins.kesoid.detail;

import static com.google.common.truth.Truth.assertThat;
import static cz.geokuk.plugins.kesoid.detail.JSouvisiTest.naEdt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.swing.*;
import javax.swing.border.EtchedBorder;

import org.junit.Test;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.core.program.Akce;
import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.Kesoid;
import cz.geokuk.plugins.kesoid.SouvislostiProTesty;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.importek.ZnamkaZFeedu;
import cz.geokuk.plugins.kesoid.kind.KesoidPlugin;
import cz.geokuk.plugins.kesoid.kind.KesoidPluginManager;
import cz.geokuk.plugins.kesoid.kind.kes.EKesDiffTerRating;
import cz.geokuk.plugins.kesoid.kind.kes.EKesSize;
import cz.geokuk.plugins.kesoid.kind.kes.JKesDetail;
import cz.geokuk.plugins.kesoid.kind.kes.Kes;
import cz.geokuk.plugins.kesoid.kind.simplewaypoint.JSimpleWaypointDetail;
import cz.geokuk.plugins.kesoid.kind.simplewaypoint.SimpleWaypoint;
import cz.geokuk.plugins.kesoid.kind.znamka.JDetailZnamek;
import cz.geokuk.plugins.kesoid.kind.znamka.ProdejniMisto;
import cz.geokuk.plugins.kesoid.kind.znamka.Znamka;
import cz.geokuk.plugins.kesoid.mvc.KeskyVyfiltrovanyEvent;
import cz.geokuk.plugins.refbody.RefbodyModel;
import cz.geokuk.util.gui.CornerLayoutManager;
import cz.geokuk.util.gui.ERoh;
import cz.geokuk.util.gui.JRolovaciRoh;
import cz.geokuk.util.gui.JZkracenyLabel;

/**
 * Karty všech druhů (keš, známka, prodejní místo, vlastní bod) v rohu mapy: žádný popisek se neořízne zleva, zprava ani zespodu, a to ani výřezem rohu, když je
 * okno nízké a v rohu je posuvník.
 */
public class JKesoidDetailKartyVRohuTest {

	private static final KesoidPlugin KES = mock(KesoidPlugin.class);
	private static final KesoidPlugin BOD = mock(KesoidPlugin.class);

	private final SouvislostiProTesty t = new SouvislostiProTesty();
	private final JPanel rohy = new JPanel(new CornerLayoutManager());
	private JKesoidDetailContainer karta;
	/** Kolikrát se naplnila karta vlastního bodu. */
	private int naplneniBodu;
	private JRolovaciRoh roh;

	private final Znamka znamka = SouvislostiProTesty.znamka("TZ777", "777 Hrad Bouzov a hradní nádvoří s věží", 0, 49.7, 17.0);
	private final Znamka znamka2 = SouvislostiProTesty.znamka("TZ778", "778 Javoříčské jeskyně, krasová údolí a naučná stezka Špraněk", 1, 49.68, 17.0);
	private final ProdejniMisto misto = SouvislostiProTesty.misto("TZP77", "Pokladna hradu Bouzov, Bouzov 8, 783 25 Bouzov, otevřeno denně kromě pondělí", 49.7, 17.0);
	private final Kes kes = new Kes();
	private final SimpleWaypoint bod = new SimpleWaypoint();

	{
		znamka.setPopis("Hrad Bouzov byl založen na přelomu 13. a 14. století, v letech 1696 až 1939 patřil řádu německých rytířů, kteří jej přestavěli.");
		znamka.setOdkazWeb("https://www.turisticke-znamky.cz/");
		znamka.setAuthor("Spolek přátel hradů a zámků severní Moravy a Slezska");
		znamka.setProdejniMista(List.of(new ZnamkaZFeedu.MistoZFeedu(0, true, "Prodej dočasně pozastaven z důvodu rekonstrukce pokladny a nádvoří hradu, předpokládané obnovení na jaře", null, null),
				new ZnamkaZFeedu.MistoZFeedu(5, false, "Informační centrum Litovel, náměstí Přemysla Otakara 778, 784 01 Litovel", new Wgs(49.70, 17.07), "https://www.litovel.eu/")));
		misto.spocitejZ(List.of(znamka, znamka2));

		kes.setIdentifier("GC8XKQZ");
		kes.setAuthor("Spolek přátel hradů a zámků severní Moravy a Slezska");
		kes.setHidden("2019-05-12");
		kes.setSize(EKesSize.REGULAR);
		kes.setDifficulty(EKesDiffTerRating.TWO_HALF);
		kes.setTerrain(EKesDiffTerRating.THREE);
		kes.setHodnoceni(87);
		kes.setHodnoceniPocet(1234);
		kes.setBestOf(14);
		kes.setZnamka(90);
		kes.setFavorit(42);
		kes.addWpt(wpt("GC8XKQZ", "Hradní stezka kolem zříceniny a pověst o bílé paní z Moravy", KES));

		bod.setIdentifier("BOD1");
		bod.addWpt(wpt("BOD1", "Parkoviště u dolní brány hradu, vjezd z obce Kozov po polní cestě", BOD));
	}

	private static Wpt wpt(final String jmeno, final String nazev, final KesoidPlugin p) {
		final Wpt w = new Wpt();
		w.setName(jmeno);
		w.setNazev(nazev);
		w.setWgs(new Wgs(49.7, 17.0));
		w.setKesoidPlugin(p);
		return w;
	}

	/** Karta v pravém dolním rohu mapy dané velikosti s vybraným kešoidem. */
	private void ukaz(final Kesoid kesoid, final int sirka, final int vyska) {
		final RefbodyModel refbody = mock(RefbodyModel.class);
		when(refbody.getHc()).thenReturn(new Wgs(49.8, 15.5));
		final KesoidPluginManager pluginy = mock(KesoidPluginManager.class);
		when(pluginy.createKesoidDetails()).thenReturn(Map.of(SouvislostiProTesty.PLUGIN, new JDetailZnamek(), KES, new JKesDetail(), BOD, new JSimpleWaypointDetail() {
			private static final long serialVersionUID = 1L;

			@Override
			public void napln(final Wpt wpt) {
				naplneniBodu++;
				super.napln(wpt);
			}
		}));
		karta = new JKesoidDetailContainer();
		karta.inject(new Akce());
		karta.inject(refbody);
		karta.inject(pluginy);
		karta.initAfterInject();
		final KesBag bag = t.bag(List.of(znamka, znamka2, misto), List.of(SouvislostiProTesty.prodej(misto, znamka), SouvislostiProTesty.prodej(misto, znamka2)));
		karta.onEvent(new KeskyVyfiltrovanyEvent(bag, bag));
		roh = new JRolovaciRoh(karta);
		roh.setBorder(BorderFactory.createEtchedBorder(EtchedBorder.RAISED));
		rohy.add(new JPanel(), null);
		rohy.add(roh, ERoh.JV);
		rohy.setSize(sirka, vyska);
		rozvrhni(rohy);
		karta.ukaz(kesoid.getMainWpt());
		rozvrhni(rohy);
	}

	/** Rozvrhne celý strom dvakrát, jako při revalidaci po prvním zobrazení; bez okna Swing strom sám nevaliduje. */
	private static void rozvrhni(final Container c) {
		for (int i = 0; i < 2; i++) {
			zneplatni(c);
			rozvrhniZneplatneny(c);
		}
	}

	private static void zneplatni(final Container c) {
		c.invalidate();
		for (final Component d : c.getComponents()) {
			if (d instanceof final Container cc) {
				zneplatni(cc);
			}
		}
	}

	private static void rozvrhniZneplatneny(final Container c) {
		c.doLayout();
		for (final Component d : c.getComponents()) {
			if (d instanceof final Container cc) {
				rozvrhniZneplatneny(cc);
			}
		}
	}

	/**
	 * Viditelné popisky, které nejsou vidět celé: ořízne je některý předek uvnitř karty, nebo vyčnívají ze šířky výřezu rohu (vodorovně se v rohu neposouvá) či z
	 * výšky karty.
	 */
	private List<String> oriznute() {
		final List<String> vysledek = new ArrayList<>();
		oriznute(karta, vysledek);
		return vysledek;
	}

	private void oriznute(final Container c, final List<String> vysledek) {
		for (final Component d : c.getComponents()) {
			if (!d.isVisible()) {
				continue;
			}
			if (d instanceof JList || d instanceof final JLabel l0 && l0.getText() != null && !l0.getText().isEmpty()) {
				final Rectangle cely = SwingUtilities.convertRectangle(c, d.getBounds(), karta);
				Rectangle videt = new Rectangle(0, 0, roh.getViewport().getWidth(), karta.getHeight());
				for (Container p = c; p != karta; p = p.getParent()) {
					videt = videt.intersection(SwingUtilities.convertRectangle(p.getParent(), p.getBounds(), karta));
				}
				if (!videt.contains(cely)) {
					vysledek.add((d instanceof final JLabel l ? l.getText() : "seznam") + " " + cely + " mimo " + videt);
				}
			}
			if (d instanceof final JLabel l && l.getText() != null && !l.getText().isEmpty()) {
				// Užší popisek než jeho text text ořízne sám; zkracovací popisek je k tomu určený.
				final Dimension text = l.getPreferredSize();
				if (!(l instanceof JZkracenyLabel) && (text.width > l.getWidth() || text.height > l.getHeight())) {
					vysledek.add(l.getText() + " " + l.getSize() + " menší než text " + text);
				}
			}
			// Řádky seznamu Souvisí jsou zalomené podle šířky, kterou si seznam nárokuje; užší seznam je ořízne vpravo.
			if (d instanceof final JList<?> list && list.getPreferredSize().width > list.getWidth()) {
				vysledek.add("seznam " + list.getSize() + " užší než řádky " + list.getPreferredSize());
			}
			if (d instanceof final Container cc) {
				oriznute(cc, vysledek);
			}
		}
	}

	private void overVRohu(final Kesoid kesoid, final int sirka, final int vyska) {
		ukaz(kesoid, sirka, vyska);
		assertThat(roh.getWidth()).isAtMost(sirka / 4);
		assertThat(karta.getWidth()).isAtMost(roh.getViewport().getWidth());
		assertThat(oriznute()).isEmpty();
	}

	@Test
	public void kesVOkne1024() throws Exception {
		naEdt(() -> {
			overVRohu(kes, 1024, 768);
			// Zalomený název má celý v tooltipu.
			final List<JLabel> sTooltipem = popisky(karta, new ArrayList<>()).stream().filter(l -> l.getText() != null && l.getText().startsWith("<html>") && l.getToolTipText() != null && l.getToolTipText().contains(kes.getNazev())).toList();
			assertThat(sTooltipem).hasSize(1);
		});
	}

	@Test
	public void znamkaVOkne1024() throws Exception {
		naEdt(() -> overVRohu(znamka, 1024, 768));
	}

	@Test
	public void prodejniMistoVOkne1024() throws Exception {
		naEdt(() -> overVRohu(misto, 1024, 768));
	}

	@Test
	public void vlastniBodVOkne1024() throws Exception {
		naEdt(() -> overVRohu(bod, 1024, 768));
	}

	/** V nízkém okně má roh posuvník; obsah se zalomí do šířky bez něj. */
	@Test
	public void vNizkemOkneSPosuvnikem() throws Exception {
		naEdt(() -> {
			for (final Kesoid k : List.<Kesoid> of(kes, znamka, misto, bod)) {
				rohy.removeAll();
				ukaz(k, 1280, 300);
				assertThat(roh.getVerticalScrollBar().isVisible()).isTrue();
				assertThat(karta.getWidth()).isAtMost(roh.getViewport().getWidth());
				assertThat(oriznute()).isEmpty();
			}
		});
	}

	/** Karta se znovu naplní, jen když se změnou okna změní šířka rohu; samotná změna výšky ji nepřeplňuje. */
	@Test
	public void znovuSeNaplniJenPriZmeneSirky() throws Exception {
		naEdt(() -> {
			ukaz(bod, 1920, 1080);
			final int poZobrazeni = naplneniBodu;
			final int sirka = karta.getNejvetsiSirka();
			rohy.setSize(1920, 900);
			rozvrhni(rohy);
			assertThat(karta.getNejvetsiSirka()).isEqualTo(sirka);
			assertThat(naplneniBodu).isEqualTo(poZobrazeni);
			rohy.setSize(1024, 900);
			rozvrhni(rohy);
			assertThat(karta.getNejvetsiSirka()).isLessThan(sirka);
			assertThat(naplneniBodu).isEqualTo(poZobrazeni + 1);
			assertThat(oriznute()).isEmpty();
		});
	}

	/** Co se do velmi úzké karty keše nevejde ani zalomené, ořízne se jen vpravo; začátek řádků zůstane vidět. */
	@Test
	public void veVelmiUzkeKarteKeseNicNevycnivaZleva() throws Exception {
		naEdt(() -> {
			ukaz(kes, 640, 768);
			for (final JLabel l : popisky(karta, new ArrayList<>())) {
				final Rectangle r = SwingUtilities.convertRectangle(l.getParent(), l.getBounds(), karta);
				assertThat(r.x).isAtLeast(0);
			}
		});
	}

	/** Hodnocení keše se v úzké kartě zalomí na víc řádků a řádek je dost vysoký, aby nic neořízl. */
	@Test
	public void hodnoceniKeseSeZalomi() throws Exception {
		naEdt(() -> {
			ukaz(kes, 1024, 768);
			final JLabel hodnoceni = popisek("1234x");
			final JLabel favorit = popisek("BestOf:");
			assertThat(favorit.getParent() == hodnoceni.getParent()).isTrue();
			final Container radek = hodnoceni.getParent();
			int nejnizsi = 0;
			int nejvyssi = Integer.MAX_VALUE;
			for (final Component c : radek.getComponents()) {
				nejnizsi = Math.max(nejnizsi, c.getY());
				nejvyssi = Math.min(nejvyssi, c.getY());
			}
			assertThat(nejnizsi).isGreaterThan(nejvyssi);
			assertThat(oriznute()).isEmpty();
		});
	}

	/** Jméno autora se zkrátí výpustkou a celé je v tooltipu. */
	@Test
	public void dlouhyAutorSeZkrati() throws Exception {
		naEdt(() -> {
			ukaz(kes, 1024, 768);
			final JLabel autor = popisek(kes.getAuthor());
			assertThat(autor.getWidth()).isLessThan(autor.getFontMetrics(autor.getFont()).stringWidth(kes.getAuthor()));
			assertThat(autor.getToolTipText(null)).isEqualTo(kes.getAuthor());
			assertThat(oriznute()).isEmpty();
		});
	}

	private JLabel popisek(final String text) {
		for (final JLabel l : popisky(karta, new ArrayList<>())) {
			if (text.equals(l.getText())) {
				return l;
			}
		}
		throw new AssertionError("Na kartě není popisek " + text);
	}

	private static List<JLabel> popisky(final Container c, final List<JLabel> vysledek) {
		for (final Component d : c.getComponents()) {
			if (d instanceof final JLabel l && d.isVisible()) {
				vysledek.add(l);
			}
			if (d instanceof final Container cc) {
				popisky(cc, vysledek);
			}
		}
		return vysledek;
	}
}
