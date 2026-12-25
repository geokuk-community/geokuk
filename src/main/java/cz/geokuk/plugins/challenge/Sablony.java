package cz.geokuk.plugins.challenge;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import cz.geokuk.plugins.challenge.Challenge.OblastDef;
import cz.geokuk.plugins.challenge.Challenge.Stred;
import cz.geokuk.plugins.challenge.Challenge.Typ;
import cz.geokuk.plugins.challenge.Challenge.ZdrojPravidel;

/** Přednastavené definice; uživatel je může upravit, protože jde o obyčejná data {@link Challenge}. */
public final class Sablony {

	/** Označení oblastí v {@link PoskytovatelOblasti}. */
	public static final String STAT_CESKO = "stat-cz";
	/** Hlavní město Praha a okresy Praha-východ a Praha-západ jako jeden obrys. */
	public static final String PRAHA = "praha";

	/** Název keše na gc.com tak, jak je v originále, s kódem před ním. */
	public static final String NAZEV_CESKO = Katalog360.najdi("GC4PCQB").sablona().nazev();
	public static final String NAZEV_PRAHA = Katalog360.najdi("GC56R49").sablona().nazev();

	/** Starší názvy šablon, které se v uloženém seznamu aktivních převedou na současné. */
	private static final java.util.Map<String, String> STARE_NAZVY = new java.util.HashMap<>();

	static {
		STARE_NAZVY.put("360° of the Czech Republic", NAZEV_CESKO);
		STARE_NAZVY.put("360° of Prague", NAZEV_PRAHA);
	}

	private Sablony() {}

	/** Současný název šablony pro název uložený dřív; ostatní názvy beze změny. */
	static String soucasnyNazev(final String nazev) {
		final String novy = STARE_NAZVY.get(nazev);
		return novy == null ? nazev : novy;
	}

	/** PGC „360 from home“ je odznak bez GC kódu; střed je domov a počítá se po kouli. */
	public static Challenge od360Domova() {
		return new Challenge("360° od domova", Typ.SEKTORY_360, Stred.domov(), OblastDef.zadna(), ZdrojPravidel.PGC);
	}

	/** GC4PCQB: střed je výchozí bod listingu, oblast stát ČR. */
	public static Challenge cesko360() {
		return Katalog360.najdi("GC4PCQB").sablona();
	}

	/** GC56R49: střed je výchozí bod listingu, oblast hl. m. Praha a okresy Praha-východ a Praha-západ. */
	public static Challenge praha360() {
		return Katalog360.najdi("GC56R49").sablona();
	}

	/** Všech 81 kombinací obtížnosti a terénu po půlkách od 1 do 5, střed v domově. */
	public static Challenge maticeDT() {
		return new Challenge("Matice D/T", Typ.DT_MATICE, Stred.domov(), OblastDef.zadna(), ZdrojPravidel.PGC);
	}

	/** Nález v každém z 365 dnů roku (bez 29. 2.); kandidáty jsou budoucí eventy. */
	public static Challenge kalendar() {
		return new Challenge("Kalendář", Typ.KALENDAR, Stred.domov(), OblastDef.zadna(), ZdrojPravidel.PGC);
	}

	/** 360° od domova, všechny z {@link Katalog360} a matice D/T. */
	public static List<Challenge> vse() {
		final List<Challenge> v = new ArrayList<>();
		v.add(od360Domova());
		for (final Katalog360.Polozka p : Katalog360.polozky()) {
			v.add(p.sablona());
		}
		v.add(maticeDT());
		return Collections.unmodifiableList(v);
	}

	/** Šablony včetně kalendáře, jen když se v rozhraní nabízí ({@link ChallengeModel#setKalendarVUi}). */
	static List<Challenge> vse(final boolean kalendar) {
		if (!kalendar) {
			return vse();
		}
		final List<Challenge> v = new java.util.ArrayList<>(vse());
		v.add(kalendar());
		return Collections.unmodifiableList(v);
	}
}
