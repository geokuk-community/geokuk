package cz.geokuk.plugins.kesoid.kind.photo;

import java.util.*;

import cz.geokuk.plugins.kesoid.importek.DvojiceRawJpg;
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

	private static final String VAZBA = "fotka:";
	private static final Set<String> JPG = DvojiceRawJpg.JPG;
	private static final Set<String> RAW = DvojiceRawJpg.RAW;

	private final KesoidyBuilder builder;
	/** Fotky z JPG podle cesty bez přípony, čekají na RAW téhož snímku. */
	private final Map<String, Photo> jpg = new HashMap<>();
	/** Snímky, jejichž JPG má polohu 0, 0 (fotoaparát bez signálu); RAW se skutečnou polohou se k nim nepřipojí. */
	private final Set<String> jpgNaNule = new HashSet<>();
	private boolean druheKolo;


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
		final String pripona = pripona(fotka.cesta());
		final String snimek = fotka.cesta().substring(0, fotka.cesta().length() - pripona.length()).toLowerCase(Locale.ROOT);
		if (JPG.contains(pripona)) {
			builder.vazba(fotka.bod().zdroj(), VAZBA + snimek);
			if (jpg.putIfAbsent(snimek, photo) == null && naNule(fotka)) {
				jpgNaNule.add(snimek);
			}
		} else if (RAW.contains(pripona)) {
			builder.vazba(fotka.bod().zdroj(), VAZBA + snimek);
			final Photo zJpg = jpg.get(snimek);
			if (zJpg != null && zJpg.muzeBytTyzSnimek(photo) && (naNule(fotka) || !jpgNaNule.contains(snimek))) {
				zJpg.pridejRaw(fotka.jmenoSouboru());
				return EProcakResult.DONE;
			}
			if (!druheKolo) {
				return EProcakResult.PROBABLY_MY_BUT_NEXT_ROUND;
			}
		}
		builder.kesoid(photo, PhotoPlugin.PHOTO, fotka.bod())
				.jmeno(fotka.jmenoSouboru())
				.sym(SYM)
				.hotovo();
		log.debug("photo: " + photo.getFirstWpt());
		return EProcakResult.DONE;
	}

	private static boolean naNule(final Fotka fotka) {
		return fotka.bod().wgs() != null && fotka.bod().wgs().lat == 0 && fotka.bod().wgs().lon == 0;
	}

	private static String pripona(final String cesta) {
		return DvojiceRawJpg.pripona(cesta);
	}

	@Override
	public void roundDone() {
		druheKolo = true;
	}


	@Override
	public void allDone() {
		// TODO Auto-generated method stub

	}



}
