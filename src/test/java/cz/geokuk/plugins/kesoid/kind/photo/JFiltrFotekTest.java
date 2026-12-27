package cz.geokuk.plugins.kesoid.kind.photo;

import static com.google.common.truth.Truth.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.time.LocalDate;
import java.util.Set;
import java.util.function.Predicate;

import javax.swing.*;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

import cz.geokuk.plugins.kesoid.VzhledZdroje;
import cz.geokuk.core.coord.VyrezModel;
import cz.geokuk.core.coordinates.MouRect;
import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.framework.BeanBag;
import cz.geokuk.framework.EventManager;
import cz.geokuk.plugins.kesoid.*;
import cz.geokuk.plugins.kesoid.filtr.FilterDefinitionChangedEvent;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.mvc.KeskyNactenyEvent;
import cz.geokuk.plugins.kesoid.mvc.KesoidModel;

/** Panel filtru fotek: pole a strom nastaví filtr hned a ukazují ten, který platí. */
public class JFiltrFotekTest {

	private final KesoidModel model = mock(KesoidModel.class);
	private final VyrezModel vyrez = mock(VyrezModel.class);
	private JFiltrFotek panel;
	private Predicate<Kesoid> filtr;

	@Before
	public void panel() throws Exception {
		when(model.getFiltrFotek()).thenAnswer(i -> filtr);
		doAnswer(i -> {
			filtr = i.getArgument(0);
			panel.onEvent(new FilterDefinitionChangedEvent(null, null, null));
			return null;
		}).when(model).setFiltrFotek(any());
		SwingUtilities.invokeAndWait(() -> {
			panel = novyPanel();
			nacti("/f/leto/a.jpg", "/f/leto/b.jpg", "/f/zima/c.jpg");
		});
	}

	/** Zapojí ho skutečný kontejner, jako v programu. */
	private JFiltrFotek novyPanel() {
		final BeanBag kontejner = new BeanBag();
		kontejner.inject(new EventManager());
		kontejner.registerSigleton(model);
		kontejner.registerSigleton(vyrez);
		final JFiltrFotek novy = new JFiltrFotek();
		kontejner.init(novy);
		return novy;
	}

	/** Fotky jsou pořízené 1. 6., 2. 6.… 2026, poslední nemá datum. */
	private void nacti(final String... cesty) {
		final KesBag bag = new KesBag(new Genom(), cesty.length);
		for (int i = 0; i < cesty.length; i++) {
			final Photo fotka = FiltrFotekTest.fotka(cesty[i], i == cesty.length - 1 ? null : "2026:06:0" + (i + 1) + " 10:00:00");
			final Wpt wpt = new Wpt();
			wpt.setWgs(new Wgs(50 + i * 0.1, 15));
			fotka.addWpt(wpt);
			bag.add(wpt);
		}
		bag.done();
		new BarvySlozek().onEvent(new KeskyNactenyEvent(bag));
		panel.onEvent(new KeskyNactenyEvent(bag));
	}

	private static void vEdt(final Runnable r) throws Exception {
		SwingUtilities.invokeAndWait(r);
	}

	@Test
	public void datumSePouzijeHnedANeplatneFiltrNezmeni() throws Exception {
		vEdt(() -> {
			assertThat(panel.jStav.getText()).isEqualTo("Vyhovuje 3 z 3 fotek");
			panel.jOd.setText("2. 6. 2026");
			assertThat(filtr).isEqualTo(new FiltrFotek(LocalDate.of(2026, 6, 2), null, Set.of()));
			assertThat(panel.jStav.getText()).isEqualTo("Vyhovuje 1 z 3 fotek, bez data pořízení 1");

			final Predicate<Kesoid> pred = filtr;
			panel.jDo.setText("31.2.2026");
			assertThat(filtr).isEqualTo(pred);
			assertThat(panel.jStav.getText()).isEqualTo("Datum zapište jako 24. 12. 2026.");

			panel.jDo.setText("");
			panel.jOd.setText("");
			assertThat(filtr).isNull();
		});
	}

	@Test
	public void vyberSlozekAZruseni() throws Exception {
		vEdt(() -> {
			// 0 všechny, 1 /f, 2 leto, 3 zima
			panel.jSlozky.setSelectionRow(2);
			assertThat(filtr).isEqualTo(new FiltrFotek(null, null, Set.of("/f/leto")));
			panel.jSlozky.addSelectionRow(3);
			assertThat(filtr).isEqualTo(new FiltrFotek(null, null, Set.of("/f/leto", "/f/zima")));
			panel.jSlozky.setSelectionRow(0);
			assertThat(filtr).isNull();

			panel.jSlozky.setSelectionRow(3);
			panel.jOd.setText("1.6.2026");
			assertThat(panel.jNaMape.isEnabled()).isFalse();
			panel.jVse.doClick();
			assertThat(filtr).isNull();
			assertThat(panel.jOd.getText()).isEmpty();
			assertThat(panel.jSlozky.getSelectionCount()).isEqualTo(0);
			assertThat(panel.jNaMape.isEnabled()).isTrue();
		});
	}

	@Test
	public void poNacteniZustaneVybranaSlozkaKteraJeste() throws Exception {
		vEdt(() -> {
			panel.jSlozky.setSelectionRow(2);
			nacti("/f/leto/a.jpg", "/f/podzim/d.jpg", "/f/zima/c.jpg");
			assertThat(filtr).isEqualTo(new FiltrFotek(null, null, Set.of("/f/leto")));
			assertThat(panel.jStav.getText()).isEqualTo("Vyhovuje 1 z 3 fotek");
			nacti("/f/podzim/d.jpg", "/f/zima/c.jpg");
			assertThat(filtr).isNull();
		});
	}

	@Test
	public void znovuOtevrenyPanelUkazePlatnyFiltr() throws Exception {
		vEdt(() -> {
			final FiltrFotek platny = new FiltrFotek(LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 2), Set.of("/f/leto"));
			filtr = platny;
			panel = novyPanel();
			nacti("/f/leto/a.jpg", "/f/leto/b.jpg", "/f/zima/c.jpg");
			assertThat(filtr).isEqualTo(platny);
			assertThat(panel.jOd.getText()).isEqualTo("1. 6. 2026");
			assertThat(panel.jDo.getText()).isEqualTo("2. 6. 2026");
			assertThat(panel.jSlozky.isRowSelected(2)).isTrue();
		});
	}

	@Test
	public void slozkaSFotkamiMaVeStromuSvouBarvu() throws Exception {
		vEdt(() -> {
			assertThat(ikona(2)).isEqualTo(new JFiltrFotek.Ctverecek(BarvySlozek.PALETA.get(0)));
			assertThat(ikona(3)).isEqualTo(new JFiltrFotek.Ctverecek(BarvySlozek.PALETA.get(1)));
			assertThat(ikona(1)).isNotInstanceOf(JFiltrFotek.Ctverecek.class);
		});
	}

	@Test
	public void ctverecekMaBarvuSlozkyATmavyOkraj() {
		final Icon ctverecek = new JFiltrFotek.Ctverecek(VzhledZdroje.plny(Color.ORANGE.getRGB()));
		final BufferedImage obrazek = new BufferedImage(ctverecek.getIconWidth() + 6, ctverecek.getIconHeight() + 6, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = obrazek.createGraphics();
		ctverecek.paintIcon(null, g, 3, 3);
		g.dispose();
		final int konec = 3 + ctverecek.getIconWidth() - 1;
		assertThat(obrazek.getRGB(3, 3)).isEqualTo(0);
		assertThat(obrazek.getRGB(konec, konec)).isEqualTo(0);
		for (int i = 4; i < konec; i++) {
			assertThat(obrazek.getRGB(i, 4)).isEqualTo(0xFF222222);
			assertThat(obrazek.getRGB(4, i)).isEqualTo(0xFF222222);
			assertThat(obrazek.getRGB(i, konec - 1)).isEqualTo(0xFF222222);
			assertThat(obrazek.getRGB(konec - 1, i)).isEqualTo(0xFF222222);
		}
		for (int i = 5; i < konec - 1; i++) {
			assertThat(obrazek.getRGB(i, i)).isEqualTo(Color.ORANGE.getRGB());
		}
	}

	private Icon ikona(final int radek) {
		final Object uzel = panel.jSlozky.getPathForRow(radek).getLastPathComponent();
		return ((JLabel) panel.jSlozky.getCellRenderer().getTreeCellRendererComponent(panel.jSlozky, uzel, false, true, false, radek, false)).getIcon();
	}

	@Test
	public void naMapeUkazeJenVyhovujici() throws Exception {
		vEdt(() -> {
			panel.jSlozky.setSelectionRow(3);
			panel.jNaMape.doClick();
		});
		final ArgumentCaptor<MouRect> oblast = ArgumentCaptor.forClass(MouRect.class);
		verify(vyrez).zoomTo(oblast.capture());
		Assert.assertEquals(50.2, oblast.getValue().getStred().toWgs().lat, 0.001);
	}
}
