package cz.geokuk.plugins.kesoid.kind.photo;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

import javax.imageio.ImageIO;

/** Obrázky se čtyřmi barevnými čtvrtinami a soubory RAW, které je mají jako vložený náhled. */
final class ObrazkyProTesty {

	/** Čtvrtiny: vlevo nahoře, vpravo nahoře, vlevo dole, vpravo dole. */
	static final Color[] BARVY = { Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW };

	private ObrazkyProTesty() {}

	static byte[] obrazek(final int w, final int h, final String format) throws IOException {
		final BufferedImage obrazek = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
		final Graphics2D g = obrazek.createGraphics();
		for (int i = 0; i < 4; i++) {
			g.setColor(BARVY[i]);
			g.fillRect(i % 2 * w / 2, i / 2 * h / 2, w - w / 2, h - h / 2);
		}
		g.dispose();
		final ByteArrayOutputStream vystup = new ByteArrayOutputStream();
		if (!ImageIO.write(obrazek, format, vystup)) {
			throw new IOException("Formát " + format + " nejde zapsat");
		}
		return vystup.toByteArray();
	}

	/** RAW založený na TIFF, každý z obrázků je v jednom adresáři: první jako pás, druhý jako náhled. */
	static byte[] tiff(final byte[] pas, final byte[] nahled) {
		final int ifd1 = 8 + 2 + 2 * 12 + 4;
		final int data = ifd1 + 2 + 2 * 12 + 4;
		final ByteBuffer b = ByteBuffer.allocate(data + pas.length + nahled.length);
		b.put(new byte[] { 'M', 'M', 0, '*' }).putInt(8);
		adresar(b, 0x111, data, 0x117, pas.length, ifd1);
		adresar(b, 0x201, data + pas.length, 0x202, nahled.length, 0);
		return b.put(pas).put(nahled).array();
	}

	private static void adresar(final ByteBuffer b, final int znackaZacatku, final int zacatek, final int znackaDelky, final int delka, final int dalsi) {
		b.putShort((short) 2);
		b.putShort((short) znackaZacatku).putShort((short) 4).putInt(1).putInt(zacatek);
		b.putShort((short) znackaDelky).putShort((short) 4).putInt(1).putInt(delka);
		b.putInt(dalsi);
	}

	static byte[] cr3(final byte[] nahled) {
		final ByteBuffer b = ByteBuffer.allocate(24 + 100 + 24 + nahled.length);
		b.putInt(24).put(ascii("ftypcrx \0\0\0\1crx isom"));
		b.position(124);
		b.putInt(24 + nahled.length).put(ascii("PRVW")).putInt(0).putShort((short) 1).putShort((short) 1620).putShort((short) 1080).putShort((short) 1);
		return b.putInt(nahled.length).put(nahled).array();
	}

	static byte[] raf(final byte[] nahled) {
		final ByteBuffer b = ByteBuffer.allocate(200 + nahled.length);
		b.put(ascii("FUJIFILMCCD-RAW 0201")).putInt(84, 200).putInt(88, nahled.length);
		return b.put(200, nahled).array();
	}

	private static byte[] ascii(final String text) {
		return text.getBytes(StandardCharsets.ISO_8859_1);
	}
}
