package cz.geokuk.plugins.kesoid.detail;

import static com.google.common.truth.Truth.assertThat;

import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.List;

import javax.swing.*;

import org.junit.Test;

import cz.geokuk.plugins.kesoid.*;
import cz.geokuk.plugins.kesoid.kind.znamka.ProdejniMisto;
import cz.geokuk.plugins.kesoid.kind.znamka.Znamka;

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
			assertThat(l.getModel().getElementAt(0).text()).isEqualTo("<html>TZ301 No. 301 Rozhledna – Mám");
			assertThat(l.getModel().getElementAt(1).viditelny()).isFalse();
			assertThat(l.getModel().getElementAt(1).text()).endsWith(JSouvisi.PRIPONA_SKRYTEHO + "</font>");
			assertThat(l.getVisibleRowCount()).isEqualTo(2);

			o.napln(z1, s, null, k -> true);
			assertThat(o.nadpisy()).containsExactly("Prodává se v (1):");
			assertThat(o.seznamy().get(0).getModel().getElementAt(0).text()).isEqualTo("<html>TZP31 Chata");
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
			assertThat(model.getElementAt(0).text()).startsWith("<html>1. TZ302");
			assertThat(model.getElementAt(1).text()).startsWith("<html>2. TZ301");
			assertThat(model.getElementAt(2).text()).startsWith("<html>3. TZ303");
			o.napln(z1, ser, null, k -> true);
			assertThat(o.nadpisy()).containsExactly("Dobrodružství (1):");
			assertThat(o.seznamy().get(0).getModel().getElementAt(0).text()).isEqualTo("<html>TZP31 Chata");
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
