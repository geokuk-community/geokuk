package cz.geokuk.plugins.cesty;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.function.Predicate;
import java.util.regex.Pattern;

import cz.geokuk.core.program.FPref;
import cz.geokuk.framework.Dlg;
import cz.geokuk.framework.MyPreferences;
import cz.geokuk.framework.NabidkyPoStartu;
import cz.geokuk.plugins.cesty.data.Doc;

/** Neuložené cesty zapíše, když program končí kvůli došlé paměti, do samostatného souboru ve složce cest a po startu je nabídne k otevření. */
public class ZachranaCest {

	private static final String PREDPONA = "zachrana-cest-";
	/** Názvy se řadí podle času. */
	private static final Pattern NAZEV = Pattern.compile(PREDPONA + "[0-9-]+\\.gpx");

	private CestyModel cestyModel;
	/** Soubor záchrany tohoto běhu programu. */
	private File soubor;

	public void inject(final CestyModel cestyModel) {
		this.cestyModel = cestyModel;
	}

	/** Zapíše neuložené změny; vrací text pro uživatele, nebo null, když není co zachraňovat. Volá se z libovolného vlákna. */
	public synchronized String zachran() throws IOException {
		final Doc doc = cestyModel.getDoc();
		if (!doc.isChanged() || doc.isEmpty()) {
			return null;
		}
		if (soubor == null) {
			soubor = new File(cestyModel.slozkaCest(), PREDPONA + DateTimeFormatter.ofPattern("yyyy-MM-dd-HH-mm-ss").format(LocalDateTime.now()) + ".gpx");
		}
		new Ukladac().uloz(soubor, doc);
		return "Neuložené změny v cestách jsou zachráněné v souboru\n" + soubor + "\nPři příštím spuštění je GeoKuk nabídne k otevření.";
	}

	/** Nabídne k otevření poslední zachráněné cesty, každé jen jednou; soubor zůstane na disku. */
	public void nabidni(final boolean automatizace) {
		if (!automatizace && !GraphicsEnvironment.isHeadless()) {
			NabidkyPoStartu.ukaz(() -> nabidni(Dlg::anone));
		}
	}

	void nabidni(final Predicate<String> dotaz) {
		final MyPreferences pref = MyPreferences.current().node(FPref.VYLET_node);
		final File zachranene = posledni(cestyModel.slozkaCest(), pref.get(FPref.NABIDNUTA_ZACHRANA_value, ""));
		if (zachranene == null) {
			return;
		}
		final boolean otevrit = dotaz.test("Minule programu došla paměť. Neuložené změny v cestách jsou zachráněné v souboru\n" + zachranene + "\nOtevřít je?");
		pref.put(FPref.NABIDNUTA_ZACHRANA_value, zachranene.getName());
		if (!otevrit) {
			return;
		}
		if (cestyModel.getDoc().isChanged()) {
			// Co už uživatel po startu nakreslil, zůstane.
			cestyModel.importuj(Collections.singletonList(zachranene));
		} else {
			cestyModel.otevriZachranene(zachranene);
		}
	}

	/** Poslední záchrana novější než už nabídnutá, null když není. */
	static File posledni(final File slozka, final String nabidnuta) {
		File posledni = null;
		final File[] soubory = slozka.listFiles(f -> NAZEV.matcher(f.getName()).matches() && f.getName().compareTo(nabidnuta) > 0);
		if (soubory != null) {
			for (final File f : soubory) {
				if (posledni == null || f.getName().compareTo(posledni.getName()) > 0) {
					posledni = f;
				}
			}
		}
		return posledni;
	}
}
