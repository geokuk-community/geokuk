package cz.geokuk.plugins.kesoid.importek;

import java.io.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.Future;
import java.util.function.Function;
import java.util.zip.ZipEntry;

import com.drew.imaging.*;
import com.drew.lang.Rational;
import com.drew.metadata.Metadata;
import com.drew.metadata.exif.*;
import com.google.common.collect.ImmutableSet;
import com.google.common.io.Files;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.framework.ProgressModel;
import cz.geokuk.plugins.kesoid.sestaveni.Vyska;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class NacitacImageMetadata extends NacitacInputStream0 {

	/** Přípony souborů, ve kterých se hledá poloha a čas pořízení; PNG bývá snímek obrazovky, k nálezu patří podle času. WebP chybí, bývá to obrázek z webu. */
	static final ImmutableSet<String> PRIPONY = ImmutableSet.of("jpg", "jpeg", "tif", "tiff", "heic", "heif", "avif", "raw", "cr2", "cr3", "nef", "nrw",
			"arw", "dng", "orf", "rw2", "raf", "pef", "srw", "png");

	/** Ve složce GPX bývají PNG obrázky k listingům, ne snímky z výletu. */
	static final ImmutableSet<String> PRIPONY_VE_SLOZCE_GPX = ImmutableSet.copyOf(PRIPONY.stream().filter(p -> !p.equals("png")).iterator());

	/** Fotky v zipu nejsou v indexu a čtou se při každém načtení celé, proto jen základní formáty. */
	private static final ImmutableSet<String> PRIPONY_V_ZIPU = ImmutableSet.of("jpg", "tif", "raw");

	/** Čas pořízení pro fotku na mapě vždy v zápisu EXIF, ať ho zapsal kdokoli. */
	private static final DateTimeFormatter CAS_EXIF = DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss");

	/** Délka proudu, kterou neznáme. */
	private static final long NEZNAMA = -1;

	/** null = každá fotka se čte vždy znovu. */
	private final IndexFotek index;
	/** Čas změny a velikost fotek z posledního skenu, ať se nemusí zjišťovat znovu. */
	private volatile Function<File, IndexFotek.Klic> klicZeSkenu = f -> null;

	NacitacImageMetadata() {
		this(null);
	}

	NacitacImageMetadata(final IndexFotek index) {
		this.index = index;
	}

	@Override
	protected void nacti(final File file, final IImportBuilder builder, final Future<?> future, final ProgressModel progressModel) throws IOException {
		if (future != null && future.isCancelled()) {
			return;
		}
		UdajeFotky udaje = zIndexu(file);
		if (udaje == null) {
			final IndexFotek.Klic klic = IndexFotek.Klic.z(file);
			try (InputStream fis = otevri(file); InputStream istm = wrapByProgressor(fis, file.toString(), progressModel)) {
				udaje = precti(istm, klic.velikost(), file.toString());
			} catch (final NeznamyFormat e) {
				// Nečitelné fotky pamatuje a hlásí jen zdroj fotek; obrázek ve složce GPX se do indexu zapíše bez údajů a znovu se nečte.
				if (sbirajiSeChyby()) {
					throw e;
				}
				log.info("Fotka {} má neznámý formát: {}", file, e.getMessage());
				udaje = UdajeFotky.ZADNE;
			}
			if (index != null) {
				index.uloz(klic, udaje);
			}
		}
		predej(udaje, file.toString(), builder);
	}

	/** V testu jde podvrhnout výpadek čtení. */
	InputStream otevri(final File file) throws IOException {
		return new FileInputStream(file);
	}

	/** Fotka se nezměnila od chvíle, kdy se přečetla, a znovu se číst nebude. */
	boolean jeVIndexu(final File fotka) {
		return zIndexu(fotka) != null;
	}

	boolean jeVIndexu(final IndexFotek.Klic klic) {
		return index != null && index.najdi(klic) != null;
	}

	/** @param klice čas změny a velikost fotky ze skenu, null u fotky, kterou sken nezná */
	void setKlicZeSkenu(final Function<File, IndexFotek.Klic> klice) {
		klicZeSkenu = klice;
	}

	/** Klíč ze skenu stačí; jen když nesedí (jiná přesnost času), zjistí se čas a velikost ze souboru. */
	private UdajeFotky zIndexu(final File fotka) {
		if (index == null) {
			return null;
		}
		final IndexFotek.Klic zeSkenu = klicZeSkenu.apply(fotka);
		final UdajeFotky udaje = zeSkenu == null ? null : index.najdi(zeSkenu);
		if (udaje != null) {
			return udaje;
		}
		final IndexFotek.Klic zeSouboru = IndexFotek.Klic.z(fotka);
		return zeSouboru.equals(zeSkenu) ? null : index.najdi(zeSouboru);
	}

	@Override
	protected void nacti(final InputStream istm, final String name, final IImportBuilder builder, final Future<?> future) throws IOException {
		if (future != null && future.isCancelled()) {
			return;
		}
		try {
			predej(precti(istm, NEZNAMA, name), name, builder);
		} catch (final NeznamyFormat e) {
			log.info("Fotka {} má neznámý formát: {}", name, e.getMessage());
		}
	}

	@Override
	void uklid(final Collection<File> soubory, final Set<File> nedostupne, final OblastUklidu oblast) {
		if (index != null) {
			index.uklid(soubory, nedostupne, oblast);
		}
	}

	@Override
	void poNacteni() {
		if (index != null) {
			index.zavri();
		}
	}

	private static void predej(final UdajeFotky udaje, final String name, final IImportBuilder builder) {
		if (udaje.poloha() == null) {
			log.debug("Image {} has no GPS position.", name);
			return;
		}
		final LocalDateTime porizeno = udaje.casPorizeni();
		builder.pridej(new Fotka(bod(builder, name, udaje.poloha(), Fotka.NAZEV, Vyska.NEUVEDENA, null), name, porizeno == null ? null : CAS_EXIF.format(porizeno), udaje.orientace()));
	}

	/**
	 * @param delka
	 *            délka proudu; bez ní by se soubor založený na TIFF (většina RAW) přečetl celý
	 */
	static UdajeFotky precti(final InputStream istm, final long delka, final String name) throws IOException {
		final HlidanyProud hlidany = new HlidanyProud(istm);
		final BufferedInputStream bis = new BufferedInputStream(hlidany);
		final Metadata metadata;
		try {
			final FileType typ = FileTypeDetector.detectFileType(bis);
			metadata = typ == FileType.Crx ? MetadataCr3.precti(bis) : ImageMetadataReader.readMetadata(bis, delka, typ);
		} catch (final ImageProcessingException e) {
			hlidany.vyhodChybu();
			throw new NeznamyFormat(e.getMessage());
		}
		hlidany.vyhodChybu();
		final GpsDirectory gps = metadata.getFirstDirectoryOfType(GpsDirectory.class);
		final ExifIFD0Directory ifd0 = metadata.getFirstDirectoryOfType(ExifIFD0Directory.class);
		final Integer orientace = ifd0 == null ? null : ifd0.getInteger(ExifDirectoryBase.TAG_ORIENTATION);
		final String[] cas = casPorizeni(metadata, ifd0);
		return new UdajeFotky(gps == null ? null : poloha(gps), cas[0], cas[1], orientace == null ? 0 : orientace,
				metadata.containsDirectoryOfType(ExifThumbnailDirectory.class));
	}

	/**
	 * Čas pořízení a posun od UTC; DNG z Androidu má čas pořízení jen v IFD0. Čas změny (DateTime) se nebere, mění ho editory.
	 *
	 * @return pole o dvou prvcích, prvky mohou být null
	 */
	private static String[] casPorizeni(final Metadata metadata, final ExifIFD0Directory ifd0) {
		final ExifSubIFDDirectory exif = blokSCasem(metadata);
		final String zExif = exif == null ? null : exif.getString(ExifDirectoryBase.TAG_DATETIME_ORIGINAL);
		if (UdajeFotky.casPorizeni(zExif) == null && ifd0 != null) {
			final String puvodni = ifd0.getString(ExifDirectoryBase.TAG_DATETIME_ORIGINAL);
			if (UdajeFotky.casPorizeni(puvodni) != null) {
				return new String[] { puvodni, ifd0.getString(ExifDirectoryBase.TAG_TIME_ZONE_ORIGINAL) };
			}
		}
		return new String[] { zExif, exif == null ? null : exif.getString(ExifDirectoryBase.TAG_TIME_ZONE_ORIGINAL) };
	}

	/** RAW (NEF, DNG, ARW) má víc bloků Exif a čas pořízení nebývá v prvním; přednost má blok s platným časem. */
	private static ExifSubIFDDirectory blokSCasem(final Metadata metadata) {
		ExifSubIFDDirectory sCasem = null;
		for (final ExifSubIFDDirectory blok : metadata.getDirectoriesOfType(ExifSubIFDDirectory.class)) {
			final String cas = blok.getString(ExifDirectoryBase.TAG_DATETIME_ORIGINAL);
			if (UdajeFotky.casPorizeni(cas) != null) {
				return blok;
			}
			if (sCasem == null && cas != null) {
				sCasem = blok;
			}
		}
		return sCasem;
	}

	/** Poloha z GPS, null bez světových stran nebo mimo rozsah; stranu některé programy píšou slovem a k ní i záporná čísla. */
	static Wgs poloha(final GpsDirectory gps) {
		final Double sirka = stupne(gps.getRationalArray(GpsDirectory.TAG_LATITUDE), gps.getString(GpsDirectory.TAG_LATITUDE_REF), 'N', 'S', 90);
		final Double delka = stupne(gps.getRationalArray(GpsDirectory.TAG_LONGITUDE), gps.getString(GpsDirectory.TAG_LONGITUDE_REF), 'E', 'W', 180);
		return sirka == null || delka == null ? null : new Wgs(sirka, delka);
	}

	private static Double stupne(final Rational[] cisla, final String strana, final char kladna, final char zaporna, final double nejvic) {
		if (cisla == null || cisla.length != 3 || strana == null || strana.isBlank()) {
			return null;
		}
		final char s = Character.toUpperCase(strana.strip().charAt(0));
		if (s != kladna && s != zaporna) {
			return null;
		}
		final double hodnota = Math.abs(cisla[0].doubleValue()) + Math.abs(cisla[1].doubleValue()) / 60 + Math.abs(cisla[2].doubleValue()) / 3600;
		if (!(hodnota <= nejvic)) {
			return null;
		}
		return s == zaporna ? -hodnota : hodnota;
	}

	@Override
	boolean umiNacist(final File file) {
		return jeFotka(file);
	}

	/** Podle přípony; fotka v zipu je součást zdroje zip. */
	static boolean jeFotka(final File soubor) {
		return PRIPONY.contains(pripona(soubor.getName()));
	}

	@Override
	boolean umiNacist(final ZipEntry zipEntry) {
		return PRIPONY_V_ZIPU.contains(pripona(zipEntry.getName()));
	}

	static String pripona(final String jmeno) {
		return Files.getFileExtension(jmeno.toLowerCase(Locale.ROOT));
	}

	/** Soubor s příponou fotky v neznámém formátu (poškozený nebo jiný typ souboru); do indexu se nezapíše a počítá se mezi nepřečtené fotky. */
	static final class NeznamyFormat extends IOException {
		private static final long serialVersionUID = 1L;

		NeznamyFormat(final String podrobnosti) {
			super("Neznámý formát souboru" + (podrobnosti == null ? "" : " (" + podrobnosti + ")"));
		}

		/** Zásobník nic neřekne, chyba je v souboru. */
		@Override
		public synchronized Throwable fillInStackTrace() {
			return this;
		}

		static boolean je(final Throwable chyba) {
			for (Throwable t = chyba; t != null; t = t.getCause()) {
				if (t instanceof NeznamyFormat) {
					return true;
				}
			}
			return false;
		}
	}

	/** Knihovna u HEIC a AVIF chybu čtení spolkne a vrátí metadata bez údajů; fotka by se tak do indexu zapsala jako prázdná. */
	private static final class HlidanyProud extends FilterInputStream {
		private IOException chyba;

		HlidanyProud(final InputStream in) {
			super(in);
		}

		@Override
		public int read() throws IOException {
			try {
				return super.read();
			} catch (final IOException e) {
				throw zapamatuj(e);
			}
		}

		@Override
		public int read(final byte[] b, final int off, final int len) throws IOException {
			try {
				return super.read(b, off, len);
			} catch (final IOException e) {
				throw zapamatuj(e);
			}
		}

		@Override
		public long skip(final long n) throws IOException {
			try {
				return super.skip(n);
			} catch (final IOException e) {
				throw zapamatuj(e);
			}
		}

		private IOException zapamatuj(final IOException e) {
			if (chyba == null) {
				chyba = e;
			}
			return e;
		}

		void vyhodChybu() throws IOException {
			if (chyba != null) {
				throw chyba;
			}
		}
	}
}
