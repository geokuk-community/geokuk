package cz.geokuk.plugins.kesoid.detail;

import static com.google.common.truth.Truth.assertThat;
import static cz.geokuk.plugins.kesoid.detail.JSouvisiTest.naEdt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.util.List;
import java.util.Map;

import javax.swing.*;
import javax.swing.border.EtchedBorder;

import org.junit.Test;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.core.program.Akce;
import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.SouvislostiProTesty;
import cz.geokuk.plugins.kesoid.kind.KesoidPluginManager;
import cz.geokuk.plugins.kesoid.kind.znamka.JDetailZnamek;
import cz.geokuk.plugins.kesoid.kind.znamka.ProdejniMisto;
import cz.geokuk.plugins.kesoid.kind.znamka.Znamka;
import cz.geokuk.plugins.kesoid.mvc.KeskyVyfiltrovanyEvent;
import cz.geokuk.plugins.refbody.RefbodyModel;
import cz.geokuk.util.gui.CornerLayoutManager;
import cz.geokuk.util.gui.ERoh;
import cz.geokuk.util.gui.JRolovaciRoh;

/**
 * Karta detailu v pravém dolním rohu mapy se vejde do šířky rohu (nejvýš čtvrtina šířky mapy): název, popis a oddíl Souvisí se zalomí, nic se neořízne zleva
 * a v širokém okně je karta stejně široká jako bez omezení.
 */
public class JKesoidDetailContainerSirkaTest {

	private static final String NAZEV = "777 Hrad Bouzov a hradní nádvoří s věží";
	private static final String POPIS = "Hrad Bouzov byl založen na přelomu 13. a 14. století, v letech 1696 až 1939 patřil řádu německých rytířů, kteří jej přestavěli.";

	private final SouvislostiProTesty t = new SouvislostiProTesty();
	private final JPanel rohy = new JPanel(new CornerLayoutManager());
	/** Souvislosti známky s prodejním místem, nastaví {@link #znamka()}. */
	private KeskyVyfiltrovanyEvent kartaSouvislosti;

	private JKesoidDetailContainer karta() {
		final RefbodyModel refbody = mock(RefbodyModel.class);
		when(refbody.getHc()).thenReturn(new Wgs(49.8, 15.5));
		final KesoidPluginManager pluginy = mock(KesoidPluginManager.class);
		when(pluginy.createKesoidDetails()).thenReturn(Map.of(SouvislostiProTesty.PLUGIN, new JDetailZnamek()));
		final JKesoidDetailContainer karta = new JKesoidDetailContainer();
		karta.inject(new Akce());
		karta.inject(refbody);
		karta.inject(pluginy);
		karta.initAfterInject();
		return karta;
	}

	private JRolovaciRoh doRohu(final JKesoidDetailContainer karta) {
		final JRolovaciRoh roh = new JRolovaciRoh(karta);
		roh.setBorder(BorderFactory.createEtchedBorder(EtchedBorder.RAISED));
		rohy.add(new JPanel(), null);
		rohy.add(roh, ERoh.JV);
		return roh;
	}

	/**
	 * Rozvrhne celý strom; dvakrát, jako při revalidaci po prvním zobrazení. Bez okna Swing strom nevaliduje a BoxLayout by si pamatoval rozměry podle dřívějšího
	 * obsahu, proto se nejdřív všechno zneplatní.
	 */
	private static void rozvrhni(final Container c) {
		for (int i = 0; i < 2; i++) {
			rozvrhniStrom(c);
		}
	}

	private static void rozvrhniStrom(final Container c) {
		zneplatni(c);
		rozvrhniZneplatneny(c);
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

	private Znamka znamka() {
		final Znamka z = SouvislostiProTesty.znamka("TZ777", NAZEV, 0, 49.7, 17.0);
		z.setPopis(POPIS);
		z.setOdkazWeb("https://www.turisticke-znamky.cz/");
		z.setOdkazWikipedie("https://cs.wikipedia.org/");
		z.setOdkazFacebook("https://www.facebook.com/");
		z.setAuthor("Spolek přátel hradů a zámků severní Moravy");
		final ProdejniMisto m = SouvislostiProTesty.misto("TZP77", "Pokladna hradu Bouzov, Bouzov 8, 783 25 Bouzov, otevřeno denně kromě pondělí", 49.7, 17.0);
		final KesBag bag = t.bag(List.of(z, m), List.of(SouvislostiProTesty.prodej(m, z)));
		kartaSouvislosti = new KeskyVyfiltrovanyEvent(bag, bag);
		return z;
	}

	/** Viditelné popisky karty, které z karty vyčnívají (zleva nebo zprava). */
	private static List<String> vycnivajici(final JComponent karta) {
		final List<String> vysledek = new java.util.ArrayList<>();
		vycnivajici(karta, karta, vysledek);
		return vysledek;
	}

	private static void vycnivajici(final JComponent karta, final Container c, final List<String> vysledek) {
		for (final Component d : c.getComponents()) {
			if (!d.isVisible()) {
				continue;
			}
			if (d instanceof final JLabel l && l.getText() != null && !l.getText().isEmpty()) {
				final Rectangle r = SwingUtilities.convertRectangle(c, d.getBounds(), karta);
				if (r.x < 0 || r.x + r.width > karta.getWidth()) {
					vysledek.add(l.getText() + " " + r.x + ".." + (r.x + r.width) + " / " + karta.getWidth());
				}
			}
			if (d instanceof final Container cc) {
				vycnivajici(karta, cc, vysledek);
			}
		}
	}

	@Test
	public void vOkne1280SeKartaVejdeDoRohu() throws Exception {
		naEdt(() -> {
			final JKesoidDetailContainer karta = karta();
			final JRolovaciRoh roh = doRohu(karta);
			final Znamka z = znamka();
			karta.onEvent(kartaSouvislosti);
			rohy.setSize(1280, 800);
			rozvrhni(rohy);
			karta.ukaz(z.getMainWpt());
			rozvrhni(rohy);

			// Roh má nejvýš čtvrtinu šířky mapy; texty se do něj zalomí, jméno autora zkrátí, nic nevyčnívá.
			assertThat(roh.getWidth()).isAtMost(320);
			assertThat(vycnivajici(karta)).isEmpty();
		});
	}

	@Test
	public void vSirokemOkneJeKartaJakoBezOmezeni() throws Exception {
		naEdt(() -> {
			final Znamka z = znamka();
			final JKesoidDetailContainer volna = karta();
			volna.onEvent(kartaSouvislosti);
			volna.ukaz(z.getMainWpt());
			assertThat(volna.getNejvetsiSirka()).isEqualTo(Integer.MAX_VALUE);
			final int volnaSirka = volna.getPreferredSize().width;

			final JKesoidDetailContainer karta = karta();
			doRohu(karta);
			karta.onEvent(kartaSouvislosti);
			rohy.setSize(1920, 1080);
			rozvrhni(rohy);
			karta.ukaz(z.getMainWpt());
			rozvrhni(rohy);
			assertThat(karta.getPreferredSize().width).isEqualTo(volnaSirka);
			assertThat(vycnivajici(karta)).isEmpty();
		});
	}

	@Test
	public void poZmenseniOknaSeKartaZnovuZalomi() throws Exception {
		naEdt(() -> {
			final JKesoidDetailContainer karta = karta();
			doRohu(karta);
			final Znamka z = znamka();
			karta.onEvent(kartaSouvislosti);
			rohy.setSize(1920, 1080);
			rozvrhni(rohy);
			karta.ukaz(z.getMainWpt());
			rozvrhni(rohy);
			final int siroka = karta.getNejvetsiSirka();

			rohy.setSize(1280, 800);
			rozvrhni(rohy);
			rozvrhni(rohy);
			assertThat(karta.getNejvetsiSirka()).isLessThan(siroka);
			assertThat(vycnivajici(karta)).isEmpty();
		});
	}
}
