package cz.geokuk.plugins.kesoid.importek;

import java.io.File;
import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.Future;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import cz.geokuk.framework.ProgressModel;
import cz.geokuk.plugins.kesoid.sestaveni.BodZdroje;
import cz.geokuk.util.file.CsvReader;
import cz.geokuk.util.file.TextovySoubor;
import lombok.extern.slf4j.Slf4j;

/**
 * Export sbírky turistických známek z turisticke-znamky.cz: CSV se středníkem nebo TXT s tabulátorem, UTF-8 (i s BOM) nebo Windows-1250. Sloupce se hledají
 * podle záhlaví, kromě čísla a počtu ve sbírce jsou volitelné. Vydá {@link SouborSbirkyZnamek} a za každou známku, kterou uživatel má nebo kde byl,
 * {@link ZnamkaZeSbirky}. Jen samostatné soubory, ne v ZIPu.
 */
@Slf4j
public class NacitacSbirkyZnamek extends Nacitac0 {

	/** Prefix jmen bodů řádků sbírky; jména jsou jen pro hlášení, do bagu nejdou. */
	static final String PREFIX_JMENA = "ZS";

	@Override
	boolean umiNacist(final File file) {
		return RozpoznaniSbirkyZnamek.jeSbirka(file);
	}

	@Override
	boolean umiNacist(final ZipEntry zipEntry) {
		return false;
	}

	@Override
	protected void nacti(final ZipFile zipFile, final ZipEntry zipEntry, final IImportBuilder builder, final Future<?> future, final ProgressModel aProgressModel) {
		throw new UnsupportedOperationException("Sbírka známek se v ZIPu nečte");
	}

	@Override
	protected void nacti(final File file, final IImportBuilder builder, final Future<?> future, final ProgressModel aProgressModel) throws IOException {
		nacti(TextovySoubor.dekoduj(Files.readAllBytes(file.toPath())), file.toString(), builder);
	}

	void nacti(final String text, final String name, final IImportBuilder builder) throws IOException {
		final int konecZahlavi = text.indexOf('\n');
		final char oddelovac = RozpoznaniSbirkyZnamek.oddelovac(konecZahlavi < 0 ? text : text.substring(0, konecZahlavi));
		final CsvReader csv = new CsvReader(new StringReader(text), oddelovac);
		final List<String> zahlavi = RozpoznaniSbirkyZnamek.normalizuj(csv.next());
		final int sCislo = zahlavi.indexOf(RozpoznaniSbirkyZnamek.SLOUPEC_CISLO);
		final int sMam = zahlavi.indexOf(RozpoznaniSbirkyZnamek.SLOUPEC_MAM);
		if (sCislo < 0 || sMam < 0) {
			log.warn("{} nemá záhlaví exportu sbírky známek, nečtu.", name);
			return;
		}
		final int sNazev = zahlavi.indexOf("název");
		final int sZeme = zahlavi.indexOf("země");
		final int sTyp = zahlavi.indexOf("typ");
		final int sByl = zahlavi.indexOf("byl jsem zde");
		int radek = 1;
		int pocet = 0;
		int vadnych = 0;
		List<String> pole;
		while ((pole = csv.next()) != null) {
			radek++;
			if (pole.size() == 1 && pole.get(0).isBlank()) {
				continue;
			}
			final int cislo = cislo(pole(pole, sCislo));
			if (cislo <= 0) {
				vadnych++;
				continue;
			}
			final String mam = pole(pole, sMam);
			int pocetPodob = cislo(mam);
			if (pocetPodob < 0) {
				log.debug("{}, řádek {}: „Mám ve sbírce“ = {}, beru jako 1", name, radek, mam);
				pocetPodob = 1;
			}
			final boolean byl = !pole(pole, sByl).isEmpty() && !"0".equals(pole(pole, sByl));
			if (pocetPodob == 0 && !byl) {
				continue;
			}
			final String nazev = pole(pole, sNazev);
			builder.pridej(new ZnamkaZeSbirky(bod(builder, PREFIX_JMENA + radek, nazev), nebo(pole(pole, sZeme), sZeme), nebo(pole(pole, sTyp), sTyp), cislo, nazev,
					pocetPodob, byl));
			pocet++;
		}
		builder.pridej(new SouborSbirkyZnamek(bod(builder, PREFIX_JMENA + 0, name), pocet));
		log.info("Sbírka známek {}: {} známek ve sbírce, {} řádků bez čísla přeskočeno.", name, pocet, vadnych);
	}

	private static BodZdroje bod(final IImportBuilder builder, final String jmeno, final String nazev) {
		return new BodZdroje(jmeno, false, null, nazev, cz.geokuk.plugins.kesoid.sestaveni.Vyska.NEUVEDENA, null, builder.zdroj());
	}

	/** Hodnota sloupce, null když export sloupec nemá. */
	private static String nebo(final String hodnota, final int sloupec) {
		return sloupec < 0 ? null : hodnota;
	}

	private static String pole(final List<String> pole, final int i) {
		return i < 0 || i >= pole.size() ? "" : pole.get(i).trim();
	}

	/** Číslo; prázdné je 0, nečíselné -1. */
	private static int cislo(final String s) {
		if (s.isEmpty()) {
			return 0;
		}
		try {
			return Integer.parseInt(s);
		} catch (final NumberFormatException e) {
			return -1;
		}
	}
}
