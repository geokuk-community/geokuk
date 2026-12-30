package cz.geokuk.plugins.kesoid.importek;

import static com.google.common.truth.Truth.assertThat;

import java.util.LinkedHashSet;
import java.util.List;

import org.junit.Test;

/** Zápis přípon v poli nastavení. */
public class PriponyFotekTest {

	@Test
	public void rozeberSneseBezneZapisy() {
		assertThat((Iterable<String>) PriponyFotek.rozeber("  JPG, .heic;*.Cr3\tjpg\npng ")).containsExactly("jpg", "heic", "cr3", "png").inOrder();
		assertThat((Iterable<String>) PriponyFotek.rozeber(" , ")).isEmpty();
	}

	@Test
	public void vychoziPriponyPrezijiZapis() {
		assertThat((Iterable<String>) PriponyFotek.rozeber(PriponyFotek.text(PriponyFotek.VYCHOZI))).containsExactlyElementsIn(PriponyFotek.VYCHOZI).inOrder();
	}

	/** Pořadí v políčku nezávisí na pořadí v množině, které se u zdroje fotek mění s každým spuštěním. */
	@Test
	public void textMaStalePoradi() {
		assertThat(PriponyFotek.text(new LinkedHashSet<>(List.of("mp4", "png", "heic", "abc", "jpg")))).isEqualTo("jpg heic png abc mp4");
		final ZdrojFotek z = new ZdrojFotek("f1", "", null, new LinkedHashSet<>(List.of("png", "heic", "jpg")), "", "", List.of(), true, null);
		assertThat(PriponyFotek.text(z.pripony())).isEqualTo("jpg heic png");
	}

	@Test
	public void neznamePripony() {
		assertThat((Iterable<String>) PriponyFotek.nezname(PriponyFotek.rozeber("jpg mp4 a|b"))).containsExactly("mp4", "a|b").inOrder();
	}
}
