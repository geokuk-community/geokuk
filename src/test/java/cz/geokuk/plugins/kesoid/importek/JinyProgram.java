package cz.geokuk.plugins.kesoid.importek;

import java.io.*;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.OpenOption;
import java.nio.file.StandardOpenOption;
import java.sql.*;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import org.junit.Assert;

/**
 * GeoGet ve vlastním procesu: drží otevřenou databázi a provádí příkazy SQL, které dostává po řádcích. Zámky souborů ve Windows platí mezi procesy, zápis ze stejné JVM by je
 * neprověřil. Když GeoKuk zápis zablokuje, příkaz skončí chybou a s ním i test.
 */
final class JinyProgram implements AutoCloseable {

	private static final String HOTOVO = "hotovo";
	private static final String BEZ_SDILENI = "bez-sdileni";

	private final Process proces;
	private final BufferedReader odpovedi;
	private final Writer prikazy;

	JinyProgram(final File databaze) throws IOException {
		this(databaze, "");
	}

	private JinyProgram(final File databaze, final String rezim) throws IOException {
		proces = new ProcessBuilder(new File(System.getProperty("java.home"), "bin/java").getPath(), "-cp", System.getProperty("java.class.path"), JinyProgram.class.getName(),
				databaze.getPath(), rezim).redirectError(ProcessBuilder.Redirect.INHERIT).start();
		odpovedi = new BufferedReader(new InputStreamReader(proces.getInputStream(), StandardCharsets.UTF_8));
		prikazy = new OutputStreamWriter(proces.getOutputStream(), StandardCharsets.UTF_8);
	}

	void proved(final String... sql) throws IOException {
		for (final String prikaz : sql) {
			prikazy.write(prikaz + "\n");
			prikazy.flush();
			Assert.assertEquals(prikaz, HOTOVO, odpovedi.readLine());
		}
	}

	/** Antivir nebo zálohování: dokud neskončí, soubor ve Windows nikdo jiný neotevře. */
	static JinyProgram drziSouborBezSdileni(final File soubor) throws IOException {
		final JinyProgram program = new JinyProgram(soubor, BEZ_SDILENI);
		Assert.assertEquals(HOTOVO, program.odpovedi.readLine());
		return program;
	}

	@Override
	public void close() throws Exception {
		prikazy.close();
		if (!proces.waitFor(30, TimeUnit.SECONDS)) {
			proces.destroyForcibly();
			Assert.fail("Druhý program se neukončil");
		}
	}

	public static void main(final String[] args) throws Exception {
		final PrintStream vystup = new PrintStream(System.out, true, StandardCharsets.UTF_8);
		final BufferedReader vstup = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
		if (args[1].equals(BEZ_SDILENI)) {
			try (FileChannel soubor = FileChannel.open(new File(args[0]).toPath(), bezSdileni())) {
				vystup.println(HOTOVO);
				vstup.readLine();
			}
			return;
		}
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + args[0]); Statement s = c.createStatement()) {
			for (String prikaz = vstup.readLine(); prikaz != null; prikaz = vstup.readLine()) {
				try {
					s.execute(prikaz);
					vystup.println(HOTOVO);
				} catch (final SQLException e) {
					vystup.println("chyba: " + e);
				}
			}
		}
	}

	/** Volby NOSHARE_* jsou v JDK jen pro Windows; přímé použití třídy hlásí překladač jako varování. */
	private static Set<OpenOption> bezSdileni() throws ClassNotFoundException {
		final Set<OpenOption> volby = new HashSet<>();
		volby.add(StandardOpenOption.READ);
		for (final Object volba : Class.forName("com.sun.nio.file.ExtendedOpenOption").getEnumConstants()) {
			if (volba.toString().startsWith("NOSHARE_")) {
				volby.add((OpenOption) volba);
			}
		}
		return volby;
	}
}
