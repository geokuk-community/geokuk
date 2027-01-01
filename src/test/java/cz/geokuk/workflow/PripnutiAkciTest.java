package cz.geokuk.workflow;

import static com.google.common.truth.Truth.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.Test;

/** Každá akce ve workflow je připnutá na plné SHA s komentářem verze, aby ji tag nemohl podvrhnout. */
public class PripnutiAkciTest {

	private static final Path WORKFLOW = Path.of(".github/workflows");
	private static final Pattern USES = Pattern.compile("^\\s*(?:-\\s*)?uses:\\s*(\\S+)(.*)$");
	private static final Pattern PRIPNUTA = Pattern.compile("[^@\\s]+@[0-9a-f]{40}");
	private static final Pattern KOMENTAR_VERZE = Pattern.compile("\\s+#\\s*v\\S+.*");

	@Test
	public void akceJsouPripnuteNaPlneSha() throws IOException {
		final List<String> nepripnute = new ArrayList<>();
		int akci = 0;
		try (Stream<Path> soubory = Files.list(WORKFLOW)) {
			for (final Path soubor : soubory.filter(s -> s.toString().endsWith(".yml")).sorted().toList()) {
				final List<String> radky = Files.readAllLines(soubor, StandardCharsets.UTF_8);
				for (int i = 0; i < radky.size(); i++) {
					final Matcher m = USES.matcher(radky.get(i));
					if (!m.matches() || m.group(1).startsWith("./")) {
						continue;
					}
					akci++;
					if (!PRIPNUTA.matcher(m.group(1)).matches() || !KOMENTAR_VERZE.matcher(m.group(2)).matches()) {
						nepripnute.add(soubor.getFileName() + ":" + (i + 1) + " " + radky.get(i).trim());
					}
				}
			}
		}
		assertThat(akci).isGreaterThan(0);
		assertThat(nepripnute).isEmpty();
	}
}
