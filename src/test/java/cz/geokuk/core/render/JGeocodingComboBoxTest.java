package cz.geokuk.core.render;

import static com.google.common.truth.Truth.assertThat;

import java.util.*;

import org.junit.*;

/** Nabídka jmen z polohy a z adresy: předvybrané jméno, volba uživatele a adresa, která dorazí později. */
public class JGeocodingComboBoxTest {

	private final List<String> zmeny = new ArrayList<>();
	private JGeocodingComboBox nabidka;

	@Before
	public void setUp() {
		nabidka = new JGeocodingComboBox();
		nabidka.addListener(vzor -> zmeny.add(vzor.getText()));
	}

	private static SortedMap<String, String> vzory(final String... klicAText) {
		final SortedMap<String, String> vzory = new TreeMap<>();
		for (int i = 0; i + 1 < klicAText.length; i += 2) {
			vzory.put(klicAText[i], klicAText[i + 1]);
		}
		return vzory;
	}

	private void souradnice(final String wgs, final String utm) {
		nabidka.addPatterns(vzory("C1-wgs", wgs, "C2-utm", utm), null);
	}

	private List<String> polozky() {
		final List<String> polozky = new ArrayList<>();
		for (int i = 0; i < nabidka.getItemCount(); i++) {
			polozky.add(nabidka.getItemAt(i));
		}
		return polozky;
	}

	private String text() {
		return nabidka.getPatterned().getText();
	}

	@Test
	public void bezVolbyPlatiPrvni() {
		souradnice("wgs 1", "utm 1");
		assertThat(polozky()).containsExactly("wgs 1", "utm 1").inOrder();
		assertThat(nabidka.getSelectedItem()).isEqualTo("wgs 1");
		assertThat(text()).isEqualTo("wgs 1");
		assertThat(zmeny).containsExactly("wgs 1");
	}

	@Test
	public void zvolenyDruhJmenaVydrziPosunMapy() {
		souradnice("wgs 1", "utm 1");
		nabidka.setSelectedIndex(1);
		souradnice("wgs 2", "utm 2");
		assertThat(polozky()).containsExactly("wgs 2", "utm 2").inOrder();
		assertThat(text()).isEqualTo("utm 2");
		assertThat(zmeny).containsExactly("wgs 1", "utm 1", "utm 2").inOrder();
	}

	@Test
	public void napsanyTextSePosunemMapyNezmeni() {
		souradnice("wgs 1", "utm 1");
		nabidka.setSelectedItem("moje mapa");
		souradnice("wgs 2", "utm 2");
		assertThat(nabidka.getSelectedItem()).isEqualTo("moje mapa");
		assertThat(text()).isEqualTo("moje mapa");
	}

	/** Dokud se nenajde adresa nového místa, platí jméno ze souřadnic, pak se vrátí zvolený druh adresy. */
	@Test
	public void zvolenaAdresaSeVratiPoNalezeni() {
		souradnice("wgs 1", "utm 1");
		nabidka.setSelectedIndex(1);
		nabidka.addPatterns(null, vzory("A20", "Brno, Lidická", "A22", "Brno"));
		assertThat(polozky()).containsExactly("Brno, Lidická", "Brno", "wgs 1", "utm 1").inOrder();
		assertThat(text()).isEqualTo("utm 1");
		nabidka.setSelectedIndex(1);
		assertThat(text()).isEqualTo("Brno");

		nabidka.addPatterns(vzory("C1-wgs", "wgs 2", "C2-utm", "utm 2"), JGeocodingComboBox.PRAZDNE_GEOTAGGINGG_PATTERNS);
		assertThat(polozky()).containsExactly("wgs 2", "utm 2").inOrder();
		assertThat(text()).isEqualTo("utm 2");

		nabidka.addPatterns(null, vzory("A20", "Jihlava, Hlavní", "A22", "Jihlava"));
		assertThat(text()).isEqualTo("Jihlava");
	}

	/** Než se najde adresa nového místa, zastoupí ji naposledy zvolený druh jména ze souřadnic. */
	@Test
	public void adresuZastoupiNaposledyZvoleneJmenoZeSouradnic() {
		souradnice("wgs 1", "utm 1");
		nabidka.addPatterns(null, vzory("A22", "Brno"));
		nabidka.setSelectedIndex(2);
		assertThat(text()).isEqualTo("utm 1");
		nabidka.setSelectedIndex(0);
		assertThat(text()).isEqualTo("Brno");
		nabidka.addPatterns(vzory("C1-wgs", "wgs 2", "C2-utm", "utm 2"), JGeocodingComboBox.PRAZDNE_GEOTAGGINGG_PATTERNS);
		assertThat(text()).isEqualTo("utm 2");
	}

	@Test
	public void stejnyVzorNicNehlasi() {
		souradnice("wgs 1", "utm 1");
		zmeny.clear();
		nabidka.setPatterned(nabidka.getPatterned());
		assertThat(zmeny).isEmpty();
	}

	@Test
	public void vracenyVzorJeKopie() {
		souradnice("wgs 1", "utm 1");
		nabidka.getPatterned().setText("jiný");
		assertThat(text()).isEqualTo("wgs 1");
	}
}
