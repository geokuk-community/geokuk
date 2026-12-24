package cz.geokuk.plugins.kesoid.kind.photo;

import cz.geokuk.plugins.kesoid.importek.Fotka;
import cz.geokuk.plugins.kesoid.importek.Zaznam;
import cz.geokuk.plugins.kesoid.kind.*;
import cz.geokuk.plugins.kesoid.sestaveni.KesoidyBuilder;
import cz.geokuk.util.procak.EProcakResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RequiredArgsConstructor
public class PhotoGpxWptProcak implements ZaznamProcak {
	/** Sym waypointu fotky, podle něj se kreslí ikona. */
	static final String SYM = "Photo";

	private final KesoidyBuilder builder;


	@Override
	public EProcakResult process(final Zaznam zaznam) {
		return switch (zaznam) {
		case Fotka f -> zFotky(f);
		default -> EProcakResult.NEVER;
		};
	}

	/** Identifikátor fotky je její cesta (jméno bodu), jméno waypointu je jméno souboru. */
	private EProcakResult zFotky(final Fotka fotka) {
		final Photo photo = new Photo();
		photo.setIdentifier(fotka.cesta());
		photo.setPorizeno(fotka.porizeno());
		photo.setOrientace(fotka.orientace());
		builder.kesoid(photo, PhotoPlugin.PHOTO, fotka.bod())
				.jmeno(fotka.jmenoSouboru())
				.sym(SYM)
				.hotovo();
		log.debug("photo: " + photo.getFirstWpt());
		return EProcakResult.DONE;
	}

	@Override
	public void roundDone() {
		// TODO Auto-generated method stub

	}


	@Override
	public void allDone() {
		// TODO Auto-generated method stub

	}



}
