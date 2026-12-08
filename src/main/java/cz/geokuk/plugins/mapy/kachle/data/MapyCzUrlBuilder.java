package cz.geokuk.plugins.mapy.kachle.data;

import java.net.MalformedURLException;
import java.net.URL;

import cz.geokuk.util.net.Urls;

class MapyCzUrlBuilder implements KachleUrlBuilder {

	private static final String URLBASE1 = "http://mapserver.mapy.cz/";
	private final String kategorie;

	public MapyCzUrlBuilder(final String kategorie) {
		this.kategorie = kategorie;

	}

	@Override
	public URL buildUrl(final Ka kaOne) throws MalformedURLException {

		final StringBuilder sb = new StringBuilder();
		sb.append(URLBASE1);
		final KaLoc kaloc = kaOne.getLoc();
		sb.append(kategorie);
		sb.append('/');
		sb.append(kaloc.getMoumer());
		sb.append('-');
		sb.append(kaloc.getFromSzUnsignedX());
		sb.append('-');
		sb.append(kaloc.getFromSzUnsignedY());
		final URL url = Urls.of(sb.toString());
		return url;
	}

}
