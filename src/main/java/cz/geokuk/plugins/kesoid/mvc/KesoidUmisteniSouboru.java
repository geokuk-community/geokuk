/**
 *
 */
package cz.geokuk.plugins.kesoid.mvc;

import java.io.File;
import java.util.List;
import java.util.Objects;

import cz.geokuk.core.program.FConst;
import cz.geokuk.core.program.UmisteniSouboru0;
import cz.geokuk.plugins.kesoid.importek.ZapnutiOddilu;
import cz.geokuk.plugins.kesoid.importek.ZdrojFotek;
import cz.geokuk.util.file.Filex;

/**
 * @author Martin Veverka
 *
 */
public class KesoidUmisteniSouboru extends UmisteniSouboru0 {

	/** Výchozí složka s keškami z Geogetu nebo jiného programu (GPX). */
	public static final Filex KES_DIR = new Filex(new File(FConst.DATA_DIR, "gpx"), false, true);
	public static final Filex CESTY_DIR = new Filex(new File(FConst.DATA_DIR, "cesty"), false, true);
	public static final Filex GEOGET_DATA_DIR = new Filex(vychoziSlozkaGeogetu(System.getProperty("os.name", ""), FConst.HOME_DIR), false, false);
	public static final Filex GSAK_DATA_DIR = new Filex(new File(FConst.HOME_DIR, "AppData/Roaming/gsak/data"), false, false);
	public static final Filex OPENSAK_DATA_DIR = new Filex(vychoziSlozkaOpensaku(System.getProperty("os.name", ""), FConst.HOME_DIR, System.getenv("APPDATA")), false, false);
	public static final Filex FOTKY_DIR = new Filex(new File(FConst.HOME_DIR, "Pictures"), false, false);

	public static final File IKONY_DIR = new File(FConst.DATA_DIR, "ikony");
	public static final Filex IMAGE_3RDPARTY_DIR = new Filex(new File(IKONY_DIR, "ostatni"), false, true);
	public static final Filex IMAGE_MY_DIR = new Filex(new File(IKONY_DIR, "moje"), false, true);

	/** Stažený feed turistických známek; složka vzniká až s prvním stažením, kdo známky nesbírá, ji nemá. */
	public static final File ZNAMKY_DIR = new File(FConst.DATA_DIR, "znamky");

	/** Údaje přečtené z fotek; soubor jde smazat jako ostatní cache. */
	public static final File INDEX_FOTEK = new File(FConst.DATA_DIR, "cache/fotky.sqlite");

	public static final File VYLETY_DIR = new File(FConst.DATA_DIR, "vylety");
	public static final Filex ANO_GGT = new Filex(new File(VYLETY_DIR, "lovim.ggt"), false, true);
	public static final Filex NE_GGT = new Filex(new File(VYLETY_DIR, "tedne.ggt"), false, true);

	private Filex kesDir;
	private Filex cestyDir;

	private Filex geogetDataDir;
	private Filex gsakDataDir;
	private Filex opensakDataDir;
	private List<ZdrojFotek> zdrojeFotek = List.of(ZdrojFotek.novy("f1", "Fotky", FOTKY_DIR));
	private ZapnutiOddilu zapnutiFotek = ZapnutiOddilu.NEZVOLENO;
	private Filex image3rdPartyDir;
	private Filex imageMyDir;

	private Filex neGgtFile;
	private Filex anoGgtFile;

	@Override
	public boolean equals(final Object o) {
		if (this == o) {
			return true;
		}
		if (o == null || getClass() != o.getClass()) {
			return false;
		}
		final KesoidUmisteniSouboru that = (KesoidUmisteniSouboru) o;
		return equalsDataLocations(that) && equalsImageLocations(that) && equalsGgtLocations(that) && equalsPathLocations(that) && equalsZdrojeFotek(that);
	}

	/** Porovná, zda se shodují umístění datových složek. */
	public boolean equalsDataLocations(final KesoidUmisteniSouboru that) {
		if (!Objects.equals(kesDir, that == null ? null : that.kesDir)) {
			return false;
		}
		if (!Objects.equals(geogetDataDir, that == null ? null : that.geogetDataDir)) {
			return false;
		}
		if (!Objects.equals(gsakDataDir, that == null ? null : that.gsakDataDir)) {
			return false;
		}
		if (!Objects.equals(opensakDataDir, that == null ? null : that.opensakDataDir)) {
			return false;
		}
		if (that == null || !bezBarev(zdrojeFotek).equals(bezBarev(that.zdrojeFotek))) {
			return false;
		}
		return zapnutiFotek == that.zapnutiFotek;
	}

	private static List<ZdrojFotek> bezBarev(final List<ZdrojFotek> zdroje) {
		return zdroje.stream().map(ZdrojFotek::bezVzhledu).toList();
	}

	/** Porovná, zda se shodují zdroje fotek včetně barev. */
	public boolean equalsZdrojeFotek(final KesoidUmisteniSouboru that) {
		return that != null && zdrojeFotek.equals(that.zdrojeFotek);
	}

	/** Porovná, zda se shodují umístění složek s obrázky (ikonami). */
	public boolean equalsImageLocations(final KesoidUmisteniSouboru that) {
		if (!Objects.equals(image3rdPartyDir, that == null ? null : that.image3rdPartyDir)) {
			return false;
		}
		if (!Objects.equals(imageMyDir, that == null ? null : that.imageMyDir)) {
			return false;
		}
		return true;
	}

	/** Porovná, zda se shodují umístění dat výletů. */
	public boolean equalsGgtLocations(final KesoidUmisteniSouboru that) {
		if (!Objects.equals(anoGgtFile, that == null ? null : that.anoGgtFile)) {
			return false;
		}
		if (!Objects.equals(neGgtFile, that == null ? null : that.neGgtFile)) {
			return false;
		}
		return true;
	}

	/** Porovná, zda se shodují umístění složek s cestami. */
	public boolean equalsPathLocations(final KesoidUmisteniSouboru that) {
		if (!Objects.equals(cestyDir, that == null ? null : that.cestyDir)) {
			return false;
		}
		return true;
	}

	/**
	 * @return the neGgtFile
	 */
	public Filex getAnoGgtFile() {
		check(anoGgtFile);
		return anoGgtFile;
	}

	public Filex getCestyDir() {
		check(cestyDir);
		return cestyDir;
	}

	public Filex getGeogetDataDir() {
		return geogetDataDir;
	}

	public Filex getGsakDataDir() {
		return gsakDataDir;
	}

	public Filex getOpensakDataDir() {
		return opensakDataDir;
	}

	/** Zdroje fotek v pořadí, i vypnuté. */
	public List<ZdrojFotek> getZdrojeFotek() {
		return zdrojeFotek;
	}

	/** Zdroje fotek, které se načítají: jen se zapnutými Fotkami. */
	public List<ZdrojFotek> getZdrojeFotekKNacteni() {
		return zapnutiFotek == ZapnutiOddilu.ZAPNUTO ? zdrojeFotek : List.of();
	}

	/** Složka prvního zapnutého zdroje fotek, null, když jsou Fotky nebo každý zdroj vypnuté. */
	public File getPrvniSlozkaFotek() {
		return getZdrojeFotekKNacteni().stream().filter(ZdrojFotek::jeZapnuty).map(ZdrojFotek::koren).findFirst().orElse(null);
	}

	public ZapnutiOddilu getZapnutiFotek() {
		return zapnutiFotek;
	}

	public void setZapnutiFotek(final ZapnutiOddilu zapnutiFotek) {
		this.zapnutiFotek = Objects.requireNonNull(zapnutiFotek);
	}

	/** Kopie, kterou jde změnit bez změny tohoto umístění. */
	public KesoidUmisteniSouboru kopie() {
		final KesoidUmisteniSouboru k = new KesoidUmisteniSouboru();
		k.kesDir = kesDir;
		k.cestyDir = cestyDir;
		k.geogetDataDir = geogetDataDir;
		k.gsakDataDir = gsakDataDir;
		k.opensakDataDir = opensakDataDir;
		k.zdrojeFotek = zdrojeFotek;
		k.zapnutiFotek = zapnutiFotek;
		k.image3rdPartyDir = image3rdPartyDir;
		k.imageMyDir = imageMyDir;
		k.neGgtFile = neGgtFile;
		k.anoGgtFile = anoGgtFile;
		return k;
	}

	public Filex getImage3rdPartyDir() {
		return image3rdPartyDir;
	}

	public Filex getImageMyDir() {
		return imageMyDir;
	}

	/**
	 * @return the kesDir
	 */
	public Filex getKesDir() {
		check(kesDir);
		return kesDir;
	}

	/**
	 * @return the neGgtFile
	 */
	public Filex getNeGgtFile() {
		check(neGgtFile);
		return neGgtFile;
	}

	/*
	 * (non-Javadoc)
	 *
	 * @see java.lang.Object#hashCode()
	 */
	@Override
	public int hashCode() {
		final int prime = 31;
		int result = 1;
		result = prime * result + (geogetDataDir == null ? 0 : geogetDataDir.hashCode());
		result = prime * result + (image3rdPartyDir == null ? 0 : image3rdPartyDir.hashCode());
		result = prime * result + (imageMyDir == null ? 0 : imageMyDir.hashCode());
		result = prime * result + (kesDir == null ? 0 : kesDir.hashCode());
		result = prime * result + (cestyDir == null ? 0 : cestyDir.hashCode());
		result = prime * result + (neGgtFile == null ? 0 : neGgtFile.hashCode());
		result = prime * result + (anoGgtFile == null ? 0 : anoGgtFile.hashCode());
		return result;
	}

	/**
	 * @param anoGgtFile
	 *            the neGgtFile to set
	 */
	public void setAnoGgtFile(final Filex anoGgtFile) {
		this.anoGgtFile = anoGgtFile;
	}

	public void setCestyDir(final Filex cestyDir) {
		this.cestyDir = cestyDir;
	}

	public void setGeogetDataDir(final Filex geogetDir) {
		geogetDataDir = geogetDir;
	}

	public void setGsakDataDir(final Filex gsakDir) {
		gsakDataDir = gsakDir;
	}

	public void setOpensakDataDir(final Filex opensakDir) {
		opensakDataDir = opensakDir;
	}

	public void setZdrojeFotek(final List<ZdrojFotek> zdrojeFotek) {
		this.zdrojeFotek = List.copyOf(zdrojeFotek);
	}

	public void setImage3rdPartyDir(final Filex image3rdPartyDir) {
		this.image3rdPartyDir = image3rdPartyDir;
	}

	public void setImageMyDir(final Filex imageMyDir) {
		this.imageMyDir = imageMyDir;
	}

	/**
	 * @param kesDir
	 *            the kesDir to set
	 */
	public void setKesDir(final Filex kesDir) {
		this.kesDir = kesDir;
	}

	/**
	 * @param neGgtFile
	 *            the neGgtFile to set
	 */
	public void setNeGgtFile(final Filex neGgtFile) {
		this.neGgtFile = neGgtFile;
	}

	/** GeoGet je program pro Windows; jinde běží ve Wine, kde je disk C: složkou drive_c. */
	static File vychoziSlozkaGeogetu(final String os, final File home) {
		if (os.startsWith("Windows")) {
			return new File("C:\\geoget\\data");
		}
		return new File(home, ".wine/drive_c/geoget/data");
	}

	/** Instalace z Microsoft Store má data v Dokumentech, ostatní ve složce AppData. */
	static File vychoziSlozkaOpensaku(final String os, final File home, final String appData) {
		if (os.startsWith("Windows")) {
			final File dokumenty = new File(home, "Documents/opensak");
			if (dokumenty.isDirectory()) {
				return dokumenty;
			}
			return appData == null ? new File(home, "AppData/Roaming/opensak") : new File(appData, "opensak");
		}
		if (os.startsWith("Mac")) {
			return new File(home, "Library/Application Support/opensak");
		}
		return new File(home, ".local/share/opensak");
	}

	/**
	 * @param file
	 */
	private void check(final Filex file) {
		if (file == null) {
			throw new RuntimeException("Jmena souboru jeste nebyla inicializovana.");
		}
	}
}
