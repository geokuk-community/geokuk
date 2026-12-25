package cz.geokuk.plugins.kesoid.importek;

import java.io.File;
import java.lang.management.ManagementFactory;
import java.lang.reflect.*;
import java.util.*;

import org.junit.Assert;
import org.junit.Test;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.kesoid.sestaveni.*;

public class ZabaleneZaznamyTest {

	private static final List<Class<? extends Zaznam>> ZABALENE = List.of(GpxWpt.class, GeogetKes.class, GeogetWpt.class, GsakKes.class, GsakWpt.class, OpensakKes.class,
			OpensakWpt.class);
	private static final String[] TEXTY = { "", "GC1", "Hrad", "Kešička ďábelská", "\u20ac 5 – „lom“", "\ud83c\udf32 les", "\ud83c osamocený", "\u0000\u007f\u0080\u07ff\u0800\uffff" };

	private final Random r = new Random(5);
	private final Zdroj zdroj = new Zdroj(new File("a.db3"));
	private final DotahovacZDatabaze dotahovac = kod -> kod;

	/** Všechna pole všech druhů záznamů přežijí zápis, i přes hranici bloků. Nové pole záznamu se do porovnání dostane samo. */
	@Test
	public void slozeneZaznamyMajiStejneUdaje() throws Exception {
		final List<Zaznam> puvodni = new ArrayList<>();
		for (int i = 0; i < 20_000; i++) {
			puvodni.add(nahodny(ZABALENE.get(i % ZABALENE.size())));
		}
		final ZabaleneZaznamy zabalene = zabal(puvodni);
		for (int pruchod = 0; pruchod < 2; pruchod++) {
			final Iterator<Zaznam> it = zabalene.iterator();
			for (final Zaznam z : puvodni) {
				final Zaznam slozeny = it.next();
				Assert.assertNotSame(z, slozeny);
				Assert.assertEquals(popis(z), popis(slozeny));
				Assert.assertEquals(popis(z.bod()), popis(slozeny.bod()));
			}
			Assert.assertFalse(it.hasNext());
		}
	}

	@Test
	public void textDelsiNezBlok() throws Exception {
		final GpxWpt dlouhy = (GpxWpt) nahodny(GpxWpt.class);
		dlouhy.desc = "ž".repeat(400_000);
		final List<Zaznam> puvodni = List.of(nahodny(GsakWpt.class), dlouhy, nahodny(GeogetWpt.class), dlouhy);
		final Iterator<Zaznam> it = zabal(puvodni).iterator();
		for (final Zaznam z : puvodni) {
			Assert.assertEquals(popis(z), popis(it.next()));
		}
		Assert.assertFalse(it.hasNext());
	}

	/** Pořadí uživatelských tagů určuje pořadí genů. */
	@Test
	public void uzivatelskeTagyMajiPuvodniPoradi() {
		final Map<String, String> tagy = new LinkedHashMap<>();
		for (final String s : new String[] { "z", "a", "m", "b" }) {
			tagy.put(s, s + "1");
		}
		final GeogetKes k = GeogetKes.builder().bod(bod()).uzivatelskeTagy(tagy).build();
		final GeogetKes slozena = (GeogetKes) zabal(List.of(k)).iterator().next();
		Assert.assertEquals(List.copyOf(tagy.entrySet()), List.copyOf(slozena.uzivatelskeTagy().entrySet()));
	}

	/** Opakovaný text je po složení v paměti jednou, i pro kešoidy na mapě. */
	@Test
	public void opakovaneTextySeSdileji() {
		final List<Zaznam> dve = List.of(GeogetKes.builder().bod(bod()).autor(new String("Autor")).build(), GeogetKes.builder().bod(bod()).autor(new String("Autor")).build());
		final Iterator<Zaznam> it = zabal(dve).iterator();
		Assert.assertSame(((GeogetKes) it.next()).autor(), ((GeogetKes) it.next()).autor());
	}

	@Test
	public void ostatniDruhyZustavajiObjektem() {
		final Zaznam fotka = new Fotka(bod(), "a/b.jpg", null, 1);
		final Zaznam wpt = new GsakWpt(bod(), "GC1", "Parking Area", "P");
		final Iterator<Zaznam> it = zabal(List.of(fotka, wpt, fotka)).iterator();
		Assert.assertSame(fotka, it.next());
		Assert.assertEquals(popis(wpt), popis(it.next()));
		Assert.assertSame(fotka, it.next());
		Assert.assertFalse(it.hasNext());
	}

	@Test
	public void prazdnyZdroj() {
		Assert.assertFalse(zabal(List.of()).iterator().hasNext());
	}

	/** Fotka ve složce je samostatný zdroj, ve složce jich můžou být desetitisíce. */
	@Test
	public void zdrojSJednimZaznamemAlokujeMalo() {
		final List<Zaznam> fotka = List.of(new Fotka(bod(), "a/b.jpg", null, 1));
		final List<Zaznam> wpt = List.of(new GsakWpt(bod(), "GC1", "Parking Area", "P"));
		zabal(fotka);
		zabal(wpt);
		final com.sun.management.ThreadMXBean vlakna = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
		final long pred = vlakna.getCurrentThreadAllocatedBytes();
		for (int i = 0; i < 500; i++) {
			zabal(fotka);
			zabal(wpt);
		}
		final long naZdroj = (vlakna.getCurrentThreadAllocatedBytes() - pred) / 1000;
		Assert.assertTrue(naZdroj + " B na zdroj", naZdroj < 10_000);
	}

	/** Limit paměti počítá i záznamy držené jako objekt a slovník opakovaných textů. */
	@Test
	public void velikostZahrnujeObjektyASlovnik() {
		final ZabaleneZaznamy.Zapis zapis = new ZabaleneZaznamy.Zapis();
		zapis.pridej(new Fotka(bod(), "a/b.jpg", null, 1));
		Assert.assertTrue("objekt: " + zapis.bajtu(), zapis.bajtu() > 200);
		final long pred = zapis.bajtu();
		zapis.pridej(new GsakWpt(bod(), "GC1", "x".repeat(1000), "P"));
		Assert.assertTrue("slovník: " + (zapis.bajtu() - pred), zapis.bajtu() - pred > 1000);
		final long celkem = zapis.bajtu();
		zapis.hotovo();
		Assert.assertEquals(celkem, zapis.bajtu());
	}

	private static ZabaleneZaznamy zabal(final List<Zaznam> zaznamy) {
		final ZabaleneZaznamy.Zapis zapis = new ZabaleneZaznamy.Zapis();
		zaznamy.forEach(zapis::pridej);
		return zapis.hotovo();
	}

	private BodZdroje bod() {
		return new BodZdroje("GC1", false, new Wgs(50, 14), "Hrad", Vyska.NEUVEDENA, null, zdroj);
	}

	private Zaznam nahodny(final Class<? extends Zaznam> typ) throws Exception {
		return (Zaznam) hodnota(typ, typ.getSimpleName());
	}

	private Object hodnota(final Class<?> typ, final String jmeno) throws Exception {
		if (typ == String.class) {
			// Prefix se počítá z kódu keše, načítač ho nezadává; u waypointu GeoGetu je to údaj.
			return jmeno.equals("Kes.prefix") || r.nextInt(5) == 0 ? null : TEXTY[r.nextInt(TEXTY.length)] + (r.nextBoolean() ? r.nextInt(1000) : "");
		}
		if (typ == int.class) {
			return r.nextInt(3) == 0 ? -1 : r.nextInt() >> r.nextInt(32);
		}
		if (typ == long.class) {
			return r.nextLong() >> r.nextInt(64);
		}
		if (typ == double.class) {
			return r.nextInt(4) == 0 ? 0 : r.nextGaussian() * 1000;
		}
		if (typ == boolean.class) {
			return r.nextBoolean();
		}
		if (typ == Wgs.class) {
			return r.nextInt(9) == 0 ? null : new Wgs(r.nextDouble() * 180 - 90, r.nextDouble() * 400 - 200);
		}
		if (typ == Zdroj.class) {
			return zdroj;
		}
		if (typ == DotahovacZDatabaze.class) {
			return r.nextBoolean() ? null : dotahovac;
		}
		if (typ == Vyska.class) {
			return new Vyska[] { Vyska.NENACTENA, Vyska.NEUVEDENA, new Vyska.Znama(r.nextInt(2000) - 100) }[r.nextInt(3)];
		}
		if (typ == Nalez.class) {
			return r.nextBoolean() ? null : new Nalez(TEXTY[r.nextInt(TEXTY.length)]);
		}
		if (typ == Map.class) {
			final Map<String, String> tagy = new LinkedHashMap<>();
			for (int i = r.nextInt(4); i > 0; i--) {
				tagy.put("gen" + r.nextInt(50), TEXTY[r.nextInt(TEXTY.length)]);
			}
			return tagy;
		}
		if (typ == Groundspeak.class && r.nextInt(3) == 0) {
			return null;
		}
		if (typ.isRecord()) {
			final RecordComponent[] slozky = typ.getRecordComponents();
			final Class<?>[] typy = new Class<?>[slozky.length];
			final Object[] hodnoty = new Object[slozky.length];
			for (int i = 0; i < slozky.length; i++) {
				typy[i] = slozky[i].getType();
				hodnoty[i] = hodnota(typy[i], (typ.getSimpleName().endsWith("Kes") ? "Kes." : "") + slozky[i].getName());
			}
			return typ.getDeclaredConstructor(typy).newInstance(hodnoty);
		}
		final Constructor<?> k = typ.getDeclaredConstructor();
		k.setAccessible(true);
		final Object o = k.newInstance();
		for (final Field f : pole(typ)) {
			final Object h = hodnota(f.getType(), f.getName());
			if (f.getType() == GpxLink.class || f.getType() == Gpxg.class) {
				for (final Field g : pole(f.getType())) {
					if (g.getType() == Map.class) {
						((Gpxg) h).userTags.forEach(((Gpxg) f.get(o))::putUserTag);
					} else {
						g.set(f.get(o), g.get(h));
					}
				}
			} else {
				f.set(o, h);
			}
		}
		return o;
	}

	private static List<Field> pole(final Class<?> typ) {
		final List<Field> pole = new ArrayList<>();
		for (final Field f : typ.getDeclaredFields()) {
			if (!Modifier.isStatic(f.getModifiers()) && !Modifier.isPrivate(f.getModifiers()) && !f.isSynthetic()) {
				pole.add(f);
			}
		}
		Assert.assertFalse(typ.toString(), pole.isEmpty());
		return pole;
	}

	/** Všechna pole záznamu i s vnořenými; společné objekty musí být tytéž. */
	private static String popis(final Object o) {
		try {
			if (o == null || o instanceof String || o instanceof Number || o instanceof Boolean || o instanceof Map) {
				return o instanceof String s ? "\"" + s.chars().boxed().toList() + "\"" : String.valueOf(o);
			}
			if (o instanceof Wgs w) {
				return w.lat + " " + w.lon;
			}
			if (o instanceof Zdroj || o instanceof DotahovacZDatabaze) {
				return "@" + System.identityHashCode(o);
			}
			final StringBuilder sb = new StringBuilder(o.getClass().getSimpleName()).append('[');
			if (o.getClass().isRecord()) {
				for (final RecordComponent c : o.getClass().getRecordComponents()) {
					c.getAccessor().setAccessible(true);
					sb.append(c.getName()).append('=').append(popis(c.getAccessor().invoke(o))).append(", ");
				}
			} else {
				for (final Field f : pole(o.getClass())) {
					sb.append(f.getName()).append('=').append(popis(f.get(o))).append(", ");
				}
			}
			return sb.append(']').toString();
		} catch (final ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}
}
