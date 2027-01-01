package cz.geokuk.plugins.kesoid.mapicon;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import javax.swing.*;

import org.junit.*;

import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.mvc.IkonyNactenyEvent;

/** Dialog zvýraznění keší: pořadí pravidel a správa vlastních předvoleb. */
public class JZvyrazneniDialogTest {

	private static final Zvyrazneni.Pravidlo A = new Zvyrazneni.Pravidlo(Color.RED, "gc:druh");
	private static final Zvyrazneni.Pravidlo B = new Zvyrazneni.Pravidlo(Color.GREEN, "gc:druh", "ter50:ter");
	private static final Zvyrazneni.Pravidlo C = new Zvyrazneni.Pravidlo(Color.BLUE);
	private static final Zvyrazneni PRVNI = new Zvyrazneni("První", Arrays.asList(A, B, C));
	private static final Zvyrazneni DRUHA = new Zvyrazneni("Druhá", Arrays.asList(B));

	private final Genom genom = new Genom();
	private final ModelZvyrazneni model = new ModelZvyrazneni();
	private JZvyrazneniDialog dialog;

	@Before
	public void otevri() throws Exception {
		Assume.assumeFalse("bez displeje", GraphicsEnvironment.isHeadless());
		vEdt(() -> {
			model.setPredvolbyZvyrazneni(Arrays.asList(PRVNI, DRUHA));
			model.setZvyrazneni(PRVNI);
			dialog = new JZvyrazneniDialog();
			dialog.inject(model);
			model.setOdberatel(dialog::onEvent);
			dialog.initAfterInject();
			dialog.onEvent(new IkonyNactenyEvent(new IkonBag(genom), ASada.STANDARD));
		});
	}

	@After
	public void zavri() throws Exception {
		if (dialog != null) {
			vEdt(dialog::dispose);
		}
		model.uklid();
	}

	private static void vEdt(final Runnable co) throws Exception {
		SwingUtilities.invokeAndWait(co);
	}

	private static <T extends Component> List<T> najdi(final Container kde, final Class<T> trida) {
		final List<T> nalezene = new ArrayList<>();
		for (final Component c : kde.getComponents()) {
			if (trida.isInstance(c)) {
				nalezene.add(trida.cast(c));
			} else if (c instanceof Container) {
				nalezene.addAll(najdi((Container) c, trida));
			}
		}
		return nalezene;
	}

	private JButton tlacitko(final String text) {
		return najdi(dialog.getContentPane(), JButton.class).stream().filter(b -> text.equals(b.getText())).findFirst().orElseThrow();
	}

	/** Tlačítka pravidel, která jdou stisknout. */
	private String aktivni() {
		final StringBuilder sb = new StringBuilder();
		for (final String text : new String[] { "Upravit…", "Odebrat", "Nahoru", "Dolů" }) {
			sb.append(tlacitko(text).isEnabled() ? text + " " : "");
		}
		return sb.toString().trim();
	}

	private List<Zvyrazneni.Pravidlo> pravidla() {
		return Collections.list(dialog.pravidla.elements());
	}

	/** Stiskne tlačítko a postupně odpoví na dotazy, které kvůli němu vyskočí. */
	private void stiskni(final String text, final List<Consumer<JOptionPane>> odpovedi) {
		if (!odpovedi.isEmpty()) {
			odpovez(dialog, new ArrayDeque<>(odpovedi), System.nanoTime(), new boolean[1]);
		}
		tlacitko(text).doClick();
	}

	/** Odpoví jen na dotaz v okně, které vlastní testovaný dialog; zobrazený dotaz jiného testu v téže JVM nechá být. */
	private static void odpovez(final Window vlastnik, final Deque<Consumer<JOptionPane>> odpovedi, final long od, final boolean[] vypsano) {
		SwingUtilities.invokeLater(() -> {
			for (final Window okno : Window.getWindows()) {
				final List<JOptionPane> dotazy = okno.isShowing() && okno.getOwner() == vlastnik ? najdi(okno, JOptionPane.class) : Collections.emptyList();
				if (!dotazy.isEmpty() && dotazy.get(0).getValue() == JOptionPane.UNINITIALIZED_VALUE) {
					final Consumer<JOptionPane> odpoved = odpovedi.remove();
					if (!odpovedi.isEmpty()) {
						odpovez(vlastnik, odpovedi, System.nanoTime(), new boolean[1]);
					}
					odpoved.accept(dotazy.get(0));
					return;
				}
			}
			if (!vypsano[0] && System.nanoTime() - od > TimeUnit.SECONDS.toNanos(10)) {
				vypsano[0] = true;
				System.err.println("Do 10 s se nenašel dotaz dialogu zvýraznění k odpovědi, zobrazená okna: " + zobrazenaOkna());
			}
			odpovez(vlastnik, odpovedi, od, vypsano);
		});
	}

	private static List<String> zobrazenaOkna() {
		final List<String> okna = new ArrayList<>();
		for (final Window okno : Window.getWindows()) {
			if (okno.isShowing()) {
				final String titulek = okno instanceof Dialog ? ((Dialog) okno).getTitle() : okno instanceof Frame ? ((Frame) okno).getTitle() : "";
				okna.add(okno.getClass().getSimpleName() + " „" + titulek + "“" + (okno.getOwner() == null ? "" : " vlastník " + okno.getOwner().getClass().getSimpleName()));
			}
		}
		return okna;
	}

	private static Consumer<JOptionPane> nazev(final String nazev) {
		return dotaz -> {
			dotaz.setInputValue(nazev);
			dotaz.setValue(JOptionPane.OK_OPTION);
		};
	}

	private static Consumer<JOptionPane> zrus() {
		return dotaz -> dotaz.setValue(JOptionPane.CANCEL_OPTION);
	}

	/** V editoru pravidla vybere terén 5 a potvrdí. */
	private Consumer<JOptionPane> teren5(final int volba) {
		return dotaz -> {
			JEditorPravidlaTest.vybery(najdi(dotaz, JEditorPravidla.class).get(0)).get("Terén").setSelectedItem(genom.ALELA_ter50);
			dotaz.setValue(volba);
		};
	}

	@Test
	public void tlacitkaPodleVybranehoPravidla() throws Exception {
		vEdt(() -> {
			Assert.assertEquals(Arrays.asList(A, B, C), pravidla());
			Assert.assertEquals("", aktivni());
			dialog.jPravidla.setSelectedIndex(0);
			Assert.assertEquals("Upravit… Odebrat Dolů", aktivni());
			dialog.jPravidla.setSelectedIndex(1);
			Assert.assertEquals("Upravit… Odebrat Nahoru Dolů", aktivni());
			dialog.jPravidla.setSelectedIndex(2);
			Assert.assertEquals("Upravit… Odebrat Nahoru", aktivni());
		});
	}

	/** Na pořadí záleží, platí první pravidlo, kterému keš vyhovuje. */
	@Test
	public void presunAOdebraniPravidla() throws Exception {
		vEdt(() -> {
			dialog.jPravidla.setSelectedIndex(2);
			tlacitko("Nahoru").doClick();
			Assert.assertEquals(Arrays.asList(A, C, B), pravidla());
			Assert.assertEquals("výběr jde s pravidlem", 1, dialog.jPravidla.getSelectedIndex());
			tlacitko("Nahoru").doClick();
			tlacitko("Dolů").doClick();
			tlacitko("Dolů").doClick();
			Assert.assertEquals(Arrays.asList(A, B, C), pravidla());
			tlacitko("Odebrat").doClick();
			Assert.assertEquals(Arrays.asList(A, B), pravidla());
			Assert.assertEquals("vybrané je poslední zbylé", 1, dialog.jPravidla.getSelectedIndex());
			Assert.assertEquals("model se mění až tlačítkem Použít", PRVNI, model.getZvyrazneni());
			tlacitko("Použít").doClick();
			Assert.assertEquals(new Zvyrazneni(JZvyrazneniDialog.VLASTNI, Arrays.asList(A, B)), model.getZvyrazneni());
		});
	}

	@Test
	public void stejnaPravidlaJakoPredvolbaJsouTaPredvolba() throws Exception {
		vEdt(() -> {
			dialog.zobraz(new Zvyrazneni("cokoli", DRUHA.getPravidla()));
			tlacitko("Použít").doClick();
			Assert.assertEquals(DRUHA, model.getZvyrazneni());
			dialog.zobraz(new Zvyrazneni("cokoli", Zvyrazneni.TEREN.getPravidla()));
			tlacitko("Použít").doClick();
			Assert.assertEquals(Zvyrazneni.TEREN, model.getZvyrazneni());
		});
	}

	@Test
	public void smazaniPredvolbyNechaZvyrazneniPlatit() throws Exception {
		vEdt(() -> {
			Assert.assertTrue(tlacitko("Smazat předvolbu").isEnabled());
			tlacitko("Smazat předvolbu").doClick();
			Assert.assertEquals(Collections.singletonList(DRUHA), model.getPredvolbyZvyrazneni());
			Assert.assertEquals(new Zvyrazneni(JZvyrazneniDialog.VLASTNI, PRVNI.getPravidla()), model.getZvyrazneni());
			Assert.assertFalse("není co mazat", tlacitko("Smazat předvolbu").isEnabled());
		});
	}

	@Test(timeout = 30000)
	public void ulozeniPredvolbyPodStejnymNazvemJiNahradiNaMiste() throws Exception {
		vEdt(() -> {
			dialog.jPravidla.setSelectedIndex(0);
			tlacitko("Odebrat").doClick();
			final Object[] nabidnuty = new Object[1];
			stiskni("Uložit jako předvolbu…", Arrays.asList(nazev("První").andThen(d -> nabidnuty[0] = d.getInitialSelectionValue())));
			final Zvyrazneni nova = new Zvyrazneni("První", Arrays.asList(B, C));
			Assert.assertEquals("nabídne se název upravované předvolby", "První", nabidnuty[0]);
			Assert.assertEquals(Arrays.asList(nova, DRUHA), model.getPredvolbyZvyrazneni());
			Assert.assertEquals(nova, model.getZvyrazneni());
		});
	}

	@Test(timeout = 30000)
	public void novaPredvolbaSePridaNaKonec() throws Exception {
		vEdt(() -> {
			stiskni("Uložit jako předvolbu…", Arrays.asList(nazev(" Třetí ")));
			final Zvyrazneni treti = new Zvyrazneni("Třetí", PRVNI.getPravidla());
			Assert.assertEquals(Arrays.asList(PRVNI, DRUHA, treti), model.getPredvolbyZvyrazneni());
			Assert.assertEquals(treti, model.getZvyrazneni());
		});
	}

	/** Zrušený dotaz, prázdný název ani název vestavěné předvolby nic neuloží. */
	@Test(timeout = 30000)
	public void bezPouzitelnehoNazvuSeNicNeulozi() throws Exception {
		vEdt(() -> {
			final Object[] hlaska = new Object[1];
			stiskni("Uložit jako předvolbu…", Arrays.asList(zrus()));
			stiskni("Uložit jako předvolbu…", Arrays.asList(nazev("  ")));
			stiskni("Uložit jako předvolbu…", Arrays.asList(nazev(Zvyrazneni.OBTIZNOST.getNazev()), zrus().andThen(d -> hlaska[0] = d.getMessage())));
			Assert.assertEquals("Tak se jmenuje vestavěná předvolba, zvolte jiný název.", hlaska[0]);
			Assert.assertEquals(Arrays.asList(PRVNI, DRUHA), model.getPredvolbyZvyrazneni());
			Assert.assertEquals(PRVNI, model.getZvyrazneni());
		});
	}

	@Test(timeout = 30000)
	public void pridaniAUpravaPravidlaVEditoru() throws Exception {
		vEdt(() -> {
			stiskni("Přidat…", Arrays.asList(teren5(JOptionPane.CANCEL_OPTION)));
			Assert.assertEquals("zrušený editor nic nepřidá", Arrays.asList(A, B, C), pravidla());
			stiskni("Přidat…", Arrays.asList(teren5(JOptionPane.OK_OPTION)));
			final Zvyrazneni.Pravidlo nove = new Zvyrazneni.Pravidlo(Color.YELLOW, "ter50:ter");
			Assert.assertEquals(Arrays.asList(A, B, C, nove), pravidla());
			Assert.assertEquals("nové pravidlo je vybrané", 3, dialog.jPravidla.getSelectedIndex());
			dialog.jPravidla.setSelectedIndex(0);
			stiskni("Upravit…", Arrays.asList(teren5(JOptionPane.CANCEL_OPTION)));
			Assert.assertEquals(A, pravidla().get(0));
			stiskni("Upravit…", Arrays.asList(teren5(JOptionPane.OK_OPTION)));
			Assert.assertEquals(Arrays.asList(new Zvyrazneni.Pravidlo(Color.RED, "gc:druh", "ter50:ter"), B, C, nove), pravidla());
		});
	}

	@Test
	public void popisPravidlaSlovy() throws Exception {
		vEdt(() -> {
			Assert.assertEquals("Všechny waypointy", dialog.popis(C));
			final String druh = genom.GEN_druhKesoidu.getDisplayName() + ": " + genom.ALELA_gc.getDisplayName();
			Assert.assertEquals("neznámé vlastnosti jsou poslední", druh + ", Terén: 5, aaa:nic, bbb:nic",
					dialog.popis(new Zvyrazneni.Pravidlo(Color.RED, "aaa:nic", "bbb:nic", "ter50:ter", "gc:druh")));
			final JLabel radek = (JLabel) dialog.jPravidla.getCellRenderer().getListCellRendererComponent(dialog.jPravidla, B, 1, false, false);
			Assert.assertEquals(druh + ", Terén: 5", radek.getText());
			final BufferedImage obrazek = new BufferedImage(radek.getIcon().getIconWidth(), radek.getIcon().getIconHeight(), BufferedImage.TYPE_INT_RGB);
			radek.getIcon().paintIcon(null, obrazek.getGraphics(), 0, 0);
			Assert.assertEquals(Color.GREEN.getRGB(), obrazek.getRGB(obrazek.getWidth() / 2, obrazek.getHeight() / 2));
		});
	}
}
