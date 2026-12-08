package cz.geokuk.core.program;

import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;
import java.util.function.Consumer;

import javax.swing.*;

import cz.geokuk.framework.JMyDialog0;
import cz.geokuk.img.ImageLoader;
import cz.geokuk.util.net.Urls;
import cz.geokuk.util.process.BrowserOpener;

public class JOProgramuDialog extends JMyDialog0 {

	private static final long serialVersionUID = 7180968190465321695L;

	public JOProgramuDialog() {
		setTitle("O programu");
		init();
	}

	@Override
	protected String getTemaNapovedyDialogu() {
		return null;
	}

	static final String NADPIS_AUTORSTVI = "Autorství";
	static final String NADPIS_ODKAZY = "Odkazy";

	static final String PODTITUL = "Plánování geovýletů";
	static final String AUTORSTVI = "© 2009–2026 Martin Veverka a GeoKuk community";
	/** Věta o licenci z původního dialogu beze změny. */
	static final String LICENCE_PUVODNI_1 = "GeoKuk je svobodný software";
	static final String LICENCE_PUVODNI_2 = "pod licencí GNU GPL v3.";

	static final String TEXT_GITHUB = "Projekt na GitHubu";
	static final String TEXT_WIKI = "Uživatelská wiki";
	static final String TEXT_AUTORI = "Autoři a poděkování";
	static final String TEXT_PROFIL_AUTORA = "Profil Martina Veverky na geocaching.com";

	/** Všechna tlačítka-odkazy dialogu: text a adresa. */
	static final String[][] ODKAZY = {
			{ TEXT_GITHUB, FConst.WEB_PAGE_URL },
			{ TEXT_WIKI, FConst.WEB_PAGE_WIKI },
			// Oddíl Původ v README; kotva je v ASCII, aby ji přijal každý prohlížeč.
			{ TEXT_AUTORI, FConst.WEB_PAGE_URL + "#p%C5%AFvod" },
			{ TEXT_PROFIL_AUTORA, "http://www.geocaching.com/profile/?guid=22cad0c7-59a3-417c-99d1-7c9079e9ae27" } };

	static final String KLIC_URL = "url";

	/** Otevře webovou stránku; v testech se dá nahradit. */
	static Consumer<URL> otevirac = BrowserOpener::displayURL;

	@Override
	protected void initComponents() {
		final Box box = Box.createVerticalBox();
		add(box);
		box.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));

		final JLabel nadpis = new JLabel("GeoKuk");
		nadpis.setFont(new Font("Arial", Font.BOLD, 30));
		box.add(vystredeny(nadpis));
		box.add(vystredeny(new JLabel("Verze " + FConst.VERSION)));
		box.add(vystredeny(new JLabel(PODTITUL)));
		box.add(Box.createVerticalStrut(10));

		final JPanel autorstvi = sekce(NADPIS_AUTORSTVI);
		autorstvi.add(vystredeny(new JLabel(AUTORSTVI)));
		autorstvi.add(Box.createVerticalStrut(6));
		for (final String radek : new String[] { LICENCE_PUVODNI_1, LICENCE_PUVODNI_2 }) {
			final JLabel l = new JLabel(radek);
			l.setFont(new Font("Serif", Font.ITALIC, 12));
			autorstvi.add(vystredeny(l));
		}
		final JButton licence = new JButton("Licence a použité knihovny");
		licence.addActionListener(e -> ukazLicence());
		autorstvi.add(vystredeny(licence));
		box.add(autorstvi);
		box.add(Box.createVerticalStrut(10));

		final JPanel odkazy = sekce(NADPIS_ODKAZY);
		final JPanel tlacitka = new JPanel(new GridLayout(0, 2, 6, 6));
		tlacitka.add(odkaz(TEXT_GITHUB));
		tlacitka.add(odkaz(TEXT_WIKI));
		tlacitka.add(odkaz(TEXT_AUTORI));
		final JButton profil = odkaz(TEXT_PROFIL_AUTORA);
		profil.setIcon(ImageLoader.seekResIcon("gccom.png"));
		profil.setText("Profil Martina Veverky");
		profil.setToolTipText(TEXT_PROFIL_AUTORA);
		profil.getAccessibleContext().setAccessibleName(TEXT_PROFIL_AUTORA);
		tlacitka.add(profil);
		odkazy.add(vystredeny(tlacitka));
		box.add(odkazy);
	}

	/** Oddíl dialogu s nadpisem v rámečku. */
	private static JPanel sekce(final String nadpis) {
		final JPanel p = new JPanel();
		p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
		p.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createTitledBorder(BorderFactory.createEtchedBorder(), nadpis),
				BorderFactory.createEmptyBorder(2, 10, 6, 10)));
		return p;
	}

	private static <T extends JComponent> T vystredeny(final T c) {
		c.setAlignmentX(CENTER_ALIGNMENT);
		return c;
	}

	static String adresa(final String text) {
		for (final String[] o : ODKAZY) {
			if (o[0].equals(text)) {
				return o[1];
			}
		}
		throw new IllegalArgumentException(text);
	}

	/** Tlačítko, které otevře webovou stránku v prohlížeči; adresa je v seznamu {@link #ODKAZY} podle textu. */
	private static JButton odkaz(final String text) {
		final String url = adresa(text);
		final JButton b = new JButton(text);
		b.putClientProperty(KLIC_URL, url);
		b.addActionListener(e -> {
			try {
				otevirac.accept(Urls.of(url));
			} catch (final MalformedURLException e1) {
				// Adresy jsou pevné a ověřuje je test.
			}
		});
		return b;
	}

	private void ukazLicence() {
		final JTextArea text = new JTextArea(textLicence());
		text.setEditable(false);
		text.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
		text.setCaretPosition(0);
		final JScrollPane posuv = new JScrollPane(text);
		posuv.setPreferredSize(new Dimension(640, 480));
		JOptionPane.showMessageDialog(this, posuv, "Licence a použité knihovny", JOptionPane.PLAIN_MESSAGE);
	}

	/** Seznam knihoven, mapových podkladů a jejich licencí a texty licencí GNU GPL v3 a LGPL v3, přibalené v programu. */
	static String textLicence() {
		return precti("/THIRD-PARTY.txt") + "\n\n" + precti("/MAPOVE-PODKLADY.txt") + "\n\n" + precti("/LICENSE") + "\n\n" + precti("/LGPL-3.0.txt");
	}

	private static String precti(final String zdroj) {
		try (InputStream in = JOProgramuDialog.class.getResourceAsStream(zdroj)) {
			if (in == null) {
				return "";
			}
			try (Scanner sc = new Scanner(in, StandardCharsets.UTF_8.name()).useDelimiter("\\A")) {
				return sc.hasNext() ? sc.next() : "";
			}
		} catch (final IOException e) {
			return "";
		}
	}
}
