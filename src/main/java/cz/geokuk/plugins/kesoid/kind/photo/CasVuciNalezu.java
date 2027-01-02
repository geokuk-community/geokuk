package cz.geokuk.plugins.kesoid.kind.photo;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Kdy byla fotka pořízena vůči nálezu: s časem nálezu v minutách a hodinách („−25 min od nálezu“), bez něj ve dnech („den před nálezem“, „v den nálezu“).
 *
 * @param cas
 *            čas nálezu, null když se počítá jen se dnem
 * @param den
 *            den nálezu (u eventu den konání), když čas chybí
 * @param ceho
 *            vůči čemu s časem („nálezu“, „fotky z mapy“)
 */
record CasVuciNalezu(LocalDateTime cas, LocalDate den, String ceho) {

	CasVuciNalezu(final LocalDateTime cas, final LocalDate den) {
		this(cas, den, "nálezu");
	}

	/** Prázdné, když fotka čas pořízení neuvádí. */
	String popis(final LocalDateTime porizeno) {
		if (porizeno == null) {
			return "";
		}
		if (cas != null) {
			final long minut = Duration.between(cas, porizeno).toMinutes();
			if (minut == 0) {
				return "v čase " + ceho;
			}
			return (minut < 0 ? "−" : "+") + delka(Math.abs(minut)) + " od " + ceho;
		}
		final long dni = ChronoUnit.DAYS.between(den, porizeno.toLocalDate());
		if (dni == 0) {
			return "v den nálezu";
		}
		final long kolik = Math.abs(dni);
		return (kolik == 1 ? "den" : kolik + (kolik < 5 ? " dny" : " dní")) + (dni < 0 ? " před nálezem" : " po nálezu");
	}

	private static String delka(final long minut) {
		final long dni = minut / (24 * 60);
		final long hodin = minut / 60 % 24;
		final long zbytek = minut % 60;
		final StringBuilder sb = new StringBuilder();
		if (dni > 0) {
			sb.append(dni).append(" d");
		}
		if (hodin > 0) {
			sb.append(sb.isEmpty() ? "" : " ").append(hodin).append(" h");
		}
		if (zbytek > 0 && dni == 0) {
			sb.append(sb.isEmpty() ? "" : " ").append(zbytek).append(" min");
		}
		return sb.toString();
	}
}
