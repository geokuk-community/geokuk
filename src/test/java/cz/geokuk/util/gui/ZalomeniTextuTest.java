package cz.geokuk.util.gui;

import static com.google.common.truth.Truth.assertThat;

import java.awt.Canvas;
import java.awt.Font;
import java.awt.FontMetrics;

import org.junit.Test;

/** Zalomení prostého textu a HTML popisku po slovech. */
public class ZalomeniTextuTest {

	private final FontMetrics fm = new Canvas().getFontMetrics(new Font(Font.SANS_SERIF, Font.PLAIN, 12));

	@Test
	public void htmlKtereSeVejdeBezeZmeny() {
		assertThat(ZalomeniTextu.zalomHtml("<html>TZP31 Chata", fm, 300, 5)).isEqualTo("<html>TZP31 Chata");
		assertThat(ZalomeniTextu.zalomHtml("bez značky html", fm, 10, 5)).isEqualTo("bez značky html");
		assertThat(ZalomeniTextu.zalomHtml(null, fm, 10, 5)).isNull();
	}

	/** Značky zůstanou na místě i u zalomení, entity se počítají jako jeden znak a zůstanou zapsané. */
	@Test
	public void htmlSeZalomiSeZnackami() {
		final String html = "<html><font color=\"gray\">TZ1 <strike>Knihkupectví &amp; kavárna, Celetná 18</strike>, Praha 1 (skryté filtrem)</font>";
		final int sirka = fm.stringWidth("Knihkupectví & kavárna,");
		final String z = ZalomeniTextu.zalomHtml(html, fm, sirka, 5);
		assertThat(z).contains("<br>");
		assertThat(z.replace("<br>", " ")).isEqualTo(html);
		for (final String radek : z.substring(6).split("<br>")) {
			final String viditelny = radek.replaceAll("<[^>]*>", "").replace("&amp;", "&");
			assertThat(fm.stringWidth(viditelny)).isAtMost(sirka);
		}
	}

	@Test
	public void htmlNejvysMaxRadkuSVypustkouAZnackySeUzavrou() {
		final String html = "<html><strike>" + "slovo ".repeat(40).strip() + "</strike> – stav";
		final String z = ZalomeniTextu.zalomHtml(html, fm, 80, 2);
		assertThat(z.split("<br>")).hasLength(2);
		assertThat(z).contains(" …");
		assertThat(z).endsWith("</strike>");
		assertThat(z).doesNotContain("stav");
	}

	@Test
	public void prostyText() {
		assertThat(ZalomeniTextu.zalom("a b c", fm, 300, 3)).containsExactly("a b c");
		assertThat(ZalomeniTextu.zalom("x".repeat(100), fm, 50, 10).size()).isGreaterThan(1);
	}
}
