package cz.geokuk.plugins.kesoid.kind.photo;

import static com.google.common.truth.Truth.assertThat;

import java.util.*;

import org.junit.Test;
import org.mockito.Mockito;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.kesoid.importek.Fotka;
import cz.geokuk.plugins.kesoid.importek.Zaznam;
import cz.geokuk.plugins.kesoid.sestaveni.*;
import cz.geokuk.util.procak.Procak;
import cz.geokuk.util.procak.ProcakDispatcher;

/** RAW a JPG téhož snímku jsou jedna fotka. */
public class RawAJpgTest {

	private static final String CAS = "2026:06:01 10:20:30";

	private static Fotka fotka(final String cesta, final String cas) {
		return fotka(cesta, cas, new Wgs(50, 15));
	}

	private static Fotka fotka(final String cesta, final String cas, final Wgs poloha) {
		return new Fotka(new BodZdroje(cesta, false, poloha, null, null, null, null), cesta, cas, 1);
	}

	/** Fotky ze všech kol jako „cesta [RAW…]“. */
	@SuppressWarnings("unchecked")
	private static List<String> nacti(final Fotka... zaznamy) {
		final List<Photo> fotky = new ArrayList<>();
		final KesoidyBuilder builder = Mockito.mock(KesoidyBuilder.class);
		Mockito.when(builder.kesoid(Mockito.any(), Mockito.any(), Mockito.any())).thenAnswer(volani -> {
			fotky.add(volani.getArgument(0));
			fotky.get(fotky.size() - 1).addWpt(new cz.geokuk.plugins.kesoid.Wpt());
			return Mockito.mock(KesoidBuilder.class, Mockito.RETURNS_SELF);
		});
		final ProcakDispatcher<Zaznam> dispatcher = new ProcakDispatcher<>(List.of(new PhotoGpxWptProcak(builder)), Mockito.mock(Procak.class));
		for (final Fotka f : zaznamy) {
			dispatcher.dispatch(f);
		}
		dispatcher.done();
		return fotky.stream().map(f -> f.getIdentifier() + " " + f.getRaw()).sorted().toList();
	}

	@Test
	public void spojiSeVObouPoradichABezOhleduNaVelikostPismen() {
		final Fotka jpg = fotka("/f/IMG_1.JPG", CAS);
		final Fotka raw = fotka("/f/img_1.nef", CAS);
		assertThat((Iterable<String>) nacti(jpg, raw)).containsExactly("/f/IMG_1.JPG [img_1.nef]");
		assertThat((Iterable<String>) nacti(raw, jpg)).containsExactly("/f/IMG_1.JPG [img_1.nef]");
	}

	@Test
	public void vicRawJednohoSnimku() {
		assertThat((Iterable<String>) nacti(fotka("/f/1.dng", CAS), fotka("/f/1.jpeg", CAS), fotka("/f/1.cr3", CAS))).containsExactly("/f/1.jpeg [1.cr3, 1.dng]");
	}

	@Test
	public void rawBezJpgZustane() {
		assertThat((Iterable<String>) nacti(fotka("/f/1.nef", CAS), fotka("/f/2.jpg", CAS), fotka("/g/2.nef", CAS), fotka("/f/1.heic", CAS)))
				.containsExactly("/f/1.heic []", "/f/1.nef []", "/f/2.jpg []", "/g/2.nef []");
	}

	@Test
	public void jinyCasJeJinySnimekNeznamyNe() {
		assertThat((Iterable<String>) nacti(fotka("/f/1.jpg", CAS), fotka("/f/1.nef", "2025:06:01 10:20:30"))).containsExactly("/f/1.jpg []", "/f/1.nef []");
		assertThat((Iterable<String>) nacti(fotka("/f/1.jpg", null), fotka("/f/1.nef", CAS))).containsExactly("/f/1.jpg [1.nef]");
	}

	/** JPG s polohou 0, 0 (fotoaparát bez signálu) nezakryje RAW se skutečnou polohou; RAW na 0, 0 se k němu připojí. */
	@Test
	public void jpgNaNuleNezakryjeRawSPolohou() {
		final Wgs nula = new Wgs(0, 0);
		assertThat((Iterable<String>) nacti(fotka("/f/1.jpg", CAS, nula), fotka("/f/1.nef", CAS))).containsExactly("/f/1.jpg []", "/f/1.nef []");
		assertThat((Iterable<String>) nacti(fotka("/f/1.nef", CAS), fotka("/f/1.jpg", CAS, nula))).containsExactly("/f/1.jpg []", "/f/1.nef []");
		assertThat((Iterable<String>) nacti(fotka("/f/1.jpg", CAS, nula), fotka("/f/1.nef", CAS, nula))).containsExactly("/f/1.jpg [1.nef]");
		assertThat((Iterable<String>) nacti(fotka("/f/1.jpg", CAS, new Wgs(0, 15)), fotka("/f/1.nef", CAS))).containsExactly("/f/1.jpg [1.nef]");
		assertThat((Iterable<String>) nacti(fotka("/f/1.jpg", CAS, new Wgs(50, 0)), fotka("/f/1.nef", CAS))).containsExactly("/f/1.jpg [1.nef]");
	}
}
