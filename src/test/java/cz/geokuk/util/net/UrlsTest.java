package cz.geokuk.util.net;

import java.net.MalformedURLException;
import java.net.URL;

import org.junit.Assert;
import org.junit.Test;

public class UrlsTest {

	/** Platné adresy dají stejné URL jako zastaralý konstruktor. */
	@Test
	@SuppressWarnings("deprecation")
	public void platneAdresyJakoStaryKonstruktor() throws Exception {
		final String[] adresy = { "https://www.geocaching.com/geocache/GC12345", "https://coord.info/GC12345", "http://example.com", "http://example.com:8080/a/b?x=1&y=2#k",
				"https://mapserver.mapy.cz/turist-m/14-8800-5373", "https://tile.openstreetmap.org/14/8800/5373.png",
				"https://example.com/wms?SERVICE=WMS&BBOX=1.000,-2.000,3.000,4.000&FORMAT=image/png", "https://nominatim.openstreetmap.org/search?q=Brno%20n%C3%A1m%C4%9Bst%C3%AD",
				"https://cs.wikipedia.org/wiki/Žďár_nad_Sázavou", "http://[::1]:8080/x", "file:/tmp/a.txt", "https://user@example.com/a" };
		for (final String a : adresy) {
			Assert.assertEquals(a, new URL(a), Urls.of(a));
			Assert.assertEquals(a, new URL(a).toExternalForm(), Urls.of(a).toExternalForm());
		}
	}

	/** Adresy, které starý konstruktor přijal, ale URI ne, projdou se zakódovanými znaky. */
	@Test
	public void nepovoleneZnakyZakoduje() throws Exception {
		Assert.assertEquals("https://example.com/a%20b?q=x%7Cy", Urls.of("https://example.com/a b?q=x|y").toExternalForm());
		Assert.assertEquals("https://example.com/%7Bz%7D/%7Bx%7D", Urls.of("https://example.com/{z}/{x}").toExternalForm());
		Assert.assertEquals("https://example.com/100%25", Urls.of("https://example.com/100%").toExternalForm());
		Assert.assertEquals("https://example.com/a%2Fb", Urls.of("https://example.com/a%2Fb").toExternalForm());
		Assert.assertEquals("https://example.com/a#b%23c", Urls.of("https://example.com/a#b#c").toExternalForm());
		Assert.assertEquals("https://example.com/a%5B1%5D", Urls.of("https://example.com/a[1]").toExternalForm());
	}

	@Test
	public void neplatneAdresyHlasiMalformedUrl() {
		for (final String a : new String[] { null, "", "GC12345", "neznamy://example.com", "http://exa mple.com:xx/" }) {
			try {
				Urls.of(a);
				Assert.fail(a);
			} catch (final MalformedURLException e) {
				// očekáváno
			}
		}
	}

	/** Přesměrování: relativní i absolutní Location jako {@code new URL(context, spec)}. */
	@Test
	@SuppressWarnings("deprecation")
	public void presmerovaniJakoStaryKonstruktor() throws Exception {
		final URL zaklad = new URL("http://example.com/a/b?x=1");
		for (final String kam : new String[] { "https://jinde.cz/c", "/c/d", "c", "../c", "?y=2", "//cdn.example.com/c" }) {
			Assert.assertEquals(kam, new URL(zaklad, kam), Urls.of(zaklad, kam));
		}
		final URL bezCesty = new URL("http://example.com");
		Assert.assertEquals(new URL(bezCesty, "c"), Urls.of(bezCesty, "c"));
		Assert.assertEquals("https://example.com/a%20b", Urls.of(new URL("https://example.com/x"), "/a b").toExternalForm());
	}
}
