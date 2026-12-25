package cz.geokuk.util.exception;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;

import org.junit.After;
import org.junit.Assert;
import org.junit.Test;

/** Došlou paměť pozná handler i zabalenou do výjimky z práce na pozadí. */
public class MyExceptionHandlerTest {

	@After
	public void zrusZachranu() {
		MyExceptionHandler.setZachrana(() -> null);
	}

	/** Zprávy, se kterými by se program ukončil. */
	private static List<String> dojdePamet(final Callable<String> zachrana) {
		final List<String> zpravy = new ArrayList<>();
		MyExceptionHandler.setZachrana(zachrana);
		new MyExceptionHandler() {
			@Override
			void ukonci(final String zprava) {
				zpravy.add(zprava);
			}
		}.uncaughtException(Thread.currentThread(), new OutOfMemoryError("Java heap space"));
		return zpravy;
	}

	@Test
	public void predUkoncenimZachraniNeulozene() {
		final List<String> zpravy = dojdePamet(() -> "Zachráněno.");
		Assert.assertEquals(1, zpravy.size());
		Assert.assertTrue(zpravy.get(0), zpravy.get(0).contains("Zachráněno."));
	}

	@Test
	public void bezNeulozenychZmenSeOZachraneNepise() {
		final List<String> zpravy = dojdePamet(() -> null);
		Assert.assertEquals(1, zpravy.size());
		Assert.assertFalse(zpravy.get(0), zpravy.get(0).contains("null"));
	}

	@Test
	public void neuspesnaZachranaNezabraniUkonceni() {
		final List<String> zpravy = dojdePamet(() -> {
			throw new OutOfMemoryError("Java heap space");
		});
		Assert.assertEquals(1, zpravy.size());
		Assert.assertTrue(zpravy.get(0), zpravy.get(0).contains("nepodařilo zachránit"));
	}

	@Test
	public void najdeOomZabalenouVPraciNaPozadi() {
		final OutOfMemoryError oome = new OutOfMemoryError("Java heap space");
		Assert.assertSame(oome, MyExceptionHandler.najdiOom(new RuntimeException("Chyba při práci na pozadí", new ExecutionException(oome))));
		Assert.assertSame(oome, MyExceptionHandler.najdiOom(oome));
	}

	@Test
	public void jinaChybaNeniOom() {
		Assert.assertNull(MyExceptionHandler.najdiOom(new RuntimeException(new IllegalStateException())));
		Assert.assertNull(MyExceptionHandler.najdiOom(null));
	}

	@Test(timeout = 5000)
	public void zacyklenePricinyNezamrznou() {
		final RuntimeException a = new RuntimeException("a");
		final RuntimeException b = new RuntimeException("b", a);
		a.initCause(b);
		Assert.assertNull(MyExceptionHandler.najdiOom(a));
	}
}
