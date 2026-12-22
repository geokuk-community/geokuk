package cz.geokuk.core.program;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

import javax.swing.AbstractButton;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;

import org.junit.Assert;
import org.junit.Assume;
import org.junit.Test;

import cz.geokuk.util.net.Urls;

/** Dialog O programu: společné autorství, věta o licenci beze změny, texty a odkazy nejsou prázdné a každé tlačítko míří na svou adresu. */
public class JOProgramuDialogTest {

	private static void komponenty(final Component c, final List<Component> vysledek) {
		vysledek.add(c);
		if (c instanceof Container) {
			for (final Component k : ((Container) c).getComponents()) {
				komponenty(k, vysledek);
			}
		}
	}

	@Test
	public void textyAOdkazyNejsouPrazdne() throws MalformedURLException {
		for (final String s : new String[] { JOProgramuDialog.NADPIS_AUTORSTVI, JOProgramuDialog.NADPIS_ODKAZY, JOProgramuDialog.AUTORSTVI, JOProgramuDialog.LICENCE_PUVODNI_1,
				JOProgramuDialog.LICENCE_PUVODNI_2, JOProgramuDialog.PODTITUL }) {
			Assert.assertFalse(s.trim().isEmpty());
		}
		for (final String[] odkaz : JOProgramuDialog.ODKAZY) {
			Assert.assertFalse(odkaz[0].trim().isEmpty());
			final URL u = Urls.of(odkaz[1]);
			Assert.assertTrue(odkaz[1], "http".equals(u.getProtocol()) || "https".equals(u.getProtocol()));
			Assert.assertFalse(odkaz[1], u.getHost().isEmpty());
		}
	}

	@Test
	public void autorstviPodtitulALicence() {
		Assert.assertEquals("© 2009–2026 Martin Veverka a GeoKuk community", JOProgramuDialog.AUTORSTVI);
		Assert.assertEquals("Plánování geovýletů", JOProgramuDialog.PODTITUL);
		Assert.assertEquals("GeoKuk je svobodný software", JOProgramuDialog.LICENCE_PUVODNI_1);
		Assert.assertEquals("pod licencí GNU GPL v3.", JOProgramuDialog.LICENCE_PUVODNI_2);
		Assert.assertEquals("http://www.geocaching.com/profile/?guid=22cad0c7-59a3-417c-99d1-7c9079e9ae27", JOProgramuDialog.adresa(JOProgramuDialog.TEXT_PROFIL_AUTORA));
	}

	/** Odkazy jsou na projekt, wiki, autory v README a profil Martina Veverky; archivovaný původní repozitář dialog neodkazuje. */
	@Test
	public void odkazyBezPuvodnihoRepozitare() {
		final List<String> texty = new ArrayList<>();
		for (final String[] odkaz : JOProgramuDialog.ODKAZY) {
			texty.add(odkaz[0]);
			Assert.assertFalse(odkaz[1], odkaz[1].contains("marvertin"));
		}
		Assert.assertEquals(java.util.Arrays.asList(JOProgramuDialog.TEXT_GITHUB, JOProgramuDialog.TEXT_WIKI, JOProgramuDialog.TEXT_AUTORI, JOProgramuDialog.TEXT_PROFIL_AUTORA), texty);
	}

	@Test
	public void dialogMaSpolecneAutorstviAKazdeTlacitkoMiriNaSvouAdresu() throws Exception {
		Assume.assumeFalse("bez displeje", GraphicsEnvironment.isHeadless());
		final List<String> texty = new ArrayList<>();
		final List<String[]> tlacitka = new ArrayList<>();
		SwingUtilities.invokeAndWait(() -> {
			final JOProgramuDialog d = new JOProgramuDialog();
			try {
				final List<Component> vse = new ArrayList<>();
				komponenty(d.getContentPane(), vse);
				for (final Component c : vse) {
					if (c instanceof JLabel) {
						texty.add(((JLabel) c).getText());
					}
					if (c instanceof AbstractButton) {
						final Object url = ((AbstractButton) c).getClientProperty(JOProgramuDialog.KLIC_URL);
						if (url != null) {
							tlacitka.add(new String[] { c.getAccessibleContext().getAccessibleName(), (String) url });
						}
					}
				}
			} finally {
				d.dispose();
			}
		});
		Assert.assertTrue(texty.contains(JOProgramuDialog.AUTORSTVI));
		Assert.assertTrue(texty.contains(JOProgramuDialog.PODTITUL));
		Assert.assertEquals("každé tlačítko-odkaz je v seznamu právě jednou", JOProgramuDialog.ODKAZY.length, tlacitka.size());
		for (final String[] odkaz : JOProgramuDialog.ODKAZY) {
			Assert.assertTrue(odkaz[0], tlacitka.stream().anyMatch(t -> odkaz[0].equals(t[0]) && odkaz[1].equals(t[1])));
		}
	}

	@Test
	public void adresyTlacitekJsouOcekavane() {
		Assert.assertEquals(FConst.WEB_PAGE_URL, JOProgramuDialog.adresa(JOProgramuDialog.TEXT_GITHUB));
		Assert.assertEquals("https://github.com/geokuk-community/geokuk", JOProgramuDialog.adresa(JOProgramuDialog.TEXT_GITHUB));
		Assert.assertEquals(FConst.WEB_PAGE_WIKI, JOProgramuDialog.adresa(JOProgramuDialog.TEXT_WIKI));
		Assert.assertEquals("https://github.com/geokuk-community/geokuk/wiki", JOProgramuDialog.adresa(JOProgramuDialog.TEXT_WIKI));
		Assert.assertEquals("https://github.com/geokuk-community/geokuk#p%C5%AFvod", JOProgramuDialog.adresa(JOProgramuDialog.TEXT_AUTORI));
	}

	/** Tlačítko otevře právě tu adresu, kterou má ve vlastnosti a v seznamu odkazů. */
	@Test
	public void tlacitkoOtevreSvouAdresu() throws Exception {
		Assume.assumeFalse("bez displeje", GraphicsEnvironment.isHeadless());
		final List<String> otevrene = new ArrayList<>();
		final java.util.function.Consumer<URL> puvodni = JOProgramuDialog.otevirac;
		JOProgramuDialog.otevirac = u -> otevrene.add(u.toString());
		try {
			SwingUtilities.invokeAndWait(() -> {
				final JOProgramuDialog d = new JOProgramuDialog();
				try {
					final List<Component> vse = new ArrayList<>();
					komponenty(d.getContentPane(), vse);
					for (final Component c : vse) {
						if (c instanceof AbstractButton && ((AbstractButton) c).getClientProperty(JOProgramuDialog.KLIC_URL) != null) {
							final AbstractButton b = (AbstractButton) c;
							otevrene.clear();
							b.doClick();
							Assert.assertEquals(1, otevrene.size());
							Assert.assertEquals(b.getClientProperty(JOProgramuDialog.KLIC_URL), otevrene.get(0));
							Assert.assertEquals(JOProgramuDialog.adresa(c.getAccessibleContext().getAccessibleName()), otevrene.get(0));
						}
					}
				} finally {
					d.dispose();
				}
			});
		} finally {
			JOProgramuDialog.otevirac = puvodni;
		}
	}

	@Test
	public void licenceMaVDialoguJenJednuVetuNahoreSPuvodnimZnenim() throws Exception {
		Assume.assumeFalse("bez displeje", GraphicsEnvironment.isHeadless());
		final List<String> texty = new ArrayList<>();
		SwingUtilities.invokeAndWait(() -> {
			final JOProgramuDialog d = new JOProgramuDialog();
			try {
				final List<Component> vse = new ArrayList<>();
				komponenty(d.getContentPane(), vse);
				for (final Component c : vse) {
					if (c instanceof JLabel && ((JLabel) c).getText() != null && ((JLabel) c).getText().contains("GPL")) {
						texty.add(((JLabel) c).getText());
					}
				}
			} finally {
				d.dispose();
			}
		});
		Assert.assertEquals(java.util.Collections.singletonList("pod licencí GNU GPL v3."), texty);
	}

	/** Nahoře je nadpis, verze a podtitul; autorství je ve vlastním oddílu. */
	@Test
	public void nahoreNadpisVerzeAPodtitul() throws Exception {
		Assume.assumeFalse("bez displeje", GraphicsEnvironment.isHeadless());
		SwingUtilities.invokeAndWait(() -> {
			final JOProgramuDialog d = new JOProgramuDialog();
			try {
				final List<Component> vse = new ArrayList<>();
				komponenty(d.getContentPane(), vse);
				Component nadpis = null;
				Component verze = null;
				Component podtitul = null;
				Component autorstvi = null;
				for (final Component c : vse) {
					if (c instanceof JLabel && "GeoKuk".equals(((JLabel) c).getText())) {
						nadpis = c;
					}
					if (c instanceof JLabel && ("Verze " + FConst.VERSION).equals(((JLabel) c).getText())) {
						verze = c;
					}
					if (c instanceof JLabel && JOProgramuDialog.PODTITUL.equals(((JLabel) c).getText())) {
						podtitul = c;
					}
					if (c instanceof JLabel && JOProgramuDialog.AUTORSTVI.equals(((JLabel) c).getText())) {
						autorstvi = c;
					}
				}
				Assert.assertNotNull(nadpis);
				Assert.assertNotNull(verze);
				Assert.assertNotNull(podtitul);
				Assert.assertNotNull(autorstvi);
				final Container spolecna = nadpis.getParent();
				Assert.assertSame(spolecna, verze.getParent());
				Assert.assertSame(spolecna, podtitul.getParent());
				Assert.assertNotSame("autorství je ve vlastním oddílu", spolecna, autorstvi.getParent());
				final int n = spolecna.getComponentZOrder(nadpis);
				Assert.assertEquals("verze je pod nadpisem", n + 1, spolecna.getComponentZOrder(verze));
				Assert.assertEquals("podtitul je pod verzí", n + 2, spolecna.getComponentZOrder(podtitul));
			} finally {
				d.dispose();
			}
		});
	}
}
