package cz.geokuk.core.render;

import static com.google.common.truth.Truth.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/** Papírové měřítko jde vybrat i napsat, nesmysl vrátí předchozí hodnotu. */
public class JPapirMeritkoComboBoxTest {

	private final JPapirMeritkoComboBox nabidka = new JPapirMeritkoComboBox();

	private int napis(final String text) {
		nabidka.setSelectedItem(text);
		return nabidka.getMeritko();
	}

	@Test
	public void vsechnaNabizenaMeritkaJdouVybrat() {
		final List<Integer> meritka = new ArrayList<>();
		for (int i = 0; i < nabidka.getItemCount(); i++) {
			nabidka.setSelectedIndex(i);
			meritka.add(nabidka.getMeritko());
		}
		assertThat(meritka).containsExactly(10_000, 15_000, 20_000, 25_000, 50_000, 100_000).inOrder();
	}

	@Test
	public void napsaneMeritkoSePrecteASrovna() {
		assertThat(napis("30000")).isEqualTo(30_000);
		final Object srovnane = nabidka.getSelectedItem();
		assertThat(srovnane.toString()).startsWith("1 : ");
		assertThat(napis("1:30 000")).isEqualTo(30_000);
		assertThat(nabidka.getSelectedItem()).isEqualTo(srovnane);
	}

	@Test
	public void nesmyslVratiPredchoziMeritko() {
		nabidka.setMeritko(25_000);
		final Object predchozi = nabidka.getSelectedItem();
		for (final String nesmysl : new String[] { "abc", "", "0", "1 : ", "99999999999" }) {
			assertThat(napis(nesmysl)).isEqualTo(25_000);
			assertThat(nabidka.getSelectedItem()).isEqualTo(predchozi);
		}
	}

	@Test
	public void nulaZNastaveniNicNezmeni() {
		nabidka.setMeritko(25_000);
		nabidka.setMeritko(0);
		assertThat(nabidka.getMeritko()).isEqualTo(25_000);
	}
}
