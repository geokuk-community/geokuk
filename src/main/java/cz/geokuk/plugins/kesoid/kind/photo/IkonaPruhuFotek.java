package cz.geokuk.plugins.kesoid.kind.photo;

import java.awt.*;
import java.awt.font.FontRenderContext;
import java.time.format.DateTimeFormatter;
import java.util.List;

import javax.swing.Icon;

import cz.geokuk.plugins.kesoid.importek.KatalogFotek.FotkaVKatalogu;

/**
 * Náhledy fotek s časem nebo „bez polohy · podle času“ pod každým a „+N další“ do bubliny odznaku fotek na mapě. Do řádku se vejde tolik náhledů, kolik dovolí šířka mapy,
 * a řádky přibývají, dokud bublina nezabere polovinu výšky mapy.
 */
final class IkonaPruhuFotek implements Icon {

	static final int NEJMENSI_STRANA = 64;
	static final int NEJVETSI_STRANA = 200;
	static final int VYCHOZI_STRANA = 112;
	/** O kolik bodů změní stranu náhledů jeden zub kolečka. */
	static final int KROK_STRANY = 8;
	static final String RADA = "Ctrl+kolečko: velikost náhledů";
	private static final int MEZERA = 4;
	private static final int POPISEK = 13;
	private static final int DALSI = 56;
	/** Řádek s radou pod náhledy. */
	private static final int RADEK_RADY = 14;
	/** Výška textu bubliny nad náhledy. */
	private static final int TEXT_BUBLINY = 20;
	private static final Dimension VYCHOZI_MAPA = new Dimension(800, 600);
	private static final DateTimeFormatter CAS = DateTimeFormatter.ofPattern("H:mm");
	private static final Font PISMO = new Font(Font.SANS_SERIF, Font.PLAIN, 10);
	/** Šířka rady; vyhlazení a zlomkové míry dávají podle systému různou šířku, bere se větší. */
	private static final int SIRKA_RADY = Math.max(sirka(RADA, new FontRenderContext(null, true, true)), Math.max(sirka(RADA, new FontRenderContext(null, true, false)),
			sirka(RADA, new FontRenderContext(null, false, false)))) + 2;

	/** Kolik náhledů je v řádku a kolik řádků. */
	record Rozlozeni(int vRadku, int radku, int ukazanych) {}

	private final NahledyFotek nahledy;
	private final List<FotkaVKatalogu> fotky;
	private final Runnable poNacteni;
	private final int strana;
	private final Rozlozeni rozlozeni;
	/** Výška popisku pod náhledem; fotka bez polohy má popisek na dva řádky. */
	private final int popisek;

	IkonaPruhuFotek(final NahledyFotek nahledy, final List<FotkaVKatalogu> fotky, final Runnable poNacteni, final int strana, final Dimension mapa) {
		this.nahledy = nahledy;
		this.fotky = List.copyOf(fotky);
		this.poNacteni = poNacteni;
		this.strana = omezStranu(strana);
		popisek = fotky.stream().anyMatch(f -> f.poloha() == null) ? 2 * POPISEK : POPISEK;
		rozlozeni = rozloz(fotky.size(), this.strana, mapa, popisek);
	}

	private static int sirka(final String text, final FontRenderContext frc) {
		return (int) Math.ceil(PISMO.getStringBounds(text, frc).getWidth());
	}

		static int omezStranu(final int strana) {
		return Math.max(NEJMENSI_STRANA, Math.min(NEJVETSI_STRANA, strana));
	}

	/**
	 * Rozložení {@code pocet} náhledů se stranou {@code strana} na mapu velikosti {@code mapa}; prázdná mapa se počítá jako 800×600. Náhledů je nejvýš tolik,
	 * kolik jich drží v paměti {@link NahledyFotek}, jinak by se vytlačené četly dokola.
	 */
	static Rozlozeni rozloz(final int pocet, final int strana, final Dimension mapa) {
		return rozloz(pocet, strana, mapa, POPISEK);
	}

	/** @param popisek výška popisku pod náhledem */
	static Rozlozeni rozloz(final int pocet, final int strana, final Dimension mapa, final int popisek) {
		final Dimension m = mapa == null || mapa.width <= 0 || mapa.height <= 0 ? VYCHOZI_MAPA : mapa;
		final int vRadku = Math.max(1, Math.min(Math.max(pocet, 1), (m.width - DALSI) / (strana + MEZERA)));
		final int nejvicRadku = Math.max(1, (m.height / 2 - TEXT_BUBLINY - RADEK_RADY + MEZERA) / (strana + popisek + MEZERA));
		final int radku = Math.max(1, Math.min(nejvicRadku, (pocet + vRadku - 1) / vRadku));
		final int ukazanych = Math.min(Math.min(pocet, vRadku * radku), NahledyFotek.V_PAMETI);
		return new Rozlozeni(vRadku, Math.max(1, (ukazanych + vRadku - 1) / vRadku), ukazanych);
	}

	Rozlozeni rozlozeni() {
		return rozlozeni;
	}

	int ukazanych() {
		return rozlozeni.ukazanych();
	}

	int dalsich() {
		return fotky.size() - ukazanych();
	}

	static String popisek(final FotkaVKatalogu fotka) {
		if (fotka.poloha() == null) {
			return NahledyVPruhu.BEZ_POLOHY;
		}
		return fotka.porizeno() == null ? "" : CAS.format(fotka.porizeno());
	}

	/** Popisek, který se pod náhled nevejde, se zalomí za „·“ na dva řádky. */
	static java.util.List<String> radkyPopisku(final String text, final FontMetrics fm, final int strana) {
		final int tecka = text.indexOf(" · ");
		if (fm.stringWidth(text) <= strana || tecka < 0) {
			return java.util.List.of(text);
		}
		return java.util.List.of(text.substring(0, tecka), text.substring(tecka + 3));
	}

	static String textDalsich(final int dalsich) {
		return "+" + dalsich + " další";
	}

	@Override
	public int getIconWidth() {
		return Math.max(SIRKA_RADY, Math.min(ukazanych(), rozlozeni.vRadku()) * (strana + MEZERA) + (dalsich() > 0 ? DALSI : 0));
	}

	@Override
	public int getIconHeight() {
		return rozlozeni.radku() * (strana + popisek + MEZERA) - MEZERA + RADEK_RADY;
	}

	@Override
	public void paintIcon(final Component c, final Graphics g, final int x, final int y) {
		final Graphics2D g2 = (Graphics2D) g.create();
		try {
			g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			g2.setFont(PISMO);
			final FontMetrics fm = g2.getFontMetrics();
			final int vyskaRadku = strana + popisek + MEZERA;
			for (int i = 0; i < ukazanych(); i++) {
				final FotkaVKatalogu f = fotky.get(i);
				final int x0 = x + i % rozlozeni.vRadku() * (strana + MEZERA);
				final int y0 = y + i / rozlozeni.vRadku() * vyskaRadku;
				final Icon nahled = NahledyVPruhu.zmensena(nahledy.najdi(f.cesta(), f.orientace(), poNacteni), strana);
				if (nahled == null) {
					g2.setColor(Color.LIGHT_GRAY);
					g2.fillRect(x0, y0, strana, strana);
				} else {
					nahled.paintIcon(c, g2, x0 + (strana - nahled.getIconWidth()) / 2, y0 + (strana - nahled.getIconHeight()) / 2);
				}
				g2.setColor(Color.DARK_GRAY);
				int radek = y0 + strana + POPISEK - 3;
				for (final String text : radkyPopisku(popisek(f), fm, strana)) {
					g2.drawString(text, x0 + (strana - fm.stringWidth(text)) / 2, radek);
					radek += POPISEK;
				}
			}
			g2.setColor(Color.DARK_GRAY);
			if (dalsich() > 0) {
				final int naPoslednim = ukazanych() - (rozlozeni.radku() - 1) * rozlozeni.vRadku();
				g2.drawString(textDalsich(dalsich()), x + naPoslednim * (strana + MEZERA) + 2, y + (rozlozeni.radku() - 1) * vyskaRadku + strana / 2 + 4);
			}
			g2.setColor(Color.GRAY);
			g2.drawString(RADA, x, y + getIconHeight() - 3);
		} finally {
			g2.dispose();
		}
	}
}
