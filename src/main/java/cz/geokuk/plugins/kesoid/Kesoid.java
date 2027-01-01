package cz.geokuk.plugins.kesoid;

import java.awt.Color;
import java.io.File;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;

import javax.swing.Icon;

import cz.geokuk.plugins.kesoid.data.EKesoidKind;
import cz.geokuk.plugins.kesoid.genetika.Alela;
import cz.geokuk.plugins.kesoid.genetika.Genotyp;
import cz.geokuk.util.lang.CompactText;
import cz.geokuk.util.lang.FString;
import cz.geokuk.util.net.Urls;

public abstract class Kesoid extends Weikoid0 implements Cloneable {

	private static String[] urlPrefixes = new String[] { "http://www.geocaching.com/seek/cache_details.aspx?guid=", "http://www.waymarking.com/waymarks/", "http://dataz.cuzk.cz/gu/ztl", };
	// protected static String URL_PREFIX_SHOW = "http://www.geocaching.com/seek/cache_details.aspx?guid=";
	/** URL tvaru prefix + identifikátor (tak ji skládají loadery databází) se nedrží, uloží se jen sdílená značka {@code #index}. */
	private static final String[] URL_Z_IDENTIFIKATORU = { "http://coord.info/", "https://coord.info/", "https://www.geocaching.com/geocache/" };
	private static final String[] ZNACKY_URL_Z_IDENTIFIKATORU = { "#0", "#1", "#2" };

	/** Jednoznacna identifikace jako GC124X4 nebo WM4587; {@link CompactText} */
	private Object identifier;

	private EKesVztah vztah = EKesVztah.NORMAL;
	private EKesStatus status = EKesStatus.ACTIVE;

	private String author;
	private String hidden;

	private String zbytekUrl;

	private Set<Alela> userDefinedAlelas;

	public void addWpt(final Wpt wpt) {
		if (wpt == null) {
			return;
		}
		//wpt.getKesoidPlugin(); // jen kontrola, zda tam je
		// najít konec
		Weikoid0 weik = this;
		while (weik.next instanceof Wpt) {
			weik = weik.next;
		}
		wpt.next = weik.next;
		weik.next = wpt;
	}

	public abstract Genotyp buildGenotyp(Genotyp g);

	public final Genotyp doBuildGenotyp(final Genotyp g0) {
		Genotyp g = buildGenotyp(g0);
		if (userDefinedAlelas != null) {
			for (final Alela alela : userDefinedAlelas) {
				assert alela != null;
				g = g.with(alela);
			}
		}
		return g;
	}

	/** Údaje čtené ze zdroje až při zobrazení (hint, výška) se při příštím zobrazení přečtou znovu; zdroj se mohl změnit. */
	public void zapomenDotazeneUdaje() {
		for (final Wpt wpt : getWpts()) {
			wpt.zapomenDotazenouVysku();
		}
	}

	/** Nadmořská výška načtená až při zobrazení; {@link Wpt#VYSKA_NENACTENA}, když se ji nepodařilo přečíst. */
	public int nactiNadmorskouVysku() {
		return 0;
	}

	public String getAuthor() {
		return author;
	}

	/**
	 * @return the firstWpt
	 */
	public Wpt getFirstWpt() {
		if (next instanceof Wpt) {
			return (Wpt) next;
		} else {
			return null;
		}
	}

	public String getHidden() {
		return hidden;
	}

	public String getIdentifier() {
		return CompactText.unpack(identifier);
	}

	public abstract EKesoidKind getKesoidKind();

	public Wpt getMainWpt() {
		return getFirstWpt();
	}

	public String getNazev() {
		return getFirstWpt().getNazev();
	}

	public String[] getProhledavanci() {
		return new String[] { getNazev(), getIdentifier() };
	}

	public File getSourceFile() {
		return null;
	}

	public EKesStatus getStatus() {
		return status;
	}

	/**
	 * @return the url
	 */
	public String getUrl() {
		if (zbytekUrl == null || zbytekUrl.length() == 0) {
			return zbytekUrl;
		}
		final char c = zbytekUrl.charAt(0);
		if (c == '#') {
			return URL_Z_IDENTIFIKATORU[zbytekUrl.charAt(1) - '0'] + getIdentifier();
		}
		if (c == '-') {
			return zbytekUrl.substring(1);
		}
		final int index = c - '0';
		return urlPrefixes[index] + zbytekUrl.substring(1);
	}

	public abstract Icon getUrlIcon();

	public URL getUrlPrint() {
		return null;
	}

	public URL getUrlShow() {
		try {
			final String url = getUrl();
			return Urls.of(url);
		} catch (final MalformedURLException e) {
			return null;
		}
	}

	/** Adresy pro zobrazení ({@link #getUrlShow()}) v pořadí kešoidů; kešoidy bez adresy nebo s neplatnou adresou vynechá. */
	public static List<URL> zobrazitelneAdresy(final Collection<? extends Kesoid> kesoidy) {
		final List<URL> adresy = new ArrayList<>(kesoidy.size());
		for (final Kesoid kesoid : kesoidy) {
			final URL url = kesoid.getUrlShow();
			if (url != null) {
				adresy.add(url);
			}
		}
		return adresy;
	}

	/** Barva, která na mapě odliší skupinu kešoidů stejného druhu; null = ikona beze změny. */
	public Color getBarvaSkupiny() {
		final VzhledZdroje vzhled = getVzhledSkupiny();
		return vzhled == null ? null : new Color(vzhled.barva());
	}

	/** Vzhled skupiny v režimu teček; null = podle druhu a typu. */
	public VzhledZdroje getVzhledSkupiny() {
		return null;
	}

	public EKesVztah getVztah() {
		return vztah;
	}

	/** Kešoid bez vztahu (fotka, obecný waypoint) má jen výchozí alelu vztahu; filtr podle vztahu ho neskrývá. */
	public boolean maVztah() {
		return true;
	}

	/** Uživatel kešoid našel; vlastní kešoid to být může taky. */
	public boolean isNalezeny() {
		return vztah == EKesVztah.FOUND;
	}

	//////////////////////////////////////////////////////////////////
	public Iterable<Wpt> getWpts() {
		return () -> new Iterator<Wpt>() {

			private Weikoid0 curwk = Kesoid.this.next; // na první waypoint

			@Override
			public boolean hasNext() {
				return curwk instanceof Wpt;
			}

			@Override
			public Wpt next() {
				if (!hasNext()) {
					throw new NoSuchElementException();
				}
				final Wpt result = (Wpt) curwk;
				curwk = curwk.next;
				return result;
			}

			@Override
			public void remove() {
				throw new UnsupportedOperationException();
			}
		};
	}

	public int getWptsCount() {
		int count = 0;
		for (@SuppressWarnings("unused")
		final Wpt wpt : getWpts()) {
			count++;
		}
		return count;

	}

	public abstract void prispejDoTooltipu(StringBuilder sb, Wpt wpt);

	public void promoteVztah(final EKesVztah vztah) {
		if (this.vztah == null) {
			this.vztah = vztah;
		}
		if (vztah.ordinal() > this.vztah.ordinal()) {
			this.vztah = vztah;
		}
	}

	public void setAuthor(final String author) {
		this.author = author == null ? "" : author.intern();
	}

	public void setHidden(final String hidden) {
		this.hidden = FString.intern(hidden);
	}

	public void setIdentifier(final String identifier) {
		if (zbytekUrl != null && zbytekUrl.startsWith("#")) {
			zbytekUrl = '-' + getUrl();
		}
		this.identifier = CompactText.pack(identifier);
	}

	public void setStatus(final EKesStatus status) {
		this.status = status;
	}

	/**
	 * @param aUrl
	 *            the url to set
	 */
	public void setUrl(final String aUrl) {
		if (aUrl == null) {
			zbytekUrl = null;
			return;
		}
		final String identifier = getIdentifier();
		if (identifier != null) {
			for (int i = 0; i < URL_Z_IDENTIFIKATORU.length; i++) {
				final String prefix = URL_Z_IDENTIFIKATORU[i];
				if (aUrl.length() == prefix.length() + identifier.length() && aUrl.startsWith(prefix) && aUrl.endsWith(identifier)) {
					zbytekUrl = ZNACKY_URL_Z_IDENTIFIKATORU[i];
					return;
				}
			}
		}
		// Řetězcová konkatenace zde provedená vytvoří nový řetězec, takže se nemusíme bát,
		// že podstringy všechno nesou
		char index = '0';
		for (final String prefix : urlPrefixes) {
			if (aUrl.startsWith(prefix)) {
				zbytekUrl = index + aUrl.substring(prefix.length());
				return;
			}
			index++;
		}
		zbytekUrl = '-' + aUrl; // nemá žádný prefix
	}

	public void setUserDefinedAlelas(final Set<Alela> userDefinedAlelas) {
		this.userDefinedAlelas = userDefinedAlelas;
	}

	public void setVztahx(final EKesVztah vztah) {
		this.vztah = vztah;
	}

}
