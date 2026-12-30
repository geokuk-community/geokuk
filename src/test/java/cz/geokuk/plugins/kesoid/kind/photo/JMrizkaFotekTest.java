package cz.geokuk.plugins.kesoid.kind.photo;

import static com.google.common.truth.Truth.assertThat;
import static cz.geokuk.plugins.kesoid.kind.photo.FotkyUNalezuTest.naEdt;
import static cz.geokuk.plugins.kesoid.kind.photo.FotkyUNalezuTest.seznam;

import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import javax.swing.*;

import org.junit.Test;

import cz.geokuk.plugins.kesoid.importek.KatalogFotek.FotkaVKatalogu;

/** Mřížka náhledů v okénku fotek z nálezu: kdy se ukáže, klávesy, výběr společný s fotkou, Esc. */
public class JMrizkaFotekTest {

	/** Rozložený prohlížeč; mřížka má víc sloupců i řádků. */
	private static JProhlizecFotekNalezu prohlizec(final int fotek) {
		final JProhlizecFotekNalezu p = new JProhlizecFotekNalezu(new NahledyFotek());
		p.ukaz(seznam(fotek), 0);
		p.setSize(900, 700);
		rozloz(p);
		return p;
	}

	private static void rozloz(final java.awt.Container c) {
		c.doLayout();
		for (final java.awt.Component k : c.getComponents()) {
			if (k instanceof final java.awt.Container cc) {
				rozloz(cc);
			}
		}
	}

	private static void stiskni(final JComponent c, final KeyStroke klavesa) {
		final Object jmeno = c.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(klavesa);
		assertThat(jmeno).isNotNull();
		c.getActionMap().get(jmeno).actionPerformed(new ActionEvent(c, ActionEvent.ACTION_PERFORMED, ""));
	}

	private static void stiskni(final JComponent c, final int klavesa) {
		stiskni(c, KeyStroke.getKeyStroke(klavesa, 0));
	}

	@Test
	public void mrizkaOdTrinactiFotek() throws Exception {
		naEdt(() -> {
			final JProhlizecFotekNalezu p = new JProhlizecFotekNalezu(new NahledyFotek());
			p.ukaz(seznam(JProhlizecFotekNalezu.MRIZKA_OD - 1), 0);
			assertThat(p.jeVMrizce()).isFalse();
			p.ukaz(seznam(JProhlizecFotekNalezu.MRIZKA_OD), 0);
			assertThat(p.jeVMrizce()).isTrue();
			assertThat(p.mrizka().isVisible()).isTrue();
			assertThat(p.platno().isVisible()).isFalse();
		});
	}

	/** Šipky, PgUp a PgDn posouvají po řádcích a stránkách, Home a End na kraj; vybraná buňka je vždy vidět. */
	@Test
	public void klavesyVMrizce() throws Exception {
		naEdt(() -> {
			final JProhlizecFotekNalezu p = prohlizec(50);
			final JMrizkaFotek m = p.mrizka();
			final int sloupcu = m.sloupcu();
			final int radku = m.radkuNaStranku();
			assertThat(sloupcu).isGreaterThan(1);
			stiskni(p, KeyEvent.VK_UP);
			assertThat(p.vybrana()).isEqualTo(0);
			stiskni(p, KeyEvent.VK_DOWN);
			assertThat(p.vybrana()).isEqualTo(sloupcu);
			stiskni(p, KeyEvent.VK_RIGHT);
			assertThat(p.vybrana()).isEqualTo(sloupcu + 1);
			stiskni(p, KeyEvent.VK_PAGE_DOWN);
			assertThat(p.vybrana()).isEqualTo(Math.min(49, sloupcu + 1 + radku * sloupcu));
			stiskni(p, KeyEvent.VK_END);
			assertThat(p.vybrana()).isEqualTo(49);
			assertThat(m.seznam().getSelectedIndex()).isEqualTo(49);
			rozloz(p);
			final Rectangle bunka = m.seznam().getCellBounds(49, 49);
			assertThat(m.getViewport().getViewRect().contains(bunka)).isTrue();
			stiskni(p, KeyEvent.VK_PAGE_UP);
			assertThat(p.vybrana()).isEqualTo(Math.max(49 % sloupcu, 49 - radku * sloupcu));
			stiskni(p, KeyEvent.VK_HOME);
			assertThat(p.vybrana()).isEqualTo(0);
			rozloz(p);
			assertThat(m.getViewport().getViewRect().contains(m.seznam().getCellBounds(0, 0))).isTrue();
		});
	}

	/** Výběr se zachová při přechodu mřížka → fotka → mřížka; otočení a zoom v mřížce nic nedělají. */
	@Test
	public void vyberSeZachovaPriPrepnuti() throws Exception {
		naEdt(() -> {
			final JProhlizecFotekNalezu p = prohlizec(20);
			stiskni(p, KeyEvent.VK_DOWN);
			stiskni(p, KeyEvent.VK_RIGHT);
			final int vybrana = p.vybrana();
			stiskni(p, KeyStroke.getKeyStroke(KeyEvent.VK_R, 0));
			stiskni(p, KeyStroke.getKeyStroke('+'));
			assertThat(p.platno().getOtoceni()).isEqualTo(0);
			assertThat(p.platno().jePrizpusobena()).isTrue();
			stiskni(p, KeyEvent.VK_ENTER);
			assertThat(p.jeVMrizce()).isFalse();
			assertThat(p.vybrana()).isEqualTo(vybrana);
			assertThat(p.popis()).startsWith((vybrana + 1) + " / 20: ");
			p.posun(1);
			stiskni(p, KeyEvent.VK_G);
			assertThat(p.jeVMrizce()).isTrue();
			assertThat(p.mrizka().seznam().getSelectedIndex()).isEqualTo(vybrana + 1);
			// Ve fotce šipky nahoru a dolů výběr nemění.
			stiskni(p, KeyEvent.VK_G);
			stiskni(p, KeyEvent.VK_DOWN);
			assertThat(p.vybrana()).isEqualTo(vybrana + 1);
		});
	}

	/** Esc ve fotce se vrátí do mřížky, jen když se okénko otevřelo v mřížce; v mřížce okénko zavře. */
	@Test
	public void escPodleToho() throws Exception {
		naEdt(() -> {
			final JProhlizecFotekNalezu p = prohlizec(20);
			assertThat(p.zpet()).isFalse();
			stiskni(p, KeyEvent.VK_ENTER);
			assertThat(p.zpet()).isTrue();
			assertThat(p.jeVMrizce()).isTrue();

			final JProhlizecFotekNalezu malo = prohlizec(5);
			assertThat(malo.jeVMrizce()).isFalse();
			stiskni(malo, KeyEvent.VK_G);
			assertThat(malo.jeVMrizce()).isTrue();
			stiskni(malo, KeyEvent.VK_ENTER);
			assertThat(malo.zpet()).isFalse();
		});
	}

	/** Esc v okénku: z fotky otevřené z mřížky zpět do mřížky, z mřížky zavře. */
	@Test
	public void escVOkenku() throws Exception {
		org.junit.Assume.assumeFalse("bez displeje", java.awt.GraphicsEnvironment.isHeadless());
		final OknoFotekNalezu[] o = new OknoFotekNalezu[1];
		try {
			naEdt(() -> {
				o[0] = new OknoFotekNalezu(null, new NahledyFotek(), OknoFotekNalezu.Ulozeni.ZADNE);
				o[0].ukaz("GC1 Keš", seznam(20), 0);
				stiskni(((JProhlizecFotekNalezu) o[0].getContentPane()), KeyEvent.VK_ENTER);
				final JRootPane r = o[0].getRootPane();
				final Action esc = r.getActionMap().get(r.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0)));
				esc.actionPerformed(new ActionEvent(r, ActionEvent.ACTION_PERFORMED, ""));
				assertThat(o[0].isVisible()).isTrue();
				assertThat(((JProhlizecFotekNalezu) o[0].getContentPane()).jeVMrizce()).isTrue();
				esc.actionPerformed(new ActionEvent(r, ActionEvent.ACTION_PERFORMED, ""));
				assertThat(o[0].isVisible()).isFalse();
			});
		} finally {
			naEdt(() -> {
				if (o[0] != null) {
					o[0].dispose();
				}
			});
		}
	}

	/** Klik vybere, dvojklik otevře fotku. */
	@Test
	public void klikADvojklik() throws Exception {
		naEdt(() -> {
			final JProhlizecFotekNalezu p = prohlizec(20);
			final JList<FotkaVKatalogu> s = p.mrizka().seznam();
			final Rectangle r = s.getCellBounds(3, 3);
			p.mrizka().stisk(new java.awt.Point(r.x + 5, r.y + 5), 1);
			assertThat(p.vybrana()).isEqualTo(3);
			assertThat(p.jeVMrizce()).isTrue();
			p.mrizka().stisk(new java.awt.Point(r.x + 5, r.y + 5), 2);
			assertThat(p.jeVMrizce()).isFalse();
			assertThat(p.vybrana()).isEqualTo(3);
		});
	}

	@Test
	public void oRadky() {
		// 10 fotek po 4: řádky 0–3, 4–7, 8–9.
		assertThat(JMrizkaFotek.oRadky(1, 10, 4, 1)).isEqualTo(5);
		assertThat(JMrizkaFotek.oRadky(6, 10, 4, 1)).isEqualTo(9);
		assertThat(JMrizkaFotek.oRadky(5, 10, 4, 1)).isEqualTo(9);
		assertThat(JMrizkaFotek.oRadky(9, 10, 4, 1)).isEqualTo(9);
		assertThat(JMrizkaFotek.oRadky(9, 10, 4, -1)).isEqualTo(5);
		assertThat(JMrizkaFotek.oRadky(2, 10, 4, -1)).isEqualTo(2);
		assertThat(JMrizkaFotek.oRadky(9, 10, 4, -5)).isEqualTo(1);
		assertThat(JMrizkaFotek.oRadky(0, 10, 4, 5)).isEqualTo(8);
		assertThat(JMrizkaFotek.oRadky(0, 0, 4, 1)).isEqualTo(0);
	}

	/** Pod náhledem je čas, u první fotky dne i den; fotka bez polohy má značku. */
	@Test
	public void popisky() {
		final List<FotkaVKatalogu> f = new ArrayList<>(seznam(2));
		f.add(new FotkaVKatalogu("/nic/a.jpg", null, LocalDateTime.of(2026, 6, 1, 11, 5), null, 0, null));
		f.add(new FotkaVKatalogu("/nic/b.jpg", f.get(0).poloha(), LocalDateTime.of(2026, 6, 2, 8, 0), null, 0, null));
		assertThat(JMrizkaFotek.popisek(f, 0)).isEqualTo("1. 6. 10:00");
		assertThat(JMrizkaFotek.popisek(f, 1)).isEqualTo("10:01");
		assertThat(JMrizkaFotek.popisek(f, 2)).isEqualTo("11:05 · bez polohy · podle času");
		assertThat(JMrizkaFotek.popisek(f, 3)).isEqualTo("2. 6. 8:00");
	}
}
