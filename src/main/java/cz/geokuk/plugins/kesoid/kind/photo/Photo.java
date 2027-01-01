package cz.geokuk.plugins.kesoid.kind.photo;

import java.io.File;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import javax.swing.Icon;

import cz.geokuk.img.ImageLoader;
import cz.geokuk.plugins.kesoid.Kesoid;
import cz.geokuk.plugins.kesoid.VzhledZdroje;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.data.EKesoidKind;
import cz.geokuk.plugins.kesoid.genetika.Genotyp;
import cz.geokuk.util.lang.FString;
import lombok.*;

/**
 * Kesoid representing coordinates loaded from EXIF of a picture.
 */
public class Photo extends Kesoid {

	private static final DateTimeFormatter CAS_EXIF = DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss");
	private static final DateTimeFormatter CAS_UI = DateTimeFormatter.ofPattern("d. M. yyyy H:mm");

	/** Mění se po načtení ve vlákně Swingu, čte ho i vlákno, které připravuje ikony. */
	private volatile VzhledZdroje vzhledSkupiny;

	/** Místní čas pořízení, null = fotka ho nemá nebo je neplatný. */
	private LocalDateTime porizeno;

	/** Otočení podle EXIF (1 až 8), 0 = neuvedené. */
	@Getter(AccessLevel.PACKAGE)
	@Setter(AccessLevel.PACKAGE)
	private int orientace;

	/** Jména souborů RAW téhož snímku, fotka sama je z JPG. */
	@Getter(AccessLevel.PACKAGE)
	private final List<String> raw = new ArrayList<>();

	void pridejRaw(final String jmenoSouboru) {
		raw.add(jmenoSouboru);
	}

	/** Fotoaparát může po vynulování čítače použít stejné jméno pro jiný snímek; rozliší je čas, když ho mají oba soubory. */
	boolean muzeBytTyzSnimek(final Photo jina) {
		return porizeno == null || jina.porizeno == null || porizeno.equals(jina.porizeno);
	}

	/**
	 * @param casExif
	 *            čas tak, jak je v EXIF, nebo null
	 */
	void setPorizeno(final String casExif) {
		try {
			porizeno = casExif == null ? null : LocalDateTime.parse(casExif.trim(), CAS_EXIF);
		} catch (final DateTimeException e) {
			porizeno = null;
		}
	}

	/** Čas pořízení pro uživatele, nebo null. */
	String casPorizeni() {
		return porizeno == null ? null : CAS_UI.format(porizeno);
	}

	@Override
	public VzhledZdroje getVzhledSkupiny() {
		return vzhledSkupiny;
	}

	void setVzhledSkupiny(final VzhledZdroje vzhledSkupiny) {
		this.vzhledSkupiny = vzhledSkupiny;
	}

	/** Místní čas pořízení, null = fotka ho nemá. */
	public LocalDateTime getPorizeno() {
		return porizeno;
	}

	LocalDate denPorizeni() {
		return porizeno == null ? null : porizeno.toLocalDate();
	}

	/** Složka fotky; u fotky v zipu cesta k zipu a složka uvnitř. */
	String slozka() {
		final String cesta = getIdentifier();
		int konec = cesta.length() - 1;
		while (konec > 0 && !SlozkaVeStromu.jeOddelovac(cesta.charAt(konec))) {
			konec--;
		}
		return cesta.substring(0, Math.max(konec, 0));
	}

	@Override
	public boolean maVztah() {
		return false;
	}

	@Override
	public Genotyp buildGenotyp(final Genotyp genotyp) {
		final GenotypBuilderPhoto genotypBuilder = new GenotypBuilderPhoto(genotyp.getGenom());
		return genotypBuilder.build(this, genotyp);
	}

	@Override
	public EKesoidKind getKesoidKind() {
		return EKesoidKind.PHOTO;
	}

	@Override
	public File getSourceFile() {
		final File file = new File(getIdentifier());
		if (file.exists()) {
			return file;
		} else {
			return null;
		}
	}

	@Override
	public Icon getUrlIcon() {
		return ImageLoader.seekResIcon("gccom.png");
	}

	@Override
	public void prispejDoTooltipu(final StringBuilder sb, final Wpt wpt) {
		sb.append("<b>").append(FString.html(wpt.getName())).append("</b>");
		final String cas = casPorizeni();
		if (cas != null) {
			sb.append("<br>").append(cas);
		}
	}
}
