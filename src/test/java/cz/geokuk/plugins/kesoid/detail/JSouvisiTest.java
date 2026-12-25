package cz.geokuk.plugins.kesoid.detail;

import static com.google.common.truth.Truth.assertThat;
import static com.google.common.truth.Truth.assertWithMessage;

import java.awt.Component;
import java.awt.Container;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.List;

import javax.swing.*;

import org.junit.Test;

import cz.geokuk.plugins.kesoid.*;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.genetika.Genotyp;
import cz.geokuk.plugins.kesoid.kind.znamka.ProdejniMisto;
import cz.geokuk.plugins.kesoid.kind.znamka.Znamka;
import cz.geokuk.plugins.kesoid.mapicon.IkonBag;

/** Oddíl Souvisí v detailu keše: skupiny, řádky, skryté filtrem a přechod na kešoid. Bez zobrazení okna. */
public class JSouvisiTest {

	private final Znamka z1 = SouvislostiProTesty.znamka("TZ301", "No. 301 Rozhledna", 1, 50, 15);
	private final Znamka z2 = SouvislostiProTesty.znamka("TZ302", "No. 302 Hrad", 0, 50.1, 15.1);
	private final ProdejniMisto m = SouvislostiProTesty.misto("TZP31", "Chata", 50.2, 15.2);
	private final Souvislosti s = Souvislosti.z(List.of(SouvislostiProTesty.prodej(m, z1), SouvislostiProTesty.prodej(m, z2)));

	@Test
	public void textRadku() {
		assertThat(FormatKesoidu.souvisejici(z1, null, "Mám", true)).isEqualTo("<html>TZ301 No. 301 Rozhledna – Mám");
		assertThat(FormatKesoidu.souvisejici(z2, 2, null, false)).isEqualTo("<html><font color=\"gray\">2. TZ302 No. 302 Hrad" + JSouvisi.PRIPONA_SKRYTEHO + "</font>");
		z1.setStatus(EKesStatus.ARCHIVED);
		assertThat(FormatKesoidu.souvisejici(z1, null, null, true)).contains("<strike><font color=\"red\">No. 301 Rozhledna</font></strike>");
	}

	@Test
	public void textEscapujeHtml() {
		final Znamka zla = SouvislostiProTesty.znamka("TZ<b>", "A & <i>B</i>", 0, 50, 15);
		assertThat(FormatKesoidu.souvisejici(zla, null, "<u>", true)).isEqualTo("<html>TZ&lt;b&gt; A &amp; &lt;i&gt;B&lt;/i&gt; – &lt;u&gt;");
	}

	@Test
	public void bezSouvislostiSkryty() throws Exception {
		naEdt(() -> {
			final JSouvisi o = new JSouvisi(k -> {});
			o.napln(SouvislostiProTesty.znamka("TZ999", "Jiná", 0, 49, 14), s, null, k -> true);
			assertThat(o.isVisible()).isFalse();
			o.napln(null, s, null, k -> true);
			assertThat(o.isVisible()).isFalse();
		});
	}

	@Test
	public void mistoUkazeZnamkySeStavemZnamkaMista() throws Exception {
		naEdt(() -> {
			final JSouvisi o = new JSouvisi(k -> {});
			o.napln(m, s, null, k -> k != z2);
			assertThat(o.isVisible()).isTrue();
			assertThat(o.nadpisy()).containsExactly("Prodává (2):");
			final JList<JSouvisi.Radek> l = o.seznamy().get(0);
			assertThat(l.getModel().getSize()).isEqualTo(2);
			assertThat(l.getModel().getElementAt(0).kesoid()).isSameAs(z1);
			assertThat(l.getModel().getElementAt(0).text().replace("<br>", " ")).isEqualTo("<html>TZ301 No. 301 Rozhledna – Mám");
			assertThat(l.getModel().getElementAt(1).viditelny()).isFalse();
			assertThat(l.getModel().getElementAt(1).text().replace("<br>", " ")).endsWith(JSouvisi.PRIPONA_SKRYTEHO + "</font>");
			assertThat(l.getVisibleRowCount()).isEqualTo(2);

			o.napln(z1, s, null, k -> true);
			assertThat(o.nadpisy()).containsExactly("Prodává se v (1):");
			assertThat(o.seznamy().get(0).getModel().getElementAt(0).text().replace("<br>", " ")).isEqualTo("<html>TZP31 Chata");
		});
	}

	@Test
	public void seznamNejvysSestRadku() throws Exception {
		final List<Souvislost> mnoho = new ArrayList<>();
		for (int i = 0; i < 10; i++) {
			mnoho.add(SouvislostiProTesty.prodej(m, SouvislostiProTesty.znamka("TZ" + (400 + i), "Z" + i, 0, 50, 15)));
		}
		naEdt(() -> {
			final JSouvisi o = new JSouvisi(k -> {});
			o.napln(m, Souvislosti.z(mnoho), null, k -> true);
			assertThat(o.seznamy().get(0).getVisibleRowCount()).isEqualTo(JSouvisi.MAX_RADKU);
		});
	}

	/** Seřazený typ: zastávky (první konce) ohlašují dobrodružství (druhý konec); dobrodružství je vypíše podle pořadí, ne podle názvu. */
	@Test
	public void serazenyTypUkazePoradiUDruhehoKonce() throws Exception {
		final Znamka z3 = SouvislostiProTesty.znamka("TZ303", "No. 303 Mlýn", 0, 50.3, 15.3);
		final Souvislosti ser = Souvislosti.z(List.of(new Souvislost(SouvislostiProTesty.SERAZENY, z1, m, 2), new Souvislost(SouvislostiProTesty.SERAZENY, z3, m, 3),
				new Souvislost(SouvislostiProTesty.SERAZENY, z2, m, 1)));
		naEdt(() -> {
			final JSouvisi o = new JSouvisi(k -> {});
			o.napln(m, ser, null, k -> true);
			assertThat(o.nadpisy()).containsExactly("Zastávky (3):");
			final ListModel<JSouvisi.Radek> model = o.seznamy().get(0).getModel();
			assertThat(model.getElementAt(0).text().replace("<br>", " ")).startsWith("<html>1. TZ302");
			assertThat(model.getElementAt(1).text().replace("<br>", " ")).startsWith("<html>2. TZ301");
			assertThat(model.getElementAt(2).text().replace("<br>", " ")).startsWith("<html>3. TZ303");
			o.napln(z1, ser, null, k -> true);
			assertThat(o.nadpisy()).containsExactly("Dobrodružství (1):");
			assertThat(o.seznamy().get(0).getModel().getElementAt(0).text().replace("<br>", " ")).isEqualTo("<html>TZP31 Chata");
		});
	}

	@Test
	public void klikLevymPrejdeNaKesoidSeznamNebereFokus() throws Exception {
		final List<Kesoid> prechody = new ArrayList<>();
		naEdt(() -> {
			final JSouvisi o = new JSouvisi(prechody::add);
			o.napln(m, s, null, k -> true);
			final JList<JSouvisi.Radek> l = o.seznamy().get(0);
			assertThat(l.isFocusable()).isFalse();
			l.setSize(300, 100);
			final Rectangle druhy = l.getCellBounds(1, 1);
			final MouseEvent prave = new MouseEvent(l, MouseEvent.MOUSE_CLICKED, 0, 0, druhy.x + 2, druhy.y + 2, 1, false, MouseEvent.BUTTON3);
			final MouseEvent klik = new MouseEvent(l, MouseEvent.MOUSE_CLICKED, 0, 0, druhy.x + 2, druhy.y + 2, 1, false, MouseEvent.BUTTON1);
			for (final java.awt.event.MouseListener ml : l.getMouseListeners()) {
				ml.mouseClicked(prave);
				ml.mouseClicked(klik);
			}
		});
		assertThat(prechody).containsExactly(z2);
	}

	@Test
	public void ikonaATooltipVRadku() throws Exception {
		naEdt(() -> {
			final JSouvisi o = new JSouvisi(k -> {});
			o.napln(m, s, null, k -> true);
			final JSouvisi.Radek r = o.seznamy().get(0).getModel().getElementAt(0);
			assertThat(r.ikona()).isNull();
			assertThat(r.tooltip()).isEqualTo(z1.getMainWpt().textToolTipu());
		});
	}

	/** Související kešoid bez waypointu: řádek bez ikony a tooltipu, klik na něj nic neudělá. */
	@Test
	public void kesoidBezWaypointu() throws Exception {
		final Znamka prazdna = new Znamka();
		prazdna.setIdentifier("TZ000");
		final List<Kesoid> prechody = new ArrayList<>();
		naEdt(() -> {
			final JSouvisi o = new JSouvisi(prechody::add);
			o.napln(m, Souvislosti.z(List.of(SouvislostiProTesty.prodej(m, prazdna))), null, k -> true);
			final JList<JSouvisi.Radek> l = o.seznamy().get(0);
			final JSouvisi.Radek r = l.getModel().getElementAt(0);
			assertThat(r.ikona()).isNull();
			assertThat(r.tooltip()).isNull();
			assertThat(r.text()).isEqualTo("<html>TZ000 ");
			l.setSize(300, 100);
			final Rectangle prvni = l.getCellBounds(0, 0);
			final MouseEvent klik = new MouseEvent(l, MouseEvent.MOUSE_CLICKED, 0, 0, prvni.x + 2, prvni.y + 2, 1, false, MouseEvent.BUTTON1);
			for (final java.awt.event.MouseListener ml : l.getMouseListeners()) {
				ml.mouseClicked(klik);
			}
		});
		assertThat(prechody).isEmpty();
	}

	/**
	 * Prodejní místo na mapě s dlouhou adresou v názvu: řádek seznamu „Prodává se v“ se zalomí do šířky oddílu a nic z něj se neusekne (RC16, Karolinum). Zkouší
	 * se výchozí i široké písmo, protože šířka textu závisí na písmech systému. Hlídá se pravý okraj řádku vůči oddílu, ne šířka oddílu (ta je vždy nejvýš jeho
	 * vlastní šířka).
	 */
	@Test
	public void dlouhaAdresaMistaSeVSeznamuNeusekne() throws Exception {
		final String nazev = "Knihkupectví Karolinum, Celetná 18, Praha 1 - Staré Město, vchod z průchodu u Ovocného trhu naproti Stavovskému divadlu";
		final ProdejniMisto dlouhe = SouvislostiProTesty.misto("TZP293994", nazev, 50.087, 14.424);
		final Znamka z = SouvislostiProTesty.znamka("TZ293", "No. 293 Karolinum", 0, 50.087, 14.424);
		final Souvislosti sv = Souvislosti.z(List.of(SouvislostiProTesty.prodej(dlouhe, z)));
		final String[] klice = { "Label.font", "List.font", "Panel.font" };
		final Font[] puvodni = new Font[klice.length];
		for (int i = 0; i < klice.length; i++) {
			puvodni[i] = UIManager.getFont(klice[i]);
		}
		try {
			for (final Font pismo : new Font[] { puvodni[1], new Font("DejaVu Sans", Font.PLAIN, puvodni[1].getSize()) }) {
				for (final String k : klice) {
					UIManager.put(k, pismo);
				}
				naEdt(() -> {
					final JSouvisi o = new JSouvisi(k -> {});
					o.napln(z, sv, null, k -> true);
					assertThat(o.nadpisy()).containsExactly("Prodává se v (1):");
					o.setSize(o.getPreferredSize());
					rozvrhni(o);
					final JList<JSouvisi.Radek> l = o.seznamy().get(0);
					final String text = l.getModel().getElementAt(0).text();
					assertThat(text).contains("<br>");
					assertThat(text.replace("<html>", "").replace("<br>", " ")).isEqualTo("TZP293994 " + nazev);
					assertThat(text.split("<br>").length).isAtMost(JSouvisi.RADKU_POLOZKY);
					final Component bunka = l.getCellRenderer().getListCellRendererComponent(l, l.getModel().getElementAt(0), 0, false, false);
					final Rectangle r = SwingUtilities.convertRectangle(l, l.getCellBounds(0, 0), o);
					final int pravyOkrajViditelny = SwingUtilities.convertRectangle(l, l.getVisibleRect(), o).x + l.getVisibleRect().width;
					assertThat(bunka.getPreferredSize().width).isAtMost(r.width);
					assertThat(r.x + bunka.getPreferredSize().width).isAtMost(pravyOkrajViditelny);
					assertThat(pravyOkrajViditelny).isAtMost(o.getWidth());
				});
			}
		} finally {
			for (int i = 0; i < klice.length; i++) {
				UIManager.put(klice[i], puvodni[i]);
			}
		}
	}

	/**
	 * Známka prodávaná na třech místech, první má krátký název a další dva se zalomí (RC16, TZ1363, TZ3612): seznam ukáže všechny tři bez posuvníku. JList
	 * by výšku spočítal jako trojnásobek prvního řádku.
	 */
	@Test
	public void zalomeneRadkyBezPosuvniku() throws Exception {
		final String adresa = "Informační centrum, náměstí Svobody 1, Horní Dolní, vchod z ulice Dlouhá vedle radnice a pošty";
		final Znamka z = SouvislostiProTesty.znamka("TZ1363", "No. 1363 Mlýn", 0, 50, 15);
		final Souvislosti sv = Souvislosti.z(List.of(SouvislostiProTesty.prodej(SouvislostiProTesty.misto("TZP1", "Chata", 50, 15), z),
				SouvislostiProTesty.prodej(SouvislostiProTesty.misto("TZP2", "Za " + adresa, 50, 15), z),
				SouvislostiProTesty.prodej(SouvislostiProTesty.misto("TZP3", "Zz " + adresa, 50, 15), z)));
		naEdt(() -> {
			final JSouvisi o = new JSouvisi(k -> {});
			o.napln(z, sv, null, k -> true);
			final JList<JSouvisi.Radek> l = o.seznamy().get(0);
			assertThat(l.getModel().getSize()).isEqualTo(3);
			assertThat(l.getModel().getElementAt(0).text()).doesNotContain("<br>");
			assertThat(l.getModel().getElementAt(1).text()).contains("<br>");
			assertThat(l.getPreferredScrollableViewportSize().height).isEqualTo(l.getPreferredSize().height);
		});
	}

	/** Delší seznam než MAX_RADKU se posouvá, okno ukáže právě prvních MAX_RADKU řádků i se zalomenými. */
	@Test
	public void dlouhySeznamSeZalomenymiUkazeMaxRadku() throws Exception {
		final String adresa = "Informační centrum, náměstí Svobody 1, Horní Dolní, vchod z ulice Dlouhá vedle radnice a pošty";
		final Znamka z = SouvislostiProTesty.znamka("TZ1363", "No. 1363 Mlýn", 0, 50, 15);
		final List<Souvislost> mnoho = new ArrayList<>();
		mnoho.add(SouvislostiProTesty.prodej(SouvislostiProTesty.misto("TZP0", "A", 50, 15), z));
		for (int i = 1; i < 10; i++) {
			mnoho.add(SouvislostiProTesty.prodej(SouvislostiProTesty.misto("TZP" + i, "B" + i + " " + adresa, 50, 15), z));
		}
		naEdt(() -> {
			final JSouvisi o = new JSouvisi(k -> {});
			o.napln(z, Souvislosti.z(mnoho), null, k -> true);
			final JList<JSouvisi.Radek> l = o.seznamy().get(0);
			final Rectangle sest = l.getCellBounds(0, JSouvisi.MAX_RADKU - 1);
			assertThat(l.getPreferredScrollableViewportSize().height).isEqualTo(sest.y + sest.height + l.getInsets().bottom);
			assertThat(l.getPreferredScrollableViewportSize().height).isLessThan(l.getPreferredSize().height);
		});
	}

	/** Řádek s ikonou: ikona i tooltip jsou v buňce, text se zalomí do šířky, která po ikoně zbude. Kešoid bez waypointu ikonu nemá. */
	@Test
	public void ikonaZuziTextRadku() throws Exception {
		final Icon ikona = new ImageIcon(new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB));
		final IkonBag ikony = new IkonBag() {
			@Override
			public Icon seekIkon(final Genotyp genotyp) {
				return ikona;
			}
		};
		textVyuzijeCelouSirku(3, ikony, ikona);
		final Znamka prazdna = new Znamka();
		prazdna.setIdentifier("TZ000");
		z1.getMainWpt().computeGenotypIfNotExistsForAllRing(new Genom());
		naEdt(() -> {
			final JSouvisi o = new JSouvisi(k -> {});
			o.napln(m, Souvislosti.z(List.of(SouvislostiProTesty.prodej(m, z1), SouvislostiProTesty.prodej(m, prazdna))), ikony, k -> true);
			final JList<JSouvisi.Radek> l = o.seznamy().get(0);
			assertThat(l.getModel().getElementAt(0).ikona()).isSameAs(ikona);
			assertThat(l.getModel().getElementAt(1).ikona()).isNull();
			final JSouvisi.Radek r = l.getModel().getElementAt(0);
			final JLabel bunka = (JLabel) l.getCellRenderer().getListCellRendererComponent(l, r, 0, false, false);
			assertThat(bunka.getText()).isEqualTo(r.text());
			assertThat(bunka.getIcon()).isSameAs(ikona);
			assertThat(bunka.getToolTipText()).isEqualTo(r.tooltip());
		});
	}

	/** Seznam s posuvníkem (víc než MAX_RADKU položek): text se zalomí do šířky bez posuvníku; s právě MAX_RADKU položkami posuvník není a šířka je celá. */
	@Test
	public void posuvnikZuziTextRadku() throws Exception {
		textVyuzijeCelouSirku(JSouvisi.MAX_RADKU + 1, null, null);
		textVyuzijeCelouSirku(JSouvisi.MAX_RADKU, null, null);
	}

	/**
	 * Text řádku se zalomí právě do šířky, kterou má v rozvrženém oddílu (výřez bez okrajů seznamu a buňky, bez ikony a mezery za ní). Název místa je jedno
	 * dlouhé slovo, které se dělí po znacích: první díl má šířku přesně na řádek a druhý o pixel menší, než by se k němu vešel další znak. Každý pixel navíc
	 * nebo méně proto změní zalomení.
	 */
	private void textVyuzijeCelouSirku(final int pocet, final IkonBag ikony, final Icon ikona) throws Exception {
		final Znamka z = SouvislostiProTesty.znamka("TZ1363", "No. 1363 Mlýn", 0, 50, 15);
		final int[] sirka = new int[1];
		final FontMetrics[] fm = new FontMetrics[1];
		naEdt(() -> {
			final JList<JSouvisi.Radek> l = rozvrzenySeznam(z, "x".repeat(300), pocet, ikony);
			final JViewport vyrez = (JViewport) l.getParent();
			final JScrollPane scroll = (JScrollPane) vyrez.getParent();
			assertThat(scroll.getVerticalScrollBar().isVisible()).isEqualTo(pocet > JSouvisi.MAX_RADKU);
			final JComponent bunka = (JComponent) l.getCellRenderer().getListCellRendererComponent(l, l.getModel().getElementAt(0), 0, false, false);
			fm[0] = l.getFontMetrics(l.getFont());
			sirka[0] = vyrez.getWidth() - sirkaOkraju(l.getInsets()) - sirkaOkraju(bunka.getInsets()) - (ikona == null ? 0 : ikona.getIconWidth() + ((JLabel) bunka).getIconTextGap());
		});
		naEdt(() -> {
			final String prvni = presne(fm[0], sirka[0]);
			final String druhy = presne(fm[0], sirka[0] - fm[0].stringWidth("i") + 1);
			final JList<JSouvisi.Radek> l = rozvrzenySeznam(z, prvni + druhy + "ixxxx", pocet, ikony);
			assertThat(l.getModel().getElementAt(0).text()).isEqualTo("<html>TZP0<br>" + prvni + "<br>" + druhy + "<br>ixxxx");
			final Component bunka = l.getCellRenderer().getListCellRendererComponent(l, l.getModel().getElementAt(0), 0, false, false);
			assertThat(bunka.getPreferredSize().width).isAtMost(l.getParent().getWidth() - sirkaOkraju(l.getInsets()));
		});
	}

	/** Oddíl známky prodávané na {@code pocet} místech stejného názvu, rozvržený bez okna; vrátí seznam míst. */
	private static JList<JSouvisi.Radek> rozvrzenySeznam(final Znamka z, final String nazev, final int pocet, final IkonBag ikony) {
		final List<Souvislost> sv = new ArrayList<>();
		for (int i = 0; i < pocet; i++) {
			final ProdejniMisto misto = SouvislostiProTesty.misto("TZP" + i, nazev, 50, 15);
			misto.getMainWpt().computeGenotypIfNotExistsForAllRing(new Genom());
			sv.add(SouvislostiProTesty.prodej(misto, z));
		}
		final JSouvisi o = new JSouvisi(k -> {});
		o.napln(z, Souvislosti.z(sv), ikony, k -> true);
		// V detailu je oddíl roztažený na šířku karet pluginů (25 velikostí písma), i když je jeho obsah užší.
		o.setSize(Math.round(o.getFont().getSize2D() * 25), o.getPreferredSize().height);
		rozvrhni(o);
		final JList<JSouvisi.Radek> l = o.seznamy().get(0);
		assertThat(l.getModel().getSize()).isEqualTo(pocet);
		return l;
	}

	/** Slovo ze znaků bez mezer se šířkou přesně {@code sirka} pixelů. */
	private static String presne(final FontMetrics fm, final int sirka) {
		final String[] slova = new String[sirka + 1];
		slova[0] = "";
		for (int w = 1; w <= sirka; w++) {
			for (final char c : "xiltmnrfeo".toCharArray()) {
				final int wc = fm.charWidth(c);
				if (wc > 0 && wc <= w && slova[w - wc] != null) {
					slova[w] = slova[w - wc] + c;
					break;
				}
			}
		}
		assertWithMessage("šířku " + sirka + " jde složit ze znaků").that(slova[sirka]).isNotNull();
		assertWithMessage("šířka textu je součet šířek znaků").that(fm.stringWidth(slova[sirka])).isEqualTo(sirka);
		return slova[sirka];
	}

	private static int sirkaOkraju(final Insets i) {
		return i.left + i.right;
	}

	/** Rozvržení celého stromu komponent bez okna. */
	private static void rozvrhni(final Container c) {
		c.doLayout();
		for (final Component k : c.getComponents()) {
			if (k instanceof final Container sub) {
				rozvrhni(sub);
			}
		}
	}

	static void naEdt(final Runnable r) throws Exception {
		try {
			SwingUtilities.invokeAndWait(r);
		} catch (final InvocationTargetException e) {
			if (e.getCause() instanceof Error) {
				throw (Error) e.getCause();
			}
			throw new AssertionError(e.getCause());
		}
	}
}
