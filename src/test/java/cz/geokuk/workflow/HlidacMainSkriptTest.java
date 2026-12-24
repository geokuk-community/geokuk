package cz.geokuk.workflow;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HexFormat;
import java.util.concurrent.TimeUnit;

import org.junit.Assert;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** Hlídač main: kdy skript issue založí, doplní a zavře. Příkaz gh je podvržený, odpovídá ze souborů a zapisuje změny. */
public class HlidacMainSkriptTest {

	private static final String SKRIPT = ".github/skripty/hlidac_main.py";
	private static final String TITULEK = "Smoke na main je červený";

	private static final String GH = """
			#!/bin/sh
			d=$(dirname "$0")
			case "$*" in
			  *" -X "*) echo "$*" >> "$d/zapisy"; cat >> "$d/zapisy"; echo '{}' ;;
			  */jobs*) echo "$*" | sed 's|.*/runs/\\([0-9]*\\)/jobs.*|\\1|' | { read -r id; cat "$d/joby-$id"; } ;;
			  */workflows/*) cat "$d/behy" ;;
			  */actions/runs/*) cat "$d/beh" ;;
			  */compare/*) cat "$d/compare" ;;
			  */issues*creator=github-actions%5Bbot%5D*) cat "$d/issues" ;;
			  */issues*) cat "$d/issues-vsech" ;;
			esac
			""";

	@Rule
	public TemporaryFolder slozka = new TemporaryFolder();

	@Before
	public void podvrzenyGh() throws Exception {
		Assume.assumeFalse("podvržený gh je skript pro sh", System.getProperty("os.name").startsWith("Windows"));
		Assume.assumeTrue(new File(SKRIPT).isFile() && jePython());
		zapis("gh", GH);
		Assert.assertTrue(new File(slozka.getRoot(), "gh").setExecutable(true));
		zapis("issues", "[]");
		// Issue se stejným názvem od někoho jiného: hlídač ho nesmí najít, měnit ani zavřít.
		zapis("issues-vsech", "[{\"number\":99,\"title\":\"" + TITULEK + "\"}]");
		zapis("compare", "{\"commits\":[{\"sha\":\"cccccccccc\",\"commit\":{\"message\":\"Změna od @nekdo (#7)\\n\\ntělo\"}}]}");
		zapis("joby-2", joby("failure", "[{\"name\":\"Smoke test\",\"conclusion\":\"failure\"}]"));
	}

	@Test
	public void cervenyBehZaloziIssueSViniky() throws Exception {
		behy(beh(2, "failure"), beh(1, "success"));
		final String zapisy = spust(false);
		Assert.assertTrue(zapisy, zapisy.contains("/issues -X POST") && zapisy.contains(TITULEK));
		Assert.assertTrue(zapisy, zapisy.contains("Smoke test") && zapisy.contains("Změna od"));
		Assert.assertFalse("zmínka by poslala upozornění", zapisy.contains("@nekdo"));
	}

	@Test
	public void dalsiCervenyBehDoplniStejneIssue() throws Exception {
		zapis("joby-3", joby("failure", "[]"));
		behy(beh(3, "failure"), beh(2, "failure"), beh(1, "success"));
		otevreneIssue();
		final String zapisy = spust(false);
		Assert.assertTrue(zapisy, zapisy.contains("/issues/5 -X PATCH") && zapisy.contains("celkem 2"));
		Assert.assertFalse(zapisy, zapisy.contains("POST"));
	}

	@Test
	public void zelenyBehIssueZavre() throws Exception {
		behy(beh(3, "success"), beh(2, "failure"));
		otevreneIssue();
		final String zapisy = spust(false);
		Assert.assertTrue(zapisy, zapisy.contains("/issues/5/comments -X POST") && zapisy.contains("\"closed\""));
	}

	@Test
	public void zelenyBehBezIssueNicNezapise() throws Exception {
		behy(beh(1, "success"));
		Assert.assertEquals("", spust(false));
	}

	@Test
	public void jobBezRunneruNeniChybaAniNaprava() throws Exception {
		zapis("joby-3", joby("cancelled", "[]"));
		behy(beh(3, "failure"), beh(1, "success"));
		Assert.assertEquals("", spust(false));

		behy(beh(3, "failure"), beh(2, "failure"), beh(1, "success"));
		otevreneIssue();
		final String zapisy = spust(false);
		Assert.assertTrue(zapisy, zapisy.contains("/issues/5 -X PATCH"));
		Assert.assertFalse(zapisy, zapisy.contains("\"closed\""));
	}

	@Test
	public void behKteryJesteNeniVSeznamuSePocita() throws Exception {
		behy(beh(1, "success"));
		zapis("beh", beh(2, "failure"));
		final String zapisy = spust(false, "2");
		Assert.assertTrue(zapisy, zapisy.contains("/issues -X POST"));
	}

	@Test
	public void zkouskaNicNezapise() throws Exception {
		behy(beh(2, "failure"), beh(1, "success"));
		Assert.assertEquals("", spust(true));
	}

	private void behy(final String... behy) throws IOException {
		zapis("behy", "{\"workflow_runs\":[" + String.join(",", behy) + "]}");
	}

	private void otevreneIssue() throws IOException {
		zapis("issues", "[{\"number\":4,\"title\":\"Jiné issue\"},{\"number\":5,\"title\":\"" + TITULEK + "\"}]");
	}

	private static String beh(final int id, final String vysledek) {
		return String.format("{\"id\":%d,\"run_number\":%d,\"name\":\"Smoke\",\"status\":\"completed\",\"conclusion\":\"%s\",\"head_sha\":\"%08d\",\"html_url\":\"u\",\"display_title\":\"Titulek\"}", id, id, vysledek, id);
	}

	private static String joby(final String vysledek, final String kroky) {
		return "{\"jobs\":[{\"name\":\"smoke\",\"conclusion\":\"" + vysledek + "\",\"html_url\":\"u\",\"steps\":" + kroky + "},{\"name\":\"jiny\",\"conclusion\":\"skipped\",\"html_url\":\"u\",\"steps\":[]}]}";
	}

	private Path zapis(final String jmeno, final String obsah) throws IOException {
		return Files.write(slozka.getRoot().toPath().resolve(jmeno), obsah.getBytes(StandardCharsets.UTF_8));
	}

	/** Vrátí, co by skript na GitHubu změnil. */
	private String spust(final boolean zkouska, final String... beh) throws Exception {
		final Path zapisy = zapis("zapisy", "");
		final ProcessBuilder pb = new ProcessBuilder("python3", SKRIPT, "smoke.yml").redirectErrorStream(true);
		pb.environment().put("PATH", slozka.getRoot() + File.pathSeparator + System.getenv("PATH"));
		pb.environment().put("PYTHONIOENCODING", "utf-8");
		pb.environment().put("GH_REPO", "o/r");
		pb.environment().put("ZKOUSKA", String.valueOf(zkouska));
		pb.environment().put("BEH", beh.length == 0 ? "" : beh[0]);
		final Process p = pb.start();
		final String vystup = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
		Assert.assertTrue(p.waitFor(60, TimeUnit.SECONDS));
		Assert.assertEquals(vystup, 0, p.exitValue());
		// json.dumps píše znaky mimo ASCII jako \\uXXXX.
		return odkoduj(new String(Files.readAllBytes(zapisy), StandardCharsets.UTF_8));
	}

	private static String odkoduj(final String text) {
		return java.util.regex.Pattern.compile("\\\\u([0-9a-f]{4})").matcher(text)
				.replaceAll(m -> java.util.regex.Matcher.quoteReplacement(String.valueOf((char) HexFormat.fromHexDigits(m.group(1)))));
	}

	private static boolean jePython() {
		try {
			return new ProcessBuilder("python3", "--version").redirectErrorStream(true).start().waitFor() == 0;
		} catch (final Exception e) {
			return false;
		}
	}
}
