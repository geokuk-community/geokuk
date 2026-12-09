package cz.geokuk.plugins.kesoid.kind.munzee;

import java.util.Map;

import cz.geokuk.plugins.kesoid.EKesVztah;
import cz.geokuk.plugins.kesoid.importek.*;
import cz.geokuk.plugins.kesoid.kind.*;
import cz.geokuk.plugins.kesoid.sestaveni.BodZdroje;
import cz.geokuk.plugins.kesoid.sestaveni.KesoidyBuilder;
import cz.geokuk.util.procak.EProcakResult;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class MunzeeGpxWptProcak implements ZaznamProcak {
	private static final String MZ = "MZ";
	private static final String MU = "MU";

	private static final String GEOCACHE = "Geocache";
	private static final String GEOCACHE_FOUND = "Geocache Found";

	private final GpxToWptContext ctx;
	private final KesoidyBuilder builder;


	@Override
	public EProcakResult process(final Zaznam zaznam) {
		return switch (zaznam) {
		case GpxWpt gpxwpt -> zGpx(gpxwpt);
		// Kešoid z databáze s kódem MU nebo MZ je munzee, nalezená i nenalezená
		case GeogetKes k when MU.equals(k.prefix()) || MZ.equals(k.prefix()) -> zGeogetu(k);
		case GsakKes k when MU.equals(k.prefix()) || MZ.equals(k.prefix()) -> zDatabaze(k.bod(), k.zalozil(), k.bod().nalez() != null, k.url(), k.zalozeno(), k.nazev(), k.typ(), k.prefix(), k.uzivatelskeTagy());
		case OpensakKes k when MU.equals(k.prefix()) || MZ.equals(k.prefix()) -> zDatabaze(k.bod(), k.zalozil(), k.nalezena(), k.url(), k.zalozeno(), k.nazev(), k.typ(), k.prefix(), Map.of());
		default -> EProcakResult.NEVER;
		};
	}

	/** Munzee z databáze GSAKu nebo OpenSAKu, nalezená i nenalezená, jakéhokoli typu. */
	private EProcakResult zDatabaze(final BodZdroje bod, final String zalozil, final boolean nalezena, final String url, final String zalozeno, final String nazev,
			final String typ, final String prefix, final Map<String, String> tagy) {
		final Munzee mz = new Munzee();
		mz.setIdentifier(bod.jmeno());
		if (ctx.getGccomNick().name.equals(zalozil)) {
			mz.setVztahx(EKesVztah.OWN);
		} else if (nalezena) {
			mz.setVztahx(EKesVztah.FOUND);
		} else {
			mz.setVztahx(EKesVztah.NORMAL);
		}
		mz.setUrl(url);
		mz.setAuthor(zalozil);
		mz.setHidden(zalozeno);
		final String sym = odstranNadbytecneMezery(typ);
		builder.kesoid(mz, MunzeePlugin.MUNZEE, bod)
				.nazev(nazev)
				.sym(MZ.equals(prefix) ? "MZ " + sym : sym)
				.uzivatelskeTagy(tagy)
				.hotovo();
		return EProcakResult.DONE;
	}

	private EProcakResult zGeogetu(final GeogetKes k) {
		final Munzee mz = new Munzee();
		mz.setIdentifier(k.bod().jmeno());
		if (ctx.getGccomNick().name.equals(k.autor())) {
			mz.setVztahx(EKesVztah.OWN);
		} else if (k.bod().nalez() != null) {
			mz.setVztahx(EKesVztah.FOUND);
		} else {
			mz.setVztahx(EKesVztah.NORMAL);
		}
		mz.setUrl(k.url());
		mz.setAuthor(k.autor());
		mz.setHidden(k.datumZalozeni());
		final String sym = odstranNadbytecneMezery(k.typ());
		builder.kesoid(mz, MunzeePlugin.MUNZEE, k.bod())
				.nazev(k.nazev())
				.sym(MZ.equals(k.prefix()) ? "MZ " + sym : sym)
				.uzivatelskeTagy(k.uzivatelskeTagy())
				.hotovo();
		return EProcakResult.DONE;
	}

	private EProcakResult zGpx(final GpxWpt gpxwpt) {
		if (isMunzee(gpxwpt)) {
			createMunzee(gpxwpt);
			return EProcakResult.DONE;
		} else {
			return EProcakResult.NEVER;
		}

	}

	private boolean isMunzee(final GpxWpt gpxWpt) {
		return (gpxWpt.name.startsWith(MZ) || gpxWpt.name.startsWith(MU)) && (GEOCACHE.equals(gpxWpt.sym) || GEOCACHE_FOUND.equals(gpxWpt.sym));
	}



	private void createMunzee(final GpxWpt gpxwpt) {
		final Munzee mz = new Munzee();
		mz.setIdentifier(gpxwpt.name);
		if (ctx.getGccomNick().name.equals(gpxwpt.groundspeak.placedBy)) {
			mz.setVztahx(EKesVztah.OWN);
		} else if (GEOCACHE_FOUND.equals(gpxwpt.sym)) {
			mz.setVztahx(EKesVztah.FOUND);
		} else {
			mz.setVztahx(EKesVztah.NORMAL);
		}
		mz.setUrl(gpxwpt.link.href);
		mz.setAuthor(gpxwpt.groundspeak.placedBy);
		mz.setHidden(gpxwpt.time);

		final String sym = odstranNadbytecneMezery(gpxwpt.groundspeak.type);
		builder.kesoid(mz, MunzeePlugin.MUNZEE, gpxwpt.bod())
				.nazev(gpxwpt.groundspeak.name)
				.sym(gpxwpt.name.startsWith(MZ) ? "MZ " + sym : sym)
				.uzivatelskeTagy(gpxwpt.gpxg.userTags)
				.hotovo();
	}


	/**
	 * @param s
	 * @return
	 */
	private String odstranNadbytecneMezery(final String s) {
		return s == null ? null : s.replaceAll(" +", " ");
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
