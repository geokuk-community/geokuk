package cz.geokuk.framework;

import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.List;

import javax.swing.*;

public abstract class JMyDialog0 extends JDialog {

	private class CancelAction extends AbstractAction {
		private static final long serialVersionUID = -4843379055570361691L;

		public CancelAction() {
			super("Zavřít");
		}

		@Override
		public void actionPerformed(final ActionEvent e) {
			dispose();
		}
	}

	private static final long serialVersionUID = 1L;
	private static final Object CANCEL_ACTION = "kanclujToVsecko";
	protected Factory factory;
	private EventManager eventManager;
	private final JFrame frame;

	private final NapovedaAction napovedaAction = new NapovedaAction(getTemaNapovedyDialogu() == null ? null : "Dialog/" + getTemaNapovedyDialogu());

	public JMyDialog0() {
		super(Dlg.parentFrame());
		frame = Dlg.parentFrame();
		assert frame != null;
	}

	public void inject(final EventManager eventManager) {
		this.eventManager = eventManager;
	}

	public void inject(final Factory factory) {
		this.factory = factory;
		factory.init(napovedaAction);
	}

	public void odregistrujUdalosti() {
		odregistrujUdalosti(this);

	}

	protected abstract String getTemaNapovedyDialogu();

	protected final void init() {
		setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
		final JButton jZavri = new JButton("Zavřít");
		final JButton jNapoveda = new JButton("Nápověda");
		final CancelAction cancelAction = new CancelAction();
		jZavri.setAction(cancelAction);
		jNapoveda.setAction(napovedaAction);
		final JPanel jDolniCudly = new JPanel();
		jDolniCudly.add(jZavri);
		if (getTemaNapovedyDialogu() != null) {
			jDolniCudly.add(jNapoveda);
		}
		add(jDolniCudly, BorderLayout.SOUTH);
		initComponents();
		pack();

		// Pracovní plocha monitoru s hlavním oknem, bez hlavního panelu Windows, ať tlačítka dialogu nejsou pod ním.
		final Rectangle plocha = pracovniPlocha(frame.getGraphicsConfiguration());
		final Dimension frmSize = frame.getSize();
		final Dimension mySize = getSize();
		final int xo = (frmSize.width - mySize.width) / 2;
		final int yo = (frmSize.height - mySize.height) / 2;
		final Point loc = frame.getLocation();
		final Point p = new Point(loc.x + xo, loc.y + yo);
		p.x = Math.max(Math.min(p.x, plocha.x + plocha.width - mySize.width), plocha.x);
		p.y = Math.max(Math.min(p.y, plocha.y + plocha.height - mySize.height), plocha.y);
		final Dimension novy = new Dimension(Math.min(mySize.width, plocha.x + plocha.width - p.x), Math.min(mySize.height, plocha.y + plocha.height - p.y));
		setLocation(p);
		setSize(novy);

		final InputMap im = getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
		final ActionMap am = getRootPane().getActionMap();
		im.put(KeyStroke.getKeyStroke("ESCAPE"), CANCEL_ACTION);
		am.put(CANCEL_ACTION, cancelAction);

		getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("F1"), "napoveda");
		getRootPane().getActionMap().put("napoveda", napovedaAction);

		addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosed(final WindowEvent aE) {
				if (eventManager != null) { // jen když byl tento dialog registrován a tak má event managera
					eventManager.unregister(JMyDialog0.this);
					odregistrujUdalosti();
				}
				// ToolTipManager si jinak pamatuje komponentu zavřeného dialogu
				ToolTipManager.sharedInstance().mouseExited(new MouseEvent(JMyDialog0.this, MouseEvent.MOUSE_EXITED, System.currentTimeMillis(), 0, 0, 0, 0, false));
			}
		});

	}

	protected abstract void initComponents();

	/** Část obrazovky, kterou nezakrývá hlavní panel systému. */
	public static Rectangle pracovniPlocha(final GraphicsConfiguration gc) {
		final Rectangle obrazovka = gc.getBounds();
		final Insets okraje = Toolkit.getDefaultToolkit().getScreenInsets(gc);
		return new Rectangle(obrazovka.x + okraje.left, obrazovka.y + okraje.top, obrazovka.width - okraje.left - okraje.right, obrazovka.height - okraje.top - okraje.bottom);
	}

	/** Pracovní plochy všech monitorů. */
	public static List<Rectangle> pracovniPlochy() {
		final List<Rectangle> plochy = new ArrayList<>();
		for (final GraphicsDevice gd : GraphicsEnvironment.getLocalGraphicsEnvironment().getScreenDevices()) {
			plochy.add(pracovniPlocha(gd.getDefaultConfiguration()));
		}
		return plochy;
	}

	/**
	 * Uložené umístění okna posunuté a zmenšené tak, aby bylo celé na ploše, které se nejvíc dotýká (okno z většího nebo odpojeného monitoru), nebo null, když
	 * okno není vidět vůbec nebo je nesmyslně malé.
	 */
	public static Rectangle naPlochu(final Rectangle okno, final List<Rectangle> plochy) {
		if (okno.width < 200 || okno.height < 200) {
			return null;
		}
		Rectangle nejlepsi = null;
		long nejvic = 0;
		for (final Rectangle plocha : plochy) {
			final Rectangle prunik = plocha.intersection(okno);
			final long obsah = prunik.isEmpty() ? 0 : (long) prunik.width * prunik.height;
			if (obsah > nejvic) {
				nejvic = obsah;
				nejlepsi = plocha;
			}
		}
		if (nejlepsi == null) {
			return null;
		}
		final int w = Math.min(okno.width, nejlepsi.width);
		final int h = Math.min(okno.height, nejlepsi.height);
		final int x = Math.max(nejlepsi.x, Math.min(okno.x, nejlepsi.x + nejlepsi.width - w));
		final int y = Math.max(nejlepsi.y, Math.min(okno.y, nejlepsi.y + nejlepsi.height - h));
		return new Rectangle(x, y, w, h);
	}

	/** Největší velikost okna, aby nepřesáhlo pracovní plochu: zadaná velikost, nejvýš 90 % plochy v každém směru. */
	public static Dimension omezNaPlochu(final Dimension zadana, final Rectangle plocha) {
		return new Dimension(Math.min(zadana.width, plocha.width * 9 / 10), Math.min(zadana.height, plocha.height * 9 / 10));
	}

	/** Změní velikost už sestaveného okna, vystředí ho na vlastníka a udrží celé v pracovní ploše. */
	protected final void nastavVelikost(final Dimension vychozi, final Dimension nejmensi) {
		final Rectangle plocha = pracovniPlocha(frame.getGraphicsConfiguration());
		setMinimumSize(new Dimension(Math.min(nejmensi.width, plocha.width), Math.min(nejmensi.height, plocha.height)));
		setSize(omezNaPlochu(vychozi, plocha));
		umistiNaPlochu(plocha);
	}

	/**
	 * Největší velikost okna podle obsahu: celý obsah bez posuvníku, nejvýš celá pracovní plocha, nejméně zadané minimum (i to nejvýš plocha).
	 *
	 * @param obsah
	 *            velikost okna, ve které se celý obsah vejde
	 */
	public static Dimension velikostPodleObsahu(final Dimension obsah, final Dimension nejmensi, final Rectangle plocha) {
		return new Dimension(Math.min(Math.max(obsah.width, nejmensi.width), plocha.width), Math.min(Math.max(obsah.height, nejmensi.height), plocha.height));
	}

	/**
	 * Otevře už sestavené okno v největší velikosti, kterou potřebuje jeho obsah, omezené pracovní plochou monitoru s hlavním oknem; větší se roztáhnout nedá,
	 * menší než minimum také ne. Posuvník obsahu zůstane, jen když se obsah nevejde ani na celou plochu.
	 */
	protected final void nastavVelikostPodleObsahu(final Dimension nejmensi) {
		final Rectangle plocha = pracovniPlocha(frame.getGraphicsConfiguration());
		final Dimension nejvetsi = velikostPodleObsahu(getPreferredSize(), nejmensi, plocha);
		setMinimumSize(new Dimension(Math.min(nejmensi.width, nejvetsi.width), Math.min(nejmensi.height, nejvetsi.height)));
		setMaximumSize(nejvetsi);
		setSize(nejvetsi);
		umistiNaPlochu(plocha);
		// Okno systém nad nejvyšší velikost nehlídá, roztažené se vrátí.
		addComponentListener(new ComponentAdapter() {
			@Override
			public void componentResized(final ComponentEvent e) {
				final Dimension max = getMaximumSize();
				if (getWidth() > max.width || getHeight() > max.height) {
					setSize(Math.min(getWidth(), max.width), Math.min(getHeight(), max.height));
				}
			}
		});
	}

	/** Vystředí okno na vlastníka a udrží ho celé v pracovní ploše. */
	private void umistiNaPlochu(final Rectangle plocha) {
		setLocationRelativeTo(frame);
		final Point p = getLocation();
		setLocation(Math.max(plocha.x, Math.min(p.x, plocha.x + plocha.width - getWidth())), Math.max(plocha.y, Math.min(p.y, plocha.y + plocha.height - getHeight())));
	}

	private void odregistrujUdalosti(final Component comp) {
		eventManager.unregister(comp);
		if (comp instanceof Container) {
			final Container container = (Container) comp;
			for (final Component c : container.getComponents()) {
				odregistrujUdalosti(c);
			}
		}
	}
}
