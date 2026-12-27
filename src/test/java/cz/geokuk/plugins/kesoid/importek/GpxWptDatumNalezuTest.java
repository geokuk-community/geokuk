package cz.geokuk.plugins.kesoid.importek;

import static com.google.common.truth.Truth.assertThat;

import org.junit.Test;

import cz.geokuk.plugins.kesoid.kind.kes.DatumyKese;

/** Datum nálezu z GPX: GeoGet uvádí čas nálezu, z logu se bez zóny bere jen den, se zónou celý údaj kvůli převodu dne do místního času. */
public class GpxWptDatumNalezuTest {

	private static GpxWpt wpt(final String found, final String log) {
		final GpxWpt w = new GpxWpt();
		w.gpxg.found = found;
		if (log != null) {
			w.groundspeak = new Groundspeak();
			w.groundspeak.denNalezuZLogu = log;
		}
		return w;
	}

	@Test
	public void geogetMaCas() {
		assertThat(wpt("2009-07-18T15:25:00.000", "2009-07-18T19:00:00").datumNalezu()).isEqualTo("2009-07-18T15:25:00.000");
		assertThat(DatumyKese.casNalezu(wpt("2009-07-18T15:25:00.000", null).datumNalezu())).isNotNull();
	}

	@Test
	public void logBezZonyJenDen() {
		assertThat(wpt(null, "2026-03-14T19:00:00").datumNalezu()).isEqualTo("2026-03-14");
		assertThat(wpt("", "2026-03-14T12:00:00.000").datumNalezu()).isEqualTo("2026-03-14");
		assertThat(DatumyKese.casNalezu(wpt(null, "2026-03-14T19:00:00").datumNalezu())).isNull();
	}

	@Test
	public void logSeZonouCely() {
		assertThat(wpt(null, "2026-03-14T23:30:00Z").datumNalezu()).isEqualTo("2026-03-14T23:30:00Z");
		assertThat(wpt(null, "2026-03-14T19:00:00-08:00").datumNalezu()).isEqualTo("2026-03-14T19:00:00-08:00");
		assertThat(wpt(null, "2026-03-14").datumNalezu()).isEqualTo("2026-03-14");
		assertThat(wpt(null, null).datumNalezu()).isNull();
	}
}
