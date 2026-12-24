package cz.geokuk.plugins.kesoid.importek;

import static com.google.common.truth.Truth.assertThat;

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

	@Test
	public void neznamePripony() {
		assertThat((Iterable<String>) PriponyFotek.nezname(PriponyFotek.rozeber("jpg mp4 a|b"))).containsExactly("mp4", "a|b").inOrder();
	}
}
