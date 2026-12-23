package cz.geokuk.plugins.mapy.kachle.gui;

import java.awt.*;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.swing.*;

import cz.geokuk.plugins.mapy.kachle.podklady.OptimalizaceDatabaze;
import cz.geokuk.plugins.mapy.kachle.podklady.OptimalizaceDatabaze.OptimalizaceChyba;
import cz.geokuk.plugins.mapy.kachle.podklady.OptimalizaceDatabaze.Prubeh;
import cz.geokuk.plugins.mapy.kachle.podklady.OptimalizaceDatabaze.Vysledek;
import cz.geokuk.plugins.mapy.kachle.podklady.StaraData;
import cz.geokuk.plugins.mapy.kachle.podklady.StavSouboruCache;

/** Obsah dialogu Optimalizace cache dlaždic: přehled, průběh a výsledek. */
class PanelOptimalizace extends JPanel {

	private static final long serialVersionUID = 1L;

	/** Řádků vyhrazených textu průběhu, aby se okno za běhu nemuselo zvětšovat. */
	static final int RADKU_PRUBEHU = 3;

	enum Faze {
		PRIPRAVENO, MALO_MISTA, NELZE, BEZI, HOTOVO, CHYBA
	}

	private final OptimalizaceDatabaze optimalizace;
	private final JLabel uvod = new JLabel(OptimalizaceTexty.UVOD);
	private final JPanel prehled = new JPanel(new GridBagLayout());
	private final JTextArea zprava = new JTextArea();
	private final JProgressBar prubeh = new JProgressBar(0, 100);
	private final JButton optimalizovat = new JButton("Optimalizovat");
	private final JButton zrusit = new JButton("Zrušit");
	private final JButton zavrit = new JButton("Zavřít");
	private final AtomicBoolean zruseno = new AtomicBoolean();
	private Faze faze;

	PanelOptimalizace(final OptimalizaceDatabaze optimalizace, final Runnable zavritOkno) {
		super(new BorderLayout(0, 10));
		this.optimalizace = optimalizace;
		setBorder(BorderFactory.createEmptyBorder(14, 16, 12, 16));
		prehled.setOpaque(false);
		zprava.setEditable(false);
		// Text zprávy je popisek: bez fokusu se nekreslí kurzor a fokus zůstane na tlačítkách.
		zprava.setFocusable(false);
		zprava.setOpaque(false);
		zprava.setLineWrap(true);
		zprava.setWrapStyleWord(true);
		zprava.setColumns(40);
		// Písmo popisku jako zbytek okna; písmo JTextArea je v některých vzhledech neproporcionální a širší.
		zprava.setFont(UIManager.getFont("Label.font").deriveFont(Font.PLAIN));
		final JPanel stred = new JPanel();
		stred.setLayout(new BoxLayout(stred, BoxLayout.Y_AXIS));
		for (final JComponent c : new JComponent[] { uvod, prehled, prubeh, zprava }) {
			c.setAlignmentX(LEFT_ALIGNMENT);
			stred.add(c);
			stred.add(Box.createVerticalStrut(8));
		}
		add(stred, BorderLayout.CENTER);
		final JPanel tlacitka = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
		tlacitka.add(optimalizovat);
		tlacitka.add(zrusit);
		tlacitka.add(zavrit);
		add(tlacitka, BorderLayout.SOUTH);
		optimalizovat.addActionListener(e -> spust());
		zrusit.addActionListener(e -> {
			zruseno.set(true);
			zrusit.setEnabled(false);
		});
		zavrit.addActionListener(e -> zavritOkno.run());
		pripravPodleStavu();
	}

	Faze faze() {
		return faze;
	}

	boolean bezi() {
		return faze == Faze.BEZI;
	}

	JButton tlacitkoOptimalizovat() {
		return optimalizovat;
	}

	JPanel prehled() {
		return prehled;
	}

	/**
	 * Načte stav souboru a nastaví přehled; cache se tím neotevírá. Objem zastaralých dlaždic se vezme ze zapamatovaného odhadu, jinak se spočítá na pozadí
	 * s nejnižší prioritou a přehled se doplní.
	 */
	void pripravPodleStavu() {
		final StavSouboruCache stav = optimalizace == null ? null : optimalizace.stav();
		if (stav == null) {
			nastav(Faze.NELZE, OptimalizaceTexty.NELZE);
			return;
		}
		final StaraData zapamatovane = optimalizace.zapamatovaneStare();
		ukazPrehled(stav, zapamatovane);
		if (zapamatovane == null) {
			final Thread spocitej = new Thread(() -> {
				final StaraData stare = optimalizace.spocitejStare();
				SwingUtilities.invokeLater(() -> {
					if (stare != null && (faze == Faze.PRIPRAVENO || faze == Faze.MALO_MISTA)) {
						ukazPrehled(stav, stare);
					}
				});
			}, "Zastaralé dlaždice cache");
			spocitej.setPriority(Thread.MIN_PRIORITY);
			spocitej.setDaemon(true);
			spocitej.start();
		}
	}

	private void ukazPrehled(final StavSouboruCache stav, final StaraData stare) {
		final long volne = optimalizace.volneMisto();
		naplnPrehled(OptimalizaceTexty.prehled(stav, stare, volne));
		final StavSouboruCache po = stav.bezStarych(stare == null ? 0 : stare.bajtu());
		if (volne >= 0 && volne < OptimalizaceDatabaze.potrebneMisto(po)) {
			nastav(Faze.MALO_MISTA, OptimalizaceTexty.maloMista(po, volne));
		} else {
			nastav(Faze.PRIPRAVENO, "");
		}
	}

	void naplnPrehled(final String[][] radky) {
		prehled.removeAll();
		final GridBagConstraints c = new GridBagConstraints();
		c.anchor = GridBagConstraints.WEST;
		for (int i = 0; i < radky.length; i++) {
			c.gridy = i;
			c.gridx = 0;
			c.insets = new Insets(1, 0, 1, 16);
			final JLabel popisek = new JLabel(radky[i][0]);
			popisek.setFont(popisek.getFont().deriveFont(Font.PLAIN));
			prehled.add(popisek, c);
			c.gridx = 1;
			c.weightx = 1;
			c.insets = new Insets(1, 0, 1, 0);
			final JLabel hodnota = new JLabel(radky[i][1]);
			hodnota.setFont(hodnota.getFont().deriveFont(Font.BOLD));
			prehled.add(hodnota, c);
		}
		// Odebrání popisků místo po nich nepřekreslí, a když se velikost okna nezmění, zůstal by vidět kus starého textu.
		prehled.revalidate();
		prehled.repaint();
	}

	void nastav(final Faze nova, final String text) {
		faze = nova;
		zprava.setRows(nova == Faze.BEZI ? RADKU_PRUBEHU : 0);
		zprava.setText(text);
		zprava.setVisible(!text.isEmpty());
		prubeh.setVisible(nova == Faze.BEZI);
		optimalizovat.setVisible(nova == Faze.PRIPRAVENO);
		zrusit.setVisible(nova == Faze.BEZI);
		zrusit.setEnabled(nova == Faze.BEZI);
		zavrit.setVisible(nova != Faze.BEZI);
		prehled.setVisible(nova != Faze.NELZE);
		revalidate();
		final Window okno = SwingUtilities.getWindowAncestor(this);
		if (okno != null) {
			okno.pack();
		}
	}

	/** Text průběhu za běhu; okno se kvůli němu znovu nebalí, text se vejde do vyhrazených řádků. */
	void ukazPrubeh(final String text) {
		zprava.setText(text);
	}

	/** Spustí optimalizaci na pozadí; cache je po dobu běhu zavřená. */
	void spust() {
		final StavSouboruCache pred = optimalizace.stav();
		final long zacatek = System.currentTimeMillis();
		zruseno.set(false);
		prubeh.setIndeterminate(true);
		nastav(Faze.BEZI, "Probíhá optimalizace, může to chvíli trvat.");
		new SwingWorker<Vysledek, long[]>() {
			private volatile long zkopirovano;
			private volatile long vynechano;

			@Override
			protected Vysledek doInBackground() {
				return optimalizace.spust(new Prubeh() {
					@Override
					public void objem(final long kopie, final long vynechane) {
						zkopirovano = kopie;
						vynechano = vynechane;
					}

					@Override
					public void zpracovano(final long hotovo, final long celkem) {
						publish(new long[] { hotovo, celkem, zkopirovano, vynechano });
					}

					@Override
					public boolean zruseno() {
						return zruseno.get();
					}
				});
			}

			@Override
			protected void process(final List<long[]> chunks) {
				final long[] posledni = chunks.get(chunks.size() - 1);
				prubeh.setIndeterminate(false);
				prubeh.setValue(posledni[1] == 0 ? 0 : (int) (posledni[0] * 100 / posledni[1]));
				ukazPrubeh(OptimalizaceTexty.prubeh(posledni[0], posledni[1], posledni[2], posledni[3], System.currentTimeMillis() - zacatek));
			}

			@Override
			protected void done() {
				try {
					if (get() == Vysledek.ZRUSENO) {
						pripravPodleStavu();
						nastav(faze, OptimalizaceTexty.ZRUSENO);
					} else {
						final StavSouboruCache po = optimalizace.stav();
						nastav(Faze.HOTOVO, OptimalizaceTexty.hotovo(pred.velikost(), po == null ? pred.velikost() : po.velikost()));
					}
				} catch (final ExecutionException e) {
					final String text = e.getCause() instanceof OptimalizaceChyba ? e.getCause().getMessage() : String.valueOf(e.getCause());
					nastav(Faze.CHYBA, OptimalizaceTexty.chyba(text));
				} catch (final InterruptedException e) {
					Thread.currentThread().interrupt();
				}
			}
		}.execute();
	}
}
