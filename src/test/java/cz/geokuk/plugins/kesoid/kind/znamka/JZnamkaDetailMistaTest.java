package cz.geokuk.plugins.kesoid.kind.znamka;

import static com.google.common.truth.Truth.assertThat;

import java.awt.Canvas;
import java.awt.Component;
import java.awt.Container;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.junit.Test;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.importek.ZnamkaZFeedu.MistoZFeedu;

/** Karta známky ukazuje jen prodejní místa, která nejsou na mapě; místa na mapě jsou v oddílu Souvisí. */
public class JZnamkaDetailMistaTest {

	private static final MistoZFeedu NA_MAPE = new MistoZFeedu(31, false, "Chata pod rozhlednou", new Wgs(50.001, 15.001), "https://example.test/chata");
	private static final MistoZFeedu SYSTEMOVE = new MistoZFeedu(39, true, "Prodej dočasně pozastaven", null, null);
	private static final MistoZFeedu BEZ_SOURADNIC = new MistoZFeedu(33, false, "Trafika bez souřadnic", null, null);
	private static final MistoZFeedu BEZ_ID = new MistoZFeedu(0, false, "Stánek bez id", new Wgs(50, 15), null);

	/** Na mapě je místo, které vzniklo jako kešoid, i když výskyt u této známky souřadnice nemá (sloučené místo je má z jiného výskytu). */
	@Test
	public void jeNaMapePodleVzniklehoKesoidu() {
		final Znamka z = new Znamka();
		z.oznacMistoNaMape(NA_MAPE.id());
		z.oznacMistoNaMape(BEZ_SOURADNIC.id());
		assertThat(JZnamkaDetail.jeNaMape(z, NA_MAPE)).isTrue();
		assertThat(JZnamkaDetail.jeNaMape(z, BEZ_SOURADNIC)).isTrue();
		assertThat(JZnamkaDetail.jeNaMape(z, SYSTEMOVE)).isFalse();
		assertThat(JZnamkaDetail.jeNaMape(z, BEZ_ID)).isFalse();
		assertThat(JZnamkaDetail.jeNaMape(new Znamka(), NA_MAPE)).isFalse();
	}

	@Test
	public void kartaUkazeJenMistaMimoMapu() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			final JZnamkaDetail karta = new JZnamkaDetail();
			karta.napln(znamka(List.of(NA_MAPE, SYSTEMOVE, BEZ_SOURADNIC, BEZ_ID)));
			final List<String> texty = texty(karta);
			assertThat(texty).containsAllOf("Prodej dočasně pozastaven", "Prodejní místa mimo mapu:", "Trafika bez souřadnic", "Stánek bez id");
			assertThat(texty).doesNotContain("Chata pod rozhlednou");

			karta.napln(znamka(List.of(NA_MAPE)));
			assertThat(texty(karta)).doesNotContain("Prodejní místa mimo mapu:");
		});
	}

	/**
	 * Dlouhý název místa s adresou se zalomí do šířky karty, nic z něj se neusekne (adresa na konci názvu). Zkouší se i široké písmo, protože šířka
	 * textu závisí na písmech systému.
	 */
	@Test
	public void dlouhaAdresaMistaSeNeusekne() throws Exception {
		final String nazev = "Turistické informační centrum Staroměstská radnice, Staroměstské náměstí 1, Celetná 18, Praha 1 - Staré Město";
		final Font vychozi = UIManager.getFont("Label.font");
		try {
			for (final Font pismo : new Font[] { vychozi, new Font("DejaVu Sans", Font.PLAIN, vychozi.getSize()) }) {
				UIManager.put("Label.font", pismo);
				dlouhaAdresaMistaSeNeusekne(nazev);
			}
		} finally {
			UIManager.put("Label.font", vychozi);
		}
	}

	private static void dlouhaAdresaMistaSeNeusekne(final String nazev) throws Exception {
		for (final String web : new String[] { null, "https://example.test/infocentrum" }) {
			SwingUtilities.invokeAndWait(() -> {
				final JZnamkaDetail karta = new JZnamkaDetail();
				karta.napln(znamka(List.of(new MistoZFeedu(34, false, nazev, null, web))));
				karta.setSize(karta.getPreferredSize());
				rozvrhni(karta);
				final JLabel misto = popisekSTooltipem(karta, nazev);
				assertThat(misto).isNotNull();
				assertThat(misto.getText().replace("<html>", "").replace("<br>", " ")).isEqualTo(nazev);
				assertThat(misto.getWidth()).isAtLeast(misto.getPreferredSize().width);
				// Šířka karty je vždy nejvýš sirka() (getPreferredSize ji ořízne); hlídá se pravý okraj popisku i odkazu „web“ vůči kartě.
				final Rectangle r = SwingUtilities.convertRectangle(misto.getParent(), misto.getBounds(), karta);
				assertThat(r.x + r.width).isAtMost(karta.getWidth());
				if (web != null) {
					final JLabel odkaz = popisekSTextem(karta, "web");
					assertThat(odkaz).isNotNull();
					final Rectangle o = SwingUtilities.convertRectangle(odkaz.getParent(), odkaz.getBounds(), karta);
					assertThat(o.x).isAtLeast(r.x + r.width);
					assertThat(o.x + odkaz.getPreferredSize().width).isAtMost(karta.getWidth());
				}
			});
		}
	}

	/** Název přesně na šířku zůstane prostým textem, o pixel širší se zalomí do HTML. */
	@Test
	public void nazevPresneNaSirkuSeNezalomi() {
		final FontMetrics fm = new Canvas().getFontMetrics(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
		final String nazev = "Chata pod rozhlednou";
		assertThat(JZnamkaDetail.zalomenyText(nazev, fm, fm.stringWidth(nazev), 5)).isEqualTo(nazev);
		assertThat(JZnamkaDetail.zalomenyText(nazev, fm, fm.stringWidth(nazev) - 1, 5)).isEqualTo("<html>Chata pod<br>rozhlednou");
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

	private static JLabel popisekSTooltipem(final Container c, final String tooltip) {
		for (final Component k : c.getComponents()) {
			if (k instanceof final JLabel l && tooltip.equals(l.getToolTipText())) {
				return l;
			}
			if (k instanceof final Container sub) {
				final JLabel l = popisekSTooltipem(sub, tooltip);
				if (l != null) {
					return l;
				}
			}
		}
		return null;
	}

	private static JLabel popisekSTextem(final Container c, final String text) {
		for (final Component k : c.getComponents()) {
			if (k instanceof final JLabel l && text.equals(l.getText())) {
				return l;
			}
			if (k instanceof final Container sub) {
				final JLabel l = popisekSTextem(sub, text);
				if (l != null) {
					return l;
				}
			}
		}
		return null;
	}

	private static Wpt znamka(final List<MistoZFeedu> mista) {
		final Znamka z = new Znamka();
		z.setProdejniMista(mista);
		z.oznacMistoNaMape(NA_MAPE.id());
		final Wpt wpt = new Wpt();
		wpt.setNazev("No. 1 Rozhledna Vymyšlená");
		z.addWpt(wpt);
		return wpt;
	}

	/** Texty viditelných popisků karty. */
	private static List<String> texty(final Container c) {
		final List<String> vysledek = new ArrayList<>();
		for (final Component k : c.getComponents()) {
			if (!k.isVisible()) {
				continue;
			}
			if (k instanceof final JLabel l && l.getText() != null) {
				vysledek.add(l.getText());
			}
			if (k instanceof final Container sub) {
				vysledek.addAll(texty(sub));
			}
		}
		return vysledek;
	}
}
