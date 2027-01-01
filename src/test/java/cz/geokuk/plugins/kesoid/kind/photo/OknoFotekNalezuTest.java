package cz.geokuk.plugins.kesoid.kind.photo;

import static com.google.common.truth.Truth.assertThat;
import static cz.geokuk.plugins.kesoid.kind.photo.FotkyUNalezuTest.naEdt;
import static cz.geokuk.plugins.kesoid.kind.photo.FotkyUNalezuTest.seznam;

import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.*;

import cz.geokuk.framework.JMyDialog0;

/** Okénko fotek z nálezu se otevře na uloženém místě a nové místo uloží. */
public class OknoFotekNalezuTest {

	private OknoFotekNalezu okno;

	@Before
	public void displej() {
		Assume.assumeFalse("bez displeje", GraphicsEnvironment.isHeadless());
	}

	@After
	public void zavri() throws Exception {
		if (okno != null) {
			naEdt(okno::dispose);
		}
	}

	@Test
	public void otevreSeNaUlozenemMisteAUloziNove() throws Exception {
		final Rectangle plocha = JMyDialog0.pracovniPlochy().get(0);
		final Rectangle ulozene = new Rectangle(plocha.x + 20, plocha.y + 30, Math.min(700, plocha.width - 40), Math.min(500, plocha.height - 40));
		final List<Rectangle> ulozena = new CopyOnWriteArrayList<>();
		naEdt(() -> {
			okno = new OknoFotekNalezu(null, new NahledyFotek(), new OknoFotekNalezu.Ulozeni() {
				@Override
				public Rectangle nacti() {
					return ulozene;
				}

				@Override
				public void uloz(final Rectangle umisteni) {
					ulozena.add(umisteni);
				}
			});
			okno.ukaz("GC1 Keš", seznam(2), 0);
		});
		naEdt(() -> assertThat(okno.getSize()).isEqualTo(ulozene.getSize()));
		final Rectangle nove = new Rectangle(ulozene.x + 10, ulozene.y + 10, ulozene.width - 100, ulozene.height - 50);
		naEdt(() -> okno.setBounds(nove));
		// Polohu bez správce oken prostředí dodat nemusí, velikost ano; uložit se má skutečné umístění okna.
		final Rectangle[] skutecne = new Rectangle[1];
		final long konec = System.currentTimeMillis() + 10_000;
		do {
			Thread.sleep(20);
			naEdt(() -> skutecne[0] = okno.getBounds());
		} while (!(skutecne[0].getSize().equals(nove.getSize()) && !ulozena.isEmpty() && ulozena.get(ulozena.size() - 1).equals(skutecne[0])) && System.currentTimeMillis() < konec);
		assertThat(skutecne[0].getSize()).isEqualTo(nove.getSize());
		assertThat(ulozena).isNotEmpty();
		assertThat(ulozena.get(ulozena.size() - 1)).isEqualTo(skutecne[0]);
		// Okénko zavřené a znovu otevřené zůstane, kde bylo.
		naEdt(() -> {
			okno.setVisible(false);
			okno.ukaz("GC2 Jiná", seznam(1), 0);
			assertThat(okno.getSize()).isEqualTo(nove.getSize());
		});
	}

	@Test
	public void bezUlozenehoVychoziVelikost() throws Exception {
		naEdt(() -> {
			okno = new OknoFotekNalezu(null, new NahledyFotek(), OknoFotekNalezu.Ulozeni.ZADNE);
			okno.ukaz("GC1 Keš", seznam(2), 0);
			final Rectangle plocha = JMyDialog0.pracovniPlocha(okno.getGraphicsConfiguration());
			assertThat(okno.getSize()).isEqualTo(JMyDialog0.omezNaPlochu(OknoFotekNalezu.VYCHOZI_VELIKOST, plocha));
		});
	}
}
