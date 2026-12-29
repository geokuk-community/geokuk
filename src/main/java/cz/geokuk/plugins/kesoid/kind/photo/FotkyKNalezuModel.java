package cz.geokuk.plugins.kesoid.kind.photo;

import cz.geokuk.core.program.FPref;
import cz.geokuk.framework.Model0;
import cz.geokuk.framework.MyPreferences;

/** Nastavení fotek z nálezu (podle času, nebo jen den nálezu) a zapnutí odznaku fotek na mapě. Volat z vlákna Swingu. */
public class FotkyKNalezuModel extends Model0 {

	private NastaveniFotekKNalezu nastaveni = NastaveniFotekKNalezu.VYCHOZI;
	private boolean odznak = true;
	private int stranaBubliny = IkonaPruhuFotek.VYCHOZI_STRANA;

	@Override
	protected void initAndFire() {
		nacti();
		fireZmena();
	}

	@Override
	protected void reloadPreferences() {
		nacti();
		fireZmena();
	}

	private void nacti() {
		final MyPreferences p = currPrefe().node(FPref.FOTKY_K_NALEZU_node);
		nastaveni = new NastaveniFotekKNalezu(p.getBoolean(FPref.FOTKY_K_NALEZU_PODLE_CASU_value, NastaveniFotekKNalezu.VYCHOZI.podleCasu()),
				p.getInt(FPref.FOTKY_K_NALEZU_HODIN_value, NastaveniFotekKNalezu.VYCHOZI.hodin()));
		odznak = p.getBoolean(FPref.ODZNAK_FOTEK_value, true);
		stranaBubliny = IkonaPruhuFotek.omezStranu(p.getInt(FPref.BUBLINA_FOTEK_NAHLED_value, IkonaPruhuFotek.VYCHOZI_STRANA));
	}

	public NastaveniFotekKNalezu getNastaveni() {
		return nastaveni;
	}

	public boolean isOdznak() {
		return odznak;
	}

	/** Strana náhledů v bublině odznaku fotek. */
	public int getStranaBubliny() {
		return stranaBubliny;
	}

	/** Uloží stranu náhledů v bublině; událost se nevysílá, bublina si ji čte při každém zobrazení. */
	public void setStranaBubliny(final int strana) {
		stranaBubliny = IkonaPruhuFotek.omezStranu(strana);
		currPrefe().node(FPref.FOTKY_K_NALEZU_node).putInt(FPref.BUBLINA_FOTEK_NAHLED_value, stranaBubliny);
	}

	public void setNastaveni(final NastaveniFotekKNalezu nove) {
		if (nove.equals(nastaveni)) {
			return;
		}
		nastaveni = nove;
		final MyPreferences p = currPrefe().node(FPref.FOTKY_K_NALEZU_node);
		p.putBoolean(FPref.FOTKY_K_NALEZU_PODLE_CASU_value, nove.podleCasu());
		p.putInt(FPref.FOTKY_K_NALEZU_HODIN_value, nove.hodin());
		fireZmena();
	}

	public void setOdznak(final boolean zapnout) {
		if (zapnout == odznak) {
			return;
		}
		odznak = zapnout;
		currPrefe().node(FPref.FOTKY_K_NALEZU_node).putBoolean(FPref.ODZNAK_FOTEK_value, zapnout);
		fireZmena();
	}

	private void fireZmena() {
		fire(new FotkyKNalezuEvent(nastaveni, odznak));
	}
}
