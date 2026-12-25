package cz.geokuk.util.file;

import java.io.File;

import org.junit.Assert;
import org.junit.Assume;
import org.junit.Test;

import cz.geokuk.plugins.kesoid.mvc.KesoidUmisteniSouboru;

public class FilexTest {

	@Test
	public void lisiSeAktivitou() {
		final Filex neaktivni = new Filex(new File("C:\\geoget\\data"), false, false);
		final Filex aktivni = new Filex(new File("C:\\geoget\\data"), false, true);
		Assert.assertNotEquals(neaktivni, aktivni);
		Assert.assertEquals(aktivni, new Filex(new File("C:\\geoget\\data"), false, true));
		Assert.assertEquals(aktivni.hashCode(), new Filex(new File("C:\\geoget\\data"), false, true).hashCode());
	}

	@Test
	public void zmenaAktivityJeZmenaUmisteni() {
		final KesoidUmisteniSouboru puvodni = new KesoidUmisteniSouboru();
		puvodni.setGeogetDataDir(new Filex(new File("C:\\geoget\\data"), false, false));
		final KesoidUmisteniSouboru nove = new KesoidUmisteniSouboru();
		nove.setGeogetDataDir(new Filex(new File("C:\\geoget\\data"), false, true));
		Assert.assertNotEquals(puvodni, nove);
		Assert.assertFalse(nove.equalsDataLocations(puvodni));
	}

	/** Relativní cesta (třeba data\gpx) se počítá od složky GeoKuk, ve které jsou složky program a data. */
	@Test
	public void relativniCestaOdSlozkyGeokuk() {
		final File koren = new File("/tmp/GeoKuk").getAbsoluteFile();
		Assert.assertEquals(Filex.canonize(new File(koren, "data/gpx")), Filex.efektivni(new File("data/gpx"), koren));
		Assert.assertEquals(Filex.canonize(new File(koren, "data/gpx")), Filex.efektivni(new File("program/../data/gpx"), koren));
	}

	/** Beta 9 až 13: „..\data\gpx“ se počítalo od složky program (se zaškrtnutím i bez něj), míří dál do data\gpx. */
	@Test
	public void relativniKProgramuZeStarsiVerze() {
		final File koren = new File("/tmp/GeoKuk").getAbsoluteFile();
		final Filex f = Filex.zNastaveni(new File("../data/gpx"), true, true, new File(koren, "program"));
		Assert.assertEquals(Filex.canonize(new File(koren, "data/gpx")), f.getFile());
		Assert.assertFalse(f.isRelativeToProgram());
		Assert.assertEquals(Filex.canonize(new File(koren, "data/gpx")), Filex.zNastaveni(new File("../data/gpx"), false, true, new File(koren, "program")).getFile());
		Assert.assertEquals(new File("/tmp/jinde").getAbsoluteFile(), Filex.zNastaveni(new File("/tmp/jinde").getAbsoluteFile(), false, true, new File(koren, "program")).getFile());
	}

	@Test
	public void efektivniSouborSeKanonizujeJednou() {
		final File zaklad = new File(System.getProperty("java.io.tmpdir")).getAbsoluteFile();
		final Filex f = new Filex(new File(zaklad, "a/../b"), false, true);
		final File prvni = f.getEffectiveFile();
		Assert.assertSame(prvni, f.getEffectiveFile());
		Assert.assertEquals(Filex.canonize(new File(zaklad, "b")), prvni);
		Assert.assertEquals(f, new Filex(new File(zaklad, "a/../b"), false, true));
	}

	@Test
	public void kanonizaceCesty() {
		final File koren = new File("/tmp/GeoKuk").getAbsoluteFile();
		Assert.assertEquals(Filex.canonize(new File(koren, "a/c")), Filex.canonize(new File(koren, "./a/b/.././c/")));
		Assert.assertEquals("nad kořen se nejde", Filex.canonize(new File("/a").getAbsoluteFile()), Filex.canonize(new File("/../../a").getAbsoluteFile()));
		Assert.assertEquals("relativní od pracovní složky", new File("pokus").getAbsoluteFile(), Filex.canonize(new File("jinde/../pokus")));
		Assert.assertEquals(new File("/").getAbsoluteFile(), Filex.canonize(new File("/").getAbsoluteFile()));
	}

	@Test
	public void kanonizaceVeWindows() {
		Assume.assumeTrue("jen Windows", File.separatorChar == '\\');
		Assert.assertEquals("C:\\GeoGet\\data", Filex.canonize(new File("c:\\GeoGet\\x\\..\\data")).getPath());
		Assert.assertEquals("C:\\", Filex.canonize(new File("c:\\")).getPath());
		Assert.assertEquals("\\\\server\\kese\\data", Filex.canonize(new File("\\\\server\\kese\\.\\data")).getPath());
	}

	@Test
	public void vypnutaSlozkaSeNepouzije() {
		final File slozka = new File("/tmp/kese").getAbsoluteFile();
		Assert.assertNull(new Filex(slozka, false, false).getEffectiveFileIfActive());
		Assert.assertEquals(Filex.canonize(slozka), new Filex(slozka, false, true).getEffectiveFileIfActive());
	}

	@Test
	public void rovnostPodleVsechSlozek() {
		final File a = new File("/a");
		Assert.assertNotEquals(new Filex(a, false, true), new Filex(new File("/b"), false, true));
		Assert.assertNotEquals(new Filex(a, false, true), new Filex(a, true, true));
		Assert.assertNotEquals(new Filex(null, false, true), new Filex(a, false, true));
		Assert.assertNotEquals(new Filex(a, false, true), new Filex(null, false, true));
		Assert.assertEquals(new Filex(null, false, true), new Filex(null, false, true));
		Assert.assertNotEquals(new Filex(a, false, true), null);
		Assert.assertNotEquals(new Filex(a, false, true), a);
	}
}
