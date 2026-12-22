package cz.geokuk.plugins.kesoid.kind.photo;

import java.io.File;
import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import javax.swing.Icon;

import cz.geokuk.img.ImageLoader;
import cz.geokuk.plugins.kesoid.Kesoid;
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

	/** Čas pořízení tak, jak je v EXIF, nebo null. */
	@Setter(AccessLevel.PACKAGE)
	private String porizeno;

	/** Otočení podle EXIF (1 až 8), 0 = neuvedené. */
	@Getter(AccessLevel.PACKAGE)
	@Setter(AccessLevel.PACKAGE)
	private int orientace;

	/** Místní čas pořízení pro uživatele, null = fotka ho nemá nebo je neplatný. */
	String casPorizeni() {
		if (porizeno == null) {
			return null;
		}
		try {
			return CAS_UI.format(LocalDateTime.parse(porizeno.trim(), CAS_EXIF));
		} catch (final DateTimeException e) {
			return null;
		}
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
