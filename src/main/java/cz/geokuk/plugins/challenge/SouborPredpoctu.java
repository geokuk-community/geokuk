package cz.geokuk.plugins.challenge;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.zip.CRC32;

import lombok.extern.slf4j.Slf4j;

/**
 * Soubor s předpočítanými klasifikacemi keší: hlavička (značka, verze formátu, klíč), počet záznamů, záznamy (otisk kódu keše, šířka a délka v miliontinách stupně,
 * klasifikace) a CRC32 všeho předchozího. Neplatný, poškozený nebo cizí (jiný klíč) soubor se čte jako nepřítomný.
 */
@Slf4j
final class SouborPredpoctu {

	private static final int ZNACKA = 0x474B5043; // GKPC
	private static final int FORMAT = 1;
	private static final int BAJTU_ZAZNAMU = 8 + 4 + 4 + 2;
	private static final int ZAZNAMU_V_BLOKU = 4096;
	private static final int NEJVIC_ZAZNAMU = 20_000_000;

	/** Jméno souboru předpočtu; dočasný soubor má navíc {@code .new}. */
	static final java.util.regex.Pattern JMENO = java.util.regex.Pattern.compile("challenge-[0-9a-f]{8}-\\d+\\.bin");
	static final java.util.regex.Pattern JMENO_DOCASNE = java.util.regex.Pattern.compile("challenge-[0-9a-f]{8}-\\d+\\.bin\\.new");

	/** Záznamy v pořadí vložení, viz {@link Hledani}. Index podle otisku kódu keše vznikne, až když je potřeba. */
	static final class Tabulka {
		static final int NENI = Integer.MIN_VALUE;

		/** Záznam jsou tři čísla vedle sebe: otisk, poloha a klasifikace. */
		private static final int CISEL_ZAZNAMU = 3;

		private long[] zaznamy;
		private int pocet;
		/** Otevřené adresování: pořadí záznamu + 1, nula je volné místo; null, dokud není potřeba. */
		private volatile int[] index;

		Tabulka(final int ocekavanyPocet) {
			zaznamy = new long[CISEL_ZAZNAMU * Math.max(16, ocekavanyPocet)];
		}

		int pocet() {
			return pocet;
		}

		void vloz(final long otisk, final int mikroLat, final int mikroLon, final short klasifikace) {
			final int z = CISEL_ZAZNAMU * pocet;
			if (z == zaznamy.length) {
				zaznamy = Arrays.copyOf(zaznamy, CISEL_ZAZNAMU * (pocet + (pocet >> 1)));
			}
			zaznamy[z] = nenulovy(otisk);
			zaznamy[z + 1] = poloha(mikroLat, mikroLon);
			zaznamy[z + 2] = klasifikace;
			pocet++;
			index = null;
		}

		/** Klasifikace uložená pro keš s tímto otiskem a těmito souřadnicemi; jinak {@link #NENI}. */
		int najdi(final long otisk, final int mikroLat, final int mikroLon) {
			return kod(poradi(nenulovy(otisk)), mikroLat, mikroLon);
		}

		private int kod(final int i, final int mikroLat, final int mikroLon) {
			return i >= 0 && zaznamy[CISEL_ZAZNAMU * i + 1] == poloha(mikroLat, mikroLon) ? (int) zaznamy[CISEL_ZAZNAMU * i + 2] : NENI;
		}

		private long otisk(final int i) {
			return zaznamy[CISEL_ZAZNAMU * i];
		}

		private static long poloha(final int mikroLat, final int mikroLon) {
			return (long) mikroLat << 32 | mikroLon & 0xFFFFFFFFL;
		}

		private static long nenulovy(final long otisk) {
			return otisk == 0 ? 1 : otisk;
		}

		/** Pořadí záznamu s tímto otiskem, nebo -1. */
		private int poradi(final long o) {
			int[] ix = index;
			if (ix == null) {
				ix = vytvorIndex();
				index = ix;
			}
			return ix[misto(ix, o)] - 1;
		}

		private int[] vytvorIndex() {
			int kapacita = 16;
			while (kapacita < pocet / 0.65 + 1) {
				kapacita <<= 1;
			}
			final int[] novy = new int[kapacita];
			for (int i = 0; i < pocet; i++) {
				novy[misto(novy, otisk(i))] = i + 1;
			}
			return novy;
		}

		private int misto(final int[] ix, final long o) {
			final int maska = ix.length - 1;
			int i = (int) (o ^ o >>> 32) & maska;
			while (ix[i] != 0 && otisk(ix[i] - 1) != o) {
				i = i + 1 & maska;
			}
			return i;
		}

		private void zapis(final DataOutputStream out) throws IOException {
			final ByteBuffer blok = ByteBuffer.allocate(ZAZNAMU_V_BLOKU * BAJTU_ZAZNAMU);
			for (int i = 0; i < pocet; i++) {
				final int z = CISEL_ZAZNAMU * i;
				// poloha je šířka a délka po čtyřech bajtech
				blok.putLong(zaznamy[z]).putLong(zaznamy[z + 1]).putShort((short) zaznamy[z + 2]);
				if (!blok.hasRemaining() || i == pocet - 1) {
					out.write(blok.array(), 0, blok.position());
					blok.clear();
				}
			}
		}
	}

	/**
	 * Hledání záznamů při průchodu kešemi. Dokud se keše nenačtou znovu, jdou v pořadí záznamů, takže se nejdřív zkusí několik dalších v řadě; index, který čte paměť na
	 * přeskáčku, se použije, jen když se pořadí liší (načtením se zamíchá). Patří jednomu průchodu v jednom vlákně.
	 */
	static final class Hledani {
		private static final int DOPREDU = 4;

		private final Tabulka tabulka;
		private int dalsi;

		Hledani(final Tabulka tabulka) {
			this.tabulka = tabulka;
		}

		/** Jako {@link Tabulka#najdi(long, int, int)}. */
		int najdi(final long otisk, final int mikroLat, final int mikroLon) {
			final long o = Tabulka.nenulovy(otisk);
			final int konec = Math.min(dalsi + DOPREDU, tabulka.pocet);
			for (int i = dalsi; i < konec; i++) {
				if (tabulka.otisk(i) == o) {
					dalsi = i + 1;
					return tabulka.kod(i, mikroLat, mikroLon);
				}
			}
			final int i = tabulka.poradi(o);
			if (i >= 0) {
				dalsi = i + 1;
			}
			return tabulka.kod(i, mikroLat, mikroLon);
		}
	}

	private SouborPredpoctu() {}

	/** Otisk kódu keše (FNV-1a, 64 bitů). */
	static long otisk(final String id) {
		long h = 0xcbf29ce484222325L;
		for (int i = 0; i < id.length(); i++) {
			h ^= id.charAt(i);
			h *= 0x100000001b3L;
		}
		return h;
	}

	static int mikrostupne(final double stupne) {
		return (int) Math.round(stupne * 1e6);
	}

	/** Načte tabulku; null, když soubor není, je poškozený nebo patří k jinému klíči. */
	static Tabulka nacti(final Path soubor, final String klic) {
		if (!Files.isRegularFile(soubor)) {
			return null;
		}
		final CRC32 crc = new CRC32();
		try (DataInputStream in = new DataInputStream(new java.util.zip.CheckedInputStream(new BufferedInputStream(Files.newInputStream(soubor), 1 << 16), crc))) {
			if (in.readInt() != ZNACKA || in.readInt() != FORMAT) {
				return null;
			}
			if (!klic.equals(in.readUTF())) {
				return null;
			}
			final int pocet = in.readInt();
			// Velikost souboru musí odpovídat počtu záznamů, ještě než se pro ně cokoli alokuje; poškozená hlavička tak nemůže vyžádat obří tabulku.
			if (pocet < 0 || pocet > NEJVIC_ZAZNAMU || Files.size(soubor) != hlavicka(klic) + (long) pocet * BAJTU_ZAZNAMU + 4) {
				return null;
			}
			final Tabulka t = new Tabulka(pocet);
			final byte[] blok = new byte[ZAZNAMU_V_BLOKU * BAJTU_ZAZNAMU];
			for (int precteno = 0; precteno < pocet;) {
				final int n = Math.min(ZAZNAMU_V_BLOKU, pocet - precteno);
				in.readFully(blok, 0, n * BAJTU_ZAZNAMU);
				final ByteBuffer b = ByteBuffer.wrap(blok);
				for (int i = 0; i < n; i++) {
					final long o = b.getLong();
					if (o == 0) {
						return null;
					}
					t.vloz(o, b.getInt(), b.getInt(), b.getShort());
				}
				precteno += n;
			}
			final long spocteno = crc.getValue();
			final int ulozeno = in.readInt();
			if ((int) spocteno != ulozeno) {
				return null;
			}
			return t;
		} catch (final EOFException e) {
			log.debug("Předpočet {} je useknutý", soubor);
			return null;
		} catch (final IOException e) {
			log.debug("Předpočet {} nejde přečíst: {}", soubor, e.toString());
			return null;
		}
	}

	private static long hlavicka(final String klic) {
		return 4 + 4 + 2 + delkaUtf(klic) + 4;
	}

	/** Počet bajtů, které zabere řetězec v {@link DataOutputStream#writeUTF}. */
	private static long delkaUtf(final String text) {
		long n = 0;
		for (int i = 0; i < text.length(); i++) {
			final char c = text.charAt(i);
			n += c >= 1 && c <= 0x7F ? 1 : c <= 0x7FF ? 2 : 3;
		}
		return n;
	}

	/** Soubor začíná značkou a verzí formátu předpočtu, tedy je to opravdu soubor, který tento kód zapsal. */
	static boolean maZnacku(final Path soubor) {
		try (DataInputStream in = new DataInputStream(Files.newInputStream(soubor))) {
			return in.readInt() == ZNACKA && in.readInt() == FORMAT;
		} catch (final IOException e) {
			return false;
		}
	}

	/** Zapíše tabulku přes dočasný soubor a atomické přejmenování, ať poškozený zápis nezničí platný soubor. */
	static void zapis(final Path soubor, final String klic, final Tabulka tabulka) throws IOException {
		final Path rodic = soubor.toAbsolutePath().getParent();
		if (rodic != null) {
			Files.createDirectories(rodic);
		}
		final Path docasny = soubor.resolveSibling(soubor.getFileName() + ".new");
		final CRC32 crc = new CRC32();
		try (DataOutputStream out = new DataOutputStream(new java.util.zip.CheckedOutputStream(new BufferedOutputStream(Files.newOutputStream(docasny), 1 << 16), crc))) {
			out.writeInt(ZNACKA);
			out.writeInt(FORMAT);
			out.writeUTF(klic);
			out.writeInt(tabulka.pocet);
			tabulka.zapis(out);
			out.flush();
			out.writeInt((int) crc.getValue());
		} catch (final IOException e) {
			Files.deleteIfExists(docasny);
			throw e;
		}
		Files.move(docasny, soubor, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
	}
}
