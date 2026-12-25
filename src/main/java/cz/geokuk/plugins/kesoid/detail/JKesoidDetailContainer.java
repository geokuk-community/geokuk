package cz.geokuk.plugins.kesoid.detail;

import java.awt.Color;
import java.awt.Font;
import java.awt.Rectangle;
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
import cz.geokuk.util.gui.JSmallPictureButton;
import cz.geokuk.util.lang.FString;

/**
 * Detailní informace o vybrané keši.
 *
 * @author Spikodrob
 *
 */
public class JKesoidDetailContainer extends JPanel implements AfterInjectInit {

	/**
	 *
	 */
	private static final long serialVersionUID = -3323887260932949747L;

	//private Kesoid kesoid;

	private JLabel jKesoidCode;
	private JLabel jKesoidNazev;
	private JLabel jKesoidSym;

	private JLabel jWptName;
	private JLabel jWptNazev;
	private JLabel jWptSym;

	private JLabel jElevation;

	private JLabel jType;
	private JLabel jAuthor;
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

	private PoziceModel poziceModel;
	private VyrezModel vyrezModel;
	/** Souvislosti plného bagu a viditelnost podle filtru, obojí z téhož {@link KeskyVyfiltrovanyEvent}. */
	private Souvislosti souvislosti = Souvislosti.ZADNE;
	private final ViditelnostFiltrem viditelnost = new ViditelnostFiltrem();
	private final JSouvisi jSouvisi = new JSouvisi(this::prejdiNa);

	{
		jDoplnek.setVisible(false);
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

	public void onEvent(final IkonyNactenyEvent event) {
		ikonBag = event.getBag();

	}

	public void onEvent(final PoziceChangedEvent aEvent) {
		if (aEvent.poziceq.isNoPosition()) {
			setVisible(false);
		} else {
			final Wpt w = aEvent.poziceq.getWpt();
			if (w == null) {
				setVisible(false);
			} else {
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
				jDetailyKesoidu.get(wpt.getKesoidPlugin()).napln(wpt);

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
		}
	}

	protected void napln() {
		final Kesoid kesoid = wpt.getKesoid();
		jKesoidCode.setText(FString.text(kesoid.getKesoidKind() == EKesoidKind.CGP ? wpt.getName() : kesoid.getIdentifier()));
		jKesoidNazev.setText(formatuj(kesoid.getNazev(), kesoid.getStatus()));
		jKesoidSym.setText(FString.text(kesoid.getFirstWpt().getSym()));

		jWptName.setText(FString.text(wpt.getName()));
		jWptNazev.setText(formatuj(wpt.getNazev(), kesoid.getStatus()));
		jWptSym.setText(FString.text(wpt.getSym()));
		jRucnePridany.setText(wpt.isRucnePridany() ? "+" : "*");
		jRucnePridany.setToolTipText(wpt.isRucnePridany() ? "Waypoint byl ručně přidán v Geogetu nebo podobném programu." : "Waypoint byl obsažen v PQ");
		final int elevation = wpt.getElevation();
		jElevation.setText(elevation == 0 ? null : elevation + " m n. m.");
		jAuthor.setText(FString.text(kesoid.getAuthor()));
		jHiddenTime.setText(JKesoidDetail0.formatujDatum(kesoid.getHidden()));
		jVztah.setIcon(vztah(kesoid.getVztah()));
		if (ikonBag != null) {
			jType.setIcon(ikonBag.seekIkon(kesoid.getMainWpt().getGenotyp()));
		}
		jAzimut.setIcon(azimut(kesoid.getMainWpt()));
		jVzdalenost.setText(vzdalenost(kesoid.getMainWpt()));
		naplnDoplnek();
		naplnSouvisi();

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
		jAuthor = new JLabel();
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
	}

	private String vzdalenost(final Wpt wpt) {
		return refbodyModel.getHc().vzdalenostStr(wpt.getWgs());
	}

}
