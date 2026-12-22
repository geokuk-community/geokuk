package cz.geokuk.plugins.kesoid.importek;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import cz.geokuk.plugins.kesoid.sestaveni.Zdroj;

/** Zaznamenává záznamy, které načítač předá vstupu. */
final class ZaznamyNacitace implements IImportBuilder {
	final Zdroj zdroj;
	final List<Zaznam> zaznamy = new ArrayList<>();

	ZaznamyNacitace(final File soubor) {
		zdroj = new Zdroj(soubor);
	}

	@Override
	public void pridej(final Zaznam zaznam) {
		zaznamy.add(zaznam);
	}

	@Override
	public Zdroj zdroj() {
		return zdroj;
	}

	@Override
	public String vygenerujJmeno() {
		throw new AssertionError("záznamy známek mají jméno vždy");
	}

	@Override
	public void init() {}

	@Override
	public void done() {}

	<T extends Zaznam> List<T> typu(final Class<T> trida) {
		return zaznamy.stream().filter(trida::isInstance).map(trida::cast).toList();
	}
}
