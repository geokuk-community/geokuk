package cz.geokuk.util.file;

import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;

/**
 * Minimal CSV reader: configurable delimiter, quoted fields with doubled quotes inside, line breaks inside quoted fields, CRLF and LF line ends.
 * A byte order mark is the caller's business. Not thread safe.
 */
public final class CsvReader {

	private static final int EOF = -1;

	private final Reader reader;
	private final char delimiter;
	private int pushedBack = Integer.MIN_VALUE;
	private boolean finished;

	public CsvReader(final Reader reader, final char delimiter) {
		if (delimiter == '"' || delimiter == '\r' || delimiter == '\n') {
			throw new IllegalArgumentException("Invalid delimiter: " + delimiter);
		}
		this.reader = reader;
		this.delimiter = delimiter;
	}

	/**
	 * Reads one record.
	 *
	 * @return fields of the next record, never empty (an empty line is one empty field); null at the end of input
	 */
	public List<String> next() throws IOException {
		if (finished) {
			return null;
		}
		int c = read();
		if (c == EOF) {
			finished = true;
			return null;
		}
		final List<String> fields = new ArrayList<>();
		final StringBuilder field = new StringBuilder();
		boolean quoted = false;
		boolean wasQuoted = false;
		while (true) {
			if (quoted) {
				if (c == EOF) {
					// Unterminated quoted field: take what we have.
					fields.add(field.toString());
					finished = true;
					return fields;
				}
				if (c == '"') {
					final int d = read();
					if (d == '"') {
						field.append('"');
					} else {
						quoted = false;
						c = d;
						continue;
					}
				} else {
					field.append((char) c);
				}
			} else if (c == delimiter) {
				fields.add(field.toString());
				field.setLength(0);
				wasQuoted = false;
			} else if (c == '\n' || c == '\r' || c == EOF) {
				if (c == '\r') {
					final int d = read();
					if (d != '\n') {
						unread(d);
					}
				}
				if (c == EOF) {
					finished = true;
				}
				fields.add(field.toString());
				return fields;
			} else if (c == '"' && field.length() == 0 && !wasQuoted) {
				quoted = true;
				wasQuoted = true;
			} else {
				field.append((char) c);
			}
			c = read();
		}
	}

	private int read() throws IOException {
		if (pushedBack != Integer.MIN_VALUE) {
			final int c = pushedBack;
			pushedBack = Integer.MIN_VALUE;
			return c;
		}
		return reader.read();
	}

	private void unread(final int c) {
		pushedBack = c;
	}
}
