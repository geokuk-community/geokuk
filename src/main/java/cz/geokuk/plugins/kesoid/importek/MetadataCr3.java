package cz.geokuk.plugins.kesoid.importek;

import java.io.*;
import java.nio.ByteBuffer;

import com.drew.lang.ByteArrayReader;
import com.drew.metadata.*;
import com.drew.metadata.exif.*;

/**
 * Metadata fotky Canon CR3. Soubor je kontejner ISO BMFF jako MP4; EXIF je v boxu {@code moov} v části označené UUID Canonu, rozdělený do boxů {@code CMT1} (IFD0),
 * {@code CMT2} (EXIF) a {@code CMT4} (GPS), každý jako samostatný TIFF. Knihovna metadata-extractor tuhle část nečte.
 */
final class MetadataCr3 {

	private static final long UUID_CANON_1 = 0x85c0b687820f11e0L;
	private static final long UUID_CANON_2 = 0x8111f4ce462b6a48L;
	/** Box {@code moov} má i s náhledem desítky kB; větší délka znamená poškozený soubor. */
	private static final int MAX_MOOV = 32 * 1024 * 1024;

	private MetadataCr3() {}

	static Metadata precti(final InputStream istm) throws IOException {
		final DataInputStream data = new DataInputStream(istm);
		while (true) {
			long delka = data.readInt() & 0xffffffffL;
			final int typ = data.readInt();
			int hlavicka = 8;
			if (delka == 1) {
				delka = data.readLong();
				hlavicka = 16;
			}
			final long obsah = delka - hlavicka;
			if (obsah < 0) {
				throw new IOException("Neplatná délka části souboru CR3");
			}
			if (typ == typ("moov")) {
				if (obsah > MAX_MOOV) {
					throw new IOException("Neplatná délka metadat souboru CR3");
				}
				final byte[] moov = new byte[(int) obsah];
				data.readFully(moov);
				final Metadata metadata = new Metadata();
				projdi(ByteBuffer.wrap(moov), metadata);
				return metadata;
			}
			data.skipNBytes(obsah);
		}
	}

	private static void projdi(final ByteBuffer boxy, final Metadata metadata) throws IOException {
		while (boxy.remaining() >= 8) {
			final int delka = boxy.getInt();
			final int typ = boxy.getInt();
			if (delka < 8 || delka - 8 > boxy.remaining()) {
				throw new IOException("Neplatná délka metadat souboru CR3");
			}
			final ByteBuffer obsah = boxy.slice(boxy.position(), delka - 8);
			boxy.position(boxy.position() + delka - 8);
			if (typ == typ("uuid") && obsah.remaining() >= 16 && obsah.getLong() == UUID_CANON_1 && obsah.getLong() == UUID_CANON_2) {
				projdi(obsah, metadata);
			} else if (typ == typ("CMT1")) {
				pridej(obsah, new ExifIFD0Directory(), metadata);
			} else if (typ == typ("CMT2")) {
				pridej(obsah, new ExifSubIFDDirectory(), metadata);
			} else if (typ == typ("CMT4")) {
				pridej(obsah, new GpsDirectory(), metadata);
			}
		}
	}

	/** Knihovna čte první IFD každého TIFFu jako IFD0, značky proto patří přenést do skutečného adresáře. */
	private static void pridej(final ByteBuffer tiff, final Directory cil, final Metadata metadata) {
		if (!tiff.hasRemaining()) {
			return;
		}
		final byte[] bajty = new byte[tiff.remaining()];
		tiff.get(bajty);
		final Metadata castecna = new Metadata();
		new ExifReader().extract(new ByteArrayReader(bajty), castecna);
		final Directory prvni = castecna.getFirstDirectoryOfType(ExifIFD0Directory.class);
		if (prvni == null) {
			return;
		}
		for (final Tag tag : prvni.getTags()) {
			cil.setObject(tag.getTagType(), prvni.getObject(tag.getTagType()));
		}
		metadata.addDirectory(cil);
	}

	private static int typ(final String nazev) {
		return nazev.charAt(0) << 24 | nazev.charAt(1) << 16 | nazev.charAt(2) << 8 | nazev.charAt(3);
	}
}
