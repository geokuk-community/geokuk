package cz.geokuk.plugins.kesoid;

import javax.swing.JComponent;

import cz.geokuk.plugins.kesoid.importek.OddilZdroju;

/** Podpanel oddílu zdrojů v panelu zdrojů stavového řádku. Dodává ho plugin jako singleton, panel nezná jeho obsah. */
public interface PodpanelOddilu {

	OddilZdroju oddil();

	/** Na EDT: obsah podpanelu nad typem zdroje; skládá se až při prvním zobrazení. */
	JComponent obsah();

	/** Otevře místo, kde se oddíl zapíná a nastavuje. */
	void otevriNastaveni();

	/** Uživatel nabídku zástupného symbolu odmítl; oddíl se dál nenabízí. */
	void neukazovat();
}
