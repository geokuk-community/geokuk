package cz.geokuk.plugins.kesoid.importek;

import java.nio.charset.StandardCharsets;
import java.util.*;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.kesoid.sestaveni.*;

/**
 * Nativní záznamy jednoho zdroje zapsané do bajtů, v pořadí čtení. Objekt záznamu s krátkými texty zabere několikanásobek toho, co jeho obsah; při průchodu se záznamy skládají
 * po jednom. Opakované texty (typ, autor, kraj) jsou ve slovníku a po složení se sdílejí. Málo početné druhy záznamů (fotky, známky) zůstávají jako objekty.
 */
final class ZabaleneZaznamy implements Iterable<Zaznam> {

	private static final int BLOK = 1 << 18;
	/** Odhad paměti záznamu uloženého jako objekt a režie jednoho textu ve slovníku. */
	private static final int BAJTU_OBJEKTU = 450;
	private static final int BAJTU_SLOVA = 60;

	private static final byte OBJEKT = 0;
	private static final byte GPX = 1;
	private static final byte GEOGET_KES = 2;
	private static final byte GEOGET_WPT = 3;
	private static final byte GSAK_KES = 4;
	private static final byte GSAK_WPT = 5;
	private static final byte OPENSAK_KES = 6;
	private static final byte OPENSAK_WPT = 7;

	/** Značky místo délky textu. */
	private static final int NENI = 0;
	private static final int STEJNY = 1;
	private static final int PRVNI_DELKA = 2;

	private final List<byte[]> bloky;
	private final String[] slovnik;
	/** Zdroje, dotahovače a záznamy, které se do bajtů nepřevádějí. */
	private final Object[] objekty;

	private ZabaleneZaznamy(final List<byte[]> bloky, final String[] slovnik, final Object[] objekty) {
		this.bloky = bloky;
		this.slovnik = slovnik;
		this.objekty = objekty;
	}

	@Override
	public Iterator<Zaznam> iterator() {
		return new Cteni();
	}

	/** Zapisuje záznamy; po {@link #hotovo()} se už nepoužije. */
	static final class Zapis {
		private final List<byte[]> bloky = new ArrayList<>();
		private final Map<String, Integer> slova = new HashMap<>();
		private final List<String> slovnik = new ArrayList<>();
		private final Map<Object, Integer> cislaObjektu = new IdentityHashMap<>();
		private final List<Object> objekty = new ArrayList<>();
		/** Začíná malé a roste, zdrojem je i jediná fotka. */
		private byte[] b = new byte[64];
		private int p;
		private long bajtu;

		/** Paměť zapsaných záznamů. */
		long bajtu() {
			return bajtu + p;
		}

		void pridej(final Zaznam zaznam) {
			final int zacatek = p;
			switch (zaznam) {
			case GpxWpt w -> gpx(w);
			case GeogetKes k -> geogetKes(k);
			case GeogetWpt w -> {
				bajt(GEOGET_WPT);
				bod(w.bod());
				text(w.kodKese(), null);
				slovo(w.prefix());
				slovo(w.typ());
				text(w.nazev(), w.bod().nazev());
			}
			case GsakKes k -> gsakKes(k);
			case GsakWpt w -> {
				bajt(GSAK_WPT);
				bod(w.bod());
				text(w.kodKese(), null);
				slovo(w.typ());
				text(w.nazev(), w.bod().nazev());
			}
			case OpensakKes k -> opensakKes(k);
			case OpensakWpt w -> {
				bajt(OPENSAK_WPT);
				bod(w.bod());
				text(w.kodKese(), null);
				slovo(w.typ());
				text(w.nazev(), w.bod().nazev());
			}
			default -> {
				bajt(OBJEKT);
				objekt(zaznam);
				bajtu += BAJTU_OBJEKTU;
			}
			}
			if (p > BLOK - BLOK / 16) {
				// Záznam blok nepřesahuje, čte se vždy z jednoho pole.
				uzavriBlok(zacatek == 0 ? p : zacatek);
			}
		}

		private void uzavriBlok(final int konec) {
			bloky.add(Arrays.copyOf(b, konec));
			bajtu += konec;
			final int zbytek = p - konec;
			final byte[] novy = new byte[Math.max(BLOK, zbytek)];
			System.arraycopy(b, konec, novy, 0, zbytek);
			b = novy;
			p = zbytek;
		}

		ZabaleneZaznamy hotovo() {
			if (p > 0) {
				bloky.add(Arrays.copyOf(b, p));
				bajtu += p;
				p = 0;
			}
			b = null;
			return new ZabaleneZaznamy(bloky, slovnik.toArray(new String[0]), objekty.toArray());
		}

		private void gpx(final GpxWpt w) {
			bajt(GPX);
			final Groundspeak s = w.groundspeak;
			bajt((w.jmenoVygenerovane ? 1 : 0) + (s != null ? 2 : 0) + (s != null && s.archived ? 4 : 0) + (s != null && s.availaible ? 8 : 0));
			text(w.name, null);
			wgs(w.wgs);
			objekt(w.zdroj);
			desetinne(w.ele);
			text(w.desc, null);
			text(w.cmt, w.desc);
			slovo(w.sym);
			slovo(w.time);
			slovo(w.type);
			text(w.link.href, null);
			text(w.link.text, w.desc);
			slovo(w.link.type);
			final Gpxg g = w.gpxg;
			cislo(g.elevation);
			text(g.found, null);
			cislo(g.flag);
			cislo(g.hodnoceni);
			cislo(g.hodnoceniPocet);
			cislo(g.bestOf);
			cislo(g.favorites);
			cislo(g.znamka);
			slovo(g.czkraj);
			slovo(g.czokres);
			tagy(g.userTags);
			if (s != null) {
				text(s.name, w.link.text);
				slovo(s.type);
				cislo(s.ownerid);
				slovo(s.owner);
				slovo(s.placedBy);
				text(s.encodedHints, null);
				slovo(s.state);
				slovo(s.country);
				slovo(s.terrain);
				slovo(s.difficulty);
				slovo(s.container);
				text(s.shortDescription, null);
				slovo(s.denNalezuZLogu);
			}
		}

		private void geogetKes(final GeogetKes k) {
			bajt(GEOGET_KES);
			bod(k.bod());
			text(k.nazev(), k.bod().nazev());
			slovo(k.autor());
			slovo(k.typ());
			slovo(k.velikost());
			slovo(k.obtiznost());
			slovo(k.teren());
			cislo(k.stav());
			cislo(k.idVlastnika());
			cislo(k.zalozeno());
			slovo(k.zeme());
			slovo(k.kraj());
			cislo(k.nalezeno());
			cislo(k.hodnoceni());
			cislo(k.hodnoceniPocet());
			cislo(k.bestOf());
			cislo(k.favority());
			cislo(k.znamka());
			tagy(k.uzivatelskeTagy());
			objekt(k.dotahovac());
		}

		private void gsakKes(final GsakKes k) {
			bajt(GSAK_KES);
			bod(k.bod());
			bajt((k.typUveden() ? 1 : 0) + (k.archivovana() ? 2 : 0) + (k.dostupna() ? 4 : 0));
			text(k.nazev(), k.bod().nazev());
			slovo(k.zalozil());
			slovo(k.vlastnik());
			cislo(k.idVlastnika());
			slovo(k.typ());
			slovo(k.velikost());
			slovo(k.obtiznost());
			slovo(k.teren());
			slovo(k.zeme());
			slovo(k.kraj());
			slovo(k.okres());
			slovo(k.zalozeno());
			text(k.nalezeno(), null);
			cislo(k.vyska());
			cislo(k.favority());
			tagy(k.uzivatelskeTagy());
			objekt(k.dotahovac());
		}

		private void opensakKes(final OpensakKes k) {
			bajt(OPENSAK_KES);
			bod(k.bod());
			bajt((k.nalezena() ? 1 : 0) + (k.archivovana() ? 2 : 0) + (k.dostupna() ? 4 : 0));
			text(k.nazev(), k.bod().nazev());
			slovo(k.zalozil());
			slovo(k.vlastnik());
			cislo(k.idVlastnika());
			slovo(k.typ());
			slovo(k.velikost());
			slovo(k.obtiznost());
			slovo(k.teren());
			slovo(k.zeme());
			slovo(k.kraj());
			slovo(k.zalozeno());
			text(k.nalezeno(), null);
			cislo(k.vyska());
			cislo(k.favority());
			objekt(k.dotahovac());
		}

		private void bod(final BodZdroje bod) {
			text(bod.jmeno(), null);
			bajt(bod.jmenoVygenerovane() ? 1 : 0);
			wgs(bod.wgs());
			text(bod.nazev(), null);
			switch (bod.vyska()) {
			case null -> bajt(0);
			case Vyska.Nenactena v -> bajt(1);
			case Vyska.Neuvedena v -> bajt(2);
			case Vyska.Znama v -> {
				bajt(3);
				cislo(v.metru());
			}
			}
			text(bod.nalez() == null ? null : bod.nalez().zapis(), null);
			objekt(bod.zdroj());
		}

		private void wgs(final Wgs wgs) {
			bajt(wgs == null ? 0 : 1);
			if (wgs != null) {
				desetinne(wgs.lat);
				desetinne(wgs.lon);
			}
		}

		private void tagy(final Map<String, String> tagy) {
			if (tagy == null) {
				cislo(-1);
				return;
			}
			cislo(tagy.size());
			tagy.forEach((k, v) -> {
				slovo(k);
				slovo(v);
			});
		}

		private void objekt(final Object o) {
			cislo(o == null ? -1 : cislaObjektu.computeIfAbsent(o, x -> {
				objekty.add(x);
				return objekty.size() - 1;
			}));
		}

		/** Text, který se ve zdroji opakuje. */
		private void slovo(final String s) {
			if (s == null) {
				cislo(-1);
				return;
			}
			Integer i = slova.get(s);
			if (i == null) {
				i = slovnik.size();
				slova.put(s, i);
				slovnik.add(s);
				bajtu += BAJTU_SLOVA + s.length();
			}
			cislo(i);
		}

		/** Text zapsaný přímo; když je stejný jako {@code predchozi}, zapíše se jen značka. */
		private void text(final String s, final String predchozi) {
			if (s == null) {
				cislo(NENI);
				return;
			}
			if (s.equals(predchozi)) {
				cislo(STEJNY);
				return;
			}
			final int delka = s.length();
			cislo(delka + PRVNI_DELKA);
			misto(3 * delka + 1);
			final int priznak = p++;
			boolean ascii = true;
			for (int i = 0; i < delka; i++) {
				final char c = s.charAt(i);
				if (c < 0x80) {
					b[p++] = (byte) c;
				} else {
					ascii = false;
					if (c < 0x800) {
						b[p++] = (byte) (0xC0 | c >> 6);
					} else {
						b[p++] = (byte) (0xE0 | c >> 12);
						b[p++] = (byte) (0x80 | c >> 6 & 0x3F);
					}
					b[p++] = (byte) (0x80 | c & 0x3F);
				}
			}
			b[priznak] = (byte) (ascii ? 1 : 0);
		}

		private void desetinne(final double d) {
			misto(8);
			final long l = Double.doubleToRawLongBits(d);
			for (int i = 56; i >= 0; i -= 8) {
				b[p++] = (byte) (l >>> i);
			}
		}

		private void cislo(final long cislo) {
			misto(10);
			long l = cislo << 1 ^ cislo >> 63;
			while ((l & ~0x7FL) != 0) {
				b[p++] = (byte) (l | 0x80);
				l >>>= 7;
			}
			b[p++] = (byte) l;
		}

		private void bajt(final int hodnota) {
			misto(1);
			b[p++] = (byte) hodnota;
		}

		private void misto(final int kolik) {
			if (b.length - p < kolik) {
				b = Arrays.copyOf(b, Math.max(b.length * 2, p + kolik));
			}
		}
	}

	/** Skládá záznamy ve stejném pořadí polí, v jakém je {@link Zapis} zapsal. Argumenty konstruktoru se v Javě vyhodnocují zleva doprava. */
	private final class Cteni implements Iterator<Zaznam> {
		private final Iterator<byte[]> dalsi = bloky.iterator();
		private byte[] b = new byte[0];
		private int p;

		@Override
		public boolean hasNext() {
			return p < b.length || dalsi.hasNext();
		}

		@Override
		public Zaznam next() {
			if (p == b.length) {
				b = dalsi.next();
				p = 0;
			}
			final byte druh = b[p++];
			return switch (druh) {
			case OBJEKT -> (Zaznam) objekt();
			case GPX -> gpx();
			case GEOGET_KES -> geogetKes();
			case GEOGET_WPT -> {
				final BodZdroje bod = bod();
				yield new GeogetWpt(bod, text(null), slovo(), slovo(), text(bod.nazev()));
			}
			case GSAK_KES -> gsakKes();
			case GSAK_WPT -> {
				final BodZdroje bod = bod();
				yield new GsakWpt(bod, text(null), slovo(), text(bod.nazev()));
			}
			case OPENSAK_KES -> opensakKes();
			case OPENSAK_WPT -> {
				final BodZdroje bod = bod();
				yield new OpensakWpt(bod, text(null), slovo(), text(bod.nazev()));
			}
			default -> throw new IllegalStateException("Neznámý druh záznamu " + druh);
			};
		}

		private GpxWpt gpx() {
			final GpxWpt w = new GpxWpt();
			final int priznaky = b[p++];
			w.jmenoVygenerovane = (priznaky & 1) != 0;
			w.name = text(null);
			w.wgs = wgs();
			w.zdroj = (Zdroj) objekt();
			w.ele = desetinne();
			w.desc = text(null);
			w.cmt = text(w.desc);
			w.sym = slovo();
			w.time = slovo();
			w.type = slovo();
			w.link.href = text(null);
			w.link.text = text(w.desc);
			w.link.type = slovo();
			final Gpxg g = w.gpxg;
			g.elevation = cele();
			g.found = text(null);
			g.flag = cele();
			g.hodnoceni = cele();
			g.hodnoceniPocet = cele();
			g.bestOf = cele();
			g.favorites = cele();
			g.znamka = cele();
			g.czkraj = slovo();
			g.czokres = slovo();
			final int tagu = cele();
			for (int i = 0; i < tagu; i++) {
				g.putUserTag(slovo(), slovo());
			}
			if ((priznaky & 2) != 0) {
				final Groundspeak s = new Groundspeak();
				s.archived = (priznaky & 4) != 0;
				s.availaible = (priznaky & 8) != 0;
				s.name = text(w.link.text);
				s.type = slovo();
				s.ownerid = cele();
				s.owner = slovo();
				s.placedBy = slovo();
				s.encodedHints = text(null);
				s.state = slovo();
				s.country = slovo();
				s.terrain = slovo();
				s.difficulty = slovo();
				s.container = slovo();
				s.shortDescription = text(null);
				s.denNalezuZLogu = slovo();
				w.groundspeak = s;
			}
			return w;
		}

		private GeogetKes geogetKes() {
			final BodZdroje bod = bod();
			return new GeogetKes(bod, text(bod.nazev()), slovo(), slovo(), slovo(), slovo(), slovo(), cele(), cele(), cele(), slovo(), slovo(), cislo(), cele(), cele(), cele(), cele(), cele(),
					tagy(), (DotahovacZDatabaze) objekt(), null);
		}

		private GsakKes gsakKes() {
			final BodZdroje bod = bod();
			final int priznaky = b[p++];
			return new GsakKes(bod, text(bod.nazev()), slovo(), slovo(), cele(), (priznaky & 1) != 0, slovo(), slovo(), slovo(), slovo(), slovo(), slovo(), slovo(), slovo(), text(null),
					(priznaky & 2) != 0, (priznaky & 4) != 0, cele(), cele(), tagy(), (DotahovacZDatabaze) objekt(), null);
		}

		private OpensakKes opensakKes() {
			final BodZdroje bod = bod();
			final int priznaky = b[p++];
			return new OpensakKes(bod, text(bod.nazev()), slovo(), slovo(), cele(), slovo(), slovo(), slovo(), slovo(), slovo(), slovo(), slovo(), (priznaky & 1) != 0, text(null),
					(priznaky & 2) != 0, (priznaky & 4) != 0, cele(), cele(), (DotahovacZDatabaze) objekt(), null);
		}

		private BodZdroje bod() {
			final String jmeno = text(null);
			final boolean vygenerovane = b[p++] != 0;
			final Wgs wgs = wgs();
			final String nazev = text(null);
			final Vyska vyska = switch (b[p++]) {
			case 0 -> null;
			case 1 -> Vyska.NENACTENA;
			case 2 -> Vyska.NEUVEDENA;
			default -> new Vyska.Znama(cele());
			};
			final String nalez = text(null);
			return new BodZdroje(jmeno, vygenerovane, wgs, nazev, vyska, nalez == null ? null : new Nalez(nalez), (Zdroj) objekt());
		}

		private Wgs wgs() {
			return b[p++] == 0 ? null : new Wgs(desetinne(), desetinne());
		}

		/** Neměnná mapa v původním pořadí. */
		private Map<String, String> tagy() {
			final int tagu = cele();
			if (tagu <= 0) {
				return tagu == 0 ? Map.of() : null;
			}
			final Map<String, String> tagy = new LinkedHashMap<>();
			for (int i = 0; i < tagu; i++) {
				tagy.put(slovo(), slovo());
			}
			return Collections.unmodifiableMap(tagy);
		}

		private Object objekt() {
			final int i = cele();
			return i < 0 ? null : objekty[i];
		}

		private String slovo() {
			final int i = cele();
			return i < 0 ? null : slovnik[i];
		}

		private String text(final String predchozi) {
			final int znacka = cele();
			if (znacka == NENI) {
				return null;
			}
			if (znacka == STEJNY) {
				return predchozi;
			}
			final int delka = znacka - PRVNI_DELKA;
			if (b[p++] != 0) {
				p += delka;
				return new String(b, p - delka, delka, StandardCharsets.ISO_8859_1);
			}
			final char[] znaky = new char[delka];
			for (int i = 0; i < delka; i++) {
				final int c = b[p++];
				if (c >= 0) {
					znaky[i] = (char) c;
				} else if ((c & 0x20) == 0) {
					znaky[i] = (char) ((c & 0x1F) << 6 | b[p++] & 0x3F);
				} else {
					znaky[i] = (char) ((c & 0x0F) << 12 | (b[p++] & 0x3F) << 6 | b[p++] & 0x3F);
				}
			}
			return new String(znaky);
		}

		private double desetinne() {
			long l = 0;
			for (int i = 0; i < 8; i++) {
				l = l << 8 | b[p++] & 0xFF;
			}
			return Double.longBitsToDouble(l);
		}

		private int cele() {
			return (int) cislo();
		}

		private long cislo() {
			long l = 0;
			for (int posun = 0;; posun += 7) {
				final byte x = b[p++];
				l |= (long) (x & 0x7F) << posun;
				if (x >= 0) {
					return l >>> 1 ^ -(l & 1);
				}
			}
		}
	}
}
