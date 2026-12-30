package cz.geokuk.plugins.kesoid.kind.kes;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.UncheckedIOException;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.concurrent.ExecutionException;

import javax.swing.*;

import cz.geokuk.framework.Dlg;
import cz.geokuk.img.ImageLoader;
import cz.geokuk.plugins.kesoid.*;
import cz.geokuk.plugins.kesoid.detail.JCitelnyPopisek;
import cz.geokuk.plugins.kesoid.detail.JKesoidDetail0;
import cz.geokuk.plugins.refbody.DomaciSouradniceSeZmenilyEvent;
import cz.geokuk.util.gui.JSmallPictureButton;
import cz.geokuk.util.lang.FString;

/**
 * Detailní informace o vybrané keši.
 *
 * @author Spikodrob
 *
 */
public class JKesDetail extends JKesoidDetail0 {

	private static class Popisek extends JLabel {
		private static final long serialVersionUID = -79636254895417957L;

		public Popisek(final String text) {
			super(text);
			final Font font = getFont().deriveFont(0);
			setFont(font);

		}

	}

	/**
	 *
	 */
	private static final long serialVersionUID = -3323887260932949747L;

	private transient Kes kes;
	private JLabel size;
	private JLabel difficulty;

	private JLabel terrain;
	private final JLabel bestOf = new JLabel();
	private final JLabel hodnoceni = new JLabel();
	private final JLabel hodnoceniPocet = new JLabel();
	private final JLabel znamka = new JLabel();
	private JFavorit jFavorit;

	private JLabel jFoundTime;

	private JSmallPictureButton zobrazHint;
	/** Běžící čtení hintu vybrané keše; výsledek jiného se zahodí. */
	private transient SwingWorker<String, Void> cteniHintu;

	private static Icon hvezdicky(final String kolik) {
		// TODO : revisit this...
		final String kolikAdjusted = kolik.replaceAll("\\.(0+|$)", "");
		final String path = "gccom/stars/stars" + kolikAdjusted.replace('.', '_') + ".gif";
		final BufferedImage image = ImageLoader.seekResImage(path, 61, 13);
		final Icon icon = new ImageIcon(image);
		return icon;
	}

	private static Icon velikost(final EKesSize size) {
		final String path = "gccom/container/" + size.name().toLowerCase() + ".gif";
		final BufferedImage image = ImageLoader.seekResImage(path, 45, 12);
		final Icon icon = new ImageIcon(image);
		return icon;
	}

	public JKesDetail() {
		initComponents();
	}

	@Override
	public void napln(final Wpt wpt) {
		final Kes vybrana = (Kes) wpt.getKesoid();
		if (vybrana != kes) {
			cteniHintu = null;
		}
		kes = vybrana;
		napln();
		zobrazHint.setEnabled(cteniHintu == null && kes.moznaMaHint());
	}

	public void onEvent(final DomaciSouradniceSeZmenilyEvent aEvent) {
		if (isVisible() && kes != null) {
			napln();
		}
	}

	private void zobrazHint() {
		final Kes ctena = kes;
		zobrazHint.setEnabled(false);
		// Databázi může mít zamčenou jiný program, čekání na něj nesmí zastavit okno.
		cteniHintu = new SwingWorker<String, Void>() {
			@Override
			protected String doInBackground() {
				return ctena.getHint();
			}

			@Override
			protected void done() {
				if (cteniHintu != this) {
					return;
				}
				cteniHintu = null;
				ukazHint(this);
			}
		};
		cteniHintu.execute();
	}

	private void ukazHint(final SwingWorker<String, Void> prectene) {
		final String hint;
		try {
			hint = prectene.get();
		} catch (final InterruptedException e) {
			Thread.currentThread().interrupt();
			return;
		} catch (final ExecutionException e) {
			zobrazHint.setEnabled(true);
			if (!(e.getCause() instanceof UncheckedIOException)) {
				throw new IllegalStateException("Hint nejde zobrazit", e.getCause());
			}
			if (jeVidet()) {
				chyba(e.getCause().getCause().getMessage());
			}
			return;
		}
		final boolean prazdny = hint == null || hint.trim().isEmpty();
		zobrazHint.setEnabled(!prazdny);
		if (jeVidet()) {
			info(prazdny ? "Keš nemá hint." : FString.text(hint));
		}
	}

	/** Pro testy: detail je na obrazovce, zpráva o hintu má smysl. */
	boolean jeVidet() {
		return isShowing();
	}

	/** Pro testy: zpráva bez okna. */
	void info(final String text) {
		Dlg.info(text, "Hint");
	}

	/** Pro testy: chyba bez okna. */
	void chyba(final String text) {
		Dlg.error(text);
	}

	/** Pro testy. */
	SwingWorker<?, ?> cteniHintu() {
		return cteniHintu;
	}

	/** Pro testy. */
	JButton tlacitkoHint() {
		return zobrazHint;
	}

	/** Řádek hodnocení na střed; v úzké kartě se zalomí a výšku má podle zalomených řádků, FlowLayout sám by počítal s jedním řádkem a zbytek ořízl. */
	private final class RadekHodnoceni extends JPanel {
		private static final long serialVersionUID = 1L;

		@Override
		public Dimension getPreferredSize() {
			final Dimension d = super.getPreferredSize();
			final Insets okraj = JKesDetail.this.getInsets();
			final int max = getNejvetsiSirka() == Integer.MAX_VALUE ? Integer.MAX_VALUE : getNejvetsiSirka() - okraj.left - okraj.right;
			if (d.width <= max) {
				return d;
			}
			final FlowLayout fl = (FlowLayout) getLayout();
			final Insets in = getInsets();
			final int sirkaRadku = max - in.left - in.right - 2 * fl.getHgap();
			int vyska = in.top + in.bottom + fl.getVgap();
			int x = 0;
			int vyskaRadku = 0;
			for (final Component c : getComponents()) {
				if (!c.isVisible()) {
					continue;
				}
				final Dimension p = c.getPreferredSize();
				if (x > 0 && x + fl.getHgap() + p.width > sirkaRadku) {
					vyska += vyskaRadku + fl.getVgap();
					x = 0;
					vyskaRadku = 0;
				}
				x += (x > 0 ? fl.getHgap() : 0) + p.width;
				vyskaRadku = Math.max(vyskaRadku, p.height);
			}
			return new Dimension(max, vyska + vyskaRadku + fl.getVgap());
		}
	}

	private void initComponents() {
		// Obsah na celou šířku karty; FlowLayout by širší obsah vystředil a ořízl z obou stran.
		setLayout(new BorderLayout());
		setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));
		size = new JLabel();
		size.setToolTipText("Velikost keše");
		difficulty = new JLabel();
		difficulty.setToolTipText("Počet hvězdiček obtížnosti.");
		terrain = new JLabel();
		terrain.setToolTipText("Počet hvězdiček terénu.");
		jFoundTime = new JCitelnyPopisek(Color.GREEN);
		jFoundTime.setToolTipText("Datum a čas nalezení keše.");

		zobrazHint = new JSmallPictureButton("Hint");
		zobrazHint.setToolTipText("Zobrazí rozkódovaný hint");

		final Box hlav = Box.createVerticalBox();
		add(hlav);

		final Box box2 = Box.createHorizontalBox();

		{

			final Box box3 = Box.createVerticalBox();
			box3.add(size);
			box3.add(Box.createGlue());
			box3.add(jFoundTime);

			box2.add(box3);
		}

		box2.add(zobrazHint);

		{
			final Box pan4a = Box.createVerticalBox();
			final JLabel lblObtiznost = new Popisek("D:");
			pan4a.add(lblObtiznost);
			final JLabel lblTeren = new Popisek("T:");
			pan4a.add(lblTeren);

			final Box pan4b = Box.createVerticalBox();
			pan4b.add(difficulty);
			pan4b.add(terrain);

			box2.add(Box.createHorizontalGlue());

			// pan4.setAlignmentX(RIGHT_ALIGNMENT);
			box2.add(pan4a);
			box2.add(pan4b);

		}

		hlav.add(box2);

		final JPanel box4 = new RadekHodnoceni();
		box4.add(new Popisek("Hodnocení:"));
		box4.add(hodnoceni);
		box4.add(new JLabel("/"));
		box4.add(hodnoceniPocet);
		box4.add(new Popisek("moje:"));
		box4.add(znamka);
		box4.add(new Popisek("BestOf:"));
		box4.add(bestOf);
		jFavorit = new JFavorit(0);
		box4.add(jFavorit);
		hlav.add(box4);

		zobrazHint.addActionListener(e -> zobrazHint());
	}

	private void napln() {
		size.setIcon(velikost(kes.getSize()));
		difficulty.setIcon(hvezdicky(kes.getDifficulty().toNumberString()));
		terrain.setIcon(hvezdicky(kes.getTerrain().toNumberString()));
		jFoundTime.setText(nalezeno(kes.getFountTime()));

		bestOf.setText(kes.getBestOf() == Kes.NENI_HODNOCENI ? "?" : kes.getBestOf() + "x");
		hodnoceni.setText(kes.getHodnoceni() == Kes.NENI_HODNOCENI ? "?" : kes.getHodnoceni() + "%");
		hodnoceniPocet.setText(kes.getHodnoceniPocet() == Kes.NENI_HODNOCENI ? "?" : kes.getHodnoceniPocet() + "x");
		znamka.setText(kes.getZnamka() == Kes.NENI_HODNOCENI ? "?" : kes.getZnamka() + "%");
		jFavorit.setKolik(kes.getFavorit());
		jFavorit.setVisible(kes.getFavorit() > 0);
	}

	/** Datum nálezu, s časem, když ho zdroj keší zná; podle stejného času se hledají fotky z nálezu. */
	static String nalezeno(final String hodnota) {
		final String den = JKesoidDetail0.formatujDatum(hodnota);
		final LocalDateTime cas = DatumyKese.casNalezu(hodnota);
		return cas == null ? den : den + " " + cas.getHour() + ":" + String.format(Locale.ROOT, "%02d", cas.getMinute());
	}
}
