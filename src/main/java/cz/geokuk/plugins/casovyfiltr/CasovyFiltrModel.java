package cz.geokuk.plugins.casovyfiltr;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.Collection;

import cz.geokuk.core.program.FPref;
import cz.geokuk.framework.Model0;
import cz.geokuk.framework.MyPreferences;
import cz.geokuk.plugins.kesoid.EKesVztah;
import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.Kesoid;
import cz.geokuk.plugins.kesoid.kind.kes.Kes;
import cz.geokuk.plugins.kesoid.kind.photo.Photo;
import cz.geokuk.plugins.kesoid.mvc.KesoidModel;
import cz.geokuk.plugins.kesoid.mvc.KeskyNactenyEvent;

/** Nastavení časového filtru (zapnuto, střed, okno) a rozsah časů fotek a nálezů v načtených datech. Volat z vlákna Swingu. */
public class CasovyFiltrModel extends Model0 {

	/** Nejstarší a nejnovější čas fotky nebo nálezu. */
	public record Rozsah(LocalDateTime od, LocalDateTime doCasu) {}

	/** Starší čas pořízení bývá nenastavené datum fotoaparátu; do rozsahu posuvníku se nepočítá. */
	static final LocalDate NEJDRIVE_FOTKA = LocalDate.of(1980, 1, 1);

	private boolean zapnuto;
	private OknoCasu okno = OknoCasu.TYDEN;
	/** null = nejnovější čas v datech. */
	private LocalDateTime stred;
	private Rozsah rozsah;
	private KesBag zpracovane;
	private KesoidModel kesoidModel;

	public void inject(final KesoidModel kesoidModel) {
		this.kesoidModel = kesoidModel;
	}

	@Override
	protected void initAndFire() {
		nacti();
		zmena(false);
	}

	@Override
	protected void reloadPreferences() {
		nacti();
		zmena(false);
	}

	private void nacti() {
		final MyPreferences p = currPrefe().node(FPref.CASOVY_FILTR_node);
		zapnuto = p.getBoolean(FPref.CASOVY_FILTR_ZAPNUTO_value, false);
		okno = p.getEnum(FPref.CASOVY_FILTR_OKNO_value, OknoCasu.TYDEN, OknoCasu.class);
		stred = cas(p.get(FPref.CASOVY_FILTR_STRED_value, null));
	}

	static LocalDateTime cas(final String text) {
		if (text == null || text.isBlank()) {
			return null;
		}
		try {
			return LocalDateTime.parse(text.trim());
		} catch (final DateTimeParseException e) {
			return null;
		}
	}

	public void onEvent(final KeskyNactenyEvent event) {
		final KesBag vsechny = event.getVsechny();
		if (vsechny == null || vsechny == zpracovane) {
			return;
		}
		zpracovane = vsechny;
		rozsah = rozsah(vsechny.getKesoidy());
		zmena(false);
	}

	/** Rozsah časů fotek a nálezů; null, když žádné nejsou. */
	static Rozsah rozsah(final Collection<Kesoid> kesoidy) {
		LocalDateTime od = null;
		LocalDateTime doCasu = null;
		for (final Kesoid k : kesoidy) {
			LocalDateTime t = null;
			LocalDateTime konec = null;
			if (k instanceof final Photo fotka && fotka.getPorizeno() != null && !fotka.getPorizeno().toLocalDate().isBefore(NEJDRIVE_FOTKA)) {
				t = fotka.getPorizeno();
				konec = t;
			} else if (k instanceof final Kes kes && kes.getVztah() == EKesVztah.FOUND) {
				final LocalDate den = CasovyFiltr.denNalezu(kes);
				if (den != null) {
					t = den.atStartOfDay();
					konec = den.atTime(23, 59);
				}
			}
			if (t != null) {
				od = od == null || t.isBefore(od) ? t : od;
				doCasu = doCasu == null || konec.isAfter(doCasu) ? konec : doCasu;
			}
		}
		return od == null ? null : new Rozsah(od, doCasu);
	}

	public boolean isZapnuto() {
		return zapnuto;
	}

	public OknoCasu getOkno() {
		return okno;
	}

	public Rozsah getRozsah() {
		return rozsah;
	}

	/** Střed okna: uložený, jinak nejnovější čas v datech, jinak teď. */
	public LocalDateTime getStred() {
		if (stred != null) {
			return stred;
		}
		return rozsah != null ? rozsah.doCasu() : LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES);
	}

	public void setZapnuto(final boolean zapnuto) {
		if (this.zapnuto != zapnuto) {
			this.zapnuto = zapnuto;
			zmena(true);
		}
	}

	public void setOkno(final OknoCasu okno) {
		if (this.okno != okno) {
			this.okno = okno;
			zmena(true);
		}
	}

	public void setStred(final LocalDateTime stred) {
		final LocalDateTime novy = stred.truncatedTo(ChronoUnit.MINUTES);
		if (!novy.equals(this.stred)) {
			this.stred = novy;
			zmena(true);
		}
	}

	/**
	 * Posune střed o šířku okna, s {@code desetina} o její desetinu; střed zůstane v rozsahu dat.
	 *
	 * @param smer
	 *            1 dopředu, -1 zpět
	 */
	public void posun(final int smer, final boolean desetina) {
		setStred(posunuty(getStred(), okno, smer, desetina, rozsah));
	}

	static LocalDateTime posunuty(final LocalDateTime stred, final OknoCasu okno, final int smer, final boolean desetina, final Rozsah rozsah) {
		final Duration krok = desetina ? okno.krok().dividedBy(10) : okno.krok();
		final LocalDateTime novy = smer < 0 ? stred.minus(krok) : stred.plus(krok);
		if (rozsah == null) {
			return novy;
		}
		return novy.isBefore(rozsah.od()) ? rozsah.od() : novy.isAfter(rozsah.doCasu()) ? rozsah.doCasu() : novy;
	}

	/** Filtr pro mapu; null, když nefiltruje. */
	CasovyFiltr filtr() {
		return zapnuto && okno != OknoCasu.VSE ? new CasovyFiltr(getStred(), okno) : null;
	}

	private void zmena(final boolean ulozit) {
		if (ulozit) {
			final MyPreferences p = currPrefe().node(FPref.CASOVY_FILTR_node);
			p.putBoolean(FPref.CASOVY_FILTR_ZAPNUTO_value, zapnuto);
			p.putEnum(FPref.CASOVY_FILTR_OKNO_value, okno);
			if (stred != null) {
				p.put(FPref.CASOVY_FILTR_STRED_value, stred.toString());
			}
		}
		if (kesoidModel != null) {
			kesoidModel.setFiltrCasu(filtr());
		}
		fire(new CasovyFiltrZmenenEvent());
	}
}
