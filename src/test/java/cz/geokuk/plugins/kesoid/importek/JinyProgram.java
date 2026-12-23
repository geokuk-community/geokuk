package cz.geokuk.plugins.kesoid.importek;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.concurrent.TimeUnit;

import org.junit.Assert;

/**
 * GeoGet ve vlastním procesu: drží otevřenou databázi a provádí příkazy SQL, které dostává po řádcích. Zámky souborů ve Windows platí mezi procesy, zápis ze stejné JVM by je
 * neprověřil. Když GeoKuk zápis zablokuje, příkaz skončí chybou a s ním i test.
 */
final class JinyProgram implements AutoCloseable {

	private static final String HOTOVO = "hotovo";

	private final Process proces;
	private final BufferedReader odpovedi;
	private final Writer prikazy;

	JinyProgram(final File databaze) throws IOException {
		proces = new ProcessBuilder(new File(System.getProperty("java.home"), "bin/java").getPath(), "-cp", System.getProperty("java.class.path"), JinyProgram.class.getName(),
				databaze.getPath()).redirectError(ProcessBuilder.Redirect.INHERIT).start();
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
}
