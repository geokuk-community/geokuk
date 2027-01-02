package cz.geokuk.plugins.kesoid.kind.photo;

import static com.google.common.truth.Truth.assertThat;
import static cz.geokuk.plugins.kesoid.kind.photo.FotkyUNalezuTest.naEdt;

import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JComponent;
import javax.swing.KeyStroke;

import org.junit.Test;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek.CasoveOkno;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek.FotkaVKatalogu;
import cz.geokuk.plugins.kesoid.kind.kes.Kes;

/** Lišta zúžení: výchozí volba, přepnutí tlačítkem i Alt+číslem, počet, osa jen s časem nálezu a víc fotkami, event bez lišty. */
public class JZuzeniFotekTest {

	private static final ZoneId PRAHA = ZoneId.of("Europe/Prague");

	private static List<FotkaVKatalogu> fotky(final int... minutyPoDvanacte) {
		final List<FotkaVKatalogu> s = new ArrayList<>();
		for (final int m : minutyPoDvanacte) {
			s.add(new FotkaVKatalogu("/f/" + m + ".jpg", new Wgs(49.5, 16.25), LocalDateTime.of(2026, 6, 1, 12, 0).plusMinutes(m), null, 0, null));
		}
		return s;
	}

	private static ZuzeniFotek zuzeni(final String nalez) {
		final Kes a = ZuzeniFotekTest.tradicni("GC1A", "2026-06-01T11:40");
		final Kes b = ZuzeniFotekTest.tradicni("GC1B", nalez);
		return ZuzeniFotek.pro(b, new PoradiNalezu(List.of(a, b), NastaveniFotekKNalezu.VYCHOZI, PRAHA), PRAHA, NastaveniFotekKNalezu.VYCHOZI);
	}

	@Test
	public void prepinaZuzeni() throws Exception {
		final List<List<FotkaVKatalogu>> zmeny = new ArrayList<>();
		naEdt(() -> {
			final JZuzeniFotek lista = new JZuzeniFotek(zmeny::add, f -> {});
			// Nález ve 13:10, předchozí v 11:40: fotky v 11:30, 12:50, 13:20 a 14:30.
			final List<FotkaVKatalogu> vsechny = fotky(-30, 50, 80, 150);
			lista.nastav(vsechny, zuzeni("2026-06-01T13:10"));
			assertThat(lista.isVisible()).isTrue();
			assertThat(lista.osa().isVisible()).isTrue();
			assertThat(lista.nazvyVoleb()).containsExactly("Do sousedních", "±30 min", "±1 h", "Celé ±2 h", "Celý den").inOrder();
			assertThat(lista.zvolena()).isEqualTo(0);
			assertThat(zmeny.get(0)).containsExactly(vsechny.get(1), vsechny.get(2), vsechny.get(3)).inOrder();
			assertThat(lista.pocet()).isEqualTo("3 z 4 fotek");

			lista.zvol(1);
			assertThat(zmeny.get(1)).containsExactly(vsechny.get(1), vsechny.get(2)).inOrder();
			final Object akce = lista.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(KeyStroke.getKeyStroke(KeyEvent.VK_4, InputEvent.ALT_DOWN_MASK));
			lista.getActionMap().get(akce).actionPerformed(new ActionEvent(lista, 0, ""));
			assertThat(lista.zvolena()).isEqualTo(3);
			assertThat(zmeny.get(2)).isEqualTo(vsechny);
			assertThat(lista.pocet()).isEqualTo("4 fotky");
		});
	}

	private static void klikni(final JOsaNalezu osa, final int x) {
		osa.dispatchEvent(new MouseEvent(osa, MouseEvent.MOUSE_CLICKED, 0, 0, x, 20, 1, false, MouseEvent.BUTTON1));
	}

	/** Skrytá lišta (okénko čeká na zúžení nové keše) na Alt+číslo nereaguje. */
	@Test
	public void skrytaListaNereagujeNaKlavesy() throws Exception {
		final List<List<FotkaVKatalogu>> zmeny = new ArrayList<>();
		naEdt(() -> {
			final JZuzeniFotek lista = new JZuzeniFotek(zmeny::add, f -> {});
			lista.nastav(fotky(50, 60), zuzeni("2026-06-01T13:10"));
			lista.skryj();
			final Object akce = lista.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(KeyStroke.getKeyStroke(KeyEvent.VK_2, InputEvent.ALT_DOWN_MASK));
			lista.getActionMap().get(akce).actionPerformed(new ActionEvent(lista, 0, ""));
			assertThat(lista.isVisible()).isFalse();
			assertThat(zmeny).hasSize(1);
		});
	}

	@Test
	public void osaJenSCasemAViceFotkami() throws Exception {
		naEdt(() -> {
			final JZuzeniFotek lista = new JZuzeniFotek(f -> {}, f -> {});
			lista.nastav(fotky(50), zuzeni("2026-06-01T13:10"));
			assertThat(lista.isVisible()).isTrue();
			assertThat(lista.osa().isVisible()).isFalse();
			lista.nastav(fotky(50, 60), zuzeni("20260601"));
			assertThat(lista.nazvyVoleb()).containsExactly("Do sousedních", "Den nálezu", "Celé ±1 den").inOrder();
			assertThat(lista.osa().isVisible()).isFalse();
			lista.nastav(fotky(50, 60), ZuzeniFotek.ZADNE);
			assertThat(lista.isVisible()).isFalse();
		});
	}

	/** Celý den (Alt+5) ukáže všechny fotky dne a osu dne, ostatní volby zase jen fotky u keše. */
	@Test
	public void celyDenAlt5() throws Exception {
		final List<List<FotkaVKatalogu>> zmeny = new ArrayList<>();
		naEdt(() -> {
			final JZuzeniFotek lista = new JZuzeniFotek(zmeny::add, f -> {});
			final List<FotkaVKatalogu> uKese = fotky(50, 80);
			final List<FotkaVKatalogu> dne = fotky(-240, 50, 80, 300);
			lista.nastav(uKese, dne, zuzeni("2026-06-01T13:10"));
			assertThat(lista.nazvyVoleb().get(4)).isEqualTo("Celý den");
			final Object akce = lista.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(KeyStroke.getKeyStroke(KeyEvent.VK_5, InputEvent.ALT_DOWN_MASK));
			lista.getActionMap().get(akce).actionPerformed(new ActionEvent(lista, ActionEvent.ACTION_PERFORMED, ""));
			assertThat(lista.zvolena()).isEqualTo(4);
			assertThat(zmeny.get(zmeny.size() - 1)).isEqualTo(dne);
			assertThat(lista.pocet()).isEqualTo("4 fotky");
			final JOsaNalezu osa = lista.osa();
			osa.setSize(424, 46);
			// Osa dne od 8:00 (fotka v 8:00) do 17:00 (fotka v 17:00).
			assertThat(osa.x(LocalDateTime.of(2026, 6, 1, 8, 0))).isEqualTo(12);
			assertThat(osa.fotkaU(osa.x(LocalDateTime.of(2026, 6, 1, 17, 0)))).isEqualTo(dne.get(3));
			lista.zvol(3);
			assertThat(zmeny.get(zmeny.size() - 1)).isEqualTo(uKese);
			// Osa je zase ±2 h kolem nálezu ve 13:10.
			assertThat(osa.x(LocalDateTime.of(2026, 6, 1, 11, 10))).isEqualTo(12);
			assertThat(osa.fotkaU(424)).isEqualTo(uKese.get(1));
		});
	}

	/** Tažení konce pruhu přidá volbu „Vlastní …“ (Alt+6), další tažení ji nahradí, dvojklik a nový výběr ji zahodí. */
	@Test
	public void vlastniZTazeni() throws Exception {
		final List<List<FotkaVKatalogu>> zmeny = new ArrayList<>();
		naEdt(() -> {
			final JZuzeniFotek lista = new JZuzeniFotek(zmeny::add, f -> {});
			final List<FotkaVKatalogu> uKese = fotky(50, 80, 150);
			// Fotka ve 13:00 je jen mezi fotkami dne.
			final List<FotkaVKatalogu> dne = fotky(-240, 50, 60, 80, 150, 300);
			final ZuzeniFotek z = zuzeni("2026-06-01T13:10");
			lista.nastav(uKese, dne, z);
			final JOsaNalezu osa = lista.osa();
			osa.setFont(new java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.PLAIN, 12));
			lista.zvol(1);
			int y = rozvrhni(osa);
			JOsaNalezuTest.tahni(osa, osa.x(LocalDateTime.of(2026, 6, 1, 13, 40, 1)), osa.x(LocalDateTime.of(2026, 6, 1, 14, 16)), y);
			assertThat(lista.nazvyVoleb()).hasSize(6);
			assertThat(lista.nazvyVoleb().get(5)).isEqualTo("Vlastní 12:40–14:15");
			assertThat(lista.zvolena()).isEqualTo(5);
			assertThat(zmeny.get(zmeny.size() - 1)).containsExactly(uKese.get(0), uKese.get(1)).inOrder();
			lista.zvol(0);
			final Object akce = lista.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(KeyStroke.getKeyStroke(KeyEvent.VK_6, InputEvent.ALT_DOWN_MASK));
			lista.getActionMap().get(akce).actionPerformed(new ActionEvent(lista, ActionEvent.ACTION_PERFORMED, ""));
			assertThat(lista.zvolena()).isEqualTo(5);
			// Na ose dne vybírá ze všech fotek dne a další tažení volbu nahradí.
			lista.zvol(4);
			y = rozvrhni(osa);
			final CasoveOkno pruh = java.util.Objects.requireNonNull(osa.pruh(), "pruh Celého dne");
			JOsaNalezuTest.tahni(osa, osa.x(pruh.doCasu()), osa.x(LocalDateTime.of(2026, 6, 1, 14, 0)), y);
			assertThat(lista.nazvyVoleb()).hasSize(6);
			assertThat(lista.nazvyVoleb().get(5)).isEqualTo("Vlastní " + String.format("%d:%02d", pruh.od().getHour(), pruh.od().getMinute()) + "–14:00");
			assertThat(zmeny.get(zmeny.size() - 1)).containsExactly(dne.get(0), dne.get(1), dne.get(2), dne.get(3)).inOrder();
			// Dvojklik na osu vrátí Do sousedních.
			final MouseEvent dvakrat = new MouseEvent(osa, MouseEvent.MOUSE_CLICKED, 0, 0, osa.x(LocalDateTime.of(2026, 6, 1, 14, 30)) + 40, y, 2, false, MouseEvent.BUTTON1);
			for (final java.awt.event.MouseListener l : osa.getMouseListeners()) {
				l.mousePressed(dvakrat);
				l.mouseReleased(dvakrat);
				l.mouseClicked(dvakrat);
			}
			assertThat(lista.zvolena()).isEqualTo(0);
			assertThat(lista.nazvyVoleb()).hasSize(5);
			lista.zvol(1);
			y = rozvrhni(osa);
			JOsaNalezuTest.tahni(osa, osa.x(LocalDateTime.of(2026, 6, 1, 13, 40, 1)), osa.x(LocalDateTime.of(2026, 6, 1, 14, 16)), y);
			lista.nastav(uKese, dne, z);
			assertThat(lista.nazvyVoleb()).hasSize(5);
			assertThat(lista.zvolena()).isEqualTo(0);
			// Tažení po novém výběru přidá vlastní volbu za všechny běžné.
			lista.zvol(1);
			y = rozvrhni(osa);
			JOsaNalezuTest.tahni(osa, osa.x(LocalDateTime.of(2026, 6, 1, 13, 40, 1)), osa.x(LocalDateTime.of(2026, 6, 1, 14, 16)), y);
			assertThat(lista.nazvyVoleb()).hasSize(6);
			assertThat(lista.nazvyVoleb().get(4)).isEqualTo("Celý den");
			assertThat(lista.nazvyVoleb().get(5)).isEqualTo("Vlastní 12:40–14:15");
		});
	}

	/** Velikost osy podle jejího rozvržení po přepnutí volby; vrátí svislou polohu osy. */
	private static int rozvrhni(final JOsaNalezu osa) {
		osa.setSize(424, 10);
		osa.setSize(424, osa.getPreferredSize().height);
		return JOsaNalezuTest.osaY(osa);
	}

	/** Klik na osu vybere nejbližší fotku ve zvoleném zúžení. */
	@Test
	public void klikNaOsuVybereFotku() throws Exception {
		final List<FotkaVKatalogu> vybrane = new ArrayList<>();
		naEdt(() -> {
			final JZuzeniFotek lista = new JZuzeniFotek(f -> {}, vybrane::add);
			final List<FotkaVKatalogu> vsechny = fotky(-30, 50, 80, 150);
			lista.nastav(vsechny, zuzeni("2026-06-01T13:10"));
			final JOsaNalezu osa = lista.osa();
			osa.setSize(424, 46);
			klikni(osa, osa.x(vsechny.get(2).porizeno()) + 3);
			// Fotka v 11:30 je mimo výchozí zúžení, klik u ní vybere nejbližší v něm.
			klikni(osa, osa.x(vsechny.get(0).porizeno()));
			lista.zvol(3);
			klikni(osa, osa.x(vsechny.get(0).porizeno()));
			assertThat(vybrane).containsExactly(vsechny.get(2), vsechny.get(1), vsechny.get(0)).inOrder();
			final java.awt.image.BufferedImage obr = new java.awt.image.BufferedImage(424, 46, java.awt.image.BufferedImage.TYPE_INT_ARGB);
			final java.awt.Graphics2D g = obr.createGraphics();
			osa.paint(g);
			g.dispose();
		});
	}
}
