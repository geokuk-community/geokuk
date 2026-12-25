package cz.geokuk.core.napoveda;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.TimeUnit;

import org.junit.Assert;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** Skript denní kontroly, že odkazy nápovědy vedou na existující stránku a nadpis wiki. */
public class OdkazyNapovedySkriptTest {

	private static final String SKRIPT = ".github/skripty/odkazy_napovedy.py";
	private static final String TABULKA = "src/main/java/cz/geokuk/core/napoveda/NapovedaWiki.java";

	@Rule
	public TemporaryFolder slozka = new TemporaryFolder();

	private record Vysledek(int kod, String vystup) {}

	private static Vysledek spust(final String... prikaz) throws IOException, InterruptedException {
		final Process p = new ProcessBuilder(prikaz).redirectErrorStream(true).start();
		final String vystup = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
		Assert.assertTrue(p.waitFor(60, TimeUnit.SECONDS));
		return new Vysledek(p.exitValue(), vystup);
	}

	@Before
	public void jenSPythonem() throws InterruptedException {
		boolean python;
		try {
			python = spust("python3", "--version").kod() == 0;
		} catch (final IOException e) {
			python = false;
		}
		Assume.assumeTrue(python && new File(SKRIPT).isFile());
	}

	private Vysledek zkontroluj(final String odkazy, final String stranka) throws Exception {
		final File java = slozka.newFile();
		Files.writeString(java.toPath(), odkazy);
		final File wiki = slozka.newFolder();
		// Jméno souboru bez diakritiky, aby test nezávisel na znakové sadě systému.
		Files.writeString(new File(wiki, "Hledani.md").toPath(), stranka);
		return spust("python3", SKRIPT, java.getPath(), wiki.getPath());
	}

	@Test
	public void kotvaJeZNadpisuJakoNaGitHubu() throws Exception {
		final String stranka = "# Hledání\n## Soubor > Umístění souborů (Ctrl+U)\ntext\n## **Tečky** a [ikony](Ikony)\n## Příklad\n## Příklad\n";
		final Vysledek v = zkontroluj("stranka(\"A\", \"Hledani\", \"soubor--umístění-souborů-ctrlu\");\nstranka(\"B\", \"Hledani\", \"tečky-a-ikony\");\n"
				+ "stranka(\"C\", \"Hledani\", \"příklad-1\");\nstranka(\"D\", \"Hledani\", null);\n", stranka);
		Assert.assertEquals(v.vystup(), 0, v.kod());
		Assert.assertTrue(v.vystup(), v.vystup().contains("Zkontrolováno odkazů: 4."));
	}

	@Test
	public void chybejiciStrankaANadpisJsouChyba() throws Exception {
		final Vysledek v = zkontroluj("stranka(\"A\", \"Jinde\", null);\nstranka(\"B\", \"Hledani\", \"příklad\");\nstranka(\"C\", \"Hledani\", \"hledání\");\n",
				"# Hledání\n```\n# Příklad\n```\n");
		Assert.assertEquals(v.vystup(), 1, v.kod());
		Assert.assertTrue(v.vystup(), v.vystup().contains("`A`: stránka „Jinde“"));
		Assert.assertTrue("nadpis v bloku kódu není nadpis: " + v.vystup(), v.vystup().contains("`B`: na stránce „Hledani“ není nadpis s kotvou `#příklad`"));
		Assert.assertFalse(v.vystup(), v.vystup().contains("`C`"));
	}

	@Test
	public void necitelnyVstupJeChybaBehu() throws Exception {
		Assert.assertEquals("odkaz v jiném tvaru", 2, zkontroluj("stranka(\"A\", \"Hledani\", null);\nstranka(TEMA, \"Hledani\", null);\n", "# Hledání\n").kod());
		Assert.assertEquals("žádný odkaz", 2, zkontroluj("", "# Hledání\n").kod());
		Assert.assertEquals("prázdná wiki", 2, spust("python3", SKRIPT, TABULKA, slozka.newFolder().getPath()).kod());
	}

	/** Tabulka v programu má tvar, který skript čte; stránka wiki tu chybí, proto kód 1, ne 2. */
	@Test
	public void ctouSeOdkazyProgramu() throws Exception {
		final File wiki = slozka.newFolder();
		Files.writeString(new File(wiki, "Home.md").toPath(), "# GeoKuk\n");
		final Vysledek v = spust("python3", SKRIPT, TABULKA, wiki.getPath());
		Assert.assertEquals(v.vystup(), 1, v.kod());
		Assert.assertTrue(v.vystup(), v.vystup().contains("`PlanovacChallenge`"));
	}
}
