package cz.geokuk.core.napoveda;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Podpis vydání: soubor {@code SHA256SUMS} s kontrolními součty souborů vydání a jeho podpis {@code SHA256SUMS.sig} (ECDSA P-256 se SHA-256, DER).
 * Hlavička {@code SHA256SUMS} nese verzi vydání a ID klíče, kterým je podepsané.
 */
final class PodpisVydani {

	static final String SOUCTY = "SHA256SUMS";
	static final String PODPIS = SOUCTY + ".sig";

	/** ID veřejných klíčů, kterými můžou být vydání podepsaná; klíč {@code <id>.pem} leží ve složce {@code podpis} vedle této třídy. */
	static final String[] ZNAME_KLICE = { "zastupny-nepouzivat" };

	private static final Pattern HLAVICKA = Pattern.compile("#\\s*([a-z]+):\\s*(\\S+)\\s*");
	private static final Pattern RADEK_SOUCTU = Pattern.compile("([0-9a-fA-F]{64}) [ *](\\S.*)");

	/** Vydání nejde ověřit; podrobnost je v příčině, uživateli stačí obecná zpráva. */
	static class YNeplatnyPodpis extends IOException {
		private static final long serialVersionUID = 1L;

		YNeplatnyPodpis(final String podrobnost) {
			this(podrobnost, null);
		}

		YNeplatnyPodpis(final String podrobnost, final Throwable pricina) {
			super("Podpis vydání se nepodařilo ověřit.", new IOException(podrobnost, pricina));
		}
	}

	private PodpisVydani() {}

	/** Známé veřejné klíče programu podle ID. */
	static Map<String, PublicKey> znameKlice() {
		final Map<String, PublicKey> klice = new LinkedHashMap<>();
		for (final String id : ZNAME_KLICE) {
			try (InputStream in = PodpisVydani.class.getResourceAsStream("podpis/" + id + ".pem")) {
				if (in == null) {
					throw new IllegalStateException("Chybí veřejný klíč " + id);
				}
				klice.put(id, klic(new String(precti(in), StandardCharsets.US_ASCII)));
			} catch (final IOException e) {
				throw new IllegalStateException("Veřejný klíč " + id + " nejde přečíst", e);
			}
		}
		return Collections.unmodifiableMap(klice);
	}

	/** Veřejný klíč EC z PEM ({@code BEGIN PUBLIC KEY}); text před a za blokem se přeskočí. */
	static PublicKey klic(final String pem) throws IOException {
		final int zacatek = pem.indexOf("-----BEGIN PUBLIC KEY-----");
		final int konec = pem.indexOf("-----END PUBLIC KEY-----");
		if (zacatek < 0 || konec < zacatek) {
			throw new IOException("Není to veřejný klíč v PEM.");
		}
		final String base64 = pem.substring(zacatek + "-----BEGIN PUBLIC KEY-----".length(), konec).replaceAll("\\s", "");
		try {
			return KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(base64)));
		} catch (final GeneralSecurityException | IllegalArgumentException e) {
			throw new IOException("Veřejný klíč nejde načíst.", e);
		}
	}

	/**
	 * Ověří podpis {@code SHA256SUMS} klíčem podle ID v hlavičce a to, že je pro {@code verze}. Vrátí součty podle jmen souborů.
	 *
	 * @throws YNeplatnyPodpis když podpis chybí, nesedí, klíč není známý, verze nesouhlasí nebo soubor nemá platný tvar
	 */
	static Map<String, String> over(final byte[] soucty, final byte[] podpis, final String verze, final Map<String, PublicKey> klice) throws YNeplatnyPodpis {
		if (soucty == null || podpis == null || podpis.length == 0) {
			throw new YNeplatnyPodpis("Vydání nemá " + SOUCTY + " nebo " + PODPIS + ".");
		}
		final Map<String, String> hlavicka = new LinkedHashMap<>();
		final Map<String, String> vysledek = new LinkedHashMap<>();
		for (final String radek : new String(soucty, StandardCharsets.UTF_8).split("\r?\n")) {
			if (radek.isEmpty()) {
				continue;
			}
			final Matcher h = HLAVICKA.matcher(radek);
			final Matcher s = RADEK_SOUCTU.matcher(radek);
			if (h.matches()) {
				if (hlavicka.put(h.group(1), h.group(2)) != null) {
					throw new YNeplatnyPodpis("Opakovaná hlavička " + h.group(1) + ".");
				}
			} else if (s.matches()) {
				if (vysledek.put(s.group(2), s.group(1).toLowerCase()) != null) {
					throw new YNeplatnyPodpis("Soubor " + s.group(2) + " je v " + SOUCTY + " dvakrát.");
				}
			} else if (!radek.startsWith("#")) {
				throw new YNeplatnyPodpis("Neplatný řádek v " + SOUCTY + ".");
			}
		}
		final String id = hlavicka.get("klic");
		final PublicKey klic = id == null ? null : klice.get(id);
		if (klic == null) {
			throw new YNeplatnyPodpis("Neznámý klíč podpisu: " + id + ".");
		}
		try {
			final Signature sig = Signature.getInstance("SHA256withECDSA");
			sig.initVerify(klic);
			sig.update(soucty);
			if (!sig.verify(podpis)) {
				throw new YNeplatnyPodpis("Podpis " + SOUCTY + " nesouhlasí s klíčem " + id + ".");
			}
		} catch (final GeneralSecurityException e) {
			throw new YNeplatnyPodpis("Podpis " + SOUCTY + " nejde ověřit klíčem " + id + ".", e);
		}
		if (!verze.equals(hlavicka.get("verze"))) {
			throw new YNeplatnyPodpis(SOUCTY + " je pro verzi " + hlavicka.get("verze") + ", stahuje se " + verze + ".");
		}
		return Collections.unmodifiableMap(vysledek);
	}

	static byte[] precti(final InputStream in) throws IOException {
		final ByteArrayOutputStream out = new ByteArrayOutputStream();
		final byte[] buf = new byte[8192];
		int n;
		while ((n = in.read(buf)) >= 0) {
			out.write(buf, 0, n);
		}
		return out.toByteArray();
	}
}
