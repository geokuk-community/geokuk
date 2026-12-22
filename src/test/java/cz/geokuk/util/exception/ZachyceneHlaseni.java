package cz.geokuk.util.exception;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BiConsumer;

/** Zachytí hlášení, která by šla do okna Přehled problémů, pro testy mimo balík; {@link #close()} vrátí původního příjemce. */
public final class ZachyceneHlaseni implements AutoCloseable {
	private final BiConsumer<String, AExcId> puvodni = FError.prijemce;
	private final List<String> hlaseni = Collections.synchronizedList(new ArrayList<>());

	public ZachyceneHlaseni() {
		FError.prijemce = (text, excid) -> hlaseni.add(text);
	}

	public List<String> getHlaseni() {
		return new ArrayList<>(hlaseni);
	}

	@Override
	public void close() {
		FError.prijemce = puvodni;
	}
}
