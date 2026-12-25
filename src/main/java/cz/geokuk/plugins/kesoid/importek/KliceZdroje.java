package cz.geokuk.plugins.kesoid.importek;

import java.util.Arrays;
import java.util.Map;

/**
 * Klíče vazeb waypointů jednoho zdroje a otisk jeho obsahu. Dva zdroje se při načítání ovlivňují (duplicitní jméno, přídavný waypoint jednoho zdroje u keše z druhého,
 * waymark u geodetického bodu z jiného souboru), když sdílejí klíč. Klíč je hash textu s jmenným prostorem; kolize hashe jen přidá zbytečné společné čtení.
 */
final class KliceZdroje {

	static final KliceZdroje PRAZDNE = new KliceZdroje(new long[0], false, 0);

	/** Seřazené, bez opakování. */
	final long[] klice;
	/** Jména se generovala číslováním za běh, v jiném běhu by se pletla. */
	final boolean bezejmenne;
	/** Otisk všeho, co ze zdroje přišlo, v pořadí čtení. */
	final long otiskObsahu;

	private KliceZdroje(final long[] klice, final boolean bezejmenne, final long otiskObsahu) {
		this.klice = klice;
		this.bezejmenne = bezejmenne;
		this.otiskObsahu = otiskObsahu;
	}

	/** Klíč jména waypointu: jméno bez dvoupísmenného prefixu, FI1234 patří ke GC1234. */
	static long klicJmena(final String jmeno) {
		return hash(hash(ZACATEK, "n:"), jmeno, Math.min(2, jmeno.length()));
	}

	static long klic(final String text) {
		return hash(ZACATEK, text);
	}

	static KliceZdroje slouc(final Iterable<KliceZdroje> zdroje) {
		final Sberac s = new Sberac();
		for (final KliceZdroje k : zdroje) {
			for (final long klic : k.klice) {
				s.pridej(klic);
			}
			s.bezejmenne |= k.bezejmenne;
		}
		return s.hotovo();
	}

	/** Počet společných klíčů. */
	int spolecnych(final KliceZdroje jine) {
		int n = 0;
		int i = 0;
		int j = 0;
		while (i < klice.length && j < jine.klice.length) {
			if (klice[i] == jine.klice[j]) {
				n++;
				i++;
				j++;
			} else if (klice[i] < jine.klice[j]) {
				i++;
			} else {
				j++;
			}
		}
		return n;
	}

	/** Mají společný klíč. */
	boolean protina(final KliceZdroje jine) {
		int i = 0;
		int j = 0;
		while (i < klice.length && j < jine.klice.length) {
			if (klice[i] == jine.klice[j]) {
				return true;
			}
			if (klice[i] < jine.klice[j]) {
				i++;
			} else {
				j++;
			}
		}
		return false;
	}

	private static final long ZACATEK = 0xcbf29ce484222325L;
	private static final long NASOBEK = 0x100000001b3L;
	/** Místo vygenerovaného jména v otisku obsahu. */
	private static final long ZNACKA_BEZ_JMENA = 0x62657a6a6d656e61L;

	private static long hash(final long h, final String s) {
		return hash(h, s, 0);
	}

	private static long hash(long h, final String s, final int od) {
		if (s == null) {
			return (h ^ 0xff) * NASOBEK;
		}
		for (int i = od; i < s.length(); i++) {
			h = (h ^ s.charAt(i)) * NASOBEK;
		}
		return (h ^ 0xfe) * NASOBEK;
	}

	private static long hash(final long h, final long v) {
		return (h ^ v) * NASOBEK + (v >>> 32);
	}

	/** Sbírá klíče a otisk obsahu při čtení zdroje. */
	static final class Sberac {
		private long[] klice = new long[64];
		private int pocet;
		private boolean bezejmenne;
		private long obsah = ZACATEK;

		void pridej(final long klic) {
			if (pocet == klice.length) {
				klice = Arrays.copyOf(klice, pocet * 2);
			}
			klice[pocet++] = klic;
		}

		void bezejmenny() {
			bezejmenne = true;
		}

		boolean maBezejmenne() {
			return bezejmenne;
		}

		/** Do otisku jde vše, co ze záznamu může ovlivnit výsledek. */
		void obsah(final Zaznam zaznam) {
			switch (zaznam) {
			case GpxWpt w -> obsah(w);
			case GeogetKes k -> obsah(k);
			case GeogetWpt w -> obsah(w);
			case GsakKes k -> obsah(k);
			case GsakWpt w -> obsah(w);
			case OpensakKes k -> obsah(k);
			case OpensakWpt w -> obsah(w);
			case Fotka f -> obsah(f);
			case ZnamkaZFeedu z -> obsah(z);
			case SouborSbirkyZnamek s -> obsah = hash(bod(obsah, s.bod()), s.pocetRadku());
			case ZnamkaZeSbirky z -> obsah(z);
			}
		}

		private void obsah(final ZnamkaZFeedu z) {
			long h = bod(obsah, z.bod());
			h = hash(h, z.bod().nazev());
			h = hash(h, z.id());
			h = hash(h, z.kodZeme());
			h = hash(h, z.nazevZeme());
			h = hash(h, z.cislo());
			h = hash(h, z.popis());
			h = hash(h, z.odkazDetail());
			h = hash(h, z.odkazWeb());
			h = hash(h, z.odkazWikipedie());
			h = hash(h, z.odkazFacebook());
			h = hash(h, z.obrazek());
			h = hash(h, z.prodejniMista().size());
			for (final ZnamkaZFeedu.MistoZFeedu m : z.prodejniMista()) {
				h = hash(h, m.id());
				h = hash(h, m.systemove() ? 1 : 0);
				h = hash(h, m.nazev());
				h = hash(h, m.wgs() == null ? 0 : Double.doubleToLongBits(m.wgs().lat));
				h = hash(h, m.wgs() == null ? 0 : Double.doubleToLongBits(m.wgs().lon));
				h = hash(h, m.web());
			}
			obsah = h;
		}

		private void obsah(final ZnamkaZeSbirky z) {
			long h = bod(obsah, z.bod());
			h = hash(h, z.zeme());
			h = hash(h, z.typ());
			h = hash(h, z.cislo());
			h = hash(h, z.nazev());
			h = hash(h, z.pocetPodob());
			obsah = hash(h, z.bylJsemZde() ? 1 : 0);
		}

		private void obsah(final OpensakKes k) {
			long h = bod(obsah, k.bod());
			h = hash(h, k.nazev());
			h = hash(h, k.zalozil());
			h = hash(h, k.vlastnik());
			h = hash(h, k.idVlastnika());
			h = hash(h, k.typ());
			h = hash(h, k.velikost());
			h = hash(h, k.obtiznost());
			h = hash(h, k.teren());
			h = hash(h, k.zeme());
			h = hash(h, k.kraj());
			h = hash(h, k.zalozeno());
			h = hash(h, k.nalezeno());
			h = hash(h, (k.nalezena() ? 1 : 0) + (k.archivovana() ? 2 : 0) + (k.dostupna() ? 4 : 0));
			h = hash(h, k.vyska());
			obsah = hash(h, k.favority());
		}

		private void obsah(final OpensakWpt w) {
			long h = bod(obsah, w.bod());
			h = hash(h, w.kodKese());
			h = hash(h, w.typ());
			obsah = hash(h, w.nazev());
		}

		private void obsah(final GsakKes k) {
			long h = bod(obsah, k.bod());
			h = hash(h, k.nazev());
			h = hash(h, k.zalozil());
			h = hash(h, k.vlastnik());
			h = hash(h, k.idVlastnika());
			h = hash(h, k.typUveden() ? 1 : 0);
			h = hash(h, k.typ());
			h = hash(h, k.velikost());
			h = hash(h, k.obtiznost());
			h = hash(h, k.teren());
			h = hash(h, k.zeme());
			h = hash(h, k.kraj());
			h = hash(h, k.okres());
			h = hash(h, k.zalozeno());
			h = hash(h, k.nalezeno());
			h = hash(h, (k.archivovana() ? 1 : 0) + (k.dostupna() ? 2 : 0));
			h = hash(h, k.vyska());
			h = hash(h, k.favority());
			obsah = hash(h, tagy(k.uzivatelskeTagy()));
		}

		private void obsah(final GsakWpt w) {
			long h = bod(obsah, w.bod());
			h = hash(h, w.kodKese());
			h = hash(h, w.typ());
			obsah = hash(h, w.nazev());
		}

		/** Jméno a souřadnice bodu; vygenerované jméno jen jako značka. */
		private static long bod(long h, final cz.geokuk.plugins.kesoid.sestaveni.BodZdroje bod) {
			h = bod.jmenoVygenerovane() ? hash(h, ZNACKA_BEZ_JMENA) : hash(h, bod.jmeno());
			h = hash(h, bod.wgs() == null ? 0 : Double.doubleToLongBits(bod.wgs().lat));
			return hash(h, bod.wgs() == null ? 0 : Double.doubleToLongBits(bod.wgs().lon));
		}

		/** Název a výška fotky jsou pevné. */
		private void obsah(final Fotka f) {
			obsah = hash(hash(hash(bod(obsah, f.bod()), f.cesta()), f.porizeno()), f.orientace());
		}

		/** Odvozené údaje bodu (název, výška, nález) a dotahovač do otisku nejdou, jdou údaje, ze kterých vznikly. */
		private void obsah(final GeogetKes k) {
			long h = bod(obsah, k.bod());
			h = hash(h, k.nazev());
			h = hash(h, k.autor());
			h = hash(h, k.typ());
			h = hash(h, k.velikost());
			h = hash(h, k.obtiznost());
			h = hash(h, k.teren());
			h = hash(h, k.stav());
			h = hash(h, k.idVlastnika());
			h = hash(h, k.zalozeno());
			h = hash(h, k.zeme());
			h = hash(h, k.kraj());
			h = hash(h, k.nalezeno());
			h = hash(h, k.hodnoceni());
			h = hash(h, k.hodnoceniPocet());
			h = hash(h, k.bestOf());
			h = hash(h, k.favority());
			h = hash(h, k.znamka());
			obsah = hash(h, tagy(k.uzivatelskeTagy()));
		}

		private void obsah(final GeogetWpt w) {
			long h = bod(obsah, w.bod());
			h = hash(h, w.kodKese());
			h = hash(h, w.prefix());
			h = hash(h, w.typ());
			obsah = hash(h, w.nazev());
		}

		/** Součet nezávisí na pořadí v mapě. */
		private static long tagy(final Map<String, String> tagy) {
			long soucet = 0;
			for (final Map.Entry<String, String> e : tagy.entrySet()) {
				soucet += hash(hash(ZACATEK, e.getKey()), e.getValue());
			}
			return soucet;
		}

		/**
		 * Hint načítaný až při zobrazení do otisku nejde. Vygenerované jméno jde jen jako značka: jeho číslo závisí na tom, které zdroje se četly dřív.
		 */
		private void obsah(final GpxWpt w) {
			long h = obsah;
			h = w.jmenoVygenerovane ? hash(h, ZNACKA_BEZ_JMENA) : hash(h, w.name);
			h = hash(h, w.wgs == null ? 0 : Double.doubleToLongBits(w.wgs.lat));
			h = hash(h, w.wgs == null ? 0 : Double.doubleToLongBits(w.wgs.lon));
			h = hash(h, Double.doubleToLongBits(w.ele));
			h = hash(h, w.desc);
			h = hash(h, w.cmt);
			h = hash(h, w.sym);
			h = hash(h, w.time);
			h = hash(h, w.type);
			h = hash(h, w.link.href);
			h = hash(h, w.link.text);
			h = hash(h, w.link.type);
			final Gpxg g = w.gpxg;
			h = hash(h, g.elevation);
			h = hash(h, g.found);
			h = hash(h, g.flag);
			h = hash(h, g.hodnoceni);
			h = hash(h, g.hodnoceniPocet);
			h = hash(h, g.bestOf);
			h = hash(h, g.favorites);
			h = hash(h, g.znamka);
			h = hash(h, g.czkraj);
			h = hash(h, g.czokres);
			h = hash(h, tagy(g.userTags));
			final Groundspeak s = w.groundspeak;
			if (s != null) {
				h = hash(h, s.name);
				h = hash(h, s.type);
				h = hash(h, s.ownerid);
				h = hash(h, s.owner);
				h = hash(h, s.placedBy);
				h = hash(h, (s.archived ? 1 : 0) + (s.availaible ? 2 : 0));
				h = hash(h, s.encodedHints);
				h = hash(h, s.state);
				h = hash(h, s.country);
				h = hash(h, s.terrain);
				h = hash(h, s.difficulty);
				h = hash(h, s.container);
				h = hash(h, s.shortDescription);
				h = hash(h, s.denNalezuZLogu);
			}
			obsah = h;
		}

		KliceZdroje hotovo() {
			final long[] serazene = Arrays.copyOf(klice, pocet);
			Arrays.sort(serazene);
			int n = 0;
			for (int i = 0; i < serazene.length; i++) {
				if (i == 0 || serazene[i] != serazene[i - 1]) {
					serazene[n++] = serazene[i];
				}
			}
			return new KliceZdroje(Arrays.copyOf(serazene, n), bezejmenne, obsah);
		}
	}
}
