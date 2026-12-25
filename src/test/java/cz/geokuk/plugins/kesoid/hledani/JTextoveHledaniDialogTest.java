package cz.geokuk.plugins.kesoid.hledani;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

import java.awt.*;
import java.util.*;
import java.util.List;
import java.util.regex.PatternSyntaxException;

import javax.swing.*;

import org.junit.*;

import cz.geokuk.core.coord.PoziceModel;
import cz.geokuk.core.coord.VyrezModel;
import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.core.hledani.*;
import cz.geokuk.plugins.kesoid.*;
import cz.geokuk.plugins.kesoid.mvc.KeskyNactenyEvent;
import cz.geokuk.plugins.kesoid.mvc.KeskyVyfiltrovanyEvent;
import cz.geokuk.plugins.refbody.ReferencniBodSeZmenilEvent;

/** Okno Najdi keš: kdy a v čem se hledá a jak ukáže výsledek. */
public class JTextoveHledaniDialogTest {

	private static final Wgs STRED = new Wgs(50, 14);

	/** Místo hledání si jen zapamatuje zadání. */
	private static final class Zadani extends HledaciSluzba {
		private final List<HledaciPodminka> podminky = new ArrayList<>();
		private Hledac hledac;

		@Override
		public synchronized <T extends Nalezenec0> void spustHledani(final Hledac0<T> hledac, final HledaciPodminka0 podm, final RefreshorVysledkuHledani<T> refreshor) {
			this.hledac = (Hledac) hledac;
			podminky.add((HledaciPodminka) podm);
		}

		private HledaciPodminka posledni() {
			return podminky.get(podminky.size() - 1);
		}

		/** Kódy keší, které poslední zadání najde. */
		private List<String> najde() {
			final List<String> kody = new ArrayList<>();
			for (final Nalezenec nalezenec : hledac.hledej(posledni())) {
				kody.add(nalezenec.getKes().getIdentifier());
			}
			return kody;
		}
	}

	private final Zadani sluzba = new Zadani();
	private final PoziceModel pozice = mock(PoziceModel.class);
	private final VyrezModel vyrez = mock(VyrezModel.class);
	private final Kesoid hrad = kesoid("GC1", "Pod hradem");
	private final Kesoid zamek = kesoid("GC2", "U zámku");
	private JTextoveHledaniDialog dialog;

	@Before
	public void otevri() throws Exception {
		Assume.assumeFalse("bez displeje", GraphicsEnvironment.isHeadless());
		vEdt(() -> {
			dialog = new JTextoveHledaniDialog();
			dialog.inject(sluzba);
			dialog.inject(pozice);
			dialog.inject(vyrez);
		});
	}

	@After
	public void zavri() throws Exception {
		if (dialog != null) {
			vEdt(dialog::dispose);
		}
	}

	private static void vEdt(final Runnable co) throws Exception {
		SwingUtilities.invokeAndWait(co);
	}

	private static Kesoid kesoid(final String kod, final String nazev) {
		final Kesoid k = mock(Kesoid.class);
		final Wpt wpt = mock(Wpt.class);
		when(k.getIdentifier()).thenReturn(kod);
		when(k.getNazev()).thenReturn(nazev);
		when(k.getProhledavanci()).thenReturn(new String[] { kod, nazev });
		when(k.getMainWpt()).thenReturn(wpt);
		return k;
	}

	private static KesBag bag(final Kesoid... kesoidy) {
		final KesBag bag = mock(KesBag.class);
		when(bag.getKesoidy()).thenReturn(Arrays.asList(kesoidy));
		return bag;
	}

	/** Načtené jsou obě keše, zobrazená jen první. */
	private void data() {
		final KesBag vsechny = bag(hrad, zamek);
		dialog.onEvent(new KeskyNactenyEvent(vsechny));
		dialog.onEvent(new KeskyVyfiltrovanyEvent(bag(hrad), vsechny));
		dialog.onEvent(new ReferencniBodSeZmenilEvent(STRED, null));
	}

	private static <T extends Component> List<T> najdi(final Container kde, final Class<T> trida) {
		final List<T> nalezene = new ArrayList<>();
		for (final Component c : kde.getComponents()) {
			if (trida.isInstance(c)) {
				nalezene.add(trida.cast(c));
			}
			if (c instanceof Container) {
				nalezene.addAll(najdi((Container) c, trida));
			}
		}
		return nalezene;
	}

	private JTextField pole() {
		return najdi(dialog.getContentPane(), JTextField.class).get(0);
	}

	private <T extends AbstractButton> T tlacitko(final Class<T> trida, final String text) {
		return najdi(dialog.getContentPane(), trida).stream().filter(b -> text.equals(b.getText())).findFirst().orElseThrow();
	}

	private boolean ukazuje(final String zprava) {
		return najdi(dialog.getContentPane(), JLabel.class).stream().anyMatch(l -> zprava.equals(l.getText()));
	}

	private void vysledek(final Exception chyba, final Kesoid... nalezene) {
		final VysledekHledani<Nalezenec> v = new VysledekHledani<>();
		v.exception = chyba;
		if (chyba == null) {
			v.nalezenci = new ArrayList<>();
			for (final Kesoid k : nalezene) {
				final Nalezenec nalezenec = new Nalezenec();
				nalezenec.setKes(k);
				v.nalezenci.add(nalezenec);
			}
		}
		dialog.refreshVysledekHledani(v);
	}

	@Test
	public void hledaSeAzKdyzJsouKeseIReferencniBod() throws Exception {
		vEdt(() -> {
			pole().setText("hrad");
			dialog.onEvent(new KeskyNactenyEvent(bag(hrad)));
			dialog.onEvent(new KeskyVyfiltrovanyEvent(bag(hrad), bag(hrad)));
			assertEquals(0, sluzba.podminky.size());
			dialog.onEvent(new ReferencniBodSeZmenilEvent(STRED, null));
			assertEquals(1, sluzba.podminky.size());
			assertEquals("hrad", sluzba.posledni().getVzorek());
			assertEquals(STRED, sluzba.posledni().getStredHledani());
			assertTrue(ukazuje("Hledá se..."));
			dialog.onEvent(new ReferencniBodSeZmenilEvent(new Wgs(50, 14), null));
			assertEquals("stejný bod nic nemění", 1, sluzba.podminky.size());
		});
	}

	@Test
	public void psaniIMazaniHledaZnovu() throws Exception {
		vEdt(() -> {
			data();
			final int predtim = sluzba.podminky.size();
			pole().setText("zam");
			assertEquals(predtim + 1, sluzba.podminky.size());
			assertEquals("zam", sluzba.posledni().getVzorek());
			assertEquals(Collections.singletonList("GC2"), sluzba.najde());
			pole().setText("");
			assertEquals(predtim + 2, sluzba.podminky.size());
			assertEquals("prázdné pole najde vše", Arrays.asList("GC1", "GC2"), sluzba.najde());
		});
	}

	@Test
	public void jenVZobrazenychKesich() throws Exception {
		vEdt(() -> {
			data();
			final int predtim = sluzba.podminky.size();
			tlacitko(JCheckBox.class, "Jen v zobrazených keších").doClick();
			assertEquals("přepnutí hledá jednou", predtim + 1, sluzba.podminky.size());
			assertTrue(sluzba.posledni().isJenVZobrazenych());
			assertEquals(Collections.singletonList("GC1"), sluzba.najde());
			tlacitko(JCheckBox.class, "Jen v zobrazených keších").doClick();
			assertEquals(Arrays.asList("GC1", "GC2"), sluzba.najde());
		});
	}

	@Test
	public void noveNacteniAZmenaFiltruHledajiZnovu() throws Exception {
		vEdt(() -> {
			data();
			final int predtim = sluzba.podminky.size();
			final KesBag jenZamek = bag(zamek);
			dialog.onEvent(new KeskyNactenyEvent(jenZamek));
			assertEquals(predtim + 1, sluzba.podminky.size());
			assertEquals(Collections.singletonList("GC2"), sluzba.najde());
			dialog.onEvent(new KeskyVyfiltrovanyEvent(bag(), jenZamek));
			assertEquals(predtim + 2, sluzba.podminky.size());
		});
	}

	@Test
	public void regularniVyraz() throws Exception {
		vEdt(() -> {
			data();
			pole().setText("h.a|z.m");
			assertEquals(Collections.emptyList(), sluzba.najde());
			tlacitko(JCheckBox.class, "Regulární výraz").doClick();
			assertTrue(sluzba.posledni().isRegularniVyraz());
			assertEquals(Arrays.asList("GC1", "GC2"), sluzba.najde());
		});
	}

	@Test
	public void vysledekSeOhlasiABarvaPoleUkazeZeNicNeni() throws Exception {
		vEdt(() -> {
			final Color obvykla = pole().getBackground();
			vysledek(null);
			assertEquals(JTextoveHledaniDialog.ERROR_COLOR, pole().getBackground());
			vysledek(null, hrad, zamek);
			assertTrue(ukazuje("Nalezeno 2 keší."));
			assertEquals(obvykla, pole().getBackground());
			vysledek(null);
			vysledek(new PatternSyntaxException("Neuzavřená skupina", "(", 1));
			assertTrue(ukazuje("Neuzavřená skupina na pozici 1"));
			assertEquals("rozepsaný výraz není neúspěch", obvykla, pole().getBackground());
		});
	}

	/** Ve stejném bodě může být víc keší, pozice proto dostane vybranou keš, ne její souřadnice. */
	@Test
	public void centrujVystrediNaVybranouKes() throws Exception {
		vEdt(() -> {
			vysledek(null, hrad, zamek);
			najdi(dialog.getContentPane(), JTable.class).get(0).setRowSelectionInterval(1, 1);
			final JButton centruj = tlacitko(JButton.class, "Centruj");
			assertTrue(centruj.isEnabled());
			centruj.doClick();
			final org.mockito.InOrder poradi = inOrder(pozice, vyrez);
			poradi.verify(pozice).setPoziceNaObjekt(zamek.getMainWpt());
			poradi.verify(vyrez).vystredovatNaPozici();
			vysledek(null);
			assertFalse("není co vystředit", centruj.isEnabled());
		});
	}

	/** Zavřené okno může Swing ještě držet, keše ale držet nesmí. */
	@Test
	public void zavreneOknoNedrziKeseANehleda() throws Exception {
		vEdt(() -> {
			data();
			vysledek(null, hrad);
			final int predtim = sluzba.podminky.size();
			dialog.dispose();
			assertEquals(0, najdi(dialog.getContentPane(), JTable.class).get(0).getRowCount());
			pole().setText("hrad");
			assertEquals(predtim, sluzba.podminky.size());
		});
	}
}
