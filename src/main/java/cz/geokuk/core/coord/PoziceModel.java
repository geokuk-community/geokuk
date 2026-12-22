/**
 *
 */
package cz.geokuk.core.coord;

import java.awt.Point;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.StringSelection;

import cz.geokuk.core.coordinates.*;
import cz.geokuk.framework.AfterInjectInit;
import cz.geokuk.framework.Model0;
import cz.geokuk.util.exception.EExceptionSeverity;
import cz.geokuk.util.exception.FExceptionDumper;

/**
 * @author Martin Veverka
 *
 */
public class PoziceModel extends Model0 implements AfterInjectInit {

	private Poziceq poziceq = new Poziceq();

	public void clearPozice() {
		setPozice(null);
	}

	public Poziceq getPoziceq() {
		return poziceq;
	}

	/*
	 * (non-Javadoc)
	 *
	 * @see cz.geokuk.program.AfterInjectInit#initAfterInject()
	 */
	@Override
	public void initAndFire() {
		clearPozice();
	}

	public void onEvent(final PoziceChangedEvent event) {
		poziceq = event.poziceq;
	}

	/**
	 * Pozice se znovu uchopí na stejném místě (po změně cest). Objekt, který byl pozicí, nehnul se a pořád existuje, zůstane pozicí, když ho žádná vrstva
	 * neuchopí (třeba zhasnutý kešoid vybraný z Najdi); jinak by se pozice změnila na pouhé souřadnice a karta by se zavřela. Odebraný bod cesty pozicí
	 * nezůstane.
	 */
	public void refreshPozice() {
		if (!poziceq.isNoPosition()) {
			novaPozice(poziceq.getPoziceMou().getMou(), true);
		}
	}

	public void setMys(final Point cur, final Mou mouCur, final Mouable mouable) {
		fire(new ZmenaSouradnicMysiEvent(cur, mouCur, mouable));
	}

	/**
	 * @param mouable
	 *            the pozice to set
	 */
	public void setPozice(final Mouable mouable) {
		if (mouable == null) {
			poziceq = new Poziceq();
			fire(new PoziceChangedEvent(poziceq));
		} else { // jdeme na nějakou pozici
			novaPozice(mouable.getMou(), false);
		}
	}

	/**
	 * Přejde přímo na daný objekt, třeba kešoid vybraný podle kódu, i když ho zobrazená vrstva neuchopí (je mimo filtr nebo vypnutá). Objekt se tak stane pozicí a
	 * jeho detail se otevře stejně jako po kliknutí na něj v mapě.
	 */
	public void setPoziceNaObjekt(final Uchopenec uchopenec) {
		if (uchopenec == null) {
			setPozice(null);
			return;
		}
		if (poziceq.isNoPosition() || poziceq.getPoziceMouable() != uchopenec) {
			poziceq = new Poziceq(uchopenec);
			fire(new PoziceChangedEvent(poziceq));
		}
	}

	public void souradniceDoClipboardu(final Mouable mouable) {
		if (mouable == null) {
			return;
		}
		final Clipboard scl = getSystemClipboard();
		final Wgs wgs = mouable.getMou().toWgs();
		final StringSelection ss = new StringSelection(wgs.toString());
		try {
			scl.setContents(ss, null);
		} catch (final IllegalStateException e2) {
			FExceptionDumper.dump(e2, EExceptionSeverity.WORKARROUND, "Kopírování do schránky");
		}
	}

	/**
	 * Pozice je doopravdy nová a není prázdná
	 *
	 * @param mou
	 */
	private void novaPozice(final Mou mou, final boolean ponechatNeuchopenyObjekt) {
		final PoziceSeMaMenitEvent event = new PoziceSeMaMenitEvent(mou);
		fire(event); // proženeme event přes všechny
		if (ponechatNeuchopenyObjekt && event.getUchopenec() == null && !poziceq.isNoPosition() && poziceq.getPoziceMouable() instanceof final Uchopenec uchopenec
				&& uchopenec.existuje()) {
			return;
		}
		Mouable mouable = event.mou;
		if (event.getUchopenec() != null) {
			mouable = event.getUchopenec();
		}
		if (poziceq.isNoPosition() || mouable.getClass() != poziceq.getPoziceMouable().getClass() || !poziceq.getPoziceMou().equals(mou)) {
			poziceq = new Poziceq(mouable);
			fire(new PoziceChangedEvent(poziceq));
		}
	}

}
