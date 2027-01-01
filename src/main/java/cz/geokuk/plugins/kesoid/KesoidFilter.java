package cz.geokuk.plugins.kesoid;

import java.util.Set;
import java.util.function.Predicate;

import cz.geokuk.plugins.kesoid.genetika.*;
import cz.geokuk.plugins.kesoid.kind.kes.Kes;
import cz.geokuk.plugins.vylety.EVylet;
import cz.geokuk.plugins.vylety.VyletModel;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class KesoidFilter {

	private final FilterDefinition filterDefinition;
	private final QualAlelaNames jmenaNechtenychAlel;
	private final VyletModel vyletModel;

	private Set<Alela> nechteneAlely;
	private Set<Alela> nechteneBezVztahu;

	/** Další podmínka, která se přidává ke všem ostatním (plánovač challenge: jen kandidáti); null = žádná. */
	private Predicate<Kesoid> doplnkovy;

	public KesoidFilter doplnkovy(final Predicate<Kesoid> doplnkovy) {
		this.doplnkovy = doplnkovy;
		return this;
	}

	private final IndexMap<Genotyp, Boolean> uzFiltrovane  = new IndexMap<>();


	public boolean isFiltered(final Wpt aWpt) {
		try {
			if (doplnkovy != null && !doplnkovy.test(aWpt.getKesoid())) {
				return false;
			}
			final Genotyp genotyp = aWpt.getGenotyp();
			final Genom genom = genotyp.getGenom();
			if (jmenaNechtenychAlel != null) {
				final Set<Alela> nechteneAlely = aWpt.getKesoid().maVztah() ? nechteneAlely(genom) : nechteneBezVztahu(genom);
				final boolean chceme = uzFiltrovane.computeIfAbsent(genotyp, g -> {
					// zbytečně se nepočítá znovu a znovu pro každý stejný genotyp
					return ! g.hasAny(nechteneAlely);
				});
				if (!chceme) {
					return false;
				}
			}

			// if (aWpt.getType() != AWptType.CACHE && ! wptTypes.contains(aWpt.getType())) return false;

			final Kesoid kesoid = aWpt.getKesoid();

			if (filterDefinition.isJenFinalUNalezenych()) {
				if (kesoid.getVztah() == EKesVztah.FOUND || kesoid.getVztah() == EKesVztah.OWN) {
					if (aWpt != kesoid.getMainWpt()) {
						return false;
					}
				}
			}

			if (kesoid instanceof Kes) {
				final Kes kes = (Kes) kesoid;

				if (kes.getVztah() == EKesVztah.NORMAL) { // jen u nenalezených
					if (kes.hasValidFinal() && filterDefinition.isJenDoTerenuUNenalezenych() && !aWpt.nutnyKLusteni() && !Wpt.TRADITIONAL_CACHE.equals(kes.getFirstWpt().getSym())) {
						return false;
					}
				}

				// Keš bez hodnoty (NENI_HODNOCENI) nastavený práh nesplní.
				if (podPrahem(kes.getFavorit(), filterDefinition.getPrahFavorit())) {
					return false;
				}
			}
			if (vyletModel != null) {
				final EVylet evylKes = vyletModel.get(kesoid);
				final EVylet evylPrah = filterDefinition.getPrahVyletu();
				if (evylKes.ordinal() < evylPrah.ordinal()) {
					return false;
				}
			}
			return true;
		} catch (final Exception e) {
			throw new RuntimeException("Filtrovani waypointu: " + aWpt, e);

		}

	}

	private static boolean podPrahem(final int hodnota, final int prah) {
		return prah > 0 && hodnota < prah;
	}

	private synchronized Set<Alela> nechteneBezVztahu(final Genom genom) {
		if (this.nechteneBezVztahu == null) {
			final Set<Alela> bez = new java.util.HashSet<>(nechteneAlely(genom));
			bez.removeIf(a -> a.getGen() == genom.GEN_vztah);
			this.nechteneBezVztahu = bez;
		}
		return this.nechteneBezVztahu;
	}

	private synchronized Set<Alela> nechteneAlely(final Genom genom) {
		if (this.nechteneAlely == null) {
			this.nechteneAlely = genom.searchAlelasByQualNames(jmenaNechtenychAlel);
		}
		return this.nechteneAlely;
	}

}
