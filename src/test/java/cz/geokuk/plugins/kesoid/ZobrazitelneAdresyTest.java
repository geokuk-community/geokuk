package cz.geokuk.plugins.kesoid;

import static com.google.common.truth.Truth.assertThat;

import java.net.URL;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.Test;

import cz.geokuk.plugins.kesoid.kind.simplewaypoint.SimpleWaypoint;

/** Nasypání výletu a cesty do GeoGetu bere jen kešoidy s odkazem, kešoid bez odkazu export neshodí. */
public class ZobrazitelneAdresyTest {

	private static Kesoid kesoid(final String url) {
		final SimpleWaypoint k = new SimpleWaypoint();
		k.setIdentifier("X");
		k.setUrl(url);
		return k;
	}

	@Test
	public void vynechaKesoidyBezAdresy() {
		final List<Kesoid> kesoidy = List.of(kesoid("https://example.test/a"), kesoid(null), kesoid("neplatná adresa"), kesoid("https://example.test/b"));
		final List<String> adresy = Kesoid.zobrazitelneAdresy(kesoidy).stream().map(URL::toExternalForm).collect(Collectors.toList());
		assertThat(adresy).containsExactly("https://example.test/a", "https://example.test/b").inOrder();
	}
}
