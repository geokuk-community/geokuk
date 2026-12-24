package cz.geokuk.plugins.kesoid.kind.photo;

import cz.geokuk.framework.AfterInjectInit;
import cz.geokuk.framework.JMyDialog0;

class JFiltrFotekDialog extends JMyDialog0 implements AfterInjectInit {

	private static final long serialVersionUID = 1L;

	private JFiltrFotek jFiltrFotek;

	JFiltrFotekDialog() {
		setTitle("Filtr fotek");
		init();
	}

	@Override
	public void initAfterInject() {
		factory.init(jFiltrFotek);
	}

	@Override
	protected String getTemaNapovedyDialogu() {
		return null;
	}

	@Override
	protected void initComponents() {
		jFiltrFotek = new JFiltrFotek();
		add(jFiltrFotek);
	}
}
