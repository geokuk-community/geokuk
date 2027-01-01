package cz.geokuk.plugins.kesoid.kind.photo;

import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.List;

import javax.imageio.*;
import javax.imageio.stream.ImageInputStream;

import com.drew.imaging.*;
import com.drew.metadata.Directory;
import com.drew.metadata.exif.ExifDirectoryBase;
import com.drew.metadata.exif.ExifThumbnailDirectory;

/**
 * Zmenšený obrázek ze souboru fotky. JPG a TIFF se zmenšují při čtení, z RAW se bere vložený náhled JPG. HEIC a AVIF Java číst neumí.
 */
final class ObrazekFotky {

	/** Náhled v CR3 začíná za metadaty, před obrazovými daty. */
	private static final int HLEDANI_V_CR3 = 1 << 20;
	private static final int NEJDELSI_VLOZENY = 64 << 20;
	/** Kde má RAF velkými bajty zapsaný začátek a délku vloženého JPG. */
	private static final int RAF_JPG = 84;

	private record CastSouboru(long zacatek, long delka) {}

	/** Formáty, ze kterých náhled udělat nejde. */
	private static final Set<String> BEZ_NAHLEDU = Set.of("heic", "heif", "avif");

	/** Text na plátno místo obrázku u fotky, ze které náhled udělat nejde; null u ostatních. */
	static String zpravaBezNahledu(final String cesta) {
		final int tecka = cesta.lastIndexOf('.');
		final String pripona = tecka < 0 ? "" : cesta.substring(tecka + 1).toLowerCase(Locale.ROOT);
		return BEZ_NAHLEDU.contains(pripona) ? "Náhled fotky " + pripona.toUpperCase(Locale.ROOT) + " není k dispozici. Fotku zobrazí tlačítko Otevřít." : null;
	}

	/**
	 * Přečtený obrázek a delší strana fotky v souboru, ze které se četl (u RAW vloženého JPG).
	 *
	 * @param puvodniDelsi
	 *            delší strana před zmenšením, otočení ji nemění
	 */
	record Nacteny(BufferedImage obrazek, int puvodniDelsi) {
		/** Obrázek, který se nezmenšoval; null zůstane null. */
		static Nacteny z(final BufferedImage obrazek) {
			return obrazek == null ? null : new Nacteny(obrazek, Math.max(obrazek.getWidth(), obrazek.getHeight()));
		}
	}

	private ObrazekFotky() {}

	/**
	 * @param orientace
	 *            otočení podle EXIF, 1 až 8, jiné hodnoty = neotočené
	 * @param strana
	 *            nejvyšší délka delší strany
	 * @return null, když v souboru není obrázek, který jde přečíst
	 */
	static BufferedImage nacti(final File soubor, final int orientace, final int strana) throws IOException {
		final Nacteny n = nactiSPuvodni(soubor, orientace, strana);
		return n == null ? null : n.obrazek();
	}

	/** Jako {@link #nacti(File, int, int)}, navíc s delší stranou fotky v souboru. */
	static Nacteny nactiSPuvodni(final File soubor, final int orientace, final int strana) throws IOException {
		final FileType typ;
		try (InputStream istm = new BufferedInputStream(new FileInputStream(soubor))) {
			typ = FileTypeDetector.detectFileType(istm);
		}
		final boolean tif = soubor.getName().toLowerCase(Locale.ROOT).matches(".*\\.tiff?");
		final Nacteny obrazek = switch (typ) {
		case Tiff, Arw, Cr2, Nef, Orf, Rw2 -> tif ? cely(soubor, strana) : vlozeny(soubor, castiTiff(soubor), strana);
		case Crx -> vlozeny(soubor, castiCr3(soubor), strana);
		case Raf -> vlozeny(soubor, castiRaf(soubor), strana);
		default -> cely(soubor, strana);
		};
		return obrazek == null ? null : new Nacteny(otocAZmensi(obrazek.obrazek(), orientace, strana), obrazek.puvodniDelsi());
	}

	private static Nacteny cely(final File soubor, final int strana) throws IOException {
		try (ImageInputStream vstup = ImageIO.createImageInputStream(soubor)) {
			return precti(vstup, strana, 0);
		}
	}

	/** Nejmenší z vložených obrázků, který na náhled stačí, jinak největší. */
	private static Nacteny vlozeny(final File soubor, final List<CastSouboru> casti, final int strana) throws IOException {
		casti.sort(Comparator.comparingLong(CastSouboru::delka));
		Nacteny nejlepsi = null;
		try (RandomAccessFile f = new RandomAccessFile(soubor, "r")) {
			for (final CastSouboru c : casti) {
				if (c.zacatek() < 0 || c.delka() < 4 || c.delka() > NEJDELSI_VLOZENY || c.zacatek() > f.length() - c.delka()) {
					continue;
				}
				final byte[] data = new byte[(int) c.delka()];
				f.seek(c.zacatek());
				f.readFully(data);
				if ((data[0] & 0xff) != 0xff || (data[1] & 0xff) != 0xd8) {
					continue;
				}
				try (ImageInputStream vstup = ImageIO.createImageInputStream(new ByteArrayInputStream(data))) {
					final Nacteny obrazek = precti(vstup, strana, strana);
					if (obrazek != null) {
						return obrazek;
					}
					vstup.seek(0);
					nejlepsi = precti(vstup, strana, 0);
				} catch (final IIOException e) {
					// Obrazová data RAW bývají bezeztrátový JPG, který Java nepřečte; zkusí se další.
				}
			}
		}
		return nejlepsi;
	}

	/** Přečte obrázek zmenšený nejvýš na dvojnásobek náhledu; null, když ho Java neumí nebo má delší stranu kratší než {@code nejmene}. */
	private static Nacteny precti(final ImageInputStream vstup, final int strana, final int nejmene) throws IOException {
		final Iterator<ImageReader> ctecky = ImageIO.getImageReaders(vstup);
		if (!ctecky.hasNext()) {
			return null;
		}
		final ImageReader ctecka = ctecky.next();
		try {
			ctecka.setInput(vstup, true, true);
			final int delsi = Math.max(ctecka.getWidth(0), ctecka.getHeight(0));
			if (delsi < nejmene) {
				return null;
			}
			final int krok = Math.max(1, delsi / (2 * strana));
			final ImageReadParam param = ctecka.getDefaultReadParam();
			param.setSourceSubsampling(krok, krok, 0, 0);
			return new Nacteny(ctecka.read(0, param), delsi);
		} finally {
			ctecka.dispose();
		}
	}

	private static List<CastSouboru> castiTiff(final File soubor) throws IOException {
		final List<CastSouboru> casti = new ArrayList<>();
		try {
			for (final ExifDirectoryBase d : ImageMetadataReader.readMetadata(soubor).getDirectoriesOfType(ExifDirectoryBase.class)) {
				pridej(casti, d, ExifThumbnailDirectory.TAG_THUMBNAIL_OFFSET, ExifThumbnailDirectory.TAG_THUMBNAIL_LENGTH);
				pridej(casti, d, ExifDirectoryBase.TAG_STRIP_OFFSETS, ExifDirectoryBase.TAG_STRIP_BYTE_COUNTS);
			}
		} catch (final ImageProcessingException e) {
			throw new IOException(e);
		}
		return casti;
	}

	private static void pridej(final List<CastSouboru> casti, final Directory d, final int zacatek, final int delka) {
		final Long z = d.getLongObject(zacatek);
		final Long n = d.getLongObject(delka);
		if (z != null && n != null) {
			casti.add(new CastSouboru(z, n));
		}
	}

	/** Část PRVW: délka, typ, 12 bajtů s rozměry, délka JPG a JPG. */
	private static List<CastSouboru> castiCr3(final File soubor) throws IOException {
		final List<CastSouboru> casti = new ArrayList<>();
		final byte[] zacatek;
		try (InputStream istm = new FileInputStream(soubor)) {
			zacatek = istm.readNBytes(HLEDANI_V_CR3);
		}
		final int prvw = new String(zacatek, StandardCharsets.ISO_8859_1).indexOf("PRVW");
		if (prvw >= 0 && prvw + 20 <= zacatek.length) {
			casti.add(new CastSouboru(prvw + 20, java.nio.ByteBuffer.wrap(zacatek).getInt(prvw + 16)));
		}
		return casti;
	}

	private static List<CastSouboru> castiRaf(final File soubor) throws IOException {
		final List<CastSouboru> casti = new ArrayList<>();
		try (RandomAccessFile f = new RandomAccessFile(soubor, "r")) {
			f.seek(RAF_JPG);
			casti.add(new CastSouboru(f.readInt(), f.readInt()));
		}
		return casti;
	}

	private static BufferedImage otocAZmensi(final BufferedImage obrazek, final int orientace, final int strana) {
		final int w = obrazek.getWidth();
		final int h = obrazek.getHeight();
		final double meritko = Math.min(1, (double) strana / Math.max(w, h));
		final int sirka = Math.max(1, (int) Math.round(w * meritko));
		final int vyska = Math.max(1, (int) Math.round(h * meritko));
		final boolean naVysku = orientace >= 5 && orientace <= 8;
		final BufferedImage vysledek = new BufferedImage(naVysku ? vyska : sirka, naVysku ? sirka : vyska, BufferedImage.TYPE_INT_RGB);
		final Graphics2D g = vysledek.createGraphics();
		g.setColor(Color.WHITE);
		g.fillRect(0, 0, vysledek.getWidth(), vysledek.getHeight());
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		g.transform(otoceni(orientace, sirka, vyska));
		g.drawImage(obrazek, 0, 0, sirka, vyska, null);
		g.dispose();
		return vysledek;
	}

	/** Převod z uloženého obrázku {@code w × h} na správně otočený. */
	private static AffineTransform otoceni(final int orientace, final int w, final int h) {
		return switch (orientace) {
		case 2 -> new AffineTransform(-1, 0, 0, 1, w, 0);
		case 3 -> new AffineTransform(-1, 0, 0, -1, w, h);
		case 4 -> new AffineTransform(1, 0, 0, -1, 0, h);
		case 5 -> new AffineTransform(0, 1, 1, 0, 0, 0);
		case 6 -> new AffineTransform(0, 1, -1, 0, h, 0);
		case 7 -> new AffineTransform(0, -1, -1, 0, h, w);
		case 8 -> new AffineTransform(0, -1, 1, 0, 0, w);
		default -> new AffineTransform();
		};
	}
}
