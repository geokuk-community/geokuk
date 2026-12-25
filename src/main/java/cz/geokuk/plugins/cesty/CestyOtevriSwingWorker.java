/**next problem
 *
 */
package cz.geokuk.plugins.cesty;

import java.io.File;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

import cz.geokuk.framework.Dlg;
import cz.geokuk.framework.MySwingWorker0;
import cz.geokuk.plugins.cesty.data.Cesta;
import cz.geokuk.plugins.cesty.data.Doc;
import cz.geokuk.plugins.kesoid.KesBag;
import lombok.extern.slf4j.Slf4j;

/**
 * @author Martin Veverka
 *
 */
@Slf4j
public class CestyOtevriSwingWorker extends MySwingWorker0<Doc, Void> {



	private final CestyZperzistentnovac cestyZperzistentnovac;
	private final KesBag kesBag;
	private final CestyModel cestyModel;
	private final File file;
	/** Ze zachráněných cest je neuložený dokument bez souboru. */
	private final boolean zachranene;

	/** Ukáže hlášku, že se cesty nepodařilo otevřít; v testech se dá nahradit. */
	static Consumer<String> oznamChybu = Dlg::error;

	public CestyOtevriSwingWorker(final CestyZperzistentnovac cestyZperzistentnovac, final KesBag vsechny, final CestyModel cestyModel, final File file) {
		this(cestyZperzistentnovac, vsechny, cestyModel, file, false);
	}

	CestyOtevriSwingWorker(final CestyZperzistentnovac cestyZperzistentnovac, final KesBag vsechny, final CestyModel cestyModel, final File file, final boolean zachranene) {
		this.zachranene = zachranene;
		this.cestyZperzistentnovac = cestyZperzistentnovac;
		kesBag = vsechny;
		this.cestyModel = cestyModel;
		this.file = file;
	}

	/*
	 * (non-Javadoc)
	 *
	 * @see javax.swing.SwingWorker#doInBackground()
	 */
	@Override
	public Doc doInBackground() throws Exception {
		final Doc doc = new Doc();
		if (!zachranene) {
			doc.setOtevrenyZeSouboru(file);
			// Cizí GPX by uložení ochudilo o výšky, časy a body, proto ho Uložit nesmí přepsat bez dotazu.
			if (Ukladac.jeZGeokuku(file)) {
				doc.setFile(file);
			}
		}
		final List<Cesta> cesty = cestyZperzistentnovac.nacti(Collections.singletonList(file), kesBag);
		for (final Cesta cesta : cesty) {
			doc.xadd(cesta);
		}
		return doc;
	}

	/*
	 * (non-Javadoc)
	 *
	 * @see javax.swing.SwingWorker#done()
	 */
	@Override
	protected void donex() throws InterruptedException {
		final Doc doc;
		try {
			doc = get();
		} catch (final ExecutionException e) {
			// Otevřené cesty zůstanou, jak byly.
			log.warn("Cesty ze souboru {} nejde otevřít.", file, e.getCause());
			oznamChybu.accept(hlaska(file, e.getCause()));
			return;
		}
		if (doc == null) {
			return; // asi zkanclváno
		}
		log.info("Načten dokument {}.", file);
		if (zachranene) {
			cestyModel.prevezmiZachranenyDokument(doc);
		} else {
			cestyModel.prevezmiNoveOtevrenyDokument(doc);
		}
	}

	static String hlaska(final File file, final Throwable pricina) {
		if (!file.isFile()) {
			return "Soubor s cestami neexistuje:\n" + file.getPath();
		}
		// Důvod je zpráva nejhlubší příčiny, třeba chyba čtení XML.
		Throwable p = pricina;
		while (p != null && p.getCause() != null && p.getCause() != p) {
			p = p.getCause();
		}
		final String duvod = p == null || p.getLocalizedMessage() == null ? "" : "\n" + p.getLocalizedMessage();
		return "Cesty ze souboru nejde otevřít:\n" + file.getPath() + duvod;
	}

}
