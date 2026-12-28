package cz.geokuk.plugins.kesoid.importek;

import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Nejmenší soubory RAW s polohou 49° 30' 30" N, 16° 15' E, časem pořízení 1. 6. 2026 10:20:30 +02:00 a otočením 6. */
final class VzorkyFotek {

	static final double LAT = 49 + 30 / 60d + 30 / 3600d;
	static final double LON = 16.25;
	static final String PORIZENO = "2026:06:01 10:20:30";

	private record Znacka(int cislo, int typ, int pocet, byte[] data) {}

	private static final List<Znacka> IFD0 = List.of(text(0x010f, "Canon"), new Znacka(0x0112, 3, 1, new byte[] { 6, 0 }));
	private static final List<Znacka> EXIF = List.of(text(0x9003, PORIZENO), text(0x9011, "+02:00"));
	private static final List<Znacka> GPS = List.of(text(1, "N"), zlomky(2, 49, 30, 30), text(3, "E"), zlomky(4, 16, 15, 0));

	private VzorkyFotek() {}

	/** RAW založený na TIFF: metadata na začátku a za nimi {@code obrazovaData} bajtů. */
	static byte[] tiff(final int obrazovaData) {
		return tiff(null, EXIF, GPS, obrazovaData);
	}

	/** RAW jako NEF, DNG nebo ARW: před blokem Exif s časem pořízení je další blok Exif (obrazová data) bez času. */
	static byte[] tiffSDalsimBlokem() {
		return tiff(List.of(new Znacka(0x0100, 3, 1, new byte[] { (byte) 160, 0 })), EXIF, GPS, 0);
	}

	/** RAW s nulovým časem pořízení v prvním bloku Exif a platným v dalším. */
	static byte[] tiffSNulovymCasemVPrvnimBloku() {
		return tiff(List.of(text(0x9003, "0000:00:00 00:00:00")), EXIF, GPS, 0);
	}

	/** Fotka s časem pořízení zapsaným tak, jak je. */
	static byte[] sCasem(final String porizeno) {
		return tiff(null, List.of(text(0x9003, porizeno)), GPS, 0);
	}

	/**
	 * Fotka s polohou ve stupních, minutách a vteřinách; záporná čísla se zapíší se znaménkem.
	 *
	 * @param stranaSirky
	 *            zápis světové strany, null = chybí
	 */
	static byte[] sPolohou(final String stranaSirky, final int[] sirka, final String stranaDelky, final int[] delka) {
		final List<Znacka> gps = new ArrayList<>();
		if (stranaSirky != null) {
			gps.add(text(1, stranaSirky));
		}
		gps.add(zlomky(2, sirka));
		if (stranaDelky != null) {
			gps.add(text(3, stranaDelky));
		}
		gps.add(zlomky(4, delka));
		return tiff(null, EXIF, gps, 0);
	}

	private static byte[] tiff(final List<Znacka> dalsiBlok, final List<Znacka> exifZnacky, final List<Znacka> gpsZnacky, final int obrazovaData) {
		return tiff(dalsiBlok, List.of(), exifZnacky, gpsZnacky, obrazovaData);
	}

	/** @param gpsZnacky null = bez bloku GPS */
	private static byte[] tiff(final List<Znacka> dalsiBlok, final List<Znacka> ifd0Navic, final List<Znacka> exifZnacky, final List<Znacka> gpsZnacky,
			final int obrazovaData) {
		final List<Znacka> ifd0 = new ArrayList<>(IFD0);
		ifd0.addAll(ifd0Navic);
		final int pocetOdkazu = 1 + (dalsiBlok == null ? 0 : 1) + (gpsZnacky == null ? 0 : 1);
		final int dalsi = 8 + delka(ifd0, pocetOdkazu);
		final int exif = dalsiBlok == null ? dalsi : dalsi + delka(dalsiBlok, 0);
		final int gps = exif + delka(exifZnacky, 0);
		if (dalsiBlok != null) {
			ifd0.add(odkaz(0x014a, dalsi));
		}
		ifd0.add(odkaz(0x8769, exif));
		if (gpsZnacky != null) {
			ifd0.add(odkaz(0x8825, gps));
		}
		final ByteBuffer b = buffer(gps + (gpsZnacky == null ? 0 : delka(gpsZnacky, 0)) + obrazovaData);
		b.put(new byte[] { 'I', 'I', '*', 0 }).putInt(8);
		ifd(b, ifd0);
		if (dalsiBlok != null) {
			ifd(b, dalsiBlok);
		}
		ifd(b, exifZnacky);
		if (gpsZnacky != null) {
			ifd(b, gpsZnacky);
		}
		return b.array();
	}

	/** DNG z Androidu (DngCreator): čas pořízení i čas změny jen v IFD0, blok Exif bez času. */
	static byte[] dngSCasemVIfd0() {
		return tiff(null, List.of(text(0x0132, "2026:06:01 10:20:00"), text(0x9003, PORIZENO), text(0x9011, "+02:00")), List.of(text(0xa420, "dng")), GPS, 0);
	}

	/** Fotka, která má čas jen jako čas změny (DateTime) v IFD0. */
	static byte[] sCasemZmenyVIfd0() {
		return tiff(null, List.of(text(0x0132, PORIZENO), text(0x9010, "+01:00")), List.of(text(0xa420, "jpg")), GPS, 0);
	}

	/** Blok Exif s časem pořízení a k tomu jiný čas pořízení v IFD0. */
	static byte[] sCasemVExifIIfd0() {
		return tiff(null, List.of(text(0x9003, "2020:01:01 00:00:00")), EXIF, GPS, 0);
	}

	/** Snímek obrazovky PNG 1 × 1 px s časem pořízení v bloku eXIf, bez polohy. */
	static byte[] pngSCasem() throws IOException {
		final ByteArrayOutputStream png = new ByteArrayOutputStream();
		javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(1, 1, java.awt.image.BufferedImage.TYPE_INT_RGB), "png", png);
		final byte[] obrazek = png.toByteArray();
		final int zaIhdr = 8 + 8 + 13 + 4;
		final byte[] exif = tiff(null, List.of(), EXIF, null, 0);
		final ByteBuffer blok = ByteBuffer.allocate(12 + exif.length);
		blok.putInt(exif.length).put("eXIf".getBytes(StandardCharsets.US_ASCII)).put(exif);
		final java.util.zip.CRC32 crc = new java.util.zip.CRC32();
		crc.update(blok.array(), 4, 4 + exif.length);
		blok.putInt((int) crc.getValue());
		return spoj(Arrays.copyOf(obrazek, zaIhdr), blok.array(), Arrays.copyOfRange(obrazek, zaIhdr, obrazek.length));
	}

	static byte[] cr3() {
		final byte[] canon = spoj(HexFormat.of().parseHex("85c0b687820f11e08111f4ce462b6a48"), box("CNCV", new byte[30]), box("CMT1", samostatny(IFD0)),
				box("CMT2", samostatny(EXIF)), box("CMT4", samostatny(GPS)));
		return spoj(box("ftyp", "crx \0\0\0\1crx isom".getBytes(StandardCharsets.ISO_8859_1)), box("moov", spoj(box("uuid", canon), box("mvhd", new byte[100]))),
				box("mdat", new byte[1000]));
	}

	private static byte[] samostatny(final List<Znacka> znacky) {
		final ByteBuffer b = buffer(8 + delka(znacky, 0));
		b.put(new byte[] { 'I', 'I', '*', 0 }).putInt(8);
		ifd(b, znacky);
		return b.array();
	}

	private static byte[] box(final String typ, final byte[] obsah) {
		return spoj(ByteBuffer.allocate(4).putInt(8 + obsah.length).array(), typ.getBytes(StandardCharsets.ISO_8859_1), obsah);
	}

	private static byte[] spoj(final byte[]... casti) {
		final ByteArrayOutputStream vysledek = new ByteArrayOutputStream();
		for (final byte[] cast : casti) {
			vysledek.writeBytes(cast);
		}
		return vysledek.toByteArray();
	}

	private static ByteBuffer buffer(final int delka) {
		return ByteBuffer.allocate(delka).order(ByteOrder.LITTLE_ENDIAN);
	}

	private static Znacka text(final int cislo, final String text) {
		final byte[] data = (text + "\0").getBytes(StandardCharsets.US_ASCII);
		return new Znacka(cislo, 2, data.length, data);
	}

	/** Se záporným číslem jako SRATIONAL, jinak RATIONAL. */
	private static Znacka zlomky(final int cislo, final int... cela) {
		final ByteBuffer b = buffer(8 * cela.length);
		for (final int c : cela) {
			b.putInt(c).putInt(1);
		}
		return new Znacka(cislo, Arrays.stream(cela).anyMatch(c -> c < 0) ? 10 : 5, cela.length, b.array());
	}

	private static Znacka odkaz(final int cislo, final int kam) {
		return new Znacka(cislo, 4, 1, buffer(4).putInt(kam).array());
	}

	private static int delka(final List<Znacka> znacky, final int navic) {
		return 2 + 12 * (znacky.size() + navic) + 4 + znacky.stream().mapToInt(z -> z.data().length > 4 ? z.data().length : 0).sum();
	}

	private static void ifd(final ByteBuffer b, final List<Znacka> znacky) {
		int data = b.position() + 2 + 12 * znacky.size() + 4;
		b.putShort((short) znacky.size());
		for (final Znacka z : znacky) {
			b.putShort((short) z.cislo()).putShort((short) z.typ()).putInt(z.pocet());
			if (z.data().length > 4) {
				b.putInt(data);
				b.put(data, z.data());
				data += z.data().length;
			} else {
				b.put(Arrays.copyOf(z.data(), 4));
			}
		}
		b.putInt(0);
		b.position(data);
	}
}
