package cz.geokuk.plugins.mapy.kachle.podklady;

import static org.junit.Assert.*;

import java.io.*;
import java.nio.file.Files;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

/** Téma offline mapy: podoba uložená v nastavení, vady souborů témat a otisk, podle kterého se dlaždice kreslí znovu. */
public class TemaOfflineMapyUlozeniTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private File zip(final String jmeno, final String... polozky) throws IOException {
		final File f = new File(tmp.getRoot().getAbsoluteFile(), jmeno);
		try (ZipOutputStream out = new ZipOutputStream(new FileOutputStream(f))) {
			for (final String p : polozky) {
				out.putNextEntry(new ZipEntry(p));
				out.closeEntry();
			}
		}
		return f;
	}

	@Test
	public void kazdeVestaveneTemaPrezijeUlozeni() {
		final Set<String> nazvy = new HashSet<>();
		for (final TemaOfflineMapy t : TemaOfflineMapy.VESTAVENA) {
			assertSame(t, TemaOfflineMapy.zTextu(t.naText()));
			assertTrue(t.isVestavene());
			assertNull(t.getSoubor());
			assertFalse(t.isPaws());
			assertTrue("název v menu je jediný: " + t.getNazev(), nazvy.add(t.getNazev()));
		}
		// Texty jsou v nastavení uživatelů.
		assertEquals("Osmarender", TemaOfflineMapy.zTextu("OSMARENDER").getNazev());
		assertEquals("Cyklo (Biker)", TemaOfflineMapy.zTextu("BIKER").getNazev());
		assertEquals("Motorkářské (Motorider)", TemaOfflineMapy.zTextu("MOTORIDER").getNazev());
		assertEquals("Mapsforge (původní)", TemaOfflineMapy.zTextu("DEFAULT").getNazev());
	}

	@Test
	public void temaZeSouboruPrezijeUlozeni() {
		final File soubor = new File(tmp.getRoot(), "Paws_4.zip");
		for (final String xml : new String[] { null, "slozka/tema.xml" }) {
			final TemaOfflineMapy t = TemaOfflineMapy.zeSouboru(soubor, xml);
			final TemaOfflineMapy z = TemaOfflineMapy.zTextu(t.naText());
			assertEquals(t, z);
			assertEquals(t.hashCode(), z.hashCode());
			assertEquals(soubor, z.getSoubor());
			assertEquals(t.getNazev(), z.getNazev());
			assertFalse(z.isVestavene());
			assertTrue(z.isPaws());
			assertNull(z.getAtribuce());
		}
		assertNotEquals(TemaOfflineMapy.zeSouboru(soubor, null), TemaOfflineMapy.zeSouboru(soubor, "a.xml"));
	}

	@Test
	public void vyberVrstevJeSoucastiTematu() {
		final TemaOfflineMapy t = TemaOfflineMapy.zeSouboru(new File(tmp.getRoot(), "a.zip"), "a.xml");
		final TemaOfflineMapy s = t.sVrstvami(VolbaVrstev.AUTOR.sVrstvou("vrstva", true, false));
		assertNotEquals(t, s);
		assertTrue(t.stejnyZdroj(s));
		assertFalse(t.stejnyZdroj(null));
		assertFalse(t.stejnyZdroj(TemaOfflineMapy.GEOKUK));
		assertNotEquals("jiný výběr vrstev se kreslí znovu", t.otisk(), s.otisk());
		assertEquals(t.otiskSouboru(), s.otiskSouboru());
		final TemaOfflineMapy presunute = s.sSouborem(new File("b.zip"));
		assertEquals("výběr vrstev se přesunem neztratí", s.getVrstvy(), presunute.getVrstvy());
		assertEquals("b.zip|a.xml", presunute.naText());
	}

	@Test
	public void temataZeSlozkyBezPodslozek() throws IOException {
		zip("temata.zip", "slozka.xml/", "/a.xml", "obr/b.XML", "a.png");
		assertTrue(new File(tmp.getRoot(), "slozka.xml").mkdir());
		assertEquals(Arrays.asList("temata.zip – a.xml", "temata.zip – obr/b.XML"),
				TemaOfflineMapy.temataVeSlozce(tmp.getRoot()).stream().map(TemaOfflineMapy::getNazev).collect(Collectors.toList()));
		assertEquals(Collections.emptyList(), TemaOfflineMapy.temataVeSlozce(null));
	}

	@Test
	public void vadnyZipSTematem() throws IOException {
		final TemaOfflineMapy.VyberVrstev vyber = new TemaOfflineMapy.VyberVrstev(VolbaVrstev.AUTOR);
		final File bez = zip("bez.zip", "x/", "readme.txt");
		chyba("není žádné téma", TemaOfflineMapy.zeSouboru(bez, null), vyber);
		final File jine = zip("jine.zip", "a.xml");
		chyba("není téma b.xml", TemaOfflineMapy.zeSouboru(jine, "b.xml"), vyber);
		assertNotNull(TemaOfflineMapy.zeSouboru(jine, "a.xml").vytvor(vyber));
	}

	private static void chyba(final String text, final TemaOfflineMapy t, final TemaOfflineMapy.VyberVrstev vyber) {
		try {
			t.vytvor(vyber);
			fail(text);
		} catch (final IOException e) {
			assertTrue(e.getMessage(), e.getMessage().contains(text));
		}
	}

	@Test
	public void zmenaSouboruTematuZmeniOtisk() throws IOException {
		final File f = tmp.newFile("a.xml");
		final TemaOfflineMapy t = TemaOfflineMapy.zeSouboru(f, null);
		final String prvni = t.otisk();
		assertEquals(prvni, t.otisk());
		Files.write(f.toPath(), new byte[] { 1 });
		assertNotEquals(prvni, t.otisk());
	}

	@Test
	public void otiskPribalenehoTematuZavisiNaIkonach() {
		final Map<String, String> soubory = new HashMap<>();
		final Function<String, InputStream> otevri = jmeno -> soubory.containsKey(jmeno) ? new ByteArrayInputStream(soubory.get(jmeno).getBytes()) : null;
		assertEquals("chybi", TemaOfflineMapy.otiskZdroje("s/t.xml", otevri));
		soubory.put("s/t.xml", "<a src=\"file:i.svg\"/>");
		final String bezIkony = TemaOfflineMapy.otiskZdroje("s/t.xml", otevri);
		soubory.put("s/i.svg", "1");
		final String sIkonou = TemaOfflineMapy.otiskZdroje("s/t.xml", otevri);
		assertNotEquals(bezIkony, sIkonou);
		soubory.put("s/i.svg", "2");
		assertNotEquals(sIkonou, TemaOfflineMapy.otiskZdroje("s/t.xml", otevri));
		assertEquals("chybi", TemaOfflineMapy.otiskZdroje("s/t.xml", jmeno -> new InputStream() {
			@Override
			public int read() throws IOException {
				throw new IOException("nečitelné");
			}
		}));
	}
}
