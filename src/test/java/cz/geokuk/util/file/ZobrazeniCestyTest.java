package cz.geokuk.util.file;

import java.io.File;
import java.util.Arrays;

import org.junit.Assert;
import org.junit.Test;

public class ZobrazeniCestyTest {

	@Test
	public void domovskaSlozkaJeVlnovka() {
		final String s = File.separator;
		Assert.assertEquals("~" + s + "data", ZobrazeniCesty.sVlnovkou(s + "home" + s + "ja" + s + "data", s + "home" + s + "ja"));
		Assert.assertEquals("~", ZobrazeniCesty.sVlnovkou(s + "home" + s + "ja", s + "home" + s + "ja"));
		Assert.assertEquals("podobný začátek není domov", s + "home" + s + "jana", ZobrazeniCesty.sVlnovkou(s + "home" + s + "jana", s + "home" + s + "ja"));
	}

	@Test
	public void zalomeniZaOddelovacem() {
		Assert.assertEquals(Arrays.asList("/aaaa/", "bbbb/", "cc"), ZobrazeniCesty.zalom("/aaaa/bbbb/cc", 4));
		Assert.assertEquals(Arrays.asList("C:\\", "dlouhy\\", "x"), ZobrazeniCesty.zalom("C:\\dlouhy\\x", 3));
		Assert.assertEquals("úsek bez oddělovače se nedělí", Arrays.asList("bezoddelovace"), ZobrazeniCesty.zalom("bezoddelovace", 3));
	}
}
