package cz.geokuk.framework;

import static com.google.common.truth.Truth.assertThat;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class SouborovePreferencesTest {

	private static final String VLASTNOST_TOVARNY = DocumentBuilderFactory.class.getName();

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	/** Tovární třída, která selže výjimkou za běhu, jako by selhalo sestavení dokumentu. */
	public static final class PadajiciTovarna extends DocumentBuilderFactory {
		static final AtomicInteger POKUSU = new AtomicInteger();

		@Override
		public DocumentBuilder newDocumentBuilder() {
			POKUSU.incrementAndGet();
			throw new IllegalStateException("test");
		}

		@Override
		public void setAttribute(final String name, final Object value) {
		}

		@Override
		public Object getAttribute(final String name) {
			return null;
		}

		@Override
		public void setFeature(final String name, final boolean value) {
		}

		@Override
		public boolean getFeature(final String name) {
			return false;
		}
	}

	/** Počká na podmínku nejvýš 30 s, pomalý stroj nevadí. */
	private static void cekej(final BooleanSupplier podminka) throws InterruptedException {
		final long konec = System.currentTimeMillis() + 30_000;
		while (!podminka.getAsBoolean()) {
			if (System.currentTimeMillis() > konec) {
				throw new AssertionError("Podmínka nenastala do 30 s");
			}
			Thread.sleep(50);
		}
	}

	@Test
	public void nastaveniVPametiNeplanujeZapis() throws Exception {
		final int pred = SouborovePreferences.naplanovanychZapisu();
		final SouborovePreferences p = SouborovePreferences.vPameti();
		p.node("a/b").put("k", "v");
		p.ulozHned();
		assertThat(p.node("a/b").get("k", null)).isEqualTo("v");
		assertThat(p.getSoubor()).isNull();
		assertThat(SouborovePreferences.naplanovanychZapisu()).isAtMost(pred);
	}

	@Test
	public void odlozenyZapisPrezijeVyjimkuZaBehu() throws Exception {
		final File soubor = new File(tmp.getRoot(), "nastaveni.xml");
		final SouborovePreferences pref = SouborovePreferences.prazdne(soubor);
		final String puvodni = System.getProperty(VLASTNOST_TOVARNY);
		System.setProperty(VLASTNOST_TOVARNY, PadajiciTovarna.class.getName());
		try {
			final int pred = PadajiciTovarna.POKUSU.get();
			pref.put("a", "1");
			cekej(() -> PadajiciTovarna.POKUSU.get() > pred);
		} finally {
			if (puvodni == null) {
				System.clearProperty(VLASTNOST_TOVARNY);
			} else {
				System.setProperty(VLASTNOST_TOVARNY, puvodni);
			}
		}
		assertThat(soubor.exists()).isFalse();

		pref.put("b", "2");
		cekej(soubor::exists);
		final String obsah = new String(Files.readAllBytes(soubor.toPath()), StandardCharsets.UTF_8);
		assertThat(obsah).contains("key=\"a\"");
		assertThat(obsah).contains("key=\"b\"");
	}

	@Test
	public void znakyMimoXmlSeVynechajiANastaveniZustaneCitelne() throws Exception {
		final File soubor = new File(tmp.getRoot(), "znaky.xml");
		final SouborovePreferences pref = SouborovePreferences.prazdne(soubor);
		pref.node("geokuk").put("ridici", "a\u0001\u001Bb");
		pref.node("geokuk").put("nonchar", "a\uFFFEb");
		pref.node("geokuk").put("pulka", "a\uD800b");
		pref.node("geokuk").put("bezne", "ěščř \uD83D\uDE00 tab\tnl\ncr\r");
		pref.node("geokuk").put("kl\u0001ic", "k");
		pref.node("geokuk").node("uz\u0001el").put("u", "v");
		pref.ulozHned();
		final SouborovePreferences nactene = SouborovePreferences.nacti(soubor);
		assertThat(nactene.node("geokuk").get("ridici", null)).isEqualTo("ab");
		assertThat(nactene.node("geokuk").get("nonchar", null)).isEqualTo("ab");
		assertThat(nactene.node("geokuk").get("pulka", null)).isEqualTo("ab");
		assertThat(nactene.node("geokuk").get("bezne", null)).isEqualTo("ěščř \uD83D\uDE00 tab\tnl\ncr\r");
		assertThat(nactene.node("geokuk").get("klic", null)).isEqualTo("k");
		assertThat(nactene.node("geokuk").node("uzel").get("u", null)).isEqualTo("v");
	}

	/** Odložený zápis na pozadí a okamžitý zápis při ukončení se nesmějí přetahovat o soubor. */
	@Test
	public void soubeznyZapisNechaPlatnySouborSPosledniHodnotou() throws Exception {
		final File soubor = new File(tmp.getRoot(), "soubeh.xml");
		final SouborovePreferences pref = SouborovePreferences.prazdne(soubor);
		final int opakovani = 200;
		final AtomicReference<Throwable> chyba = new AtomicReference<>();
		final Thread casovac = new Thread(() -> {
			try {
				for (int i = 0; i < opakovani; i++) {
					pref.put("casovac", Integer.toString(i));
					pref.flush();
				}
			} catch (final Throwable e) {
				chyba.compareAndSet(null, e);
			}
		});
		casovac.start();
		for (int i = 0; i < opakovani; i++) {
			pref.put("hned", Integer.toString(i));
			pref.ulozHned();
		}
		casovac.join();
		assertThat(chyba.get()).isNull();
		final SouborovePreferences nactene = SouborovePreferences.nacti(soubor);
		assertThat(nactene.get("casovac", null)).isEqualTo(Integer.toString(opakovani - 1));
		assertThat(nactene.get("hned", null)).isEqualTo(Integer.toString(opakovani - 1));
	}

	private static String obsah(final File soubor) {
		try {
			return new String(Files.readAllBytes(soubor.toPath()), StandardCharsets.UTF_8);
		} catch (final java.io.IOException e) {
			return "";
		}
	}

	/** Odebrání klíče i uzlu se zapíše samo, bez dalšího put. */
	@Test
	public void odebranyKlicAUzelZmiziZeSouboru() throws Exception {
		final File soubor = new File(tmp.getRoot(), "odebrani.xml");
		final SouborovePreferences pref = SouborovePreferences.prazdne(soubor);
		pref.put("odebirany", "1");
		pref.put("zustava", "2");
		pref.node("uzel").put("k", "v");
		pref.ulozHned();
		assertThat(obsah(soubor)).contains("key=\"odebirany\"");
		assertThat(obsah(soubor)).contains("name=\"uzel\"");

		pref.remove("odebirany");
		cekej(() -> !obsah(soubor).contains("key=\"odebirany\""));
		assertThat(obsah(soubor)).contains("key=\"zustava\"");

		pref.node("uzel").removeNode();
		cekej(() -> !obsah(soubor).contains("name=\"uzel\""));
		assertThat(SouborovePreferences.nacti(soubor).get("zustava", null)).isEqualTo("2");
	}

	/** Odebrání klíče, který v nastavení není, zápis neplánuje. */
	@Test
	public void odebraniNeexistujicihoKliceNeplanujeZapis() throws Exception {
		final File soubor = new File(tmp.getRoot(), "beze-zmeny.xml");
		final SouborovePreferences pref = SouborovePreferences.prazdne(soubor);
		pref.put("a", "1");
		pref.ulozHned();
		cekej(() -> SouborovePreferences.naplanovanychZapisu() == 0);
		pref.remove("neni");
		assertThat(SouborovePreferences.naplanovanychZapisu()).isEqualTo(0);
	}
}
