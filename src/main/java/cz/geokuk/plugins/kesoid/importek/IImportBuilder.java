package cz.geokuk.plugins.kesoid.importek;

import cz.geokuk.plugins.kesoid.mvc.GccomNick;
import cz.geokuk.plugins.kesoid.sestaveni.Zdroj;

public interface IImportBuilder {

	void init();

	void done();

	/**
	 * Přijme nativní záznam právě čteného zdroje. Načítač v něm má doplněný zdroj a u záznamu s platnými souřadnicemi i jméno.
	 *
	 * @throws IllegalStateException
	 *             když záznamu chybí zdroj nebo jméno
	 */
	void pridej(Zaznam zaznam);

	/** Právě čtený zdroj; načítač ho dá do záznamů. */
	Zdroj zdroj();

	/**
	 * Jméno pro záznam, který ve zdroji jméno nemá. Volat jen u záznamu s platnými souřadnicemi ({@code BodZdroje.platneSouradnice}), záznam označit jako záznam
	 * s vygenerovaným jménem.
	 */
	String vygenerujJmeno();

	/** Nick uživatele na geocaching.com, podle kterého se poznají jeho logy; null, když není známý. */
	default GccomNick getGccomNick() {
		return null;
	}
}
