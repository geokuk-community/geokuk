package cz.geokuk.plugins.kesoid.importek;

import java.time.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import cz.geokuk.core.coordinates.Wgs;

/**
 * Údaje z metadat fotky.
 *
 * @param poloha
 *            souřadnice, null u fotky bez polohy
 * @param porizeno
 *            čas pořízení tak, jak je v EXIF ({@code 2026:06:01 10:20:30}, místní čas), nebo null
 * @param posun
 *            posun času pořízení od UTC ({@code +02:00}), nebo null
 * @param orientace
 *            otočení podle EXIF (1 až 8), 0 = neuvedené
 * @param nahled
 *            fotka nese náhled v EXIF; null = neví se
 */
record UdajeFotky(Wgs poloha, String porizeno, String posun, int orientace, Boolean nahled) {

	static final UdajeFotky ZADNE = new UdajeFotky(null, null, null, 0, false);

	/** EXIF píše datum s dvojtečkami, některé fotoaparáty a programy s pomlčkami, lomítky, s „T“ nebo bez vteřin. */
	private static final Pattern CAS = Pattern.compile("\\s*(\\d{4})[:/-](\\d{1,2})[:/-](\\d{1,2})[ T:](\\d{1,2}):(\\d{1,2})(?::(\\d{1,2}))?.*");

	UdajeFotky(final Wgs poloha, final String porizeno, final String posun, final int orientace) {
		this(poloha, porizeno, posun, orientace, null);
	}

	/** Místní čas pořízení, null když chybí nebo nedává smysl ({@code 0000:00:00 00:00:00}). */
	LocalDateTime casPorizeni() {
		return casPorizeni(porizeno);
	}

	static LocalDateTime casPorizeni(final String porizeno) {
		if (porizeno == null) {
			return null;
		}
		final Matcher m = CAS.matcher(porizeno);
		if (!m.matches()) {
			return null;
		}
		try {
			return LocalDateTime.of(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)), Integer.parseInt(m.group(4)),
					Integer.parseInt(m.group(5)), m.group(6) == null ? 0 : Integer.parseInt(m.group(6)));
		} catch (final DateTimeException | NumberFormatException e) {
			return null;
		}
	}

	/** Posun od UTC, null když chybí nebo nejde přečíst. */
	static ZoneOffset posunOdUtc(final String posun) {
		if (posun == null || posun.isBlank()) {
			return null;
		}
		try {
			return ZoneOffset.of(posun.trim());
		} catch (final DateTimeException e) {
			return null;
		}
	}

	/** Místní čas jako sekundy od 1970, jako by byl v UTC; tak se ukládá do indexu a podle toho se hledá. */
	static long sekundy(final LocalDateTime cas) {
		return cas.toEpochSecond(ZoneOffset.UTC);
	}

	static LocalDateTime zeSekund(final long sekundy) {
		return LocalDateTime.ofEpochSecond(sekundy, 0, ZoneOffset.UTC);
	}
}
