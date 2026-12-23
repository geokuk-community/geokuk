package cz.geokuk.util.lang;

import static org.junit.Assert.*;

import java.util.TimeZone;

import org.junit.Test;

/** Čtení času z textu, výpis podle ISO 8601 a porovnání. */
public class ATimestampTest {

	private static final long MINUTA = 60_000;
	private static final long HODINA = 60 * MINUTA;
	private static final TimeZone PRAHA = TimeZone.getTimeZone("Europe/Prague");

	private static void over(final String ocekavaneIso, final String text) {
		assertEquals(text, ocekavaneIso, ATimestamp.from(text).toIsoString());
	}

	@Test
	public void zonaVTextu() {
		over("2015-11-28T12:33:53.120Z", "2015-11-28 17:33:53.12 GMT+05:00");
		over("2015-11-28T16:44:17.789Z", "2015-11-28 19:44:17.789 GMT+3");
		over("2015-03-07T12:33:09.000Z", "2015-3-7   6:33:09 GMT-6");
		over("1970-01-01T00:00:05.555Z", "1970-1-1 3:30:05.555 GMT+03:30");
		over("1970-01-01T00:10:01.333Z", "1970-1-1T0:10:01.333Z");
		over("1970-01-01T00:10:01.333Z", "1970-1-1T0:10:01.333UTC");
		over("1969-12-31T23:08:01.333Z", "1970-1-1T0:10:01.333+01:02");
		over("1970-01-01T01:12:01.333Z", "1970-1-1T0:10:01.333-0102");
		over("1970-01-01T08:16:00.444Z", "1970-1-1T05:16:00.444-03");
	}

	/** Chybějící části data a času mají nejnižší hodnotu, okolní mezery a oddělovač data nevadí. */
	@Test
	public void neuplnyCas() {
		over("2015-08-16T23:55:00.000Z", "2015-08-17 12:55   GMT+13");
		over("2015-03-07T06:00:00.000Z", "2015-3-7   6 UTC");
		over("2015-03-07T00:00:00.000Z", "  2015.3.7 UTC  ");
		over("2015-03-01T00:00:00.000Z", "2015/3 UTC");
	}

	/** Zadaná zóna platí, jen když v textu žádná není. */
	@Test
	public void vychoziZona() {
		assertEquals("2020-07-01T10:00:00.000Z", ATimestamp.from("2020-07-01 12:00", PRAHA).toIsoString());
		assertEquals("2020-01-01T11:00:00.000Z", ATimestamp.from("2020-01-01 12:00", PRAHA).toIsoString());
		assertEquals("2020-07-01T12:00:00.000Z", ATimestamp.from("2020-07-01 12:00 UTC", PRAHA).toIsoString());
		assertEquals("2020-07-01T12:00:00.000Z", ATimestamp.fromUtc("2020-07-01 12:00").toIsoString());
		assertEquals("2020-07-01T10:00:00.000Z", ATimestamp.fromUtc("2020-07-01 12:00 GMT+2").toIsoString());
	}

	@Test
	public void prazdnyText() {
		assertNull(ATimestamp.from((String) null));
		assertNull(ATimestamp.from("  "));
		assertNull(ATimestamp.from("", PRAHA));
		assertNull(ATimestamp.fromUtc(" "));
	}

	@Test
	public void spatnyText() {
		assertFalse("bez zóny", ATimestamp.canFrom("2015-3-7 6:33:53"));
		assertFalse(ATimestamp.canFrom("7. 3. 2015 UTC"));
		assertFalse(ATimestamp.canFrom("2015-3-7 6:3 UTC"));
		assertFalse(ATimestamp.canFrom("2015-3-7 UTC a něco"));
		assertTrue(ATimestamp.canFrom("2015-3-7 UTC"));
	}

	/** Číslo jsou milisekundy od roku 1970, stejně je vypisuje asString. */
	@Test
	public void cisloJsouMilisekundy() {
		assertEquals(1_234_567_890_123L, ATimestamp.from("1234567890123").asLong());
		assertEquals("1234567890123", ATimestamp.from(1_234_567_890_123L).asString());
		assertEquals(1_234_567_890_123L, ATimestamp.from(1_234_567_890_123L).asJavaDate().getTime());
		assertEquals(1_234_567_890_123L, ATimestamp.asJavaDate(ATimestamp.from(1_234_567_890_123L)).getTime());
		assertNull(ATimestamp.asJavaDate(null));
	}

	@Test
	public void zPolozek() {
		assertEquals("2024-02-29T23:59:58.007Z", ATimestamp.fromUtc(2024, 2, 29, 23, 59, 58, 7).toIsoString());
		assertEquals("2024-07-31T22:05:06.007Z", ATimestamp.from(2024, 8, 1, 0, 5, 6, 7, PRAHA).toIsoString());
		try {
			ATimestamp.from(2024, 8, 1, 0, 5, 6, 7, null);
			fail("bez zóny nejde čas určit");
		} catch (final IllegalArgumentException e) {
			// správně
		}
	}

	@Test
	public void vypisVZone() {
		final ATimestamp leto = ATimestamp.fromUtc(2024, 7, 31, 22, 5, 6, 7);
		assertEquals("2024-08-01T00:05:06.007+0200", leto.toIsoString(PRAHA));
		assertEquals("2024-07-31T18:35:06.007-0330", leto.toIsoString(TimeZone.getTimeZone("GMT-03:30")));
		assertEquals(leto.toIsoString(TimeZone.getDefault()), leto.toIsoStringLocal());
		assertEquals("2024-07-31 22:05:06.007 GMT+00", leto.toString());
	}

	@Test
	public void polozkyVZone() {
		final ATimestamp.Info info = ATimestamp.fromUtc(2024, 7, 31, 22, 5, 6, 7).info(PRAHA);
		assertEquals(2024, info.getYearNumber());
		assertEquals(8, info.getMonthNumber());
		assertEquals(1, info.getDayNumber());
		assertEquals(0, info.getHour());
		assertEquals(5, info.getMinute());
		assertEquals(6, info.getSecond());
		assertEquals(7, info.getMilisecond());
		assertEquals(HODINA, info.getZoneOffset());
		assertEquals(HODINA, info.getDstOffset());
		assertEquals(2 * HODINA, info.getOffset());
		assertEquals(PRAHA, info.getTimeZone());
	}

	@Test
	public void porovnani() {
		final ATimestamp drive = ATimestamp.from(1000);
		final ATimestamp stejne = ATimestamp.from(1000);
		final ATimestamp pozdeji = ATimestamp.from(1001);

		assertTrue(drive.compareTo(pozdeji) < 0);
		assertTrue(pozdeji.compareTo(drive) > 0);
		assertEquals(0, drive.compareTo(stejne));

		assertTrue(drive.isLess(pozdeji));
		assertFalse(drive.isLess(stejne));
		assertTrue(drive.isLess((Object) pozdeji));
		assertFalse(drive.isLess((Object) stejne));
		assertTrue(drive.isLessOrEqual(stejne));
		assertFalse(pozdeji.isLessOrEqual(drive));
		assertTrue(pozdeji.isGreater(drive));
		assertFalse(drive.isGreater(stejne));
		assertTrue(drive.isGreaterOrEqual(stejne));
		assertFalse(drive.isGreaterOrEqual(pozdeji));
		assertTrue(drive.isEqual(stejne));
		assertFalse(drive.isEqual(pozdeji));
		assertTrue(drive.isNotEqual(pozdeji));
		assertFalse(drive.isNotEqual(stejne));

		assertEquals(drive, stejne);
		assertEquals(drive.hashCode(), stejne.hashCode());
		assertNotEquals(drive, pozdeji);
		assertNotEquals(drive, (Object) 1000L);
	}

	@Test
	public void posunARozdil() {
		final ATimestamp cas = ATimestamp.from(5 * MINUTA);
		assertEquals(6 * MINUTA, cas.add(MINUTA).asLong());
		assertEquals(4 * MINUTA, cas.getAnother(-MINUTA).asLong());
		assertEquals(-MINUTA, cas.diff(cas.add(MINUTA)));
		assertEquals(MINUTA, cas.add(MINUTA).getDistance(cas));
	}
}
