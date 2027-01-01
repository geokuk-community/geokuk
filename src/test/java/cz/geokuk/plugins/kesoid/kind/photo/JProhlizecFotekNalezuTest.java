package cz.geokuk.plugins.kesoid.kind.photo;

import static com.google.common.truth.Truth.assertThat;
import static cz.geokuk.plugins.kesoid.kind.photo.FotkyUNalezuTest.naEdt;
import static cz.geokuk.plugins.kesoid.kind.photo.FotkyUNalezuTest.seznam;

import java.awt.Container;
import java.awt.event.KeyEvent;
import java.util.List;

import javax.swing.*;

import org.junit.Test;

import cz.geokuk.plugins.kesoid.importek.KatalogFotek.FotkaVKatalogu;

/** Okénko fotek z nálezu: proužek všech fotek, šipky dokola, popis vybrané fotky. */
public class JProhlizecFotekNalezuTest {

	@Test
	public void sipkyDokola() throws Exception {
		naEdt(() -> {
			final JProhlizecFotekNalezu p = new JProhlizecFotekNalezu(new NahledyFotek());
			p.ukaz(seznam(3), 1);
			assertThat(p.nahledu()).isEqualTo(3);
			assertThat(p.popis()).isEqualTo("2 / 3: f1.jpg, 1. 6. 2026 10:01");
			p.posun(1);
			p.posun(1);
			assertThat(p.vybrana()).isEqualTo(0);
			p.posun(-1);
			assertThat(p.vybrana()).isEqualTo(2);
		});
	}

	/** Fotka HEIC, ze které náhled udělat nejde, má na plátně vysvětlení místo prázdné plochy; ostatní fotky ho nemají. */
	@Test
	public void heicBezNahleduMaVysvetleni() throws Exception {
		naEdt(() -> {
			final JProhlizecFotekNalezu p = new JProhlizecFotekNalezu(new NahledyFotek());
			final List<FotkaVKatalogu> fotky = new java.util.ArrayList<>(seznam(1));
			fotky.add(new FotkaVKatalogu("/nic/IMG_1.HEIC", fotky.get(0).poloha(), fotky.get(0).porizeno().plusMinutes(1), null, 0, null));
			p.ukaz(fotky, 1);
			assertThat(p.platno().getZprava()).isEqualTo("Náhled fotky HEIC není k dispozici. Fotku zobrazí tlačítko Otevřít.");
			p.posun(1);
			assertThat(p.platno().getZprava()).isNull();
		});
	}

	/** Šipky listují i po kliknutí do proužku: náhled fokus nepřebere a posuvník proužku šipky nezpracuje. */
	@Test
	public void radekTakeU() throws Exception {
		naEdt(() -> {
			final JProhlizecFotekNalezu p = new JProhlizecFotekNalezu(new NahledyFotek());
			final List<FotkaVKatalogu> fotky = seznam(3);
			p.ukaz(fotky, 0);
			p.setTakeU(java.util.Map.of(fotky.get(1).cesta(), "GC1A Ráno"));
			assertThat(p.stitky()).isEmpty();
			p.posun(1);
			assertThat(p.stitky()).containsExactly("také u GC1A Ráno");
			p.ukaz(fotky, 1);
			assertThat(p.stitky()).isEmpty();
		});
	}

	/** Jiný výběr téže keše nechá vybranou stejnou fotku, čas vůči nálezu i „Také u“; jinak vybere časově nejbližší. */
	@Test
	public void zmenaVyberu() throws Exception {
		naEdt(() -> {
			final JProhlizecFotekNalezu p = new JProhlizecFotekNalezu(new NahledyFotek());
			final List<FotkaVKatalogu> fotky = seznam(5);
			final List<FotkaVKatalogu> vybrane = new java.util.ArrayList<>();
			p.setPriVyberu(vybrane::add);
			p.ukaz(fotky, 2, new CasVuciNalezu(java.time.LocalDateTime.of(2026, 6, 1, 10, 30), null));
			p.setTakeU(java.util.Map.of(fotky.get(2).cesta(), "GC1A Ráno"));
			p.zmenVyber(fotky.subList(1, 4));
			assertThat(p.popis()).isEqualTo("2 / 3: f2.jpg, 1. 6. 2026 10:02 · −28 min od nálezu");
			assertThat(p.stitky()).containsExactly("také u GC1A Ráno");
			p.zmenVyber(List.of(fotky.get(0), fotky.get(4)));
			assertThat(p.vybrana()).isEqualTo(0);
			p.vyberFotku(fotky.get(4));
			assertThat(p.vybrana()).isEqualTo(1);
			assertThat(vybrane.get(vybrane.size() - 1)).isEqualTo(fotky.get(4));
		});
	}

	/** Fotka bez polohy a RAW mají štítky, soubor i čas jsou v popisu zvlášť. */
	@Test
	public void stitkyBezPolohyARaw() throws Exception {
		naEdt(() -> {
			final JProhlizecFotekNalezu p = new JProhlizecFotekNalezu(new NahledyFotek());
			final java.time.LocalDateTime cas = java.time.LocalDateTime.of(2026, 6, 1, 10, 5);
			final List<FotkaVKatalogu> fotky = List.of(new FotkaVKatalogu("/nic/IMG_1.CR3", null, cas, null, 0, null), new FotkaVKatalogu("/nic/IMG_2.jpg", null, null, null, 0, null));
			p.ukaz(fotky, 0, new CasVuciNalezu(cas.plusMinutes(25), null));
			p.setTakeU(java.util.Map.of(fotky.get(0).cesta(), "GC1A Ráno"));
			assertThat(p.stitky()).containsExactly("také u GC1A Ráno", "bez polohy", "RAW").inOrder();
			assertThat(p.popis()).isEqualTo("1 / 2: IMG_1.CR3, 1. 6. 2026 10:05 · −25 min od nálezu");
			assertThat(p.popisFotky().stitkuVPanelu()).isEqualTo(3);
			p.posun(1);
			assertThat(p.stitky()).containsExactly("bez polohy");
			assertThat(p.popisFotky().stitkuVPanelu()).isEqualTo(1);
			assertThat(p.popis()).isEqualTo("2 / 2: IMG_2.jpg");
			p.platno().otoc(1);
			assertThat(p.popis()).isEqualTo("2 / 2: IMG_2.jpg, otočeno o 90° vpravo");
			p.posun(1);
			assertThat(p.popisFotky().stitkuVPanelu()).isEqualTo(3);
			p.ukaz(List.of(), 0);
			assertThat(p.stitky()).isEmpty();
			assertThat(p.popis()).isEqualTo(" ");
		});
	}

	@Test
	public void sipkyNepreberePruh() throws Exception {
		naEdt(() -> {
			final JProhlizecFotekNalezu p = new JProhlizecFotekNalezu(new NahledyFotek());
			p.ukaz(seznam(3), 0);
			final JComponent nahled = p.nahledVProuzku(1);
			assertThat(nahled.isFocusable()).isFalse();
			for (Container c = nahled.getParent(); c != p; c = c.getParent()) {
				final JComponent j = (JComponent) c;
				for (final int klavesa : new int[] { KeyEvent.VK_LEFT, KeyEvent.VK_RIGHT }) {
					final Object akce = j.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).get(KeyStroke.getKeyStroke(klavesa, 0));
					assertThat(akce == null ? null : j.getActionMap().get(akce)).isNull();
				}
			}
		});
	}

	/** S časem nálezu má popis fotky i čas vůči němu. */
	@Test
	public void popisVuciNalezu() throws Exception {
		naEdt(() -> {
			final JProhlizecFotekNalezu p = new JProhlizecFotekNalezu(new NahledyFotek());
			p.ukaz(seznam(3), 2, new CasVuciNalezu(java.time.LocalDateTime.of(2026, 6, 1, 10, 30), null));
			assertThat(p.popis()).isEqualTo("3 / 3: f2.jpg, 1. 6. 2026 10:02 · −28 min od nálezu");
			p.platno().otoc(1);
			assertThat(p.popis()).isEqualTo("3 / 3: f2.jpg, 1. 6. 2026 10:02 · −28 min od nálezu · otočeno o 90° vpravo");
			p.ukaz(seznam(1), 0, null);
			assertThat(p.popis()).isEqualTo("1 / 1: f0.jpg, 1. 6. 2026 10:00");
		});
	}

	@Test
	public void bezFotekNicNevybira() throws Exception {
		naEdt(() -> {
			final JProhlizecFotekNalezu p = new JProhlizecFotekNalezu(new NahledyFotek());
			p.ukaz(List.of(), 0);
			p.posun(1);
			assertThat(p.vybrana()).isEqualTo(0);
			assertThat(p.nahledu()).isEqualTo(0);
		});
	}

	@Test
	public void titulekOkna() {
		assertThat(OknoFotekNalezu.titulek("GC1 Keš", seznam(4))).isEqualTo("Fotky z nálezu: GC1 Keš (4 fotky)");
		final List<FotkaVKatalogu> sBezPolohy = new java.util.ArrayList<>(seznam(5));
		sBezPolohy.add(new FotkaVKatalogu("/f/a.jpg", null, null, null, 0, null));
		assertThat(OknoFotekNalezu.titulek("GC1 Keš", sBezPolohy)).isEqualTo("Fotky z nálezu: GC1 Keš (6 fotek, 1 bez polohy)");
	}
}
