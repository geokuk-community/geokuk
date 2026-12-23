package cz.geokuk.plugins.kesoid.mapicon;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.*;

import javax.imageio.ImageIO;
import javax.swing.Icon;
import javax.swing.ImageIcon;

import cz.geokuk.framework.Atom;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.util.exception.EExceptionSeverity;
import cz.geokuk.util.exception.FExceptionDumper;
import cz.geokuk.util.file.*;

/**
 *
 */

/**
 * @author Martin Veverka
 *
 */
public class IkonNacitacLoader {

	private static final String IKONA_SADY = "iconofsada.";

	private static final String MAPUZEL = "map";

	private File imageMyDir;

	private File image3rdPartyDir;

	private MultiFolder lastScan;

	/** Jeden genom pro všechna načtení ikon: keše načtené s ním zůstanou platné i po změně zvýraznění nebo sady. */
	private final Genom genom = new Genom();

	public IkonBag nacti(final boolean aPrenacti, final ASada jmenoSady, final Zvyrazneni zvyrazneni) throws IOException {
		if (aPrenacti) {
			lastScan = null;
		}
		// Nejdříve skenovat, čímž také zjistíme, zda došlo ke změně
		final MultiFolder mf = new MultiFolder();
		mf.addResourceTree();
		if (imageMyDir != null) {
			mf.addFolderTree(imageMyDir);
		}
		if (image3rdPartyDir != null) {
			mf.addFolderTree(image3rdPartyDir);
		}

		if (mf.equals(lastScan)) {
			return null; // nedošlo ke změně
		}
		lastScan = mf;

		final IkonBag ikonBag = zkusSestavit(mf, jmenoSady, zvyrazneni);
		if (ikonBag != null) {
			return ikonBag;
		}
		// Bez sady ikon se nenačtou ani keše, proto raději standardní sada než nic.
		FExceptionDumper.dump(new IOException("Sada ikon \"" + jmenoSady.name() + "\" nebyla nalezena nebo je vadná (chybí v ní soubor skla.txt nebo v něm není žádné použitelné sklo). Použije se sada Standard."),
				EExceptionSeverity.DISPLAY, "Sada ikon " + jmenoSady);
		final IkonBag standard = ASada.STANDARD.equals(jmenoSady) ? null : zkusSestavit(mf, ASada.STANDARD, zvyrazneni);
		if (standard != null) {
			return standard;
		}
		// Sadu Standard můžou soubory ze složek ikon překrýt, vestavěná je vždy v pořádku.
		final MultiFolder vestavene = new MultiFolder();
		vestavene.addResourceTree();
		return sestav(vestavene, ASada.STANDARD, zvyrazneni);
	}

	/** Null, když sada chybí nebo ji nejde sestavit. */
	private IkonBag zkusSestavit(final MultiFolder mf, final ASada jmenoSady, final Zvyrazneni zvyrazneni) {
		try {
			return sestav(mf, jmenoSady, zvyrazneni);
		} catch (final IOException | RuntimeException e) {
			FExceptionDumper.dump(e, EExceptionSeverity.WORKARROUND, "Sestavení sady ikon " + jmenoSady);
			return null;
		}
	}

	IkonBag sestav(final MultiFolder mf, final ASada jmenoSady, final Zvyrazneni zvyrazneni) throws IOException {
		final IkonBag ikonBag = new IkonBag(genom);
		final KeyNode<String, LamUrl> mapNode = mf.getNode(MAPUZEL);

		ikonBag.setJmenaSad(mapNode.getKeys());
		ikonBag.setJmenaAIkonySad(nactiIkonySad(mapNode));

		final IkonNacitacSada ikonNacitacSada = new IkonNacitacSada(ikonBag.getGenom());
		final String key = MAPUZEL + "/" + jmenoSady.name();
		final KeyNode<String, LamUrl> node = mf.getNode(key);
		if (node == null) {
			return null;
		}
		final Sada sada = ikonNacitacSada.loadSada(node);
		if (sada == null) {
			return null;
		}
		ikonNacitacSada.zvyrazni(sada, zvyrazneni);
		ikonBag.setSada(sada);
		return ikonBag;
	}

	public Map<ASada, Icon> nactiIkonySad(final KeyNode<String, LamUrl> mapNode) {
		final Map<ASada, Icon> jmenaAIkonySad = new TreeMap<>();
		final List<KeyNode<String, LamUrl>> subNodes = mapNode.getSubNodes();
		for (final KeyNode<String, LamUrl> nodeSada : subNodes) {
			Icon icon = null;
			for (final String klic : nodeSada.getKeys()) {
				if (klic.startsWith(IKONA_SADY)) {
					final KeyNode<String, LamUrl> node = nodeSada.getItems().get(klic);
					try {
						final BufferedImage obrazek = ImageIO.read(node.getData().url);
						if (obrazek == null) {
							throw new IOException("Neznámý formát obrázku");
						}
						icon = new ImageIcon(obrazek);
					} catch (final IOException | RuntimeException e) {
						FExceptionDumper.dump(e, EExceptionSeverity.WORKARROUND, "Načtení ikony ze sady: " + node.getData().url);
					}
				}
			}
			jmenaAIkonySad.put(Atom.valueOf(ASada.class, nodeSada.getData().name), icon);
		}
		return jmenaAIkonySad;

	}

	public void setImage3rdPartyDir(final File image3rdPartyDir) {
		this.image3rdPartyDir = image3rdPartyDir;
	}

	public void setImageMyDir(final File imageMyDir) {
		this.imageMyDir = imageMyDir;
	}
}
