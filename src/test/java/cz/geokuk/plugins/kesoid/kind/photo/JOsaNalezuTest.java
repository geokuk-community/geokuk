package cz.geokuk.plugins.kesoid.kind.photo;

import static com.google.common.truth.Truth.assertThat;
import static cz.geokuk.plugins.kesoid.kind.photo.FotkyUNalezuTest.naEdt;

import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import cz.geokuk.plugins.kesoid.importek.KatalogFotek.FotkaVKatalogu;

import cz.geokuk.plugins.kesoid.importek.KatalogFotek.CasoveOkno;
import cz.geokuk.plugins.kesoid.kind.kes.Kes;

/** Popisky nálezů na ose: kódy a časy, dokud se vejdou (i zkrácené), jinak čísla s legendou; rozhoduje šířka osy. */
public class JOsaNalezuTest {

	private static final ZoneId PRAHA = ZoneId.of("Europe/Prague");

	private static Kes kes(final String id, final String nazev, final LocalDateTime nalez) {
		final Kes k = ZuzeniFotekTest.tradicni(id, nalez.toString());
		k.getMainWpt().setNazev(nazev);
		return k;
	}

	/** Osa nálezu v indexu {@code nalez} ze série nálezů po {@code minut} minutách od 12:00. */
	private static JOsaNalezu osa(final int nalezu, final int minut, final int nalez) {
		final List<Kes> kese = new ArrayList<>();
		for (int i = 0; i < nalezu; i++) {
			kese.add(kes("GC" + (100 + i), "Keš číslo " + i, LocalDateTime.of(2026, 6, 1, 12, 0).plusMinutes((long) i * minut)));
		}
		final ZuzeniFotek z = ZuzeniFotek.pro(kese.get(nalez), new PoradiNalezu(kese, NastaveniFotekKNalezu.VYCHOZI, PRAHA), PRAHA, NastaveniFotekKNalezu.VYCHOZI);
		final JOsaNalezu osa = new JOsaNalezu(f -> {});
		osa.nastav(z.osa(), List.of());
		return osa;
	}

	/** Písmo s pevnou šířkou 6 px na znak, aby rozvržení nezáviselo na písmech systému. */
	private static FontMetrics pismo() {
		return new FontMetrics(new Font(Font.MONOSPACED, Font.PLAIN, 11)) {
			private static final long serialVersionUID = 1L;

			@Override
			public int stringWidth(final String str) {
				return 6 * str.length();
			}

			@Override
			public int getAscent() {
				return 10;
			}

			@Override
			public int getDescent() {
				return 3;
			}

			@Override
			public int getHeight() {
				return 14;
			}
		};
	}

	@Test
	public void maloNalezuMaKodACas() throws Exception {
		naEdt(() -> {
			// Nálezy ve 12:00, 13:30 a 15:00, osa 11:30–15:30 kolem prostředního.
			final JOsaNalezu.Rozvrzeni r = osa(3, 90, 1).rozvrzeni(pismo(), 600);
			assertThat(r.legenda()).isFalse();
			assertThat(r.radku()).isEqualTo(1);
			assertThat(r.nadOsou().stream().map(JOsaNalezu.Popisek::text).toList()).containsExactly("nález GC101 13:30", "GC100 12:00", "GC102 15:00").inOrder();
		});
	}

	@Test
	public void hustaSerieMaCislaALegendu() throws Exception {
		naEdt(() -> {
			// 15 nálezů po 8 minutách, osa ±2 h kolem 13:04 je všechny obsahuje.
			final JOsaNalezu osa = osa(15, 8, 8);
			final JOsaNalezu.Rozvrzeni r = osa.rozvrzeni(pismo(), 424);
			assertThat(r.legenda()).isTrue();
			assertThat(r.nadOsou().stream().map(JOsaNalezu.Popisek::text).toList()).containsExactly("1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12", "13", "14", "15")
					.inOrder();
			assertThat(r.vLegende().get(8).text()).isEqualTo("9 13:04 GC108 Keš číslo 8");
			assertThat(r.radkuLegendy()).isGreaterThan(1);
			for (final JOsaNalezu.Popisek p : r.vLegende()) {
				assertThat(p.x() + pismo().stringWidth(p.text())).isAtMost(424);
			}
		});
	}

	/** Stejné nálezy na široké ose s kódy, na úzké s legendou. */
	@Test
	public void rozhodujeSirka() throws Exception {
		naEdt(() -> {
			final JOsaNalezu osa = osa(15, 8, 8);
			final JOsaNalezu.Rozvrzeni siroka = osa.rozvrzeni(pismo(), 3000);
			assertThat(siroka.legenda()).isFalse();
			assertThat(siroka.nadOsou()).hasSize(15);
			assertThat(osa.rozvrzeni(pismo(), 424).legenda()).isTrue();
		});
	}

	/** Blízké nálezy se rozloží do dvou řádků a zkrátí; nález má přednost a zůstane celý. */
	@Test
	public void blizkeNalezyZkrati() throws Exception {
		naEdt(() -> {
			// Pět nálezů po 30 minutách od 12:00, nález ve 13:30.
			final JOsaNalezu.Rozvrzeni r = osa(5, 30, 3).rozvrzeni(pismo(), 424);
			assertThat(r.legenda()).isFalse();
			assertThat(r.radku()).isEqualTo(2);
			final List<String> texty = r.nadOsou().stream().map(JOsaNalezu.Popisek::text).toList();
			assertThat(texty.get(0)).isEqualTo("nález GC103 13:30");
			assertThat(texty).contains("GC102");
			assertThat(texty).hasSize(5);
			for (final JOsaNalezu.Popisek a : r.nadOsou()) {
				for (final JOsaNalezu.Popisek b : r.nadOsou()) {
					if (a != b && a.radek() == b.radek()) {
						final boolean prekryv = a.x() < b.x() + pismo().stringWidth(b.text()) && b.x() < a.x() + pismo().stringWidth(a.text());
						assertThat(prekryv).isFalse();
					}
				}
			}
		});
	}

	/** Na úzké ose se nevejde ani jedna strana, popisek se zkrátí a nepřeteče okraje. */
	@Test
	public void popisekNepreteceOkraj() throws Exception {
		naEdt(() -> {
			final JOsaNalezu.Rozvrzeni r = osa(1, 0, 0).rozvrzeni(pismo(), 100);
			assertThat(r.legenda()).isFalse();
			assertThat(r.nadOsou()).hasSize(1);
			final JOsaNalezu.Popisek p = r.nadOsou().get(0);
			assertThat(p.text()).isEqualTo("GC100");
			assertThat(p.x()).isAtLeast(0);
			assertThat(p.x() + pismo().stringWidth(p.text())).isAtMost(100);
		});
	}

	/** Značky před začátkem a na konci rozsahu (konec do rozsahu nepatří) na ose nejsou. */
	@Test
	public void znackaMimoRozsahNeniNaOse() throws Exception {
		naEdt(() -> {
			final LocalDateTime nalez = LocalDateTime.of(2026, 6, 1, 13, 30);
			final ZuzeniFotek.Osa o = new ZuzeniFotek.Osa(new CasoveOkno(nalez.minusHours(2), nalez.plusHours(2)), new ZuzeniFotek.Znacka(nalez, "GC1", "GC1"),
					List.of(new ZuzeniFotek.Znacka(nalez.minusHours(2).minusMinutes(1), "GC0", "GC0"), new ZuzeniFotek.Znacka(nalez.plusHours(2), "GC2", "GC2")));
			final JOsaNalezu osa = new JOsaNalezu(f -> {});
			osa.nastav(o, List.of());
			assertThat(osa.rozvrzeni(pismo(), 600).nadOsou().stream().map(JOsaNalezu.Popisek::text).toList()).containsExactly("nález GC1 13:30");
		});
	}

	/** Klik na čárku nebo popisek nálezu předá nález, ne fotku; najetí ukáže název a čas. */
	@Test
	public void klikNaNalez() throws Exception {
		naEdt(() -> {
			final List<FotkaVKatalogu> vybrane = new ArrayList<>();
			final List<ZuzeniFotek.Znacka> nalezy = new ArrayList<>();
			final List<Kes> kese = new ArrayList<>();
			for (int i = 0; i < 3; i++) {
				kese.add(kes("GC" + (100 + i), "Keš číslo " + i, LocalDateTime.of(2026, 6, 1, 12, 0).plusMinutes(i * 90L)));
			}
			final ZuzeniFotek z = ZuzeniFotek.pro(kese.get(1), new PoradiNalezu(kese, NastaveniFotekKNalezu.VYCHOZI, PRAHA), PRAHA, NastaveniFotekKNalezu.VYCHOZI);
			final FotkaVKatalogu fotka = new FotkaVKatalogu("/f/a.jpg", null, LocalDateTime.of(2026, 6, 1, 13, 0), null, 0, null);
			final JOsaNalezu osa = new JOsaNalezu(vybrane::add);
			osa.setPriKlikuNaNalez((zn, kde) -> nalezy.add(zn));
			osa.nastav(z.osa(), List.of(fotka));
			osa.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
			osa.setSize(600, 10);
			osa.setSize(600, osa.getPreferredSize().height);
			final JOsaNalezu.Rozvrzeni r = osa.rozvrzeni(osa.getFontMetrics(osa.getFont().deriveFont(10f)), 600);
			final int y = osa.getHeight() / 2;
			final int xNalezu = osa.x(LocalDateTime.of(2026, 6, 1, 13, 30));
			final JOsaNalezu.Zasah naCarce = osa.nalezU(new java.awt.Point(xNalezu, 2 + r.radku() * osa.getFontMetrics(osa.getFont().deriveFont(10f)).getHeight() + 12));
			assertThat(naCarce).isNotNull();
			assertThat(naCarce.znacka().kese()).containsExactly(kese.get(1));
			klikni(osa, naCarce.kde().x + 3, naCarce.kde().y + 3);
			assertThat(nalezy).containsExactly(naCarce.znacka());
			assertThat(vybrane).isEmpty();
			assertThat(osa.getToolTipText(udalost(osa, naCarce.kde().x + 3, naCarce.kde().y + 3))).isEqualTo("GC101 Keš číslo 1, nález 13:30");
			// Mimo nálezy vybere fotku.
			final int xFotky = osa.x(fotka.porizeno());
			assertThat(osa.nalezU(new java.awt.Point(xFotky, y))).isNull();
			klikni(osa, xFotky, y);
			assertThat(vybrane).containsExactly(fotka);
			assertThat(osa.getToolTipText(udalost(osa, xFotky, y))).isEqualTo("Fotky v čase kolem nálezu; klik vybere fotku");
		});
	}

	/** Klik a najetí na položku legendy (varianta B) otevře a popíše její nález. */
	@Test
	public void klikNaLegendu() throws Exception {
		naEdt(() -> {
			final List<ZuzeniFotek.Znacka> nalezy = new ArrayList<>();
			final JOsaNalezu osa = osa(15, 8, 8);
			osa.setPriKlikuNaNalez((zn, kde) -> nalezy.add(zn));
			osa.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
			osa.setSize(424, 10);
			osa.setSize(424, osa.getPreferredSize().height);
			final FontMetrics fm = osa.getFontMetrics(osa.getFont().deriveFont(10f));
			final JOsaNalezu.Rozvrzeni r = osa.rozvrzeni(fm, 424);
			assertThat(r.legenda()).isTrue();
			final JOsaNalezu.Popisek po = r.vLegende().get(r.vLegende().size() - 1);
			JOsaNalezu.Zasah hledany = null;
			for (int y = osa.getHeight() - 1; y >= 0 && hledany == null; y--) {
				hledany = osa.nalezU(new java.awt.Point(po.x() + 2, y));
			}
			final JOsaNalezu.Zasah zasah = java.util.Objects.requireNonNull(hledany, "zásah na položce legendy");
			assertThat(zasah.znacka()).isEqualTo(po.znacka());
			assertThat(zasah.kde().width).isEqualTo(fm.stringWidth(po.text()));
			final int x = zasah.kde().x + 2;
			final int y = zasah.kde().y + zasah.kde().height / 2;
			klikni(osa, x, y);
			assertThat(nalezy).containsExactly(po.znacka());
			assertThat(osa.getToolTipText(udalost(osa, x, y))).isEqualTo(po.znacka().popis() + ", nález " + String.format("%d:%02d", po.znacka().cas().getHour(), po.znacka().cas().getMinute()));
		});
	}

	/** Čas se zaokrouhlí na nejbližších 5 minut. */
	@Test
	public void naKrok() {
		assertThat(JOsaNalezu.naKrok(LocalDateTime.of(2026, 6, 1, 12, 2, 29))).isEqualTo(LocalDateTime.of(2026, 6, 1, 12, 0));
		assertThat(JOsaNalezu.naKrok(LocalDateTime.of(2026, 6, 1, 12, 2, 31))).isEqualTo(LocalDateTime.of(2026, 6, 1, 12, 5));
		assertThat(JOsaNalezu.naKrok(LocalDateTime.of(2026, 6, 1, 12, 57, 40))).isEqualTo(LocalDateTime.of(2026, 6, 1, 13, 0));
	}

	/** Konce pruhu jdou táhnout po 5 minutách, u nálezu a fotky se přichytí, pruh zůstane aspoň 5 minut široký a v rozsahu osy. */
	@Test
	public void tazeniKoncu() throws Exception {
		naEdt(() -> {
			final List<CasoveOkno> tazene = new ArrayList<>();
			final List<FotkaVKatalogu> vybrane = new ArrayList<>();
			final List<Kes> kese = new ArrayList<>();
			for (int i = 0; i < 3; i++) {
				kese.add(kes("GC" + (100 + i), "Keš číslo " + i, LocalDateTime.of(2026, 6, 1, 12, 0).plusMinutes(i * 90L)));
			}
			final ZuzeniFotek z = ZuzeniFotek.pro(kese.get(1), new PoradiNalezu(kese, NastaveniFotekKNalezu.VYCHOZI, PRAHA), PRAHA, NastaveniFotekKNalezu.VYCHOZI);
			final FotkaVKatalogu fotka = new FotkaVKatalogu("/f/a.jpg", null, LocalDateTime.of(2026, 6, 1, 14, 45), null, 0, null);
			final FotkaVKatalogu vPruhu = new FotkaVKatalogu("/f/b.jpg", null, LocalDateTime.of(2026, 6, 1, 13, 40), null, 0, null);
			final JOsaNalezu osa = new JOsaNalezu(vybrane::add);
			osa.setPriTazeni(tazene::add);
			osa.nastav(z.osa(), List.of(fotka, vPruhu));
			osa.setVolba(z.volby().get(1));
			osa.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
			osa.setSize(480, 10);
			osa.setSize(480, osa.getPreferredSize().height);
			final int y = osaY(osa);
			final LocalDateTime od = LocalDateTime.of(2026, 6, 1, 13, 0);
			final LocalDateTime doCasu = LocalDateTime.of(2026, 6, 1, 14, 0, 1);
			assertThat(osa.konecU(new java.awt.Point(osa.x(od) + 2, y))).isEqualTo(JOsaNalezu.Konec.OD);
			assertThat(osa.konecU(new java.awt.Point(osa.x(doCasu) - 2, y))).isEqualTo(JOsaNalezu.Konec.DO);
			assertThat(osa.konecU(new java.awt.Point(osa.x(LocalDateTime.of(2026, 6, 1, 13, 30)), y))).isNull();
			// Chytí se nejvýš 5 px od konce.
			assertThat(osa.konecU(new java.awt.Point(osa.x(od) + 5, y))).isEqualTo(JOsaNalezu.Konec.OD);
			assertThat(osa.konecU(new java.awt.Point(osa.x(od) + 6, y))).isNull();
			assertThat(osa.konecU(new java.awt.Point(osa.x(doCasu) - 6, y))).isNull();
			assertThat(osa.konecU(new java.awt.Point(osa.x(od), y - 20))).isNull();
			assertThat(osa.getToolTipText(udalost(osa, osa.x(od), y))).isEqualTo("Táhněte: začátek intervalu");
			// Po 5 minutách.
			tahni(osa, osa.x(doCasu), osa.x(LocalDateTime.of(2026, 6, 1, 14, 21)), y);
			assertThat(tazene).containsExactly(new CasoveOkno(od, LocalDateTime.of(2026, 6, 1, 14, 20)));
			// K fotce a k nálezu se konec přichytí a fotka i nález zůstanou v intervalu.
			tahni(osa, osa.x(doCasu), osa.x(fotka.porizeno()) + 3, y);
			assertThat(tazene.get(1)).isEqualTo(new CasoveOkno(od, LocalDateTime.of(2026, 6, 1, 14, 45, 1)));
			tahni(osa, osa.x(od), osa.x(LocalDateTime.of(2026, 6, 1, 12, 0)) - 3, y);
			assertThat(tazene.get(2)).isEqualTo(new CasoveOkno(LocalDateTime.of(2026, 6, 1, 12, 0), doCasu));
			// Aspoň 5 minut a v rozsahu osy.
			tahni(osa, osa.x(doCasu), 0, y);
			assertThat(tazene.get(3)).isEqualTo(new CasoveOkno(od, od.plusMinutes(5)));
			tahni(osa, osa.x(od), osa.getWidth(), y);
			assertThat(tazene.get(4)).isEqualTo(new CasoveOkno(doCasu.minusMinutes(5), doCasu));
			tahni(osa, osa.x(doCasu), osa.getWidth() + 50, y);
			assertThat(tazene.get(5)).isEqualTo(new CasoveOkno(od, LocalDateTime.of(2026, 6, 1, 15, 30)));
			// Bez posunu ani po tažení se fotka nevybere.
			tahni(osa, osa.x(doCasu), osa.x(doCasu), y);
			assertThat(tazene).hasSize(6);
			assertThat(vybrane).isEmpty();
			assertThat(osa.pruh()).isEqualTo(new CasoveOkno(od, doCasu));
		});
	}

	/** Dvojklik mimo nález vrátí výchozí zúžení, dvojklik na nález ne. */
	@Test
	public void dvojklik() throws Exception {
		naEdt(() -> {
			final int[] dvojkliku = { 0 };
			final List<ZuzeniFotek.Znacka> karty = new ArrayList<>();
			final JOsaNalezu osa = osa(3, 90, 1);
			osa.setPriDvojkliku(() -> dvojkliku[0]++);
			osa.setPriKlikuNaNalez((zn, kde) -> karty.add(zn));
			osa.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
			osa.setSize(480, 10);
			osa.setSize(480, osa.getPreferredSize().height);
			final int y = osaY(osa);
			final java.awt.event.MouseEvent dvakrat = new java.awt.event.MouseEvent(osa, java.awt.event.MouseEvent.MOUSE_CLICKED, 0, 0, osa.x(LocalDateTime.of(2026, 6, 1, 14, 0)), y, 2, false,
					java.awt.event.MouseEvent.BUTTON1);
			final java.awt.event.MouseEvent naNalez = new java.awt.event.MouseEvent(osa, java.awt.event.MouseEvent.MOUSE_CLICKED, 0, 0, osa.x(LocalDateTime.of(2026, 6, 1, 13, 30)), y, 2, false,
					java.awt.event.MouseEvent.BUTTON1);
			for (final java.awt.event.MouseListener l : osa.getMouseListeners()) {
				l.mouseClicked(dvakrat);
				l.mouseClicked(naNalez);
			}
			assertThat(dvojkliku[0]).isEqualTo(1);
			// Druhý klik dvojkliku kartu znovu neotevře.
			assertThat(karty).isEmpty();
		});
	}

	/** Svislá poloha osy. */
	static int osaY(final JOsaNalezu osa) {
		return osa.osaY();
	}

	/** Stisk v {@code x0}, tažení do {@code x1} a puštění. */
	static void tahni(final JOsaNalezu osa, final int x0, final int x1, final int y) {
		final java.awt.event.MouseEvent stisk = new java.awt.event.MouseEvent(osa, java.awt.event.MouseEvent.MOUSE_PRESSED, 0, 0, x0, y, 1, false, java.awt.event.MouseEvent.BUTTON1);
		final java.awt.event.MouseEvent tah = new java.awt.event.MouseEvent(osa, java.awt.event.MouseEvent.MOUSE_DRAGGED, 0, 0, x1, y, 0, false, java.awt.event.MouseEvent.BUTTON1);
		final java.awt.event.MouseEvent pusteni = new java.awt.event.MouseEvent(osa, java.awt.event.MouseEvent.MOUSE_RELEASED, 0, 0, x1, y, 1, false, java.awt.event.MouseEvent.BUTTON1);
		for (final java.awt.event.MouseListener l : osa.getMouseListeners()) {
			l.mousePressed(stisk);
		}
		for (final java.awt.event.MouseMotionListener l : osa.getMouseMotionListeners()) {
			l.mouseDragged(tah);
		}
		final java.awt.image.BufferedImage obr = new java.awt.image.BufferedImage(osa.getWidth(), osa.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
		final java.awt.Graphics2D g = obr.createGraphics();
		osa.paint(g);
		g.dispose();
		for (final java.awt.event.MouseListener l : osa.getMouseListeners()) {
			l.mouseReleased(pusteni);
			l.mouseClicked(new java.awt.event.MouseEvent(osa, java.awt.event.MouseEvent.MOUSE_CLICKED, 0, 0, x1, y, 1, false, java.awt.event.MouseEvent.BUTTON1));
		}
	}

	private static java.awt.event.MouseEvent udalost(final JOsaNalezu osa, final int x, final int y) {
		return new java.awt.event.MouseEvent(osa, java.awt.event.MouseEvent.MOUSE_CLICKED, 0, 0, x, y, 1, false, java.awt.event.MouseEvent.BUTTON1);
	}

	private static void klikni(final JOsaNalezu osa, final int x, final int y) {
		for (final java.awt.event.MouseListener l : osa.getMouseListeners()) {
			l.mouseClicked(udalost(osa, x, y));
		}
	}

	/** S legendou je osa vyšší a nakreslí se bez chyby. */
	@Test
	public void legendaZvysiOsu() throws Exception {
		naEdt(() -> {
			final JOsaNalezu malo = osa(3, 90, 1);
			final JOsaNalezu hodne = osa(15, 8, 8);
			for (final JOsaNalezu o : List.of(malo, hodne)) {
				o.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
				o.setSize(424, 10);
				o.setSize(424, o.getPreferredSize().height);
				final BufferedImage obr = new BufferedImage(424, o.getHeight(), BufferedImage.TYPE_INT_ARGB);
				final Graphics2D g = obr.createGraphics();
				o.paint(g);
				g.dispose();
			}
			assertThat(hodne.getPreferredSize().height).isGreaterThan(malo.getPreferredSize().height);
		});
	}
}
