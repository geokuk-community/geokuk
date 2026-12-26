package cz.geokuk.plugins.kesoid.detail;

import java.awt.*;
import java.awt.event.HierarchyBoundsAdapter;
import java.awt.event.HierarchyEvent;
import java.util.Map;

import javax.swing.*;

import cz.geokuk.core.coord.PoziceChangedEvent;
import cz.geokuk.core.coord.PoziceModel;
import cz.geokuk.core.coord.VyrezModel;
import cz.geokuk.core.program.Akce;
import cz.geokuk.framework.AfterInjectInit;
import cz.geokuk.img.ImageLoader;
import cz.geokuk.plugins.kesoid.*;
import cz.geokuk.plugins.kesoid.data.EKesoidKind;
import cz.geokuk.plugins.kesoid.kind.KesoidPlugin;
import cz.geokuk.plugins.kesoid.kind.KesoidPluginManager;
import cz.geokuk.plugins.kesoid.mapicon.IkonBag;
import cz.geokuk.plugins.kesoid.mvc.IkonyNactenyEvent;
import cz.geokuk.plugins.kesoid.mvc.KeskyNactenyEvent;
import cz.geokuk.plugins.kesoid.mvc.KeskyVyfiltrovanyEvent;
import cz.geokuk.plugins.kesoid.mvc.ZobrazNaGcComAction;
import cz.geokuk.plugins.refbody.DomaciSouradniceSeZmenilyEvent;
import cz.geokuk.plugins.refbody.RefbodyModel;
import cz.geokuk.util.gui.JRolovaciRoh;
import cz.geokuk.util.gui.JSmallPictureButton;
import cz.geokuk.util.gui.JZkracenyLabel;
import cz.geokuk.util.gui.ZalomeniTextu;
import cz.geokuk.util.lang.FString;

/**
 * Detailní informace o vybrané keši.
 * <p>
 * Karta se vejde do šířky rohu mapy ({@link JRolovaciRoh#nejvetsiSirkaObsahu()}): název, oddíl Souvisí a karty pluginů se do ní zalomí, autor se zkrátí výpustkou
 * s celým jménem v tooltipu. Co se zalomit ani zkrátit nedá, je zarovnané vlevo a ořízne se vpravo. Při změně velikosti mapy se karta znovu naplní podle nové
 * šířky.
 *
 * @author Spikodrob
 *
 */
public class JKesoidDetailContainer extends JPanel implements AfterInjectInit {

	/**
	 *
	 */
	private static final long serialVersionUID = -3323887260932949747L;

	/** Dlouhý název se zalomí nejvýš na tolik řádků. */
	static final int RADKU_NAZVU = 3;
	/** Mezera vpravo za názvem. */
	private static final int MEZERA_ZA_NAZVEM = 10;
	/** Okraj karty, jako dřív mezera FlowLayoutu. */
	private static final int OKRAJ = 5;

	//private Kesoid kesoid;

	private JLabel jKesoidCode;
	private JLabel jKesoidNazev;
	private JLabel jKesoidSym;

	private JLabel jWptName;
	private JLabel jWptNazev;
	private JLabel jWptSym;

	private JLabel jElevation;

	private JLabel jType;
	private JZkracenyLabel jAuthor;
	private JLabel jHiddenTime;
	private JLabel jVztah;

	private JLabel jVzdalenost;
	private JLabel jAzimut;

	private JSmallPictureButton jOtevriUrl;
	private JSmallPictureButton vyletAnoButton;
	private JSmallPictureButton vyletNeButton;
	private JSmallPictureButton vyletNevimButton;

	private Map<KesoidPlugin, JKesoidDetail0> jDetailyKesoidu;

	private IkonBag ikonBag;

	private Wpt wpt;

	private JLabel jRucnePridany;

	private Akce akce;

	private RefbodyModel refbodyModel;


	private KesoidPluginManager kesoidPluginManager;

	private DoplnekDetailuKese doplnek;
	private final JLabel jDoplnek = new JLabel();
	private PanelDetailuKese panel;
	/** Místo pro panel jiného modulu na konci karty. */
	private final Box slotPanelu = Box.createVerticalBox();

	private PoziceModel poziceModel;
	private VyrezModel vyrezModel;
	/** Souvislosti plného bagu a viditelnost podle filtru, obojí z téhož {@link KeskyVyfiltrovanyEvent}. */
	private Souvislosti souvislosti = Souvislosti.ZADNE;
	private final ViditelnostFiltrem viditelnost = new ViditelnostFiltrem();
	private final JSouvisi jSouvisi = new JSouvisi(this::prejdiNa);
	/** Šířka obsahu, podle které je karta naplněná. */
	private int nejvetsiSirka = Integer.MAX_VALUE;

	{
		jDoplnek.setVisible(false);
		// Obsah na celou šířku karty; FlowLayout by širší obsah vystředil a ořízl z obou stran.
		setLayout(new BorderLayout());
		setBorder(BorderFactory.createEmptyBorder(OKRAJ, OKRAJ, OKRAJ, OKRAJ));
		addHierarchyBoundsListener(new HierarchyBoundsAdapter() {
			@Override
			public void ancestorResized(final HierarchyEvent e) {
				prenaplnPodleSirky();
			}
		});
	}

	static String formatuj(final String s, final EKesStatus status) {
		return FormatKesoidu.formatuj(s, status);
	}

	private static Icon vztah(final EKesVztah vztah) {
		switch (vztah) {
		case FOUND:
			return ImageLoader.seekResIcon("kesvztah/found.gif");
		case OWN:
			return ImageLoader.seekResIcon("kesvztah/own.png");
		case NORMAL:
			return null;
		case NOT:
			return null;
		default:
			return null;
		}
	}

	/*
	 * (non-Javadoc)
	 *
	 * @see cz.geokuk.program.AfterInjectInit#initAfterInject()
	 */
	@Override
	public void initAfterInject() {
		initComponents();
	}

	public void inject(final KesoidPluginManager kesoidPluginManager) {
		this.kesoidPluginManager = kesoidPluginManager;
	}

	public void inject(final Akce akce) {
		this.akce = akce;
	}

	public void inject(final RefbodyModel refbodyModel) {
		this.refbodyModel = refbodyModel;
	}

	public void inject(final PoziceModel poziceModel) {
		this.poziceModel = poziceModel;
	}

	public void inject(final VyrezModel vyrezModel) {
		this.vyrezModel = vyrezModel;
	}

	/**
	 * Souvislosti z plného bagu a index filtrovaného bagu se mění najednou: z {@link KeskyNactenyEvent} by mezi novým bagem a doběhnutím filtru byly nové souvislosti
	 * proti starému indexu a všechno by vypadalo jako skryté filtrem. Do doběhnutí filtru ukazuje oddíl stav podle starého bagu, stejně jako mapa.
	 */
	public void onEvent(final KeskyVyfiltrovanyEvent event) {
		souvislosti = event.getVsechny() == null ? Souvislosti.ZADNE : event.getVsechny().getSouvislosti();
		viditelnost.nastav(event.getFiltrovane() == null ? null : event.getFiltrovane().getIndexator());
		if (wpt != null) {
			naplnSouvisi();
		}
	}

	public void onEvent(final DomaciSouradniceSeZmenilyEvent aEvent) {
		if (isVisible() && wpt != null) {
			napln();
		}
	}

	public void onEvent(final DoplnekDetailuEvent event) {
		doplnek = event.getDoplnek();
		if (wpt != null) {
			naplnDoplnek();
		}
	}

	public void onEvent(final PanelDetailuEvent event) {
		slotPanelu.removeAll();
		panel = event.getPanel();
		if (panel != null) {
			slotPanelu.add(panel.komponenta());
			if (wpt != null) {
				panel.napln(wpt, nejvetsiSirka);
			}
		}
		slotPanelu.revalidate();
	}

	public void onEvent(final IkonyNactenyEvent event) {
		ikonBag = event.getBag();

	}

	public void onEvent(final PoziceChangedEvent aEvent) {
		final Wpt w = aEvent.poziceq.isNoPosition() ? null : aEvent.poziceq.getWpt();
		if (w == null) {
			setVisible(false);
		} else {
			ukaz(w);
		}
	}

	/** Naplní kartu waypointem vybraným na mapě a ukáže ji. */
	void ukaz(final Wpt w) {
		final boolean jinyWpt = w != wpt;
		if (wpt == null || w.getKesoidPlugin() != wpt.getKesoidPlugin()) {
			if (wpt != null) {
				jDetailyKesoidu.get(wpt.getKesoidPlugin()).setVisible(false);
			}
			wpt = w;
			jDetailyKesoidu.get(wpt.getKesoidPlugin()).setVisible(true);
		} else {
			wpt = w;
		}
		nejvetsiSirka = spoctiNejvetsiSirku();
		naplnDetailPluginu();

		final Kesoid kesoid = wpt.getKesoid();
		if (kesoid.getUrlShow() != null) {
			jOtevriUrl.setAction(new ZobrazNaGcComAction(kesoid));
			jOtevriUrl.setVisible(true);
		} else {
			jOtevriUrl.setVisible(false);
		}
		jOtevriUrl.setText(null);
		napln();
		// boolean mameHint = kes.getHint() != null && ! kes.getHint().trim().isEmpty();
		// zobrazHint.setEnabled(mameHint);
		setVisible(true);
		if (jinyWpt) {
			// Karta v posuvném obalu začíná u nového waypointu nahoře.
			scrollRectToVisible(new Rectangle(0, 0, 1, 1));
		}
	}

	/** Šířka obsahu karty v rohu mapy; bez rohu (testy, před prvním rozvržením) neomezená. */
	private int spoctiNejvetsiSirku() {
		final JRolovaciRoh roh = (JRolovaciRoh) SwingUtilities.getAncestorOfClass(JRolovaciRoh.class, this);
		final int sirka = roh == null ? Integer.MAX_VALUE : roh.nejvetsiSirkaObsahu();
		if (sirka == Integer.MAX_VALUE) {
			return sirka;
		}
		final Insets in = getInsets();
		return Math.max(0, sirka - in.left - in.right);
	}

	/** Po změně velikosti mapy, která změní šířku rohu, naplní kartu znovu, aby se texty zalomily podle nové šířky. */
	private void prenaplnPodleSirky() {
		final int sirka = spoctiNejvetsiSirku();
		if (sirka == nejvetsiSirka) {
			return;
		}
		nejvetsiSirka = sirka;
		if (wpt != null && jDetailyKesoidu != null && isVisible()) {
			naplnDetailPluginu();
			napln();
			revalidate();
			repaint();
		}
	}

	private void naplnDetailPluginu() {
		final JKesoidDetail0 detail = jDetailyKesoidu.get(wpt.getKesoidPlugin());
		detail.setNejvetsiSirka(nejvetsiSirka);
		detail.napln(wpt);
	}

	/** Šířka obsahu, podle které je karta naplněná (testy). */
	int getNejvetsiSirka() {
		return nejvetsiSirka;
	}

	/** Název kešoidu zalomený do šířky karty; text, který se vejde, beze změny. */
	static String zalomenyNazev(final String html, final FontMetrics fm, final int sirka) {
		return sirka == Integer.MAX_VALUE ? html : ZalomeniTextu.zalomHtml(html, fm, sirka - MEZERA_ZA_NAZVEM, RADKU_NAZVU);
	}

	protected void napln() {
		final Kesoid kesoid = wpt.getKesoid();
		jKesoidCode.setText(FString.text(kesoid.getKesoidKind() == EKesoidKind.CGP ? wpt.getName() : kesoid.getIdentifier()));
		final String nazev = formatuj(kesoid.getNazev(), kesoid.getStatus());
		final String zalomeny = zalomenyNazev(nazev, jKesoidNazev.getFontMetrics(jKesoidNazev.getFont()), nejvetsiSirka);
		jKesoidNazev.setText(zalomeny);
		// Celý název v tooltipu, když se zalomil (a třeba i zkrátil výpustkou).
		jKesoidNazev.setToolTipText(zalomeny.equals(nazev) ? null : nazev);
		jKesoidSym.setText(FString.text(kesoid.getFirstWpt().getSym()));

		jWptName.setText(FString.text(wpt.getName()));
		jWptNazev.setText(formatuj(wpt.getNazev(), kesoid.getStatus()));
		jWptSym.setText(FString.text(wpt.getSym()));
		jRucnePridany.setText(wpt.isRucnePridany() ? "+" : "*");
		jRucnePridany.setToolTipText(wpt.isRucnePridany() ? "Waypoint byl ručně přidán v Geogetu nebo podobném programu." : "Waypoint byl obsažen v PQ");
		final int elevation = wpt.getElevation();
		jElevation.setText(elevation == 0 ? null : elevation + " m n. m.");
		jAuthor.setPlnyText(FString.text(kesoid.getAuthor()));
		jHiddenTime.setText(JKesoidDetail0.formatujDatum(kesoid.getHidden()));
		jVztah.setIcon(vztah(kesoid.getVztah()));
		if (ikonBag != null) {
			jType.setIcon(ikonBag.seekIkon(kesoid.getMainWpt().getGenotyp()));
		}
		jAzimut.setIcon(azimut(kesoid.getMainWpt()));
		jVzdalenost.setText(vzdalenost(kesoid.getMainWpt()));
		naplnDoplnek();
		naplnSouvisi();
		if (panel != null) {
			panel.napln(wpt, nejvetsiSirka);
		}

		// jNoFirstWpt.setVisible(wpt != kesoid.getFirstWpt());
		// kesoid.getKesoidKind().getDetail().setVisible(true);

	}

	/** Ukáže řádek doplňku k waypointu bez zbytku detailu (testy). */
	void ukazDoplnek(final Wpt w) {
		wpt = w;
		naplnDoplnek();
	}

	/** Řádek doplňku (testy). */
	JLabel radekDoplnku() {
		return jDoplnek;
	}

	/** Místo pro panel jiného modulu (testy). */
	Box slotPanelu() {
		return slotPanelu;
	}

	/** Ukáže oddíl Souvisí k waypointu bez zbytku detailu (testy). */
	void ukazSouvisi(final Wpt w) {
		wpt = w;
		naplnSouvisi();
	}

	/** Oddíl Souvisí (testy). */
	JSouvisi oddilSouvisi() {
		return jSouvisi;
	}

	/**
	 * Po přenačtení drží detail starý objekt kešoidu, index souvislostí je podle identity: oddíl proto ukáže souvislosti nástupce se stejným identifikátorem a třídou.
	 * Ostatní řádky detailu zůstávají ze starého objektu do dalšího výběru.
	 */
	private void naplnSouvisi() {
		final Kesoid stary = wpt.getKesoid();
		jSouvisi.setNejvetsiSirka(nejvetsiSirka);
		jSouvisi.napln(souvislosti.nastupce(stary), souvislosti, ikonBag, viditelnost);
	}

	/** Vystředí mapu na související kešoid a ukáže jeho detail. */
	private void prejdiNa(final Kesoid k) {
		if (poziceModel == null || vyrezModel == null || k.getMainWpt() == null) {
			return;
		}
		poziceModel.setPoziceNaObjekt(k.getMainWpt());
		vyrezModel.vystredovatNaPozici();
	}

	private void naplnDoplnek() {
		final String text = doplnek == null ? null : doplnek.radek(wpt);
		jDoplnek.setText(text);
		jDoplnek.setVisible(text != null);
	}

	private Icon azimut(final Wpt wpt) {
		return Ikonizer.findSmerIcon(refbodyModel.getHc().azimut(wpt.getWgs()));
	}

	private void initComponents() {
		jKesoidCode = new JCitelnyPopisek(Color.RED);
		jKesoidNazev = new JLabel();
		jKesoidSym = new JLabel();

		jWptName = new JLabel();
		jWptNazev = new JLabel();
		jWptSym = new JLabel();

		jType = new JLabel();
		// Dlouhé jméno autora se zkrátí výpustkou, celé je v tooltipu.
		jAuthor = new JZkracenyLabel(Integer.MAX_VALUE);
		jHiddenTime = new JLabel();
		jVztah = new JLabel();

		jVzdalenost = new JLabel();
		jAzimut = new JLabel();
		jElevation = new JLabel();
		jElevation.setToolTipText("Nadmořská výška");

		jRucnePridany = new JLabel();

		jOtevriUrl = new JSmallPictureButton();

		vyletAnoButton = new JSmallPictureButton(ImageLoader.seekResIcon("x16/vylet/vyletAno.png"));
		vyletAnoButton.setAction(akce.vyletAnoAction);
		vyletAnoButton.setText(null);
		// Mnemonika patří jen položkám menu, na tlačítku by kolidovala s menu hlavního okna.
		vyletAnoButton.setMnemonic(0);
		// vyletAnoButton.setPreferredSize(new Dimension(30,10));
		vyletNeButton = new JSmallPictureButton(ImageLoader.seekResIcon("x16/vylet/vyletNe.png"));
		vyletNeButton.setAction(akce.vyletNeAction);
		vyletNeButton.setText(null);
		vyletNeButton.setMnemonic(0);
		vyletNevimButton = new JSmallPictureButton(ImageLoader.seekResIcon("x16/vylet/vyletNevim.png"));
		vyletNevimButton.setAction(akce.vyletNevimAction);
		vyletNevimButton.setText(null);
		vyletNevimButton.setMnemonic(0);

		jKesoidNazev.setFont(jKesoidNazev.getFont().deriveFont(Font.BOLD));
		jKesoidSym.setFont(jKesoidSym.getFont().deriveFont(Font.ITALIC));
		final Box hlav = Box.createVerticalBox();
		add(hlav);

		{
			final Box box1 = Box.createHorizontalBox();
			box1.add(jKesoidNazev);
			box1.add(Box.createHorizontalStrut(10));
			hlav.add(box1);
		}

		{

			final Box box2a = Box.createVerticalBox();
			jVzdalenost.setAlignmentX(CENTER_ALIGNMENT);
			jAzimut.setAlignmentX(CENTER_ALIGNMENT);
			box2a.add(jVzdalenost);
			box2a.add(jAzimut);

			final Box box2b = Box.createVerticalBox();
			jKesoidSym.setAlignmentX(RIGHT_ALIGNMENT);
			jKesoidCode.setAlignmentX(RIGHT_ALIGNMENT);
			box2b.add(jKesoidCode);
			box2b.add(jKesoidSym);

			final Box box2 = Box.createHorizontalBox();
			box2.add(jType);
			box2.add(Box.createHorizontalStrut(5));
			box2.add(jVztah);
			box2.add(box2a);
			box2.add(Box.createGlue());
			box2.add(jElevation);
			box2.add(Box.createGlue());
			box2.add(box2b);
			box2.add(Box.createHorizontalStrut(10));
			hlav.add(box2);
		}

		final Box box9 = Box.createHorizontalBox();
		box9.add(Box.createGlue());
		box9.add(vyletAnoButton);
		box9.add(vyletNeButton);
		box9.add(vyletNevimButton);
		box9.add(Box.createHorizontalStrut(10));
		box9.add(jOtevriUrl);

		{
			final Box box8a = Box.createVerticalBox();
			jHiddenTime.setAlignmentX(LEFT_ALIGNMENT);
			jAuthor.setAlignmentX(LEFT_ALIGNMENT);
			box8a.add(jHiddenTime);
			box8a.add(jAuthor);

			final Box box8 = Box.createHorizontalBox();
			box8.add(box8a);
			box8.add(Box.createGlue());
			box8.add(box9);
			hlav.add(box8);
		}

		{
			final Box box10 = Box.createHorizontalBox();
			box10.add(jDoplnek);
			box10.add(Box.createGlue());
			hlav.add(box10);
		}
		hlav.add(jSouvisi);

		jDetailyKesoidu = kesoidPluginManager.createKesoidDetails();
		jDetailyKesoidu.values().stream().forEach(detail -> {
			detail.setVisible(false);
			hlav.add(detail);
		});
		hlav.add(slotPanelu);
	}

	private String vzdalenost(final Wpt wpt) {
		return refbodyModel.getHc().vzdalenostStr(wpt.getWgs());
	}

}
