package cz.geokuk.plugins.mapy.kachle.data;

import java.net.MalformedURLException;
import java.net.URL;
import java.nio.charset.StandardCharsets;

import com.google.common.hash.Hashing;

import cz.geokuk.util.net.Urls;

/** Adresa dlaždice ze vzoru s {z}, {x} a {y}. */
class UzivatelskyUrlBuilder implements KachleUrlBuilder {

	private final String vzor;
	private final String otisk;

	UzivatelskyUrlBuilder(final String vzor) {
		this.vzor = vzor;
		otisk = Hashing.sha256().hashString(vzor, StandardCharsets.UTF_8).toString().substring(0, 8);
	}

	/** Krátký otisk vzoru adresy. */
	String getOtisk() {
		return otisk;
	}

	@Override
	public URL buildUrl(final Ka kaOne) throws MalformedURLException {
		final KaLoc kaloc = kaOne.getLoc();
		return Urls.of(vzor.replace("{z}", String.valueOf(kaloc.getMoumer())).replace("{x}", String.valueOf(kaloc.getFromSzUnsignedX())).replace("{y}", String.valueOf(kaloc.getFromSzUnsignedY())));
	}
}
