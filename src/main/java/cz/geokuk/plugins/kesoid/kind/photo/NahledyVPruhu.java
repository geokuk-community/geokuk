package cz.geokuk.plugins.kesoid.kind.photo;

import java.awt.*;
import java.io.File;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.CompletableFuture;

import javax.swing.*;

import cz.geokuk.plugins.kesoid.importek.KatalogFotek.FotkaVKatalogu;
import cz.geokuk.util.process.OtevreniSlozky;

/** Malé náhledy fotek z nálezu: tlačítko s náhledem, popis fotky a otevření souboru. */
final class NahledyVPruhu {

	/** Strana malého náhledu. */
	static final int STRANA = 64;
	private static final DateTimeFormatter CAS = DateTimeFormatter.ofPattern("d. M. yyyy H:mm");
	/** Fotka bez polohy patří k nálezu jen podle času pořízení. */
	static final String BEZ_POLOHY = "bez polohy · podle času";

	private NahledyVPruhu() {}

	/** Tlačítko s náhledem, který se doplní, až se přečte. */
	static JButton tlacitko(final NahledyFotek nahledy, final FotkaVKatalogu fotka, final Runnable naKlik) {
		final JButton b = new JButton();
		b.setMargin(new Insets(0, 0, 0, 0));
		b.setPreferredSize(new Dimension(STRANA + 2, STRANA + 2));
		b.setToolTipText(popis(fotka));
		final Runnable[] poNacteni = new Runnable[1];
		poNacteni[0] = () -> b.setIcon(zmensena(nahledy.najdi(fotka.cesta(), fotka.orientace(), poNacteni[0]), STRANA));
		poNacteni[0].run();
		b.addActionListener(e -> naKlik.run());
		return b;
	}

	static String popis(final FotkaVKatalogu fotka) {
		final StringBuilder sb = new StringBuilder(new File(fotka.cesta()).getName());
		if (fotka.porizeno() != null) {
			sb.append(", ").append(CAS.format(fotka.porizeno()));
		}
		if (fotka.poloha() == null) {
			sb.append(", ").append(BEZ_POLOHY);
		}
		return sb.toString();
	}

	/** Datum a čas pořízení, například „1. 6. 2026 10:01“; prázdné bez času. */
	static String casPorizeni(final FotkaVKatalogu fotka) {
		return fotka.porizeno() == null ? "" : CAS.format(fotka.porizeno());
	}

	/** Například „6 fotek, 2 bez polohy“; bez polohy se uvádí, jen když takové fotky jsou. */
	static String rozpis(final java.util.List<FotkaVKatalogu> fotky) {
		final long bezPolohy = fotky.stream().filter(f -> f.poloha() == null).count();
		return fotek(fotky.size()) + (bezPolohy > 0 ? ", " + bezPolohy + " bez polohy" : "");
	}

	/** Počet fotek se správným tvarem slova: 1 fotka, 2 fotky, 5 fotek. */
	static String fotek(final int pocet) {
		final String slovo = pocet == 1 ? "fotka" : pocet >= 2 && pocet <= 4 ? "fotky" : "fotek";
		return pocet + " " + slovo;
	}

	/** Otevírání spouští program systému, proto mimo vlákno Swingu. */
	static void otevri(final File soubor) {
		if (soubor != null) {
			CompletableFuture.runAsync(() -> OtevreniSlozky.otevri(soubor));
		}
	}

	/** Otevře složku fotky a fotku v ní označí; spouští program systému, proto mimo vlákno Swingu. */
	static void ukazVeSlozce(final File soubor) {
		if (soubor != null) {
			CompletableFuture.runAsync(() -> OtevreniSlozky.ukazVeSlozce(soubor));
		}
	}

	/** Náhled zmenšený do čtverce se stranou {@code strana}; null = náhled ještě není. */
	static Icon zmensena(final Icon nahled, final int strana) {
		if (!(nahled instanceof final ImageIcon ii)) {
			return null;
		}
		final Image obrazek = ii.getImage();
		final double meritko = Math.min(1.0, (double) strana / Math.max(ii.getIconWidth(), ii.getIconHeight()));
		final int w = Math.max(1, (int) Math.round(ii.getIconWidth() * meritko));
		final int h = Math.max(1, (int) Math.round(ii.getIconHeight() * meritko));
		return new Icon() {
			@Override
			public void paintIcon(final Component c, final Graphics g, final int x, final int y) {
				final Graphics2D g2 = (Graphics2D) g.create();
				g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
				g2.drawImage(obrazek, x, y, w, h, null);
				g2.dispose();
			}

			@Override
			public int getIconWidth() {
				return w;
			}

			@Override
			public int getIconHeight() {
				return h;
			}
		};
	}
}
