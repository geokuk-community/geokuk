package cz.geokuk.plugins.kesoid.importek;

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
 */
record UdajeFotky(Wgs poloha, String porizeno, String posun, int orientace) {

	static final UdajeFotky ZADNE = new UdajeFotky(null, null, null, 0);
}
