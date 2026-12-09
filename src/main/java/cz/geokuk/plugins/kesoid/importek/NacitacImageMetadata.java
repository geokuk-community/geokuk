package cz.geokuk.plugins.kesoid.importek;

import java.io.*;
import java.util.concurrent.Future;
import java.util.zip.ZipEntry;

import com.drew.imaging.ImageMetadataReader;
import com.drew.imaging.ImageProcessingException;
import com.drew.lang.GeoLocation;
import com.drew.metadata.Metadata;
import com.drew.metadata.exif.GpsDirectory;
import com.google.common.collect.ImmutableSet;
import com.google.common.io.Files;

import cz.geokuk.core.coordinates.Wgs;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class NacitacImageMetadata extends NacitacInputStream0 {



	private static final ImmutableSet<String> SUPPORTED_FILE_EXTENSIONS = ImmutableSet.of("jpg", "raw", "tif");

	@Override
	protected void nacti(final InputStream istm, final String name, final IImportBuilder builder, final Future<?> future) throws IOException {
		if (future != null && future.isCancelled()) {
			return;
		}
		BufferedInputStream bis;
		if (istm instanceof BufferedInputStream) {
			bis = (BufferedInputStream) istm;
		} else {
			bis = new BufferedInputStream(istm);
		}
		Metadata imageMetadata;
		try {
			imageMetadata = ImageMetadataReader.readMetadata(bis);
		} catch (final ImageProcessingException e) {
			log.error("The input stream for file " + name + "couldn't be loaded!", e);
			return;
		}
		final GpsDirectory gpsDirectory = imageMetadata.getFirstDirectoryOfType(GpsDirectory.class);
		if (gpsDirectory == null) {
			log.info("Image has no GPS metadata.");
			return;
		}
		final GeoLocation exifLocation = gpsDirectory.getGeoLocation();
		if (exifLocation != null) {
			final GpxWpt gpxWpt = new GpxWpt();
			gpxWpt.wgs = new Wgs(exifLocation.getLatitude(), exifLocation.getLongitude());
			gpxWpt.name = jmenoSouboru(name, File.separatorChar);
			gpxWpt.link.href = name;
			gpxWpt.desc = "EXIF coordinates";
			gpxWpt.type = "pic";
			gpxWpt.sym = "Photo";
			doplnZdrojAJmeno(gpxWpt, builder);
			builder.pridej(gpxWpt);
		} else {
			log.info("Image {} has GPS metadata, but no lat/lon information.", name);
		}
	}

	/**
	 * Jméno souboru bez cesty: část za posledním oddělovačem {@code oddelovac} nebo „/“. Fotka v zipu má cestu jako
	 * {@code C:\data\fotky.zip/DSC05432.jpg}, jméno pak vyjde stejně na všech systémech.
	 */
	static String jmenoSouboru(final String cesta, final char oddelovac) {
		return cesta.substring(Math.max(cesta.lastIndexOf('/'), cesta.lastIndexOf(oddelovac)) + 1);
	}

	@Override
	boolean umiNacist(final File file) {
		return umiNacist(file.getName());
	}

	@Override
	boolean umiNacist(final ZipEntry zipEntry) {
		return umiNacist(zipEntry.getName());
	}

	private boolean umiNacist(final String resourceName) {
		return SUPPORTED_FILE_EXTENSIONS.contains(Files.getFileExtension(resourceName.toLowerCase()));
	}

}
