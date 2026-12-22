package cz.geokuk.core.program;

import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.font.FontRenderContext;
import java.awt.font.TextAttribute;
import java.awt.image.BufferedImage;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.FutureTask;

import cz.geokuk.framework.FKurzory;
import cz.geokuk.img.ImageLoader;
import lombok.extern.slf4j.Slf4j;

/** Při startu vedle EDT načte písma a třídy Swingu, které by si okno jinak načítalo na EDT samo. */
@Slf4j
final class PredehrevaniStartu {

	private static final String[] TRIDY = { "javax.swing.JFrame", "javax.swing.JMenuBar", "javax.swing.JMenu", "javax.swing.JMenuItem", "javax.swing.JPopupMenu", "javax.swing.JToolBar",
			"javax.swing.JButton", "javax.swing.JToggleButton", "javax.swing.JCheckBox", "javax.swing.JLabel", "javax.swing.JPanel", "javax.swing.JScrollPane", "javax.swing.JTable",
			"javax.swing.JTextField", "javax.swing.JSlider", "javax.swing.JComboBox", "javax.swing.JSpinner", "javax.swing.JTabbedPane", "javax.swing.JLayeredPane",
			"javax.swing.OverlayLayout", "javax.swing.text.html.HTMLEditorKit", "javax.swing.text.html.StyleSheet", "javax.swing.border.EmptyBorder" };

	/** Znaky textů v okně: každý znak nového písma si Windows poprvé vykreslí zvlášť, a to na EDT při prvním měření textu. */
	static final String ZNAKY = " 0123456789%.,:;-+/()[]°×–…„“\"'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz"
			+ "ÁČĎÉĚÍŇÓŘŠŤÚŮÝŽáčďéěíňóřšťúůýž";

	private static final int[] VELIKOSTI_IKONY = { 32, 16, 48, 64, 128, 256 };

	private static final FutureTask<List<Image>> IKONY_OKNA = new FutureTask<>(PredehrevaniStartu::nactiIkonyOkna);

	private PredehrevaniStartu() {
	}

	private static List<Image> nactiIkonyOkna() {
		final List<Image> ikony = new ArrayList<>();
		for (final int v : VELIKOSTI_IKONY) {
			ikony.add(ImageLoader.seekResImage("geokuk" + v + ".png", v, v));
		}
		return ikony;
	}

	/** Ikony hlavního okna; co se nestihlo načíst vedle, načte se na volajícím vlákně. */
	static List<Image> ikonyOkna() {
		IKONY_OKNA.run();
		try {
			return IKONY_OKNA.get();
		} catch (final InterruptedException e) {
			Thread.currentThread().interrupt();
			return nactiIkonyOkna();
		} catch (final java.util.concurrent.ExecutionException e) {
			throw new IllegalStateException(e.getCause());
		}
	}

	static void spust() {
		spust(PredehrevaniStartu::predehrej, "Předehřátí startu");
		spust(PredehrevaniStartu::predehrejFormatyAIkony, "Předehřátí formátů a ikon");
	}

	private static void spust(final Runnable prace, final String nazev) {
		final Thread vlakno = new Thread(prace, nazev);
		vlakno.setDaemon(true);
		vlakno.start();
	}

	/** Symbol měny v číselném formátu projde všechny jazyky Javy, jinak by na to na EDT čekal první JSpinner v menu. */
	static void predehrejFormatyAIkony() {
		new DecimalFormat().getDecimalFormatSymbols().getCurrencySymbol();
		IKONY_OKNA.run();
	}

	/** První měření textu s atributy načítá další písma; stejné písmo jako měřítko mapy (JMeritko). */
	private static void zmerPismoMeritka(final FontRenderContext kontext) {
		Font.decode("ARIAL-BOLD-12").deriveFont(Map.of(TextAttribute.LIGATURES, TextAttribute.LIGATURES_ON)).getStringBounds("0123456789 km", kontext);
	}

	/**
	 * Kontexty, se kterými Swing měří text: bez vyhlazování a s hinty plochy (třeba ClearType). Každá dvojice písma a kontextu má ve Windows vlastní sadu glyfů.
	 */
	static List<FontRenderContext> kontextyMereni(final Object hintyPlochy) {
		final List<FontRenderContext> kontexty = new ArrayList<>();
		kontexty.add(new FontRenderContext(null, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF, RenderingHints.VALUE_FRACTIONALMETRICS_OFF));
		if (hintyPlochy instanceof Map) {
			final Map<?, ?> hinty = (Map<?, ?>) hintyPlochy;
			final Object vyhlazeni = hinty.get(RenderingHints.KEY_TEXT_ANTIALIASING);
			if (vyhlazeni != null) {
				final Object zlomkove = hinty.get(RenderingHints.KEY_FRACTIONALMETRICS);
				kontexty.add(new FontRenderContext(null, vyhlazeni, zlomkove != null ? zlomkove : RenderingHints.VALUE_FRACTIONALMETRICS_DEFAULT));
			}
		}
		return kontexty;
	}

	static void predehrej() {
		try {
			cz.geokuk.plugins.mapy.kachle.gui.LogoNacitani.predehrej();
			Toolkit.getDefaultToolkit();
			final FontRenderContext frc = new FontRenderContext(null, true, true);
			final Graphics2D g = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
			for (final String rodina : new String[] { Font.DIALOG, Font.SANS_SERIF, Font.MONOSPACED }) {
				for (final int styl : new int[] { Font.PLAIN, Font.BOLD }) {
					final Font font = new Font(rodina, styl, 12);
					font.getLineMetrics("Ážq0", frc);
					g.getFontMetrics(font).stringWidth(Font.DIALOG.equals(rodina) ? ZNAKY : "Ážq0");
				}
			}
			g.dispose();
			for (final FontRenderContext kontext : kontextyMereni(Toolkit.getDefaultToolkit().getDesktopProperty("awt.font.desktophints"))) {
				for (final int styl : new int[] { Font.PLAIN, Font.BOLD }) {
					new Font(Font.DIALOG, styl, 12).getStringBounds(ZNAKY, kontext);
				}
				zmerPismoMeritka(kontext);
			}
			for (final String trida : TRIDY) {
				Class.forName(trida);
			}
			// Kurzory se kreslí při prvním použití třídy.
			Class.forName(FKurzory.class.getName());
		} catch (final Exception | LinkageError e) {
			log.debug("Předehřátí startu selhalo: {}", e.toString());
		}
	}
}
