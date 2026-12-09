package cz.geokuk.plugins.kesoid.kind.photo;

import cz.geokuk.plugins.kesoid.importek.GpxWpt;
import cz.geokuk.plugins.kesoid.importek.Zaznam;
import cz.geokuk.plugins.kesoid.kind.*;
import cz.geokuk.plugins.kesoid.sestaveni.KesoidyBuilder;
import cz.geokuk.util.procak.EProcakResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RequiredArgsConstructor
public class PhotoGpxWptProcak implements ZaznamProcak {
	private static final String PIC = "pic";

	private final KesoidyBuilder builder;


	@Override
	public EProcakResult process(final Zaznam zaznam) {
		return switch (zaznam) {
		case GpxWpt gpxwpt -> zGpx(gpxwpt);
		default -> EProcakResult.NEVER;
		};
	}

	private EProcakResult zGpx(final GpxWpt gpxwpt) {
		if (isPhoto(gpxwpt)) {
			createPhoto(gpxwpt);
			return EProcakResult.DONE;
		} else {
			return EProcakResult.NEVER;
		}

	}


	private boolean isPhoto(final GpxWpt gpxWpt) {
		return PIC.equals(gpxWpt.type);
	}


	private void createPhoto(final GpxWpt gpxwpt) {
		final Photo photo = new Photo();
		photo.setIdentifier(gpxwpt.link.href);
		builder.kesoid(photo, PhotoPlugin.PHOTO, gpxwpt.bod())
				.sym(gpxwpt.sym)
				.uzivatelskeTagy(gpxwpt.gpxg.userTags)
				.hotovo();
		log.debug("photo: " + photo.getFirstWpt());
	}

	@Override
	public void roundDone() {
		// TODO Auto-generated method stub

	}


	@Override
	public void allDone() {
		// TODO Auto-generated method stub

	}



}
