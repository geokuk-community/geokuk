package cz.geokuk.plugins.kesoid.kind.znamka;

import cz.geokuk.plugins.kesoid.kind.PopiskyDefBuilder0;
import cz.geokuk.plugins.kesoidpopisky.PopiskyPatterns;

public class ProdejniMistoPopiskyDef extends PopiskyDefBuilder0 {

	@Override
	public void init() {
		label = "Prodejní místo známek";
		defaultPattern = new PopiskyPatterns().getProdejniMistoPattern();
	}
}
