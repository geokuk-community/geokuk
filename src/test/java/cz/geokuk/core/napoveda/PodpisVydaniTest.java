package cz.geokuk.core.napoveda;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.*;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;
import java.util.Collections;
import java.util.Map;

import org.junit.Assert;
import org.junit.Test;

public class PodpisVydaniTest {

	static final KeyPair PAR = novyPar();
	static final KeyPair JINY_PAR = novyPar();

	static KeyPair novyPar() {
		try {
			final KeyPairGenerator g = KeyPairGenerator.getInstance("EC");
			g.initialize(new ECGenParameterSpec("secp256r1"));
			return g.generateKeyPair();
		} catch (final GeneralSecurityException e) {
			throw new IllegalStateException(e);
		}
	}

	static byte[] podepis(final byte[] data, final PrivateKey klic) throws GeneralSecurityException {
		final Signature s = Signature.getInstance("SHA256withECDSA");
		s.initSign(klic);
		s.update(data);
		return s.sign();
	}

	private static byte[] soucty(final String verze, final String id) {
		return ("# verze: " + verze + "\n# klic: " + id + "\n" + "60267e8360078e37cf70b34e320bbd6a9fed1f886c259834c7384910c8b57a4a  geokuk.jar\n")
				.getBytes(StandardCharsets.US_ASCII);
	}

	private static Map<String, PublicKey> klice() {
		return Collections.singletonMap("test", PAR.getPublic());
	}

	private static String duvod(final PodpisVydani.YNeplatnyPodpis e) {
		return e.getCause().getMessage();
	}

	@Test
	public void platnyPodpis() throws Exception {
		final byte[] s = soucty("6.5.1", "test");
		final Map<String, String> v = PodpisVydani.over(s, podepis(s, PAR.getPrivate()), "6.5.1", klice());
		Assert.assertEquals(Collections.singletonMap("geokuk.jar", "60267e8360078e37cf70b34e320bbd6a9fed1f886c259834c7384910c8b57a4a"), v);
	}

	@Test
	public void podpisJinymKlicem() throws Exception {
		final byte[] s = soucty("6.5.1", "test");
		try {
			PodpisVydani.over(s, podepis(s, JINY_PAR.getPrivate()), "6.5.1", klice());
			Assert.fail();
		} catch (final PodpisVydani.YNeplatnyPodpis e) {
			Assert.assertTrue(duvod(e), duvod(e).contains("nesouhlasí"));
		}
	}

	@Test
	public void zmenenySoubor() throws Exception {
		final byte[] s = soucty("6.5.1", "test");
		final byte[] podpis = podepis(s, PAR.getPrivate());
		s[s.length - 3] ^= 1;
		try {
			PodpisVydani.over(s, podpis, "6.5.1", klice());
			Assert.fail();
		} catch (final PodpisVydani.YNeplatnyPodpis e) {
			Assert.assertTrue(duvod(e), duvod(e).contains("nesouhlasí"));
		}
	}

	@Test
	public void chybejiciPodpis() throws Exception {
		for (final byte[] podpis : new byte[][] { null, new byte[0] }) {
			try {
				PodpisVydani.over(soucty("6.5.1", "test"), podpis, "6.5.1", klice());
				Assert.fail();
			} catch (final PodpisVydani.YNeplatnyPodpis e) {
				Assert.assertEquals("Podpis vydání se nepodařilo ověřit.", e.getMessage());
			}
		}
	}

	@Test
	public void poskozenyPodpis() throws Exception {
		final byte[] s = soucty("6.5.1", "test");
		try {
			PodpisVydani.over(s, "nesmysl".getBytes(StandardCharsets.US_ASCII), "6.5.1", klice());
			Assert.fail();
		} catch (final PodpisVydani.YNeplatnyPodpis e) {
			Assert.assertEquals("Podpis vydání se nepodařilo ověřit.", e.getMessage());
		}
	}

	@Test
	public void neznameIdKlice() throws Exception {
		for (final byte[] s : new byte[][] { soucty("6.5.1", "jiny"), "60267e8360078e37cf70b34e320bbd6a9fed1f886c259834c7384910c8b57a4a  geokuk.jar\n# verze: 6.5.1\n"
				.getBytes(StandardCharsets.US_ASCII) }) {
			try {
				PodpisVydani.over(s, podepis(s, PAR.getPrivate()), "6.5.1", klice());
				Assert.fail();
			} catch (final PodpisVydani.YNeplatnyPodpis e) {
				Assert.assertTrue(duvod(e), duvod(e).startsWith("Neznámý klíč"));
			}
		}
	}

	@Test
	public void verzeMusiSedetPresne() throws Exception {
		final String[][] pripady = { { "6.5.1-beta.1", "6.5.1-beta.2" }, { "6.5.1-beta.1", "6.5.1" }, { "6.5.1", "6.5.1-beta.1" }, { "6.5.0", "6.5.1" } };
		for (final String[] p : pripady) {
			final byte[] s = soucty(p[0], "test");
			try {
				PodpisVydani.over(s, podepis(s, PAR.getPrivate()), p[1], klice());
				Assert.fail(p[0] + " pro " + p[1]);
			} catch (final PodpisVydani.YNeplatnyPodpis e) {
				Assert.assertTrue(duvod(e), duvod(e).contains("je pro verzi " + p[0]));
			}
		}
		final byte[] beta = soucty("6.5.1-beta.2", "test");
		Assert.assertEquals(1, PodpisVydani.over(beta, podepis(beta, PAR.getPrivate()), "6.5.1-beta.2", klice()).size());
	}

	@Test
	public void bezVerzeNeprojde() throws Exception {
		final byte[] s = "# klic: test\n60267e8360078e37cf70b34e320bbd6a9fed1f886c259834c7384910c8b57a4a  geokuk.jar\n".getBytes(StandardCharsets.US_ASCII);
		try {
			PodpisVydani.over(s, podepis(s, PAR.getPrivate()), "6.5.1", klice());
			Assert.fail();
		} catch (final PodpisVydani.YNeplatnyPodpis e) {
			Assert.assertTrue(duvod(e), duvod(e).contains("je pro verzi null"));
		}
	}

	@Test
	public void souborDvakratNeboNeplatnyRadekNeprojde() throws Exception {
		final String zaklad = "# verze: 6.5.1\n# klic: test\n";
		final String radek = "60267e8360078e37cf70b34e320bbd6a9fed1f886c259834c7384910c8b57a4a  geokuk.jar\n";
		for (final String obsah : new String[] { zaklad + radek + radek, zaklad + radek + "nesmysl\n", zaklad + "# verze: 6.5.2\n" + radek }) {
			final byte[] s = obsah.getBytes(StandardCharsets.US_ASCII);
			try {
				PodpisVydani.over(s, podepis(s, PAR.getPrivate()), "6.5.1", klice());
				Assert.fail(obsah);
			} catch (final PodpisVydani.YNeplatnyPodpis e) {
				// očekáváno
			}
		}
	}

	/** Hlavička se stejnou hodnotou dvakrát: odmítne se už samotné opakování, ne až nesouhlas verze. */
	@Test
	public void opakovanaHlavickaNeprojde() throws Exception {
		final String radek = "60267e8360078e37cf70b34e320bbd6a9fed1f886c259834c7384910c8b57a4a  geokuk.jar\n";
		for (final String obsah : new String[] { "# verze: 6.5.1\n# verze: 6.5.1\n# klic: test\n" + radek, "# verze: 6.5.1\n# klic: test\n# klic: test\n" + radek }) {
			final byte[] s = obsah.getBytes(StandardCharsets.US_ASCII);
			try {
				PodpisVydani.over(s, podepis(s, PAR.getPrivate()), "6.5.1", klice());
				Assert.fail(obsah);
			} catch (final PodpisVydani.YNeplatnyPodpis e) {
				Assert.assertTrue(duvod(e), duvod(e).contains("Opakovaná hlavička"));
			}
		}
	}

	/** Vzorek podepsaný příkazem {@code openssl dgst -sha256 -sign} stejně jako v jobu release. */
	@Test
	public void podpisZOpensslOveriJava() throws Exception {
		final File d = new File("testData/podpis-vydani");
		final PublicKey klic = PodpisVydani.klic(new String(Files.readAllBytes(new File(d, "test-openssl.pem").toPath()), StandardCharsets.US_ASCII));
		final byte[] s = Files.readAllBytes(new File(d, "SHA256SUMS").toPath());
		final byte[] podpis = Files.readAllBytes(new File(d, "SHA256SUMS.sig").toPath());
		final Map<String, String> v = PodpisVydani.over(s, podpis, "9.9.9-beta.1", Collections.singletonMap("test-openssl", klic));
		Assert.assertEquals("60267e8360078e37cf70b34e320bbd6a9fed1f886c259834c7384910c8b57a4a", v.get("geokuk.jar"));
		Assert.assertEquals(3, v.size());
		s[s.length - 2] ^= 1;
		try {
			PodpisVydani.over(s, podpis, "9.9.9-beta.1", Collections.singletonMap("test-openssl", klic));
			Assert.fail();
		} catch (final PodpisVydani.YNeplatnyPodpis e) {
			// očekáváno
		}
	}

	@Test
	public void klicZPemSTextemPredBlokem() throws Exception {
		final String pem = "Popis klíče\n-----BEGIN PUBLIC KEY-----\n" + Base64.getMimeEncoder().encodeToString(PAR.getPublic().getEncoded()) + "\n-----END PUBLIC KEY-----\n";
		Assert.assertEquals(PAR.getPublic(), PodpisVydani.klic(pem));
	}

	@Test
	public void znameKliceJdouNacist() {
		final Map<String, PublicKey> klice = PodpisVydani.znameKlice();
		Assert.assertEquals(PodpisVydani.ZNAME_KLICE.length, klice.size());
		for (final PublicKey k : klice.values()) {
			Assert.assertEquals("EC", k.getAlgorithm());
		}
	}

	@Test
	public void poznamkyPrazdneRadkyABinarniZapis() throws Exception {
		final String soucet = "60267e8360078e37cf70b34e320bbd6a9fed1f886c259834c7384910c8b57a4a";
		final byte[] s = ("# Poznámka bez hlavičky\r\n# verze: 6.5.1\r\n\r\n# klic: test\r\n" + soucet.toUpperCase() + " *GeoKuk windows.zip\r\n").getBytes(StandardCharsets.UTF_8);
		Assert.assertEquals("součet malými písmeny", Collections.singletonMap("GeoKuk windows.zip", soucet), PodpisVydani.over(s, podepis(s, PAR.getPrivate()), "6.5.1", klice()));
	}

	@Test
	public void chybejiciSoucty() {
		Assert.assertThrows(PodpisVydani.YNeplatnyPodpis.class, () -> PodpisVydani.over(null, new byte[] { 1 }, "6.5.1", klice()));
	}

	@Test
	public void neplatnyPem() {
		for (final String pem : new String[] { "", "-----BEGIN PUBLIC KEY-----\nAAAA\n", "-----END PUBLIC KEY-----\n-----BEGIN PUBLIC KEY-----\n",
				"-----BEGIN PUBLIC KEY-----\nAAAA\n-----END PUBLIC KEY-----\n", "-----BEGIN PUBLIC KEY-----\n%%%\n-----END PUBLIC KEY-----\n" }) {
			Assert.assertThrows(pem, IOException.class, () -> PodpisVydani.klic(pem));
		}
	}
}
