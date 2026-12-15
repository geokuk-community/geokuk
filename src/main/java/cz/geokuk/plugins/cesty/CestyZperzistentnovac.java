package cz.geokuk.plugins.cesty;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

import cz.geokuk.core.coordinates.Mou;
import cz.geokuk.core.coordinates.Mouable;
import cz.geokuk.core.program.FConst;
import cz.geokuk.plugins.cesty.data.*;
import cz.geokuk.plugins.kesoid.*;
import cz.geokuk.plugins.kesoid.importek.NacitacGpx;
import cz.geokuk.util.exception.EExceptionSeverity;
import cz.geokuk.util.exception.FExceptionDumper;
import cz.geokuk.util.file.BezpecnyZapis;
import cz.geokuk.util.file.TextovySoubor;
import cz.geokuk.util.index2d.BoundingRect;
import cz.geokuk.util.index2d.Indexator;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class CestyZperzistentnovac {


	private int smimCist;

	private final Updator updator = new Updator();

	public boolean smimCist() {
		return smimCist == 0;
	}

	List<Cesta> nacti(final List<File> files, final KesBag kesBag) {
		final List<Cesta> cesty = new ArrayList<>();
		final List<String> problemy = new ArrayList<>();
		RuntimeException prvniChyba = null;
		for (final File file : files) {
			try {
				log.debug("Nacitam z: " + file);
				final String pureName = file.getName().toLowerCase();
				if (pureName.endsWith(".ggt")) {
					final Ggt ggt = loadGgt(file);
					final Cesta cesta = zbuildujCestuZGgt(ggt, kesBag);
					cesty.add(cesta);
				} else if (pureName.endsWith(".gpx")) {
					final DocImportBuilder builder = new DocImportBuilder();
					try (InputStream istm = new BufferedInputStream(new FileInputStream(file))) {
						new NacitacGpx().nactiTrasy(istm, file.toString(), builder);
					}
					if (builder.getCesty().isEmpty()) {
						problemy.add("\"" + file + "\" neobsahuje žádnou trasu (trk ani rte).");
					}
					cesty.addAll(builder.getCesty());
				}
			} catch (final Exception e) {
				// Vadný soubor nesmí zahodit cesty z ostatních vybraných souborů.
				problemy.add("\"" + file + "\" nejde načíst: " + e.getMessage());
				if (prvniChyba == null) {
					prvniChyba = new RuntimeException("Problém se souborem: \"" + file + "\"", e);
				}
			}
		}
		if (!problemy.isEmpty()) {
			final RuntimeException chyba = new RuntimeException("Některé cesty se nenačetly:\n" + String.join("\n", problemy), prvniChyba);
			if (cesty.isEmpty()) {
				throw chyba;
			}
			FExceptionDumper.dump(chyba, EExceptionSeverity.DISPLAY, "Načítání cest");
		}
		pripniNaWayponty(cesty, kesBag);
		return cesty;
	}

	void pripniNaWayponty(final Iterable<Cesta> cesty, final KesBag kesBag) {
		for (final Cesta cesta : cesty) {
			for (final Bod bod : cesta.getBody()) {
				final Mou mou = bod.getMou();
				final Wpt wpt = najdiExtremneBlizouckyWpt(mou, kesBag);
				updator.setMouableButNoChange(bod, wpt != null ? wpt : mou);
				if (wpt != null) {
					wpt.invalidate();
				}
			}
		}
	}

	void zapisGgt(final Doc doc, final File file) throws IOException {
		smimCist++;
		final Set<String> exportovano = new HashSet<>();
		try {
			BezpecnyZapis.zapisText(file, StandardCharsets.UTF_8, wrt -> {
				for (final Bod bod : doc.getBody()) {
					final Mouable mouable = bod.getMouable();
					if (mouable instanceof Wpt) {
						final Wpt wpt = (Wpt) mouable;
						zapisKdyzNeni(wrt, wpt.getName(), exportovano);
						zapisKdyzNeni(wrt, wpt.getKesoid().getIdentifier(), exportovano);
					}
				}
			});
		} finally {
			smimCist--;
		}
	}

	private Ggt loadGgt(final BufferedReader reader) throws IOException {
		String line;
		final Set<String> set = new HashSet<>();
		while ((line = reader.readLine()) != null) {
			line = line.trim();
			if (line.length() == 0) {
				continue;
			}
			set.add(line);
		}
		final Ggt vyletPul = new Ggt(set);
		return vyletPul;
	}

	private Ggt loadGgt(final File file) throws IOException {
		try (BufferedReader br = new BufferedReader(new StringReader(TextovySoubor.nacti(file)))) {
			return loadGgt(br);
		}
	}

	static Wpt najdiExtremneBlizouckyWpt(final Mou mou, final KesBag kesBag) {
		if (kesBag == null) {
			return null;
		}
		final Indexator<Wpt> indexator = kesBag.getIndexator();
		final BoundingRect br = new BoundingRect(mou.xx, mou.yy, mou.xx, mou.yy).rozsir(100);
		// Waypoint, který je na mapě nahoře, jako výběr myší; jinak by se bod cesty po načtení přepnul na kešoid pod ním.
		return indexator.bound(br).locateNearestTopmost(mou.xx, mou.yy, JKesoidySlide.PORADI_KRESLENI).orElse(null);
	}

	private void zapisKdyzNeni(final Writer wrt, final String kod, final Set<String> exportovano) throws IOException {
		if (kod == null) {
			return;
		}
		if (exportovano.add(kod)) {
			wrt.write(String.format("%s%s", kod, FConst.NL));
			// } else {
			// wrt.write(String.format("NEBERU %s%s", kod, FConst.NL));
		}
	}

	private Cesta zbuildujCestuZGgt(final Ggt ggt, final KesBag kesBag) {
		final Cesta cesta = Cesta.create();
		if (kesBag != null) {
			for (final Kesoid kesoid : kesBag.getKesoidy()) {
				if (ggt.kesides.contains(kesoid.getIdentifier())) {
					updator.pridejNaMisto(cesta, kesoid.getMainWpt());
				}
			}
		}
		return cesta;
	}
}
