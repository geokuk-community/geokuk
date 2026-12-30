package cz.geokuk.core.program;

import cz.geokuk.framework.AfterInjectInit;
import cz.geokuk.framework.JMyDialog0;

public class JUmisteniSouboruDialog extends JMyDialog0 implements AfterInjectInit {

	private static final long serialVersionUID = 7180968190465321695L;
	/** Nejmenší velikost, ve které se ovládací prvky záložek ještě nerozpadnou a tlačítko Uložit je vidět. */
	static final java.awt.Dimension NEJMENSI_VELIKOST = new java.awt.Dimension(640, 420);
	private JPrehledSouboru jPrehledSoubor;

	public JUmisteniSouboruDialog() {
		setTitle("Umístění souborů");
		init();
	}

	public void fokusni(final ESouborPanelName panelName) {
		jPrehledSoubor.fokusni(panelName);
	}

	/** Vybere záložku podle názvu, i záložku modulu. */
	public void vyberZalozku(final String nazev) {
		jPrehledSoubor.vyberZalozku(nazev);
	}

	/*
	 * (non-Javadoc)
	 *
	 * @see cz.geokuk.framework.AfterInjectInit#initAfterInject()
	 */
	@Override
	public void initAfterInject() {
		factory.init(jPrehledSoubor);
		// Záložky modulů přibudou až tady, velikost se proto počítá až s nimi.
		nastavVelikostPodleObsahu(NEJMENSI_VELIKOST);
	}

	@Override
	protected String getTemaNapovedyDialogu() {
		return "UmisteniSouboru";
	}

	@Override
	protected void initComponents() {
		jPrehledSoubor = new JPrehledSouboru(null);
		// add(new JScrollPane(jPrehledSoubor));
		add(jPrehledSoubor);
	}

}
