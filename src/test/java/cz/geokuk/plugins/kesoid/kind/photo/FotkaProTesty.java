package cz.geokuk.plugins.kesoid.kind.photo;

/** Fotka pro testy mimo balík fotek. */
public final class FotkaProTesty {

	private FotkaProTesty() {}

	/** @param porizeno čas ve tvaru EXIF („2025:07:15 12:00:00“), nebo null */
	public static Photo fotka(final String porizeno) {
		final Photo fotka = new Photo();
		fotka.setPorizeno(porizeno);
		return fotka;
	}
}
