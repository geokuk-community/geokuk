package cz.geokuk.plugins.kesoid.importek;

import java.io.*;
import java.util.*;
import java.util.concurrent.Future;
import java.util.function.Function;
import java.util.zip.ZipEntry;

import com.drew.imaging.*;
import com.drew.lang.GeoLocation;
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

	/** Přípony souborů, ve kterých se hledá poloha. PNG a WebP chybí: bývají to snímky obrazovky a obrázky z webu, ne fotky s GPS. */
	static final ImmutableSet<String> PRIPONY = ImmutableSet.of("jpg", "jpeg", "tif", "tiff", "heic", "heif", "avif", "raw", "cr2", "cr3", "nef", "nrw",
			"arw", "dng", "orf", "rw2", "raf", "pef", "srw");

	/** Fotky v zipu nejsou v indexu a čtou se při každém načtení celé, proto jen základní formáty. */
	private static final ImmutableSet<String> PRIPONY_V_ZIPU = ImmutableSet.of("jpg", "tif", "raw");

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
			try (FileInputStream fis = new FileInputStream(file); InputStream istm = wrapByProgressor(fis, file.toString(), progressModel)) {
				udaje = precti(istm, klic.velikost(), file.toString());
			}
			if (index != null) {
				index.uloz(klic, udaje);
			}
		}
		predej(udaje, file.toString(), builder);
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
		predej(precti(istm, NEZNAMA, name), name, builder);
	}

	@Override
	void uklid(final Collection<File> soubory, final Set<File> nedostupne) {
		if (index != null) {
			index.uklid(soubory, nedostupne);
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
		builder.pridej(new Fotka(bod(builder, name, udaje.poloha(), Fotka.NAZEV, Vyska.NEUVEDENA, null), name, udaje.porizeno(), udaje.orientace()));
	}

	/**
	 * @param delka
	 *            délka proudu; bez ní by se soubor založený na TIFF (většina RAW) přečetl celý
	 */
	static UdajeFotky precti(final InputStream istm, final long delka, final String name) throws IOException {
		final BufferedInputStream bis = istm instanceof final BufferedInputStream b ? b : new BufferedInputStream(istm);
		final Metadata metadata;
		try {
			final FileType typ = FileTypeDetector.detectFileType(bis);
			metadata = typ == FileType.Crx ? MetadataCr3.precti(bis) : ImageMetadataReader.readMetadata(bis, delka, typ);
		} catch (final ImageProcessingException e) {
			log.error("The input stream for file " + name + "couldn't be loaded!", e);
			return UdajeFotky.ZADNE;
		}
		final GpsDirectory gps = metadata.getFirstDirectoryOfType(GpsDirectory.class);
		final GeoLocation poloha = gps == null ? null : gps.getGeoLocation();
		final ExifSubIFDDirectory exif = metadata.getFirstDirectoryOfType(ExifSubIFDDirectory.class);
		final ExifIFD0Directory ifd0 = metadata.getFirstDirectoryOfType(ExifIFD0Directory.class);
		final Integer orientace = ifd0 == null ? null : ifd0.getInteger(ExifDirectoryBase.TAG_ORIENTATION);
		return new UdajeFotky(poloha == null ? null : new Wgs(poloha.getLatitude(), poloha.getLongitude()),
				exif == null ? null : exif.getString(ExifDirectoryBase.TAG_DATETIME_ORIGINAL),
				exif == null ? null : exif.getString(ExifDirectoryBase.TAG_TIME_ZONE_ORIGINAL),
				orientace == null ? 0 : orientace, metadata.containsDirectoryOfType(ExifThumbnailDirectory.class));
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

}
