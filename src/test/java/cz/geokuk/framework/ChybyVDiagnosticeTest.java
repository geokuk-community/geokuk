package cz.geokuk.framework;

import java.util.UUID;

import org.junit.Assert;
import org.junit.Test;

import cz.geokuk.core.napoveda.Diagnostika;

public class ChybyVDiagnosticeTest {

	/** Diagnostika drží posledních sto chyb: nové hlášení se pozná, i když při něm vypadne starší hlášení téže okolnosti. */
	@Test(timeout = 30_000)
	public void noveHlaseniSePoznaIKdyzStarsiVypadne() throws Exception {
		final String okolnost = "Okolnost " + UUID.randomUUID();
		for (int i = 0; i < 100; i++) {
			Diagnostika.zaznamenejChybu("výplň " + i);
		}
		Diagnostika.zaznamenejChybu("exc1: " + okolnost + ": první");
		for (int i = 0; i < 99; i++) {
			Diagnostika.zaznamenejChybu("výplň " + i);
		}
		final int puvodne = ChybyVDiagnostice.pocet(okolnost);
		Assert.assertEquals(1, puvodne);
		Diagnostika.zaznamenejChybu("exc2: " + okolnost + ": druhá");
		Assert.assertTrue("druhé hlášení přibylo", ChybyVDiagnostice.pribude(okolnost, puvodne));
	}
}
