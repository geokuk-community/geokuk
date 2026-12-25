package cz.geokuk.core.napoveda;

import org.junit.Assert;
import org.junit.Test;

public class VerzeJavyTest {

	@org.junit.Rule
	public org.junit.rules.TemporaryFolder tmp = new org.junit.rules.TemporaryFolder();

	@Test
	public void porovnani() {
		Assert.assertTrue(VerzeJavy.jeStarsi("21.0.3", "21.0.8"));
		Assert.assertFalse(VerzeJavy.jeStarsi("21.0.8", "21.0.8"));
		Assert.assertFalse(VerzeJavy.jeStarsi("21.0.12+7", "21.0.8"));
		Assert.assertTrue(VerzeJavy.jeStarsi("1.8.0_392", "21"));
		Assert.assertFalse(VerzeJavy.jeStarsi("21", "1.8"));
		Assert.assertTrue("příliš dlouhé číslo verze nespadne", VerzeJavy.jeStarsi("21.0.8", "21.0.99999999999"));
		Assert.assertFalse(VerzeJavy.jeStarsi("25", "21.0.8"));
		Assert.assertFalse(VerzeJavy.jeStarsi("21.0.1", null));
		Assert.assertFalse(VerzeJavy.jeStarsi("21.0.1", " "));
	}

	@Test
	public void pribalenaJavaVeSlozceProgramu() throws Exception {
		final java.io.File program = tmp.newFolder("program");
		Assert.assertTrue(VerzeJavy.jePribalena(new java.io.File(program, "runtime"), program));
		Assert.assertTrue("balík pro macOS", VerzeJavy.jePribalena(new java.io.File(program, "runtime-arm64"), program));
		Assert.assertTrue("balík pro macOS", VerzeJavy.jePribalena(new java.io.File(program, "runtime-x64"), program));
		Assert.assertFalse(VerzeJavy.jePribalena(new java.io.File(program, "jdk"), program));
		Assert.assertFalse(VerzeJavy.jePribalena(tmp.newFolder("runtime"), program));
	}

	@Test
	public void vlastniSouborMaObeVerze() {
		Assert.assertNotNull(VerzeJavy.vlastni().getProperty("doporucena"));
		Assert.assertNotNull(VerzeJavy.vlastni().getProperty("minimalni"));
	}

	@Test
	public void ruznyPocetCisel() {
		Assert.assertFalse(VerzeJavy.jeStarsi("21", "21.0.0"));
		Assert.assertTrue(VerzeJavy.jeStarsi("21", "21.0.1"));
		Assert.assertFalse(VerzeJavy.jeStarsi("21.0.1", "21"));
		Assert.assertFalse("build a další čísla nerozhodují", VerzeJavy.jeStarsi("21.0.8.1", "21.0.8.2"));
		Assert.assertFalse(VerzeJavy.jeStarsi(null, "21"));
	}

	@Test
	public void cislaVerze() {
		Assert.assertArrayEquals(new int[] { 8, 0, 392 }, VerzeJavy.cisla("1.8.0_392"));
		Assert.assertArrayEquals(new int[] { 21, 0, 12 }, VerzeJavy.cisla(" 21.0.12+7 "));
		Assert.assertArrayEquals(new int[] { 26 }, VerzeJavy.cisla("26-ea"));
		Assert.assertArrayEquals(new int[] { 21, 0, 3 }, VerzeJavy.cisla("jdk-21.0.3"));
		Assert.assertArrayEquals(new int[0], VerzeJavy.cisla("neznámá"));
	}
}
