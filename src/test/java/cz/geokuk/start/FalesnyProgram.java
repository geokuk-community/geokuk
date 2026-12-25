package cz.geokuk.start;

import java.lang.management.ManagementFactory;
import java.nio.file.*;

/** Místo programu v {@code geokuk.jar}: zapíše volby Javy, se kterými ho spouštěč pustil. */
public final class FalesnyProgram {

	static final String VOLBY = "volby.txt";

	private FalesnyProgram() {}

	public static void main(final String[] args) throws Exception {
		final Path rozepsane = Paths.get(VOLBY + ".tmp");
		Files.write(rozepsane, ManagementFactory.getRuntimeMXBean().getInputArguments());
		Files.move(rozepsane, Paths.get(VOLBY), StandardCopyOption.ATOMIC_MOVE);
	}
}
