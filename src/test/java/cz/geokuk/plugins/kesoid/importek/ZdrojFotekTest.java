package cz.geokuk.plugins.kesoid.importek;

import static com.google.common.truth.Truth.assertThat;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import org.junit.Test;

import cz.geokuk.util.file.Filex;

/** Masky jmen, vynechané složky a přiřazení fotky ke zdroji fotek. */
public class ZdrojFotekTest {

	private static final File KOREN = new File("fotky").getAbsoluteFile();

	private static ZdrojFotek zdroj(final String id, final String zahrnout, final String vyloucit, final File... vynechane) {
		return new ZdrojFotek(id, "", new Filex(KOREN, false, true), Set.of("jpg", "nef"), zahrnout, vyloucit, List.of(vynechane), true, null);
	}

	private static Path cesta(final String relativni) {
		return new File(KOREN, relativni).toPath().toAbsolutePath().normalize();
	}

	@Test
	public void maskaZahrnoutAVyloucitBezOhleduNaVelikostPismen() {
		final ZdrojFotek z = zdroj("f1", "IMG_* DSC?????.*", "*_kopie.*");
		assertThat(z.prijimaJmeno("IMG_0001.jpg")).isTrue();
		assertThat(z.prijimaJmeno("img_0001.JPG")).isTrue();
		assertThat(z.prijimaJmeno("DSC01234.nef")).isTrue();
		assertThat(z.prijimaJmeno("DSC0123.nef")).isFalse();
		assertThat(z.prijimaJmeno("IMG_0001_kopie.jpg")).isFalse();
		assertThat(z.prijimaJmeno("PXL_0001.jpg")).isFalse();
		assertThat(z.prijimaJmeno("IMG_0001.png")).isFalse();
	}

	@Test
	public void maskaNeniRegularniVyraz() {
		final ZdrojFotek z = zdroj("f1", "a+b(1).jpg", "");
		assertThat(z.prijimaJmeno("a+b(1).jpg")).isTrue();
		assertThat(z.prijimaJmeno("aab1.jpg")).isFalse();
	}

	@Test
	public void prazdnaMaskaPrijmeVse() {
		final ZdrojFotek z = zdroj("f1", "", "");
		assertThat(z.prijimaJmeno("cokoli.jpg")).isTrue();
		assertThat(z.prijimaJmeno("cokoli.txt")).isFalse();
	}

	@Test
	public void vynechanaSlozkaIPodslozkyANahledy() {
		final ZdrojFotek z = zdroj("f1", "", "", new File(KOREN, "skeny"));
		final Path koren = KOREN.toPath().toAbsolutePath().normalize();
		assertThat(z.prijima(koren, cesta("a.jpg"))).isTrue();
		assertThat(z.prijima(koren, cesta("skeny/a.jpg"))).isFalse();
		assertThat(z.prijima(koren, cesta("skeny/2019/a.jpg"))).isFalse();
		assertThat(z.prijima(koren, cesta("skenyx/a.jpg"))).isTrue();
		assertThat(z.prijima(koren, cesta("2026/@eaDir/a.jpg"))).isFalse();
		assertThat(z.prijima(koren, cesta(".skryta/a.jpg"))).isFalse();
		assertThat(z.prijima(koren, new File(KOREN.getParentFile(), "jinde/a.jpg").toPath())).isFalse();
	}

	/** Bez vynechání složek se fotka z koše načte, popisný soubor koše {@code $I…} ne. */
	@Test
	public void popisKoseSeNeceteAniBezVynechani() {
		final ZdrojFotek z = new ZdrojFotek("f1", "", new Filex(KOREN, false, true), Set.of("jpg"), "", "", List.of(), false, null);
		final Path koren = KOREN.toPath().toAbsolutePath().normalize();
		assertThat(z.prijima(koren, cesta("$RECYCLE.BIN/S-1-5-21/$R1A2B3C.jpg"))).isTrue();
		assertThat(z.prijima(koren, cesta("$RECYCLE.BIN/S-1-5-21/$I1A2B3C.jpg"))).isFalse();
		assertThat(z.prijima(koren, cesta("$Recycle.Bin/S-1-5-21/$i1A2B3C.JPG"))).isFalse();
		assertThat(z.prijima(koren, cesta("2026/$I1A2B3C.jpg"))).isTrue();
	}

	@Test
	public void fotkaPatriPrvnimuZapnutemuZdrojiKteryJiPrijme() {
		final ZdrojFotek fotak = zdroj("f1", "", "PXL_*");
		final ZdrojFotek mobil = zdroj("f2", "PXL_*", "");
		final ZdrojFotek vse = zdroj("f3", "", "");
		final List<ZdrojFotek> zdroje = List.of(fotak, mobil, vse);
		assertThat(ZdrojFotek.zdrojFotky(zdroje, new File(KOREN, "IMG_1.jpg"))).isEqualTo(fotak);
		assertThat(ZdrojFotek.zdrojFotky(zdroje, new File(KOREN, "PXL_1.jpg"))).isEqualTo(mobil);
		assertThat(ZdrojFotek.zdrojFotky(List.of(vse, mobil), new File(KOREN, "PXL_1.jpg"))).isEqualTo(vse);
		final ZdrojFotek vypnutyMobil = new ZdrojFotek("f2", "", new Filex(KOREN, false, false), Set.of("jpg"), "PXL_*", "", List.of(), true, null);
		assertThat(ZdrojFotek.zdrojFotky(List.of(fotak, vypnutyMobil, vse), new File(KOREN, "PXL_1.jpg"))).isEqualTo(vse);
		assertThat(ZdrojFotek.zdrojFotky(List.of(fotak, vypnutyMobil), new File(KOREN, "PXL_1.jpg"))).isNull();
	}

	@Test
	public void popisBezNazvuJeJmenoSlozky() {
		assertThat(zdroj("f1", "", "").popis()).isEqualTo("fotky");
		assertThat(zdroj("f1", "", "").sNazvem("Mobil").popis()).isEqualTo("Mobil");
	}
}
