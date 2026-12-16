package cz.geokuk.core.coord;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import cz.geokuk.core.coordinates.Mou;
import cz.geokuk.core.coordinates.Uchopenec;
import cz.geokuk.framework.Event0;

public class PoziceModelTest {

	private final List<Event0<?>> udalosti = new ArrayList<>();

	private final PoziceModel model = new PoziceModel() {
		@Override
		public void fire(final Event0<?> udalost) {
			udalosti.add(udalost);
		}
	};

	private static Uchopenec objekt(final int x, final int y) {
		final Mou mou = new Mou(x, y);
		return () -> mou;
	}

	@Test
	public void objektSeStanePoziciIKdyzHoVrstvaNeuchopi() {
		final Uchopenec o = objekt(1000, 2000);
		model.setPoziceNaObjekt(o);
		assertEquals(1, udalosti.size());
		final PoziceChangedEvent e = (PoziceChangedEvent) udalosti.get(0);
		assertSame("pozice je přímo ten objekt, ne jen souřadnice", o, e.poziceq.getPoziceMouable());
		assertSame(o, model.getPoziceq().getPoziceMouable());
	}

	@Test
	public void stejnyObjektNeohlasujeZnovuJinyAno() {
		final Uchopenec o = objekt(1000, 2000);
		model.setPoziceNaObjekt(o);
		model.setPoziceNaObjekt(o);
		assertEquals(1, udalosti.size());
		model.setPoziceNaObjekt(objekt(1000, 2000));
		assertEquals("jiný objekt na stejných souřadnicích je jiná pozice", 2, udalosti.size());
	}

	/** Příčina, proč klik, Najdi a Centruj nastavují pozici přímo na objekt: přes souřadnice se druhý objekt ve stejném bodě nevybere. */
	@Test
	public void setPoziceNaDruhyObjektVeStejnemBoduNezmeni() {
		final Uchopenec a = objekt(1000, 2000);
		final Uchopenec b = objekt(1000, 2000);
		model.setPozice(a);
		model.setPozice(b);
		final long zmen = udalosti.stream().filter(PoziceChangedEvent.class::isInstance).count();
		assertEquals("stejná třída i souřadnice, druhá pozice se neohlásí", 1, zmen);
	}

	@Test
	public void setPoziceNaObjektVeStejnemBoduPrepne() {
		final Uchopenec a = objekt(1000, 2000);
		final Uchopenec b = objekt(1000, 2000);
		model.setPoziceNaObjekt(a);
		model.setPoziceNaObjekt(b);
		assertEquals(2, udalosti.size());
		assertSame(b, ((PoziceChangedEvent) udalosti.get(1)).poziceq.getPoziceMouable());
		assertSame(b, model.getPoziceq().getPoziceMouable());
	}

	/** Po změně cest se pozice znovu uchopí; zhasnutý kešoid z Najdi nikdo neuchopí, a přesto musí zůstat pozicí. */
	@Test
	public void refreshNechaObjektKteryNikdoNeuchopi() {
		final Uchopenec o = objekt(1000, 2000);
		model.setPoziceNaObjekt(o);
		model.refreshPozice();
		assertSame(o, model.getPoziceq().getPoziceMouable());
		assertEquals("žádná nová pozice", 1, udalosti.stream().filter(PoziceChangedEvent.class::isInstance).count());
	}

	/** Objekt, který se mezitím posunul, pozicí nezůstane: pozice zůstane na původních souřadnicích. */
	@Test
	public void refreshNenechaObjektKteryUzNeexistuje() {
		final boolean[] existuje = { true };
		final Mou mou = new Mou(1000, 2000);
		final Uchopenec o = new Uchopenec() {
			@Override
			public Mou getMou() {
				return mou;
			}

			@Override
			public boolean existuje() {
				return existuje[0];
			}
		};
		model.setPoziceNaObjekt(o);
		existuje[0] = false;
		model.refreshPozice();
		assertEquals(mou, model.getPoziceq().getPoziceMouable());
	}

	@Test
	public void refreshPoPosunuObjektuJdePresSouradnice() {
		final Mou[] kde = { new Mou(1000, 2000) };
		final Uchopenec o = () -> kde[0];
		model.setPoziceNaObjekt(o);
		kde[0] = new Mou(1500, 2500);
		model.refreshPozice();
		assertEquals(new Mou(1000, 2000), model.getPoziceq().getPoziceMouable());
	}

	@Test
	public void nullPoziciZrusi() {
		model.setPoziceNaObjekt(objekt(1, 2));
		model.setPoziceNaObjekt(null);
		assertTrue(model.getPoziceq().isNoPosition());
	}
}
