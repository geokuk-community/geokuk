package cz.geokuk.util.gui;

import static com.google.common.truth.Truth.assertThat;
import static com.google.common.truth.Truth.assertWithMessage;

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
		for (final String radek : z.substring(6).split("<br>")) {
			assertThat(fm.stringWidth(radek.replaceAll("<[^>]*>", ""))).isAtMost(80);
		}
	}

	@Test
	public void prostyText() {
		assertThat(ZalomeniTextu.zalom("a b c", fm, 300, 3)).containsExactly("a b c");
		assertThat(ZalomeniTextu.zalom("x".repeat(100), fm, 50, 10).size()).isGreaterThan(1);
	}

	/** Text přesně na šířku se vejde na řádek, o pixel užší se zalomí. */
	@Test
	public void textPresneNaSirkuSeVejde() {
		final int sirka = fm.stringWidth("abc def");
		assertThat(ZalomeniTextu.zalom("abc def", fm, sirka, 3)).containsExactly("abc def");
		assertThat(ZalomeniTextu.zalom("abc def", fm, sirka - 1, 3)).containsExactly("abc", "def").inOrder();
		assertThat(ZalomeniTextu.zalomHtml("<html>abc def", fm, sirka, 3)).isEqualTo("<html>abc def");
		assertThat(ZalomeniTextu.zalomHtml("<html>abc def", fm, sirka - 1, 3)).isEqualTo("<html>abc<br>def");
	}

	/** Slovo delší než řádek se rozdělí po znacích, na každý řádek co nejvíc znaků; i užší řádek než jeden znak dostane aspoň jeden znak. */
	@Test
	public void dlouheSlovoSeRozdeliPresneNaSirku() {
		final String deset = "x".repeat(10);
		assertThat(ZalomeniTextu.zalom("x".repeat(25), fm, fm.stringWidth(deset), 5)).containsExactly(deset, deset, "xxxxx").inOrder();
		assertThat(ZalomeniTextu.zalom("xx", fm, 1, 2).get(0)).isEqualTo("x");
	}

	/** Výpustka se vejde do šířky: poslední řádek se zkrátí právě o tolik znaků, kolik je potřeba. */
	@Test
	public void vypustkaZkratiPosledniRadekPresneNaSirku() {
		final int sirka = fm.stringWidth("aaa …");
		assertThat(fm.stringWidth("aaaa")).isAtMost(sirka);
		assertThat(ZalomeniTextu.zalom("aaaa bbbb", fm, sirka, 1)).containsExactly("aaa …");
		assertThat(ZalomeniTextu.zalom("aaaa bbbb", fm, sirka - 1, 1)).containsExactly("aa …");
	}

	/** Zkrácení skončí na mezeře: mezera na konci řádku se před výpustkou zahodí. */
	@Test
	public void predVypustkouJenJednaMezera() {
		final int sirka = fm.stringWidth("aaa WW");
		assertWithMessage("výpustka je širší než W, zkrácení dojde až k mezeře").that(fm.stringWidth("aaa W …")).isGreaterThan(sirka);
		assertThat(ZalomeniTextu.zalom("aaa WW cccc", fm, sirka, 1)).containsExactly("aaa …");
		assertThat(ZalomeniTextu.zalomHtml("<html>aaa WW cccc", fm, sirka, 1)).isEqualTo("<html>aaa …");
	}

	/**
	 * Zalomení právě na mezeře, před kterou končí přeškrtnutí (skutečná data: {@code …</strike></font> – stav}): koncová značka zůstane, další řádek už
	 * přeškrtnutý není.
	 */
	@Test
	public void znackyPredMezerouNaKonciRadkuZustanou() {
		final int sirka = fm.stringWidth("aaa bbb");
		assertThat(ZalomeniTextu.zalomHtml("<html><font color=\"red\"><strike>aaa bbb</strike></font> – stav", fm, sirka, 5))
				.isEqualTo("<html><font color=\"red\"><strike>aaa bbb<br></strike></font>– stav");
	}

	/** Entita se do šířky počítá jako znak, který zobrazí; zápis entity zůstane. */
	@Test
	public void entitaSePocitaJakoZobrazenyZnak() {
		final String[][] entity = { { "&amp;", "&" }, { "&lt;", "<" }, { "&gt;", ">" }, { "&quot;", "\"" }, { "&apos;", "'" }, { "&nbsp;", "\u00a0" },
				{ "&#65;", "A" }, { "&#x41;", "A" }, { "&", "&" }, { "&abcdefghi;", "x" }, { "&#zz;", "x" } };
		for (final String[] e : entity) {
			final String html = "<html>x" + e[0] + "x";
			final int sirka = fm.stringWidth("x" + e[1] + "x");
			assertWithMessage(e[0]).that(ZalomeniTextu.zalomHtml(html, fm, sirka, 5)).isEqualTo(html);
			assertWithMessage(e[0]).that(ZalomeniTextu.zalomHtml(html, fm, sirka - 1, 5)).contains("<br>");
		}
		// Delší než 10 znaků už není entita, počítá se jako text.
		assertThat(ZalomeniTextu.zalomHtml("<html>x&abcdefghij;x", fm, fm.stringWidth("xxx"), 5)).contains("<br>");
	}
}
