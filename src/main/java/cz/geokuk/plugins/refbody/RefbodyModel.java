package cz.geokuk.plugins.refbody;

import java.io.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;

import javax.swing.SwingUtilities;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.core.program.FPref;
import cz.geokuk.framework.Factory;
import cz.geokuk.framework.Model0;
import cz.geokuk.plugins.kesoid.mvc.KesoidModel;
import cz.geokuk.util.exception.EExceptionSeverity;
import cz.geokuk.util.exception.FExceptionDumper;
import cz.geokuk.util.file.CloudFile;
import cz.geokuk.util.file.Filex;
import cz.geokuk.util.file.TextovySoubor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class RefbodyModel extends Model0 {



	private static final Wgs DEFAULTNI_DOMACI_SOURADNICE = new Wgs(49.8, 15.5);

	private Wgs hc;

	private Factory factory;

	private KesoidModel kesoidModel;

	public Wgs getHc() {
		return hc;
	}

	@Override
	public void inject(final Factory factory) {
		this.factory = factory;
	}

	public void inject(final KesoidModel kesoidModel) {
		this.kesoidModel = kesoidModel;
	}

	/** Za jak dlouho se zkusí znovu přečíst soubor, který se nestáhl z cloudu. */
	private static final long ZNOVU_Z_CLOUDU_MS = 60_000;

	/**
	 * Referenční body z geohome.ini GeoGetu; soubor se čte mimo EDT (složka může být na neodpovídajícím disku), akce pak dostane {@code hotovo} na EDT. Na soubor,
	 * který je jen v cloudu, se čeká, dokud se nestáhne nebo se nezmění složka GeoGetu.
	 */
	public void nactiNaPozadi(final Consumer<List<NaKonkretniBodAction>> hotovo) {
		final File file = geohome();
		if (file == null) {
			return;
		}
		final Thread vlakno = new Thread(() -> {
			final List<RefBod> body = precti(file, TextovySoubor::nacti, f -> !CloudFile.onlineOnly(List.of(f)).isEmpty(), () -> pockej() && file.equals(geohome()));
			SwingUtilities.invokeLater(() -> {
				final List<NaKonkretniBodAction> akce = new ArrayList<>();
				for (final RefBod bod : body) {
					akce.add(factory.init(new NaKonkretniBodAction(bod.nazev, bod.wgs)));
				}
				hotovo.accept(akce);
			});
		}, "Referenční body z GeoGetu");
		vlakno.setDaemon(true);
		vlakno.start();
	}

	/** Soubor pojmenovaných bodů GeoGetu; null, když se GeoGet nepoužívá. */
	private File geohome() {
		final Filex slozka = kesoidModel.getUmisteniSouboru().getGeogetDataDir();
		return slozka.isActive() ? new File(slozka.getEffectiveFile(), "geohome.ini") : null;
	}

	private static boolean pockej() {
		try {
			Thread.sleep(ZNOVU_Z_CLOUDU_MS);
			return true;
		} catch (final InterruptedException e) {
			Thread.currentThread().interrupt();
			return false;
		}
	}

	/** Čtení textu souboru, v testu náhradní. */
	interface CteniTextu {
		String nacti(File soubor) throws IOException;
	}

	static final class RefBod {
		final String nazev;
		final Wgs wgs;

		RefBod(final String nazev, final Wgs wgs) {
			this.nazev = nazev;
			this.wgs = wgs;
		}
	}

	static List<RefBod> precti(final File file) {
		return precti(file, TextovySoubor::nacti, f -> false, () -> false);
	}

	static List<RefBod> precti(final File file, final CteniTextu cteni, final Predicate<File> jenVCloudu, final BooleanSupplier znovu) {
		final List<RefBod> list = new ArrayList<>();
		try {
			if (file.canRead()) {
				// GeoGet ukládá soubor v cp1250 i v UTF-8 se značkou BOM.
				try (BufferedReader br = new BufferedReader(new StringReader(nacti(file, cteni, jenVCloudu, znovu)))) {
					String line;
					while ((line = br.readLine()) != null) {
						final String[] aa = line.split(" +", 3);
						if (aa.length != 3) {
							continue;
						}
						try {
							list.add(new RefBod(aa[2], new Wgs(Double.parseDouble(aa[0]), Double.parseDouble(aa[1]))));
						} catch (final Throwable e) {
							FExceptionDumper.dump(e, EExceptionSeverity.WORKARROUND, "Čtení souboru " + file + ", řádek " + (list.size() + 1));
						}
					}
				}
			} else {
				// Složka GeoGetu bez geohome.ini (prázdná, jen databáze) je v pořádku, referenční body z GeoGetu prostě nejsou.
				log.info("Soubor \"" + file + "\" nelze číst, referenční body z GeoGetu nejsou.");
			}
		} catch (final IOException e) {
			FExceptionDumper.dump(e, EExceptionSeverity.WORKARROUND, "Čtení souboru " + file + ", řádek " + (list.size() + 1));
		}
		return list;
	}

	/** Čtením se soubor uložený jen v cloudu stáhne. Když se to nepovede, zkouší se znovu, dokud {@code znovu} po čekání vrací true. */
	private static String nacti(final File file, final CteniTextu cteni, final Predicate<File> jenVCloudu, final BooleanSupplier znovu) throws IOException {
		do {
			final boolean zCloudu = jenVCloudu.test(file);
			try {
				return cteni.nacti(file);
			} catch (final IOException e) {
				if (!zCloudu) {
					throw e;
				}
				log.info("Soubor {} je jen v cloudu a zatím se nestáhl: {}", file, e.toString());
			}
		} while (znovu.getAsBoolean());
		return "";
	}

	public void setHc(final Wgs hc) {
		if (hc.equals(this.hc)) {
			return;
		}
		this.hc = hc;
		currPrefe().node(FPref.DOMACI_SOURADNICE_node).putWgs(FPref.HC_value, hc);
		fire(new DomaciSouradniceSeZmenilyEvent(hc));
	}

	@Override
	protected void initAndFire() {
		setHc(currPrefe().node(FPref.DOMACI_SOURADNICE_node).getWgs(FPref.HC_value, DEFAULTNI_DOMACI_SOURADNICE));
	}

}
