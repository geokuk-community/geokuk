package cz.geokuk.plugins.kesoid.kind.znamka;

import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import com.google.common.collect.ImmutableSet;

import cz.geokuk.plugins.kesoid.Kepodr;
import cz.geokuk.plugins.kesoid.Kesoid;
import cz.geokuk.plugins.kesoid.TypSouvislosti;
import cz.geokuk.plugins.kesoid.detail.JKesoidDetail0;
import cz.geokuk.plugins.kesoid.kind.*;
import cz.geokuk.plugins.kesoid.sestaveni.KesoidyBuilder;

/** Turistické známky z feedu turisticke-znamky.cz se stavem sbírky z exportu a z GeoGetu a jejich prodejní místa. */
public class ZnamkaPlugin implements KesoidPlugin {

	public static final Kepodr ZNAMKA = Kepodr.of("znamka");
	public static final Kepodr PRODEJNI_MISTO = Kepodr.of("prodejnimisto");

	/** Prodejní místo (první konec) prodává známku (druhý konec). Ohlašuje se z kešoidu místa kódy jeho známek. */
	public static final TypSouvislosti PRODEJ = new TypSouvislosti("znamka.prodej", "Prodává", "Prodává se v", false);

	/** Kvalifikované jméno alely druhu prodejního místa ({@code Genom.ALELA_tzp}); shodu hlídá test. */
	public static final String QUAL_ALELA_MISTA = "tzp:druh";

	/** Kam procák ohlásí výsledek načtení; null bez hlášení (testy). */
	private volatile Consumer<ZnamkaProcak.Vysledek> hlaseni;
	private ZnamkyModel model;

	/** Model stahování feedu vznikne, až ho program zaregistruje; testy načítání tak nic nestahují ani nezapisují. */
	@Override
	public synchronized List<Object> singletony() {
		if (model == null) {
			model = new ZnamkyModel();
			hlaseni = model::hlaseniZNacteni;
		}
		return List.of(model);
	}

	@Override
	public ZaznamProcak createProcak(final GpxToWptContext ctx, final KesoidyBuilder builder) {
		return new ZnamkaProcak(builder, hlaseni);
	}

	@Override
	public JKesoidDetail0 createDetail() {
		return new JDetailZnamek();
	}

	@Override
	public Set<Kepodr> getKepodrs() {
		return ImmutableSet.of(ZNAMKA, PRODEJNI_MISTO);
	}

	@Override
	public PopiskyDef getPopiskyDef(final Kepodr kepodr) {
		return (kepodr == PRODEJNI_MISTO ? new ProdejniMistoPopiskyDef() : new ZnamkaPopiskyDef()).doInit().build();
	}

	/** Stav známky ve sbírce („Mám“, „Byl jsem zde“, „Nemám“); u prodejního místa nic, stav nese ikona. */
	@Override
	public String popisStavu(final Kesoid kesoid) {
		return kesoid instanceof final Znamka z ? z.stavSbirky() : null;
	}

	/** Za fotkami, před obecnými waypointy (výlevka musí zůstat poslední). */
	@Override
	public int getOrder() {
		return 5500;
	}
}
