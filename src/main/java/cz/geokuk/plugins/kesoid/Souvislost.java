package cz.geokuk.plugins.kesoid;

/**
 * Souvislost dvou kešoidů po vyřešení. Kešoidy se porovnávají identitou ({@link Kesoid} nepřepisuje {@code equals}).
 *
 * @param poradi
 *            pořadí prvního konce mezi prvními konci téhož druhého; má smysl jen u seřazeného typu
 */
public record Souvislost(TypSouvislosti typ, Kesoid prvni, Kesoid druhy, int poradi) {

	/**
	 * Druhý konec pro první a naopak.
	 *
	 * @throws IllegalArgumentException
	 *             {@code k} není konec této souvislosti
	 */
	public Kesoid protejsek(final Kesoid k) {
		if (k == druhy) {
			return prvni;
		}
		if (k == prvni) {
			return druhy;
		}
		throw new IllegalArgumentException("Kešoid " + (k == null ? null : k.getIdentifier()) + " není konec souvislosti " + typ.id());
	}
}
