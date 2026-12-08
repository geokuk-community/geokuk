package cz.geokuk.plugins.kesoid.importek;

import java.io.IOException;
import java.io.InputStream;

/** Čtení GPX pro testy z jiných balíků. */
public final class NacitacGpxPristup {

	public static void nactiTrasy(final InputStream in, final PrijemceTras prijemce) throws IOException {
		new NacitacGpx().nactiTrasy(in, "test.gpx", prijemce);
	}

	private NacitacGpxPristup() {}
}
