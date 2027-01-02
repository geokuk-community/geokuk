package cz.geokuk.plugins.kesoid;

import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.io.File;
import java.lang.ref.ReferenceQueue;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.List;
import java.util.concurrent.*;

import javax.swing.*;

import cz.geokuk.api.mapicon.Imagant;
import cz.geokuk.core.coord.*;
import cz.geokuk.core.coordinates.*;
import cz.geokuk.framework.*;
import cz.geokuk.plugins.cesty.CestyModel;
import cz.geokuk.plugins.cesty.akce.OdebratZCestyAction;
import cz.geokuk.plugins.cesty.akce.PridatDoCestyAction;
import cz.geokuk.plugins.kesoid.genetika.*;
import cz.geokuk.plugins.kesoid.kind.KesoidPlugin;
import cz.geokuk.plugins.kesoid.mapicon.*;
import cz.geokuk.plugins.kesoid.mvc.*;
import cz.geokuk.plugins.vylety.*;
import cz.geokuk.util.exception.EExceptionSeverity;
import cz.geokuk.util.exception.FExceptionDumper;
import cz.geokuk.util.index2d.BoundingRect;
import cz.geokuk.util.index2d.Indexator;
import cz.geokuk.util.pocitadla.PocitadloNula;
import cz.geokuk.util.process.BrowserOpener;

import lombok.extern.slf4j.Slf4j;

@Slf4j
public class JKesoidySlide extends JSingleSlide0 implements AfterEventReceiverRegistrationInit {

	private static class PaintovaciVlakno extends Thread {

		private final WeakReference<JKesoidySlide> wrKesoidy;

		public PaintovaciVlakno(final JKesoidySlide jKesoidy) {
			super("Paintovani");
			final ReferenceQueue<JKesoidySlide> refqueue = new ReferenceQueue<>();
			wrKesoidy = new WeakReference<>(jKesoidy, refqueue);
			new Thread("Zabijec paintovaciho vlakna") {
				@Override
				public void run() {
					try {
						refqueue.remove();
					} catch (final InterruptedException e) { // když přeruší, tak také přeruším
					}
					PaintovaciVlakno.this.interrupt();
				}
			}.start();
		}

		@Override
		public void run() {
			for (;;) {
				try {
					// přičekání na požadavek ve froně nesmím držet slide waypointů, aby mohl být garbage collectorem sebrán
					final BlockingQueue<WptPaintRequest> frontaWaypointu2 = frontaSlidu();
					if (frontaWaypointu2 == null) {
						return; // slide kešoidů už je pryč, takže ani nemá cenu dál něco řešit
					}
					WptPaintRequest wpr = frontaWaypointu2.poll(10000, TimeUnit.MILLISECONDS); // aby umělo vlákno skončit, musí být timeout
					final JKesoidySlide jKesoidy = wrKesoidy.get();
					if (jKesoidy == null) {
						return; // slide kešoidů už je pryč, takže ani nemá cenu dál něco řešit
					}
					if (wpr == null) {
						continue;
					}
					final MouRect mouRect = new MouRect();
					while (wpr != null) {
						jKesoidy.naplanovane.remove(wpr.wpt);
						if (wpr.wpt.getSklivec() == null) {
							try {
								spocitejSklivece(wpr.wpt, jKesoidy);
							} catch (final RuntimeException e) {
								ohlasChybu(e);
							}
						}
						mouRect.add(wpr.mou);
						wpr = jKesoidy.frontaWaypointu.poll();
						pocitVelikostFrontyWaypointu.set(jKesoidy.frontaWaypointu.size());
					}
					vyvolejVykresleni(mouRect, jKesoidy);
				} catch (final InterruptedException e) {
					// System.out.println("Paintovaci vlakno konci diky intrerupci.");
					return;
				} catch (final RuntimeException e) {
					ohlasChybu(e);
				}
			}
		}

		private BlockingQueue<WptPaintRequest> frontaSlidu() {
			final JKesoidySlide jKesoidy = wrKesoidy.get();
			return jKesoidy == null ? null : jKesoidy.frontaWaypointu;
		}

		/** Stejná chyba by se jinak hlásila u každého waypointu, do přehledu problémů jde jen první výskyt. */
		private static void ohlasChybu(final RuntimeException e) {
			if (ohlaseneChyby.add(e.getClass())) {
				FExceptionDumper.dump(e, EExceptionSeverity.WORKARROUND, "Výpočet ikon kešoidů na pozadí");
			} else {
				log.debug("Výpočet ikon kešoidů na pozadí: {}", e.toString());
			}
		}

		/**
		 * Asynchronně volaná metoda provýpočet sklivce
		 *
		 * @param wpt
		 */
		private void spocitejSklivece(final Wpt wpt, final JKesoidySlide jKesoidy) {
			jKesoidy.computeSklivec(wpt);
		}

		private void vyvolejVykresleni(final MouRect aMouRect, final JKesoidySlide jKesoidy) {
			if (aMouRect.isEmpty()) {
				return;
			}
			SwingUtilities.invokeLater(() -> {
				if (jKesoidy.ikonBag == null) {
					return; // sada ikon ještě není načtená
				}
				final Rectangle rect = jKesoidy.getSoord().transform(aMouRect, jKesoidy.insetyIkon());
				jKesoidy.repaint(rect);
			});
		}

	}

	private static class WptPaintRequest {

		private final Wpt wpt;
		private final Mou mou;

		public WptPaintRequest(final Wpt wpt, final Mou mou) {
			this.wpt = wpt;
			this.mou = mou == null ? wpt.getWgs().toMou() : mou;
		}

	}

	// static int POLOMER_KESE = 15; // je to v pixlech
	private static final int POLOMER_CITLIVOSTI = 10;

	static final Set<Class<?>> ohlaseneChyby = ConcurrentHashMap.newKeySet();

	private static final PocitadloNula pocitVelikostFrontyWaypointu = new PocitadloNula("Velikost vykreslovací waypointové fronty", "Kolik waypointů čeká na vykreslení.");

	private static final long serialVersionUID = -5858146658366237217L;

	/** Zvětšení ikon keší, viz {@link ZvetseniIkonEvent}. */
	private volatile double meritkoIkon = 1;

	final BlockingQueue<WptPaintRequest> frontaWaypointu = new LinkedBlockingQueue<>();

	/** Waypointy, které už ve frontě čekají; každé překreslení a každá vrstva skla je jinak plánují znovu. */
	final Set<Wpt> naplanovane = ConcurrentHashMap.newKeySet();
	private Indexator<Wpt> indexator;
	/** Od tohoto zoomu výš ikony, níž tečky. */
	static final int ZOOM_IKON = 13;
	/** Od tohoto zoomu výš popisek a zvýraznění keše pod myší. */
	static final int ZOOM_POPISKU = 8;
	/** O kolik bodů pod středem waypointu je bublina s obrázkem, která se nevejde nad něj; aby nezakryla ikonu. */
	private static final int ODSTUP_BUBLINY_DOLU = 20;

	private final Tecky tecky = new Tecky();
	private EZobrazeniKesi zobrazeni = EZobrazeniKesi.AUTOMATICKY;
	private int prumer;
	private int moumerPrumeru;
	private String oznamenePrekroceni;
	private volatile LimityKresleni limity = LimityKresleni.VYCHOZI;
	/** Pro měření limitů: čas každého vykreslení na obrazovku do logu. */
	private static final boolean MERIT = Boolean.getBoolean("geokuk.merKresleni");
	/** Seznamy pro kreslení na obrazovku, mezi snímky si drží kapacitu. */
	private final EnumMap<Wpt.EZOrder, List<Wpt>> roztridene = noveSeznamy();

	private CestyModel cestyModel;

	// private List<Rectangle> repaintovaneCtverce = new ArrayList<Rectangle>();
	// private List<Rectangle> klipovanci = new ArrayList<Rectangle>();

	private Kesoid kesoidPodMysi;

	/** Poslední bod myši nad mapou bez tažení; po změně výřezu se podle něj výběr pod myší vyhodnotí znovu. Null, když myš mapu opustila nebo táhne. */
	private Point posledniBodMysi;

	private Wpt wptPodMysi;

	/** Odznak u ikon kešoidů od jiného modulu (odznak fotek), null = žádný. */
	private OdznakKesoidu odznak;
	/** Kešoid, na jehož odznaku je myš. */
	private Kesoid odznakPodMysi;

	private final JLabel jakoTooltip = new JLabel();
	private final Runnable obnovBublinu = this::obnovBublinu;

	/** Čte ho i vlákno Paintovani. */
	private volatile IkonBag ikonBag;

	private Set<Alela> fenotypoveZakazaneAlely;

	private QualAlelaNames iJmenaAlel;

	private Factory factory;

	private PoziceModel poziceModel;
	/** Komponenta s fokusem; nahraditelné v testech. */
	transient java.util.function.Supplier<Component> fokus = () -> KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();

	private KesoidModel kesoidModel;

	private final boolean vykreslovatOkamtiteAleDlouho;

	private VyletModel vyletModel;

	private VyrezModel vyrezModel;
	/** Souvislosti plného bagu a viditelnost podle filtru, obojí z téhož {@link KeskyVyfiltrovanyEvent}. */
	private Souvislosti souvislosti = Souvislosti.ZADNE;
	private final ViditelnostFiltrem viditelnost = new ViditelnostFiltrem();
	private final SouvisejiciPodMysi souvisejiciPodMysi = new SouvisejiciPodMysi();
	/** Zvýraznění od odznaku pod myší. */
	private final KresleniZvyrazneni zvyrazneniOdznaku = new KresleniZvyrazneni();
	/** Trvalé zvýraznění z {@link OdznakKesoiduModel#zvyrazni}. */
	private final KresleniZvyrazneni zvyrazneniTrvale = new KresleniZvyrazneni();

	public JKesoidySlide(final boolean vykreslovatOkamtiteAleDlouho) {
		this.vykreslovatOkamtiteAleDlouho = vykreslovatOkamtiteAleDlouho;
		setLayout(null);
		setOpaque(false);

		getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "otevritVybrany");
		getActionMap().put("otevritVybrany", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public boolean isEnabled() {
				return otevreniVybraneho() != null;
			}

			@Override
			public void actionPerformed(final java.awt.event.ActionEvent e) {
				final Runnable otevreni = otevreniVybraneho();
				if (otevreni != null) {
					otevreni.run();
				}
			}
		});

		jakoTooltip.setVisible(false);
		jakoTooltip.setHorizontalTextPosition(SwingConstants.CENTER);
		jakoTooltip.setVerticalTextPosition(SwingConstants.BOTTOM);
		add(jakoTooltip);

		repaint();

		if (!vykreslovatOkamtiteAleDlouho) {
			new PaintovaciVlakno(this).start();
		}
	}

	@Override
	public void addPopouItems(final JPopupMenu popupMenu, final MouseGestureContext ctx) {
		if (wptPodMysi != null) {
			initPopupMenuItems(popupMenu, wptPodMysi);
		}
		chain().addPopouItems(popupMenu, ctx);
	}

	/*
	 * (non-Javadoc)
	 *
	 * @see cz.geokuk.core.coord.JSingleSlide0#createRenderableSlide()
	 */
	@Override
	protected boolean jeNadMapouKNacitani() {
		return true;
	}

	@Override
	public JSingleSlide0 createRenderableSlide() {
		return new JKesoidySlide(true);
	}

	@Override
	public Cursor getMouseCursor(final boolean pressed) {
		if (wptPodMysi != null && !pressed) {
			final Cursor cursor = FKurzory.NAD_WAYPOINTEM;
			return cursor;
		} else {
			return super.getMouseCursor(pressed);
		}
	}

	/**
	 * Vrátí pozici nmyši, pokud je v blízkosti kříže
	 *
	 * @return
	 */
	@Override
	public Mouable getUpravenaMys() {
		if (wptPodMysi != null) {
			return wptPodMysi;
		} else {
			return chain().getUpravenaMys();
		}
	}

	@Override
	public Wpt getWptPodMysi() {
		return wptPodMysi;
	}

	/*
	 * (non-Javadoc)
	 *
	 * @see cz.geokuk.framework.AfterEventReceiverRegistrationInit#initAfterEventReceiverRegistration()
	 */
	@Override
	public void initAfterEventReceiverRegistration() {
		registerEvents();
	}

	public void inject(final CestyModel cestyModel) {
		this.cestyModel = cestyModel;
	}

	@Override
	public void inject(final Factory factory) {
		this.factory = factory;
	}

	public void inject(final KesoidModel kesoidModel) {
		this.kesoidModel = kesoidModel;
	}

	public void inject(final PoziceModel poziceModel) {
		this.poziceModel = poziceModel;
	}

	public void inject(final VyletModel vyletModel) {
		this.vyletModel = vyletModel;
	}

	public void inject(final VyrezModel vyrezModel) {
		this.vyrezModel = vyrezModel;
	}

	@Override
	public EJakOtacetPriRendrovani jakOtacetProRendrovani() {
		return EJakOtacetPriRendrovani.COORD;
	}

	/*
	 * (non-Javadoc)
	 *
	 * @see java.awt.event.MouseListener#mouseClicked(java.awt.event.MouseEvent)
	 */
	@Override
	public void mouseClicked(final MouseEvent e, final MouseGestureContext ctx) {
		final Kesoid sOdznakem = SwingUtilities.isLeftMouseButton(e) ? odznakVBode(e.getPoint()) : null;
		if (sOdznakem != null) {
			odznak.otevri(sOdznakem);
			// Bublina by pod otevřeným okénkem visela, dokud se myš nevrátí na mapu.
			zrusPodMysi();
			e.consume();
			return;
		}
		// Waypoint se vybere znovu v místě kliknutí: index se od posledního pohybu myši mohl změnit (filtr, načtení).
		final Wpt wpt = wptPodMysi == null ? null : najdiWptVBlizkosti(e.getPoint());
		if (wpt != null) {
			if (SwingUtilities.isLeftMouseButton(e)) {
				// Přímo waypoint, ne jeho souřadnice: ve stejném bodě může být jiný kešoid.
				poziceModel.setPoziceNaObjekt(wpt);
			}
			final Kesoid kesoid = wpt.getKesoid();
			final Runnable otevreni = e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e) ? otevreni(wpt) : null;
			if (otevreni != null) {
				otevreni.run();
			} else if (e.getClickCount() >= 3 && kesoid.getUrlPrint() != null) {
				BrowserOpener.displayURL(kesoid.getUrlPrint());
			} else if (e.getClickCount() >= 2 && kesoid.getUrlShow() != null) {
				BrowserOpener.displayURL(kesoid.getUrlShow());
			}
			e.consume();
		} else {
			chain().mouseClicked(e, ctx);
		}
	}

	private static Runnable otevreni(final Wpt wpt) {
		final KesoidPlugin plugin = wpt.getKesoidPluginNeboNull();
		return plugin == null ? null : plugin.otevreni(wpt);
	}

	/** Otevření vybraného waypointu Enterem; null bez výběru, bez vlastního otevření nebo při psaní do textového pole. */
	Runnable otevreniVybraneho() {
		if (poziceModel == null || fokus.get() instanceof javax.swing.text.JTextComponent) {
			return null;
		}
		final Wpt wpt = poziceModel.getPoziceq().getWpt();
		return wpt == null ? null : otevreni(wpt);
	}

	/*
	 * (non-Javadoc)
	 *
	 * @see java.awt.event.MouseMotionListener#mouseMoved(java.awt.event.MouseEvent)
	 */
	@Override
	public void mouseMoved(final MouseEvent e, final MouseGestureContext ctx) {
		posledniBodMysi = new Point(e.getX(), e.getY());
		vyberPodMysi(posledniBodMysi);
	}

	/** Vybere waypoint pod bodem myši: zvýraznění, popisek a kroužky souvisejících. */
	private void vyberPodMysi(final Point bod) {
		if (getSoord().getMoumer() < ZOOM_POPISKU) {
			zrusPodMysi();
			return;
		}
		odznakPodMysi = odznakVBode(bod);
		final Wpt wpt = odznakPodMysi != null ? odznakPodMysi.getMainWpt() : najdiWptVBlizkosti(bod);
		wptPodMysi = wpt;
		final Kesoid kes = wpt == null ? null : wpt.getKesoid();

		if (kes != kesoidPodMysi) {
			final Kesoid staraKes = kesoidPodMysi;
			kesoidPodMysi = kes;
			// repaint();
			repaintKes(staraKes);
			repaintKes(kesoidPodMysi);
			prekresli(souvisejiciPodMysi.nastav(kesoidPodMysi, souvislosti, viditelnost, getSoord(), meritkoIkon));
		}
		prekresli(zvyrazneniOdznaku.nastav(odznakPodMysi == null ? null : odznak.zvyrazneni(odznakPodMysi), getSoord(), meritkoIkon));

		if (wptPodMysi != null) {
			// setCursor(cursor);
			final Icon obrazek;
			if (odznakPodMysi != null) {
				// Najetí na odznak ukáže místo bubliny kešoidu obsah odznaku.
				jakoTooltip.setText(odznak.popis(odznakPodMysi));
				obrazek = odznak.bublina(odznakPodMysi, new Dimension(getWidth(), getHeight()), obnovBublinu);
			} else {
				jakoTooltip.setText(wptPodMysi.textToolTipu());
				final KesoidPlugin plugin = wptPodMysi.getKesoidPluginNeboNull();
				obrazek = plugin == null ? null : plugin.obrazekBubliny(wptPodMysi, obnovBublinu);
			}
			jakoTooltip.setIcon(obrazek);
			jakoTooltip.setOpaque(true);
			jakoTooltip.setBackground(Color.WHITE);
			jakoTooltip.setSize(jakoTooltip.getPreferredSize());

			final Point p = getSoord().transform(wptPodMysi.getWgs().toMou());
			final int podWaypointem = p.y + ODSTUP_BUBLINY_DOLU;
			p.y -= jakoTooltip.getHeight();
			if (obrazek != null) {
				if (p.y < 0) {
					p.y = podWaypointem;
				}
				p.x = Math.max(0, Math.min(p.x, getWidth() - jakoTooltip.getWidth()));
			}
			jakoTooltip.setLocation(p);
			jakoTooltip.setVisible(true);
			// System.out.println("TEXTIK ZDE: " + p);
		} else {
			jakoTooltip.setVisible(false);
			// System.out.println("TEXTIK PRYC: ");
		}
		// setToolTipText();

	}

	/** Do bubliny pod myší doplní obrázek, který se mezitím načetl. */
	private void obnovBublinu() {
		if (jakoTooltip.isVisible() && posledniBodMysi != null) {
			vyberPodMysi(posledniBodMysi);
		}
	}

	@Override
	public void mouseDragged(final MouseEvent e, final MouseGestureContext ctx) {
		// Při tažení se mapa posouvá pod kurzorem, výběr počká na další pohyb myši.
		posledniBodMysi = null;
		zrusPodMysi();
		super.mouseDragged(e, ctx);
	}

	@Override
	public void mouseWheelMoved(final MouseWheelEvent e, final MouseGestureContext ctx) {
		if (e.isControlDown() && odznak != null && getSoord().getMoumer() >= ZOOM_POPISKU) {
			final Kesoid sOdznakem = odznakVBode(e.getPoint());
			if (sOdznakem != null && odznak.kolecko(sOdznakem, e.getWheelRotation())) {
				// Ctrl+kolečko nad odznakem mění bublinu, mapa se nezoomuje.
				e.consume();
				posledniBodMysi = e.getPoint();
				vyberPodMysi(posledniBodMysi);
				return;
			}
		}
		// Zoom kolečkem: po změně výřezu se vybere kešoid pod kurzorem (onVyrezChanged).
		posledniBodMysi = new Point(e.getX(), e.getY());
		zrusPodMysi();
		super.mouseWheelMoved(e, ctx);
	}

	@Override
	public void mouseExited(final MouseEvent e, final MouseGestureContext ctx) {
		posledniBodMysi = null;
		super.mouseExited(e, ctx);
	}

	/** Zvýraznění a popisek by při posunu mapy zůstaly viset na starém místě. */
	private void zrusPodMysi() {
		if (kesoidPodMysi == null && wptPodMysi == null && !jakoTooltip.isVisible()) {
			return;
		}
		jakoTooltip.setVisible(false);
		final Kesoid stara = kesoidPodMysi;
		kesoidPodMysi = null;
		wptPodMysi = null;
		odznakPodMysi = null;
		repaintKes(stara);
		prekresli(souvisejiciPodMysi.nastav(null, souvislosti, viditelnost, getSoord(), meritkoIkon));
		prekresli(zvyrazneniOdznaku.nastav(null, getSoord(), meritkoIkon));
	}

	/** Překreslí oblast kroužků souvisejících; null nic. */
	private void prekresli(final Rectangle oblast) {
		if (oblast != null) {
			repaint(oblast);
		}
	}

	public void onEvent(final OdznakKesoiduEvent event) {
		// Do exportu se zvýraznění nekreslí, vrstva exportu ho proto ani nedrží.
		final ZvyrazneniNaMape zvyrazneni = vykreslovatOkamtiteAleDlouho ? null : event.getZvyrazneni();
		if (event.getOdznak() == odznak && isSoordInitialized() && !Objects.equals(zvyrazneni, zvyrazneniTrvale.zvyrazneni())) {
			// Změnilo se jen zvýraznění (listování okénkem fotek), překreslí se jen jeho obdélník.
			prekresli(zvyrazneniTrvale.nastav(zvyrazneni, getSoord(), meritkoIkon));
			return;
		}
		odznak = event.getOdznak();
		zvyrazneniTrvale.nastav(zvyrazneni, meritkoIkon);
		repaint();
	}

	public void onEvent(final ZobrazeniKesiEvent event) {
		zobrazeni = event.getZobrazeni();
		repaint();
	}

	public void onEvent(final ZvetseniIkonEvent event) {
		// Kroužky souvisejících mají poloměr podle starého měřítka.
		zrusPodMysi();
		meritkoIkon = event.getNasobek();
		zvyrazneniTrvale.nastav(zvyrazneniTrvale.zvyrazneni(), meritkoIkon);
		repaint();
	}

	/**
	 * Po změně výřezu by zvýraznění, popisek a kroužky souvisejících zůstaly na starém místě a nad stropem kroužků by chyběly ty, které se do výřezu dostaly. Výběr
	 * se proto zruší a vyhodnotí znovu v posledním bodě myši (i s kroužky), aby klik a pravé tlačítko zabraly i na kešoid pod stojícím kurzorem. Obdélník starých
	 * kroužků se při tom počítá už novým zobrazením; nevadí to, změna výřezu překresluje celou vrstvu.
	 */
	@Override
	protected void onVyrezChanged() {
		zrusPodMysi();
		if (posledniBodMysi != null && isVisible()) {
			vyberPodMysi(posledniBodMysi);
		}
	}

	/** Je vidět bublina nebo popisek pod myší (testy). */
	boolean jeBublinaVidet() {
		return jakoTooltip.isVisible();
	}

	/** Strana čtverečku trvalého zvýraznění v pixelech (testy). */
	int stranaTrvalehoZvyrazneni() {
		return zvyrazneniTrvale.strana();
	}

	/** Zvýraznění od odznaku pod myší a trvalé (testy). */
	ZvyrazneniNaMape[] zvyrazneni() {
		return new ZvyrazneniNaMape[] { zvyrazneniOdznaku.zvyrazneni(), zvyrazneniTrvale.zvyrazneni() };
	}

	/** Poloměr kroužků souvisejících v pixelech (testy). */
	int polomerKrouzkuSouvisejicich() {
		return souvisejiciPodMysi.polomer();
	}

	/** Kroužky souvisejících jen na obrazovce, do exportu (obrázek, KMZ, tisk) ne. */
	boolean kresliKrouzkySouvisejicich() {
		return !vykreslovatOkamtiteAleDlouho;
	}

	/** Kešoid, jehož související jsou zakroužkované (testy). */
	Kesoid getSouvisejiciPodMysi() {
		return souvisejiciPodMysi.getPodMysi();
	}

	/** Kam až od bodu sahá největší ikona sady při aktuálním zvětšení. */
	Insets insetyIkon() {
		return zvetsi(ikonBag.getSada().getBigiestIconInsets(), meritkoIkon);
	}

	static Insets zvetsi(final Insets i, final double meritko) {
		if (meritko == 1) {
			return i;
		}
		return new Insets((int) Math.ceil(i.top * meritko), (int) Math.ceil(i.left * meritko), (int) Math.ceil(i.bottom * meritko), (int) Math.ceil(i.right * meritko));
	}

	/** Jak daleko od keše myš ještě keš zasáhne. */
	int polomerCitlivosti() {
		return (int) Math.ceil(POLOMER_CITLIVOSTI * meritkoIkon);
	}

	public void onEvent(final LimityKresleniEvent event) {
		limity = event.getLimity();
		repaint();
	}

	public void onEvent(final FenotypPreferencesChangedEvent aEvent) {
		iJmenaAlel = aEvent.getJmenaNefenotypovanychAlel();
		repaintIfVse();
	}

	public void onEvent(final IkonyNactenyEvent aEvent) {
		ikonBag = aEvent.getBag();
		repaintIfVse();
	}

	public void onEvent(final KeskyNactenyEvent event) {
	}

	public void onEvent(final KeskyVyfiltrovanyEvent aEvent) {
		indexator = aEvent.getFiltrovane().getIndexator();
		viditelnost.nastav(indexator);
		souvislosti = aEvent.getVsechny() == null ? Souvislosti.ZADNE : aEvent.getVsechny().getSouvislosti();
		// Waypoint pod myší mohl z nového indexu zmizet a kroužky souvisejících by ukazovaly staré souvislosti; obojí se znovu najde při dalším pohybu myši.
		zrusPodMysi();
		repaint();
	}

	public void onEvent(final KesoidOnoffEvent event) {
		setVisible(event.isOnoff());
		if (!event.isOnoff()) {
			zrusPodMysi();
		}
	}

	public void onEvent(final PoziceSeMaMenitEvent event) {
		if (!isVisible()) {
			// Skryté kešoidy se myší nechytají, kříž by jinak přeskočil na kešoid, který není vidět.
			return;
		}
		// TODO-vylet Tato metoda by měla být na modelu, pak je otázkou s jakou citlivostí vybírat
		final int polomerCitlivosi = polomerCitlivosti();
		final Point p = getSoord().transform(event.mou);
		final Rectangle rect = new Rectangle(p.x - polomerCitlivosi, p.y - polomerCitlivosi, polomerCitlivosi * 2, polomerCitlivosi * 2);

		final Wpt wpt = indexator == null ? null
				: indexator.bound(getSoord().transforToBounding(rect)).locateNearestTopmost(event.mou.xx, event.mou.yy, Wpt.PORADI_KRESLENI).orElse(null);
		if (wpt != null && wpt.getMou().equals(event.mou)) { // je to přesně on
			int priorita = 40;
			if (wpt.isMainWpt()) {
				priorita = 50;
			}
			priorita -= wpt.getKesoid().getKesoidKind().ordinal();
			event.add(wpt, priorita);
		}
	}

	public void onEvent(final VyletChangeEvent aEvent) {
		if (aEvent.isVelkaZmena()) {
			Wpt.invalidateAllSklivec();
			repaint();
		} else {
			repaintWpt(aEvent.getKes().getMainWpt());
		}
	}

	/*
	 * (non-Javadoc)
	 *
	 * @see cz.geokuk.core.coord.JSingleSlide0#render(java.awt.Graphics)
	 */
	@Override
	public void render(final Graphics g) {
		paintComponent(g);
	}

	@Override
	protected void paintComponent(final Graphics ag) {
		final Graphics2D gg = (Graphics2D) ag;

		if (indexator == null) {
			return;
		}
		if (ikonBag == null) {
			return;
		}
		final long zacatek = System.nanoTime();
		final int pocet = indexator.count(getSoord().getBoundingRect());
		final LimityKresleni l = limity;
		final Kresleni kresleni = kresleni(zobrazeni, getSoord().getMoumer(), pocet, l, vykreslovatOkamtiteAleDlouho);
		final boolean husteTecky = kresleni == Kresleni.TECKY || kresleni == Kresleni.NAD_LIMITEM_TECEK;
		final boolean prekrocenLimit = kresleni == Kresleni.NAD_LIMITEM_IKON;
		final boolean prekrocenLimitTecek = kresleni == Kresleni.NAD_LIMITEM_TECEK;
		final String prekroceni = prekrocenLimitTecek ? "tecky " + l.getTecek() : prekrocenLimit ? "ikony " + l.getIkon() : "";
		if (!prekroceni.equals(oznamenePrekroceni)) {
			oznamenePrekroceni = prekroceni;
			final int limit = prekrocenLimitTecek ? l.getTecek() : l.getIkon();
			SwingUtilities.invokeLater(() -> kesoidModel.setPrekrocenLimitWaypointuVeVyrezu(!prekroceni.isEmpty(), prekrocenLimitTecek, limit));
		}

		final EnumMap<Wpt.EZOrder, List<Wpt>> mapa = SwingUtilities.isEventDispatchThread() ? roztridene : noveSeznamy();
		// Do exportu mapy se odznak nekreslí.
		final OdznakKesoidu o = vykreslovatOkamtiteAleDlouho ? null : odznak;
		try {
			if (husteTecky) {
				if (!prekrocenLimitTecek) {
					final int prumerTecek = prumerTecek(pocet);
					kresliTecky(gg, mapa, prumerTecek);
					if (o != null && prumerTecek >= KresleniOdznaku.NEJMENSI_TECKA) {
						kresliPrstynky(gg, o, prumerTecek);
					}
				}
				for (final List<Wpt> list : mapa.values()) {
					list.clear();
				}
			}
			// Při tečkách už jen zvýrazněná keš pod myší.
			kresli(gg, mapa, prekrocenLimit || husteTecky);
			if (o != null && kresleni == Kresleni.IKONY) {
				kresliOdznaky(gg, o);
			}
			if (kresliKrouzkySouvisejicich()) {
				souvisejiciPodMysi.kresli(gg, getSoord());
			}
			if (!vykreslovatOkamtiteAleDlouho) {
				zvyrazneniTrvale.kresli(gg, getSoord());
				zvyrazneniOdznaku.kresli(gg, getSoord());
			}
			if (MERIT && !vykreslovatOkamtiteAleDlouho) {
				log.info("Kreslení kešoidů: {}, waypointů {}, {} ms", prekrocenLimitTecek || prekrocenLimit ? "nad limitem" : husteTecky ? "tečky" : "ikony", pocet,
						(System.nanoTime() - zacatek) / 1_000_000);
			}
		} finally {
			// Nedržet waypointy po přenačtení keší.
			for (final List<Wpt> list : mapa.values()) {
				list.clear();
			}
		}
	}

	enum Kresleni {
		IKONY, TECKY, NAD_LIMITEM_IKON, NAD_LIMITEM_TECEK
	}

	/** Nad limitem se na obrazovku nekreslí nic, do souboru (render) vždy. */
	static Kresleni kresleni(final EZobrazeniKesi zobrazeni, final int moumer, final int pocet, final LimityKresleni limity, final boolean doSouboru) {
		final boolean tecky = zobrazeni == EZobrazeniKesi.TECKY || zobrazeni != EZobrazeniKesi.IKONY && (moumer < ZOOM_IKON || pocet > limity.getIkon());
		if (tecky) {
			return !doSouboru && pocet > limity.getTecek() ? Kresleni.NAD_LIMITEM_TECEK : Kresleni.TECKY;
		}
		return !doSouboru && pocet > limity.getIkon() ? Kresleni.NAD_LIMITEM_IKON : Kresleni.IKONY;
	}

	private void kresli(final Graphics2D gg, final EnumMap<Wpt.EZOrder, List<Wpt>> mapa, final boolean prekrocenLimit) {
		// Roztřídit waypointy podle pořadí vykreslování
		if (!prekrocenLimit) {
			final BoundingRect hranice = vykreslovatOkamtiteAleDlouho ? hraniceSeSpocitanymiSklivci(gg) : coVykreslovat(gg);
			indexator.bound(hranice).stream().forEach(wpt -> mapa.get(wpt.getZorder()).add(wpt));
		}

		final List<SkloAplikant> skloAplikanti = ikonBag.getSada().getSkloAplikanti();
		for (int i = 0; i < skloAplikanti.size(); i++) {
			final SkloAplikant skloAplikant = skloAplikanti.get(i);
			if (skloAplikant.aplikaceSkla == EAplikaceSkla.VSE) { // jen na skla, na kterych je vsechno
				if (!prekrocenLimit) {
					for (final List<Wpt> list : mapa.values()) {
						for (final Wpt wpt : list) {
							final Mou mou = wpt.getMou();
							paintWaypoint(gg, wpt, mou, i);
						}
					}
				}
			}
			// Vykreslení zvýrazněných
			if (kesoidPodMysi != null) {
				for (final Wpt wpt : kesoidPodMysi.getWpts()) {
					paintWaypoint(gg, wpt, null, i);
				}
			}
		}
	}

	/** Průměr podle hustoty; při posunu mapy se mění až o dva pixely, aby tečky neskákaly. */
	private int prumerTecek(final int pocet) {
		final int d = Tecky.prumer(pocet, getSoord().getDim());
		final int moumer = getSoord().getMoumer();
		if (moumer != moumerPrumeru || Math.abs(d - prumer) >= 2) {
			moumerPrumeru = moumer;
			prumer = d;
		}
		return prumer;
	}

	/** Nalezené dospod, neaktivní pod aktivní, fotky navrch; seznamy podle z-orderu se tu jen půjčí. */
	private void kresliTecky(final Graphics2D gg, final EnumMap<Wpt.EZOrder, List<Wpt>> mapa, final int prumer) {
		final List<Wpt> nalezene = mapa.get(Wpt.EZOrder.OTHER);
		final List<Wpt> neaktivni = mapa.get(Wpt.EZOrder.KESWPT);
		final List<Wpt> ostatni = mapa.get(Wpt.EZOrder.FINAL);
		final List<Wpt> fotky = mapa.get(Wpt.EZOrder.FIRST);
		indexator.bound(oblastKresleni(gg, Tecky.MAX_PRUMER)).stream().forEach(wpt -> {
			if (!wpt.isMainWpt()) {
				return;
			}
			final Kesoid kesoid = wpt.getKesoid();
			if (Tecky.jeFotka(kesoid)) {
				fotky.add(wpt);
			} else if (kesoid.getVztah() == EKesVztah.FOUND) {
				nalezene.add(wpt);
			} else if (Tecky.neaktivni(kesoid)) {
				neaktivni.add(wpt);
			} else {
				ostatni.add(wpt);
			}
		});
		final Coord soord = getSoord();
		final Point bod = new Point();
		for (final List<Wpt> list : Arrays.asList(nalezene, neaktivni, ostatni, fotky)) {
			for (final Wpt wpt : list) {
				tecky.kresli(gg, wpt, soord.transform(wpt.getMou(), bod), prumer);
			}
		}
	}

	private static EnumMap<Wpt.EZOrder, List<Wpt>> noveSeznamy() {
		final EnumMap<Wpt.EZOrder, List<Wpt>> mapa = new EnumMap<>(Wpt.EZOrder.class);
		for (final Wpt.EZOrder zorder : Wpt.EZOrder.values()) {
			mapa.put(zorder, new ArrayList<Wpt>());
		}
		return mapa;
	}

	private Genotyp computeGenotyp(final Wpt wpt) {
		Genotyp g = wpt.getGenotyp();
		final Genom genom = g.getGenom();
		switch (vyletModel.get(wpt.getKesoid())) {
		case ANO:
			g = g.with(genom.ALELA_lovime);
			break;
		case NE:
			g = g.with(genom.ALELA_ignoru);
			break;
		case NEVIM:
			break;
		}
		g = g.with(cestyModel.isOnVylet(wpt) ? genom.ALELA_nacestejsou : genom.ALELA_mimocesticu);

		if (wpt == wptPodMysi) {
			g = g.with(genom.ALELA_mouseon);
		}
		if (wpt.getKesoid() == kesoidPodMysi) {
			g = g.with(genom.ALELA_mousean);
		}
		g = g.without(fenotypoveZakazaneAlely);
		return g;
	}

	void computeSklivec(final Wpt wpt) {
		spocitejSklivec(wpt);
	}

	/** Spočítá a uloží sklivec waypointu; null, když sada ikon ještě není načtená (sklivce se pak spočítají po jejím načtení). */
	private Sklivec spocitejSklivec(final Wpt wpt) {
		final IkonBag bag = ikonBag;
		if (bag == null) {
			return null;
		}
		final Sklivec sklivec = bag.getSada().getSklivec(computeGenotyp(wpt));
		final Color barva = wpt.getKesoid().getBarvaSkupiny();
		final Sklivec vysledek = barva == null ? sklivec : sklivec.obarveny(barva);
		wpt.setSklivec(vysledek);
		return vysledek;
	}

	/**
	 * Oblast pro export: okraje ikon sada zná jen u už spočítaných sklivců, export proto sklivce v oblasti spočítá předem a oblast zvětšuje, dokud okraje rostou. Jinak by
	 * chyběly ikony kešoidů těsně za okrajem, které do obrázku zasahují.
	 */
	private BoundingRect hraniceSeSpocitanymiSklivci(final Graphics gg) {
		for (;;) {
			final Insets pred = insetyIkon();
			final BoundingRect hranice = coVykreslovat(gg);
			indexator.bound(hranice).stream().forEach(wpt -> {
				if (wpt.getSklivec() == null) {
					spocitejSklivec(wpt);
				}
			});
			if (insetyIkon().equals(pred)) {
				return hranice;
			}
		}
	}

	private BoundingRect coVykreslovat(final Graphics gg) {
		final Insets bii = insetyIkon();
		Rectangle rect = gg.getClipBounds();
		if (vykreslovatOkamtiteAleDlouho) {
			log.debug("Omezení: {}", rect);
		}
		if (rect == null) {
			rect = new Rectangle(getSize());
		}
		// klipovanci.add(rect);
		// to right a bottom je v poradku, protoze zvetsujeme obdelnik,
		// abychom chytli vsechy kese, ktere k nam mohou zapadnout
		final Rectangle rect2 = new Rectangle(rect.x - bii.right, rect.y - bii.bottom, rect.width + bii.left + bii.right, rect.height + bii.top + bii.bottom);
		final BoundingRect br = getSoord().transforToBounding(rect2);
		return br;
	}

	private void initPopupMenuItems(final JPopupMenu p, final Wpt mysNadWpt) {
		// TODO : these should be based on the waypoint type
		// Přidat zhasínače
		final JMenu zhasinace = new JMenu("Zhasni");
		p.add(zhasinace);
		final Genotyp genotyp = mysNadWpt.getGenotyp();
		for (final Alela alela : genotyp.getAlely()) {
			if (alela.getGen().isVypsatelnyVeZhasinaci() && !alela.isVychozi()) {
				zhasinace.add(factory.init(new ZhasniKeseUrciteAlelyAction(alela)));
			}
		}

		///
		final Kesoid kesoid = mysNadWpt.getKesoid();
		p.add(factory.init(new ZoomKesAction(kesoid)));
		final JMenuItem item = new JMenuItem(factory.init(new CenterWaypointAction(mysNadWpt)));
		item.setText("Centruj");
		// TODO Dát ikonu středování
		item.setIcon(null);
		p.add(item);
		if (kesoid.getUrlShow() != null) {
			p.add(factory.init(new ZobrazNaGcComAction(kesoid)));
		}
		if (kesoid.getUrlPrint() != null) {
			p.add(factory.init(new TiskniNaGcComAction(kesoid)));
		}
		if (kesoid.getUrlShow() != null) {
			p.add(factory.init(new UrlToClipboardForGeogetAction(kesoid)));
		}
		if (kesoid.getUrlPrint() != null) {
			p.add(factory.init(new UrlToListingForGeogetAction(kesoid)));
		}
		final File kesoidSourceFile = kesoid.getSourceFile();
		if (kesoidSourceFile != null) {
			p.add(factory.init(new OpenFileAction(kesoidSourceFile)));
		}
		if (kesoid.getIdentifier() != null) {
			p.add(factory.init(new KesoidCodeToClipboard(kesoid)));
		}
		final JMenu prejdiNa = MenuSouvisejicich.vytvor(kesoid, souvislosti, ikonBag, viditelnost, this::prejdiNa);
		if (prejdiNa != null) {
			p.add(prejdiNa);
		}
		p.addSeparator();
		p.add(factory.init(new PridatDoCestyAction(mysNadWpt)));
		p.add(factory.init(new OdebratZCestyAction(mysNadWpt)));
		p.addSeparator();
		p.add(factory.init(new VyletAnoAction(kesoid)));
		p.add(factory.init(new VyletNeAction(kesoid)));
		p.add(factory.init(new VyletNevimAction(kesoid)));
		p.addSeparator();
		for (final Wpt wpt : kesoid.getWpts()) {
			p.add(factory.init(new CenterWaypointAction(wpt)));
		}
	}

	/** Vystředí mapu na související kešoid, detail ho ukáže; skrytý filtrem na mapě ikonu nemá. */
	private void prejdiNa(final Kesoid k) {
		if (poziceModel == null || vyrezModel == null || k.getMainWpt() == null) {
			return;
		}
		poziceModel.setPoziceNaObjekt(k.getMainWpt());
		vyrezModel.vystredovatNaPozici();
	}

	/** Odznaky nalezených kešoidů s počtem nad ikonami, i těch, jejichž ikona je těsně mimo oblast kreslení. */
	private void kresliOdznaky(final Graphics2D gg, final OdznakKesoidu o) {
		final Point bod = new Point();
		final Coord soord = getSoord();
		indexator.bound(oblastKresleni(gg, KresleniOdznaku.presah(meritkoIkon))).stream().forEach(wpt -> {
			final int n = pocetNaOdznaku(o, wpt);
			if (n > 0) {
				KresleniOdznaku.kresli(gg, soord.transform(wpt.getMou(), bod), n, meritkoIkon);
			}
		});
	}

	private void kresliPrstynky(final Graphics2D gg, final OdznakKesoidu o, final int prumer) {
		final Point bod = new Point();
		final Coord soord = getSoord();
		indexator.bound(oblastKresleni(gg, Tecky.MAX_PRUMER)).stream().forEach(wpt -> {
			if (pocetNaOdznaku(o, wpt) > 0) {
				KresleniOdznaku.prstynek(gg, soord.transform(wpt.getMou(), bod), prumer * 2 / 3);
			}
		});
	}

	/** Odznak mají jen hlavní waypointy nalezených kešoidů. */
	private static int pocetNaOdznaku(final OdznakKesoidu o, final Wpt wpt) {
		return wpt.isMainWpt() && wpt.getKesoid().isNalezeny() ? o.pocet(wpt.getKesoid()) : 0;
	}

	/** Kešoid, na jehož odznaku je bod; null, když tam odznak není nebo se odznaky nekreslí (tečky, nad limitem). */
	Kesoid odznakVBode(final Point p) {
		final OdznakKesoidu o = odznak;
		if (o == null || indexator == null || vykreslovatOkamtiteAleDlouho) {
			return null;
		}
		final Coord soord = getSoord();
		if (kresleni(zobrazeni, soord.getMoumer(), indexator.count(soord.getBoundingRect()), limity, false) != Kresleni.IKONY) {
			return null;
		}
		// Odznak je vpravo dole od středu ikony, střed tedy leží vlevo nahoře od bodu.
		final int presah = KresleniOdznaku.presah(meritkoIkon);
		final Rectangle okoli = new Rectangle(p.x - presah, p.y - presah, presah + 1, presah + 1);
		final Point stred = new Point();
		return indexator.bound(soord.transforToBounding(okoli)).stream().filter(wpt -> {
			final int n = pocetNaOdznaku(o, wpt);
			return n > 0 && KresleniOdznaku.obdelnik(soord.transform(wpt.getMou(), stred), n, meritkoIkon).contains(p);
		}).map(Wpt::getKesoid).reduce((spodni, horni) -> horni).orElse(null);
	}

	private Wpt najdiWptVBlizkosti(final Point p) {
		// System.out.println("POSUNOVACKA TO ASI BUDE: " + e);
		final int polomerCitlivosi = polomerCitlivosti();
		final Rectangle rect = new Rectangle(p.x - polomerCitlivosi, p.y - polomerCitlivosi, polomerCitlivosi * 2, polomerCitlivosi * 2);
		if (indexator == null) {
			return null;
		}
		final Mou mou = getSoord().transform(p);
		return indexator.bound(getSoord().transforToBounding(rect)).locateNearestTopmost(mou.xx, mou.yy, Wpt.PORADI_KRESLENI).orElse(null);
	}

	/**
	 * @param g
	 * @param wpt
	 * @param mou
	 * @param i
	 */
	private void paintWaypoint(Graphics2D g, final Wpt wpt, Mou mou, final int i) {
		if (mou == null) {
			mou = wpt.getMou(); // z vykonnostnich duvodu se to vetsinou predava
		}
		Sklivec sklivec = wpt.getSklivec();

		// sklivec = null; // pro ucely testovani vzdfy vykreslujeme

		if (sklivec == null) { // nemame sklivce
			if (vykreslovatOkamtiteAleDlouho) {
				// Spočítaný sklivec se kreslí přímo; ve waypointu ho mezitím může přepsat výpočet pro obrazovku na jiném vlákně.
				sklivec = spocitejSklivec(wpt);
			} else {
				zaplanujNaplneniSklivce(wpt, mou);
				sklivec = wpt.getSklivec(); // kdyby se náhodou už zaplnilo
			}
			if (sklivec == null) {
				return;
			}
		}
		// Waypointů se může zobraztoat hodně, tak raději nekonvertujeme z Wgs
		final Point p = getSoord().transform(mou);

		final Imagant imagant = sklivec.imaganti.get(i);
		if (imagant == null) {
			return; // neni co vykreslovat
		}

		final double meritko = meritkoIkon;
		if (meritko == 1) {
			final int x = p.x + imagant.getXpos();
			final int y = p.y + imagant.getYpos();
			g.drawImage(imagant.getImage(), x, y, null);
		} else {
			final Imagant zvetseny = imagant.zvetseny(meritko);
			g.drawImage(zvetseny.getImage(), p.x + zvetseny.getXpos(), p.y + zvetseny.getYpos(), null);
		}
	}

	/**
	 *
	 */
	private void registerEvents() {
	}

	private void repaintIfVse() {
		if (iJmenaAlel == null) {
			return;
		}
		if (ikonBag == null) {
			return;
		}
		fenotypoveZakazaneAlely = ikonBag.getGenom().searchAlelasByQualNames(iJmenaAlel);
		Wpt.invalidateAllSklivec();
		repaint();
	}

	private void repaintKes(final Kesoid kes) {
		if (kes == null) {
			return;
		}
		for (final Wpt wpt : kes.getWpts()) {
			repaintWpt(wpt);
		}
	}

	private void repaintWpt(final Wpt wpt) {
		wpt.invalidate();

		if (naplanovane.add(wpt)) {
			frontaWaypointu.add(new WptPaintRequest(wpt, null));
		}
	}

	void zaplanujNaplneniSklivce(final Wpt wpt, final Mou mou) {

		if (naplanovane.add(wpt)) {
			frontaWaypointu.add(new WptPaintRequest(wpt, mou));
		}
		pocitVelikostFrontyWaypointu.set(frontaWaypointu.size());
		// spocitejSklivece(wpt);
	}

}
