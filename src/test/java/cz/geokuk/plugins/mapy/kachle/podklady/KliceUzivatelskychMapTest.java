package cz.geokuk.plugins.mapy.kachle.podklady;

import static org.junit.Assert.*;

import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;

import javax.imageio.ImageIO;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.core.coordinates.Mou;
import cz.geokuk.plugins.mapy.kachle.data.*;
import cz.geokuk.plugins.mapy.kachle.podklady.KachleManager.ItemToSave;
import cz.geokuk.util.file.Filex;

public class KliceUzivatelskychMapTest {

	private static final KaLoc LOC = KaLoc.ofJZ(new Mou(0x40000000, 0x20000000), 13);

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private File mapy;
	private File cache;
	private KachleCacheFolderHolder holder;
	private KachleGeneraceManager manager;

	@Before
	public void setUp() throws Exception {
		mapy = tmp.newFolder("mapy");
		cache = tmp.newFolder("cache");
		holder = new KachleCacheFolderHolder();
		holder.setKachleCacheDir(new Filex(cache, false, true));
	}

	@After
	public void tearDown() {
		if (manager != null) {
			manager.zavri();
		}
		UzivatelskeMapyPristup.vycisti();
	}

	/** Nový start programu s mapou „m“ na dané adrese. */
	private Ka start(final String url) throws Exception {
		tearDown();
		mapa("m", url);
		assertEquals(Collections.emptyList(), UzivatelskeMapyPristup.nacti(mapy));
		manager = new KachleGeneraceManager(holder);
		return new Ka(LOC, EKaType.podleJmena("user-m"));
	}

	private void mapa(final String id, final String url) throws Exception {
		Files.write(new File(mapy, id + ".mapa").toPath(), ("nazev=" + id + "\nurl=" + url + "\n").getBytes(StandardCharsets.UTF_8));
	}

	private void uloz(final Ka ka, final int velikost) throws Exception {
		assertTrue(manager.save(Collections.singleton(new ItemToSave(ka, png(velikost)))));
	}

	private static byte[] png(final int velikost) throws Exception {
		final ByteArrayOutputStream out = new ByteArrayOutputStream();
		ImageIO.write(new BufferedImage(velikost, velikost, BufferedImage.TYPE_INT_RGB), "png", out);
		return out.toByteArray();
	}

	private int nactenaVelikost(final Ka ka) {
		final Image obrazek = manager.load(ka);
		return obrazek == null ? 0 : ((BufferedImage) obrazek).getWidth();
	}

	@Test
	public void poZmeneAdresySeStareDlazdiceNepouziji() throws Exception {
		final Ka stara = start("https://a.example/{z}/{x}/{y}");
		uloz(stara, 10);

		final Ka nova = start("https://b.example/{z}/{x}/{y}");
		assertNull(manager.load(nova));
		assertFalse(manager.exists(nova));
		uloz(nova, 20);
		assertEquals(20, nactenaVelikost(nova));

		assertEquals("po vrácení adresy platí její dlaždice", 10, nactenaVelikost(start("https://a.example/{z}/{x}/{y}")));
		assertEquals(20, nactenaVelikost(start("https://b.example/{z}/{x}/{y}")));
	}

	/** Dlaždice uložené bez záznamu o adrese patří adrese při prvním použití. */
	@Test
	public void dlazdiceBezZaznamuZustanouPouzitelne() throws Exception {
		final Ka ka = start("https://a.example/{z}/{x}/{y}");
		final KachleDBManager puvodni = new KachleDBManager(holder);
		assertTrue(puvodni.save(Collections.singleton(new ItemToSave(ka, "user-m", png(10)))));
		puvodni.pozastav();
		assertEquals("klíč dosavadních dlaždic", "user-m", new KliceUzivatelskychMap().typ(ka.getType(), cache));
		assertEquals(10, nactenaVelikost(ka));
		final Ka nova = start("https://b.example/{z}/{x}/{y}");
		assertNull(manager.load(nova));
	}

	/** Adresa se zaznamená i u mapy, která se zatím nezobrazila. */
	@Test
	public void zaznamenaINezobrazenouMapu() throws Exception {
		mapa("jina", "https://a.example/{z}/{x}/{y}");
		final Ka ka = start("https://m.example/{z}/{x}/{y}");
		assertNull(manager.load(ka));
		mapa("jina", "https://b.example/{z}/{x}/{y}");
		start("https://m.example/{z}/{x}/{y}");
		final EKaType jina = EKaType.podleJmena("user-jina");
		assertEquals("user-jina." + jina.getOtiskAdresy(), new KliceUzivatelskychMap().typ(jina, cache));
	}

	/** Záznam, který nejde přečíst, se nepřepíše. */
	@Test
	public void necitelnyZaznamSeNeprepise() throws Exception {
		final Ka ka = start("https://a.example/{z}/{x}/{y}");
		final File zaznam = new File(cache, KliceUzivatelskychMap.SOUBOR);
		final byte[] vadny = { (byte) 0xff, (byte) 0xfe, '=' };
		Files.write(zaznam.toPath(), vadny);
		uloz(ka, 10);
		assertEquals(10, nactenaVelikost(ka));
		assertArrayEquals(vadny, Files.readAllBytes(zaznam.toPath()));
	}

	@Test
	public void vestavenyPodkladMaTypBezeZmeny() {
		assertEquals(EKaType.TURIST_M.name(), new KliceUzivatelskychMap().typ(EKaType.TURIST_M, cache));
		assertEquals(EKaType.CUZK_ZTM.name(), new KliceUzivatelskychMap().typ(EKaType.CUZK_ZTM, cache));
		assertFalse(new File(cache, KliceUzivatelskychMap.SOUBOR).exists());
	}

	/** Každá složka cache má vlastní záznam; po změně složky za běhu platí ten její. */
	@Test
	public void poZmeneSlozkyPlatiJejiZaznam() throws Exception {
		final EKaType stara = start("https://a.example/{z}/{x}/{y}").getType();
		new KliceUzivatelskychMap().typ(stara, cache);
		final EKaType nova = start("https://b.example/{z}/{x}/{y}").getType();
		final KliceUzivatelskychMap klice = new KliceUzivatelskychMap();
		assertEquals("user-m." + nova.getOtiskAdresy(), klice.typ(nova, cache));
		final File jina = tmp.newFolder("jina");
		assertEquals("user-m", klice.typ(nova, jina));
		assertTrue(new File(jina, KliceUzivatelskychMap.SOUBOR).isFile());
		assertEquals("user-m." + nova.getOtiskAdresy(), klice.typ(nova, cache));
	}

	/** Mapa přidaná za běhu se do záznamu doplní a dosavadní mapy v něm zůstanou. */
	@Test
	public void mapaPridanaZaBehuSeDoplni() throws Exception {
		final EKaType prvni = start("https://a.example/{z}/{x}/{y}").getType();
		final KliceUzivatelskychMap klice = new KliceUzivatelskychMap();
		assertEquals("user-m", klice.typ(prvni, cache));
		mapa("pridana", "https://p.example/{z}/{x}/{y}");
		assertEquals(Collections.emptyList(), UzivatelskeMapyPristup.nacti(mapy));
		final EKaType pridana = EKaType.podleJmena("user-pridana");
		assertEquals("user-pridana", klice.typ(pridana, cache));
		assertEquals(java.util.Arrays.asList("user-m=" + prvni.getOtiskAdresy(), "user-pridana=" + pridana.getOtiskAdresy()),
				Files.readAllLines(new File(cache, KliceUzivatelskychMap.SOUBOR).toPath()));
	}
}
