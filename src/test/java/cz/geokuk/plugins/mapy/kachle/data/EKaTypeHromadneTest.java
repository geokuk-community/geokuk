package cz.geokuk.plugins.mapy.kachle.data;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Assert;
import org.junit.Test;

public class EKaTypeHromadneTest {

	@Test
	public void openStreetMapNelzeStahovatHromadne() {
		Assert.assertFalse(EKaType.OPEN_STREET.isHromadneStahovaniPovoleno());
		Assert.assertTrue(EKaType.TUR_FREEMAP_SK_T.isHromadneStahovaniPovoleno());
		Assert.assertTrue(EKaType.TUR_FREEMAP_SK_F.isHromadneStahovaniPovoleno());
	}

	@Test
	public void mapyCzNelzeStahovatHromadne() {
		for (final EKaType typ : EKaType.vestavene()) {
			if (typ.getUrlBuilder() instanceof MapyCzUrlBuilder) {
				Assert.assertFalse(typ.name(), typ.isHromadneStahovaniPovoleno());
			}
		}
		Assert.assertFalse(EKaType.TURIST_M.isHromadneStahovaniPovoleno());
		Assert.assertFalse(EKaType.OPHOTO_M.isHromadneStahovaniPovoleno());
	}

	@Test
	public void cuzkZatimNelzeStahovatHromadne() {
		Assert.assertFalse(EKaType.CUZK_ORTO.isHromadneStahovaniPovoleno());
		Assert.assertFalse(EKaType.CUZK_ZTM.isHromadneStahovaniPovoleno());
	}

	@Test
	public void vestavenyPodkladBezPovoleniNelzeStahovatHromadne() throws Exception {
		final Constructor<?> konstruktor = EKaType.class.getDeclaredConstructors()[0];
		konstruktor.setAccessible(true);
		final EKaType novy = (EKaType) konstruktor.newInstance("NOVY", false, 0, 18, 18, "Nový", "", 0, null, new OpenStreatMapUrlBuilder("https://dlazdice.example.org/", ".png"));
		Assert.assertFalse(novy.isHromadneStahovaniPovoleno());
	}

	@Test
	public void hromadneJdouStahovatJenVyjmenovanePodklady() {
		final List<EKaType> povolene = new ArrayList<>(EKaType.vestavene());
		povolene.removeIf(typ -> !typ.isHromadneStahovaniPovoleno());
		Assert.assertEquals(Arrays.asList(EKaType.TUR_FREEMAP_SK_T, EKaType.TUR_FREEMAP_SK_F, EKaType.AT_BASEMAP), povolene);
	}
}
