package cz.geokuk.core.program;

import static org.junit.Assert.*;

import java.awt.Dimension;
import java.awt.Frame;
import java.awt.Point;
import java.util.ArrayList;
import java.util.List;

import org.junit.*;

import cz.geokuk.framework.*;

/** Umístění a stav hlavního okna se ukládají do nastavení a při startu se z něj obnoví. */
public class OknoModelTest {

	private final List<OknoStatusChangedEvent> udalosti = new ArrayList<>();

	@Before
	@After
	public void smazNastaveni() throws Exception {
		uzel().removeNode();
	}

	private static MyPreferences uzel() {
		return MyPreferences.current().node(FPref.OKNO_structure_node);
	}

	private OknoModel model() {
		final OknoModel model = new OknoModel() {
			@Override
			public void fire(final Event0<?> udalost) {
				udalosti.add((OknoStatusChangedEvent) udalost);
			}
		};
		model.inject(new Prefe());
		return model;
	}

	/** Model po startu programu, tedy s načteným nastavením. */
	private OknoStatusChangedEvent poStartu() {
		udalosti.clear();
		model().initAfterInject();
		assertEquals(1, udalosti.size());
		return udalosti.get(0);
	}

	private static OknoUmisteniDto umisteni(final int x, final int y, final int sirka, final int vyska) {
		final OknoUmisteniDto dto = new OknoUmisteniDto();
		dto.setPozice(new Point(x, y));
		dto.setVelikost(new Dimension(sirka, vyska));
		return dto;
	}

	@Test
	public void umisteniAMaximalizaceSeObnovi() {
		final OknoModel model = model();
		model.setOknoUmisteni(umisteni(-1200, 40, 1000, 700));
		model.setStavOkna(Frame.MAXIMIZED_BOTH);

		final OknoStatusChangedEvent e = poStartu();
		assertEquals(new Point(-1200, 40), e.getOknoStatus().getPozice());
		assertEquals(new Dimension(1000, 700), e.getOknoStatus().getVelikost());
		assertEquals(Frame.MAXIMIZED_BOTH, e.getStavOkna());
	}

	@Test
	public void minimalizovaneOknoSeOtevreNormalne() {
		model().setStavOkna(Frame.ICONIFIED);
		assertEquals(Frame.ICONIFIED, uzel().getInt(FPref.STAV_OKNA_value, Frame.NORMAL));
		assertEquals(Frame.NORMAL, poStartu().getStavOkna());
	}

	@Test
	public void bezNastaveniJeVychoziUmisteni() {
		final OknoStatusChangedEvent e = poStartu();
		assertEquals(new OknoUmisteniDto(), e.getOknoStatus());
		assertEquals(Frame.NORMAL, e.getStavOkna());
	}

	/** Hlavní okno hlásí stav při každé události, stejná hodnota nesmí pokaždé zapisovat do nastavení. */
	@Test
	public void stejnaHodnotaSeNezapisuje() throws Exception {
		final OknoModel model = model();
		model.setOknoUmisteni(umisteni(10, 20, 800, 600));
		model.setStavOkna(Frame.MAXIMIZED_BOTH);
		smazNastaveni();

		model.setOknoUmisteni(umisteni(10, 20, 800, 600));
		model.setStavOkna(Frame.MAXIMIZED_BOTH);
		assertEquals(new OknoUmisteniDto(), poStartu().getOknoStatus());
		assertEquals(Frame.NORMAL, udalosti.get(0).getStavOkna());

		model.setOknoUmisteni(umisteni(10, 20, 800, 601));
		model.setStavOkna(Frame.NORMAL);
		assertEquals(umisteni(10, 20, 800, 601), poStartu().getOknoStatus());
	}

	@Test
	public void rovnostUmisteniPodlePoziceIVelikosti() {
		final OknoUmisteniDto vzor = umisteni(1, 2, 300, 400);
		assertEquals(umisteni(1, 2, 300, 400), vzor);
		assertEquals(umisteni(1, 2, 300, 400).hashCode(), vzor.hashCode());
		assertEquals(vzor, vzor.copy());
		assertNotSame(vzor, vzor.copy());
		assertNotEquals(umisteni(9, 2, 300, 400), vzor);
		assertNotEquals(umisteni(1, 2, 300, 401), vzor);
		final OknoUmisteniDto bezPozice = vzor.copy();
		bezPozice.setPozice(null);
		assertNotEquals(bezPozice, vzor);
		assertNotEquals(vzor, bezPozice);
		final OknoUmisteniDto bezVelikosti = vzor.copy();
		bezVelikosti.setVelikost(null);
		assertNotEquals(bezVelikosti, vzor);
		assertNotEquals(vzor, bezVelikosti);
	}
}
