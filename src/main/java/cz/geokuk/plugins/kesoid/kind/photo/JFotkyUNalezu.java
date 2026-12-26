package cz.geokuk.plugins.kesoid.kind.photo;

import java.awt.*;
import java.io.File;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import javax.swing.*;

import cz.geokuk.plugins.kesoid.importek.KatalogFotek.FotkaVKatalogu;
import cz.geokuk.util.process.OtevreniSlozky;

/** Náhledy fotek z nálezu keše; klik fotku otevře v programu systému. Skrytý, když fotky nejsou. */
final class JFotkyUNalezu extends JPanel {

	private static final long serialVersionUID = 1L;

	/** Strana náhledu v pruhu. */
	static final int STRANA = 64;
	private static final int MEZERA = 4;
	/** Kolik náhledů nejvýš, když šířka karty není omezená. */
	static final int NEJVIC = 6;
	private static final DateTimeFormatter CAS = DateTimeFormatter.ofPattern("d. M. yyyy H:mm");

	private final transient NahledyFotek nahledy;
	private final JLabel nadpis = new JLabel();
	private final JButton otevritSlozku = new JButton("Otevřít složku");
	private final JPanel nahledyPruh = new JPanel(new FlowLayout(FlowLayout.LEFT, MEZERA, 0));
	private transient File slozka;

	JFotkyUNalezu(final NahledyFotek nahledy) {
		this.nahledy = nahledy;
		setLayout(new BorderLayout(0, 2));
		setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));
		nadpis.setFont(nadpis.getFont().deriveFont(Font.BOLD));
		otevritSlozku.setToolTipText("Otevře složku fotek ve správci souborů");
		otevritSlozku.setMargin(new Insets(0, 4, 0, 4));
		otevritSlozku.addActionListener(e -> otevri(slozka));
		final JPanel hlava = new JPanel(new BorderLayout());
		hlava.setOpaque(false);
		hlava.add(nadpis, BorderLayout.WEST);
		hlava.add(otevritSlozku, BorderLayout.EAST);
		nahledyPruh.setOpaque(false);
		setOpaque(false);
		add(hlava, BorderLayout.NORTH);
		add(nahledyPruh, BorderLayout.CENTER);
		setVisible(false);
	}

	/** Kolik náhledů se vejde do šířky karty. */
	static int kolikSeVejde(final int sirka) {
		return sirka == Integer.MAX_VALUE ? NEJVIC : Math.max(1, Math.min(NEJVIC, (sirka + MEZERA) / (STRANA + MEZERA)));
	}

	void ukaz(final List<FotkaVKatalogu> fotky, final int sirka) {
		nahledyPruh.removeAll();
		setVisible(!fotky.isEmpty());
		if (fotky.isEmpty()) {
			return;
		}
		nadpis.setText("Fotky z nálezu (" + fotky.size() + ")");
		slozka = new File(fotky.get(0).cesta()).getParentFile();
		otevritSlozku.setVisible(slozka != null);
		final int kolik = Math.min(fotky.size(), kolikSeVejde(sirka));
		for (int i = 0; i < kolik; i++) {
			nahledyPruh.add(tlacitko(fotky.get(i)));
		}
		revalidate();
		repaint();
	}

	/** Náhledy v pruhu (testy). */
	List<JButton> tlacitka() {
		return java.util.Arrays.stream(nahledyPruh.getComponents()).map(JButton.class::cast).toList();
	}

	String nadpis() {
		return nadpis.getText();
	}

	private JButton tlacitko(final FotkaVKatalogu fotka) {
		final JButton b = new JButton();
		b.setMargin(new Insets(0, 0, 0, 0));
		b.setPreferredSize(new Dimension(STRANA + 2, STRANA + 2));
		b.setToolTipText(popis(fotka));
		final Runnable[] poNacteni = new Runnable[1];
		poNacteni[0] = () -> b.setIcon(zmensena(nahledy.najdi(fotka.cesta(), fotka.orientace(), poNacteni[0])));
		poNacteni[0].run();
		b.addActionListener(e -> otevri(new File(fotka.cesta())));
		return b;
	}

	static String popis(final FotkaVKatalogu fotka) {
		final StringBuilder sb = new StringBuilder(new File(fotka.cesta()).getName());
		if (fotka.porizeno() != null) {
			sb.append(", ").append(CAS.format(fotka.porizeno()));
		}
		if (fotka.poloha() == null) {
			sb.append(", bez polohy");
		}
		return sb.toString();
	}

	/** Otevírání spouští program systému, proto mimo vlákno Swingu. */
	private static void otevri(final File soubor) {
		if (soubor != null) {
			CompletableFuture.runAsync(() -> OtevreniSlozky.otevri(soubor));
		}
	}

	/** Náhled zmenšený do čtverce pruhu; null = náhled ještě není. */
	private static Icon zmensena(final Icon nahled) {
		if (!(nahled instanceof final ImageIcon ii)) {
			return null;
		}
		final Image obrazek = ii.getImage();
		final double meritko = Math.min(1.0, (double) STRANA / Math.max(ii.getIconWidth(), ii.getIconHeight()));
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
