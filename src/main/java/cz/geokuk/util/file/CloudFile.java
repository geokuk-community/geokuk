package cz.geokuk.util.file;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;

import lombok.extern.slf4j.Slf4j;

/**
 * Finds files that a cloud service (OneDrive, iCloud) keeps online only: the disk holds a placeholder and reading it starts a download. The check itself does not
 * read the content.
 */
@Slf4j
public final class CloudFile {

	private static final int WINDOWS_OFFLINE = 0x1000;
	private static final int WINDOWS_RECALL_ON_OPEN = 0x40000;
	private static final int WINDOWS_RECALL_ON_DATA_ACCESS = 0x400000;
	private static final long MAC_DATALESS = 0x40000000L;
	/** Limits the length of the command line. */
	private static final int BATCH = 200;

	private CloudFile() {}

	/** Files from the given ones that are online only; empty on systems without such files. */
	public static Set<File> onlineOnly(final Collection<File> files) {
		final String os = System.getProperty("os.name", "");
		final Set<File> result = new HashSet<>();
		if (os.startsWith("Windows")) {
			for (final File file : files) {
				if (isOnlineOnlyWindows(file)) {
					result.add(file);
				}
			}
		} else if (os.startsWith("Mac")) {
			for (final Map.Entry<File, Long> e : macFlags(files).entrySet()) {
				if ((e.getValue() & MAC_DATALESS) != 0) {
					result.add(e.getKey());
				}
			}
		}
		return result;
	}

	private static boolean isOnlineOnlyWindows(final File file) {
		try {
			final int attributes = (Integer) Files.getAttribute(file.toPath(), "dos:attributes");
			return (attributes & (WINDOWS_OFFLINE | WINDOWS_RECALL_ON_OPEN | WINDOWS_RECALL_ON_DATA_ACCESS)) != 0;
		} catch (final IOException | RuntimeException e) {
			log.debug("Attributes of {} are not available: {}", file, e.toString());
			return false;
		}
	}

	/** File flags ({@code st_flags}), which Java does not offer; files that cannot be checked are missing. */
	static Map<File, Long> macFlags(final Collection<File> files) {
		final Map<File, Long> result = new HashMap<>();
		final List<File> all = new ArrayList<>(files);
		for (int from = 0; from < all.size(); from += BATCH) {
			final List<String> command = new ArrayList<>(List.of("/usr/bin/stat", "-L", "-f", "%f %N"));
			for (final File file : all.subList(from, Math.min(from + BATCH, all.size()))) {
				command.add(file.getAbsolutePath());
			}
			try {
				final Process process = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD).start();
				process.getOutputStream().close();
				final Map<String, Long> flags = parse(new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8));
				for (final File file : all.subList(from, Math.min(from + BATCH, all.size()))) {
					final Long value = flags.get(file.getAbsolutePath());
					if (value != null) {
						result.put(file, value);
					}
				}
			} catch (final IOException e) {
				log.debug("File flags are not available: {}", e.toString());
				return result;
			}
		}
		return result;
	}

	/** Lines "flags path". */
	static Map<String, Long> parse(final String output) {
		final Map<String, Long> result = new HashMap<>();
		for (final String line : output.split("\n")) {
			final int space = line.indexOf(' ');
			if (space > 0) {
				try {
					result.put(line.substring(space + 1), Long.parseLong(line.substring(0, space)));
				} catch (final NumberFormatException e) {
					log.debug("Unexpected line: {}", line);
				}
			}
		}
		return result;
	}
}
