package cz.geokuk.plugins.kesoid.importek;

import static com.google.common.truth.Truth.assertThat;

import java.time.LocalDateTime;

import org.junit.Test;

/** Čas pořízení z EXIFu: platný zápis se přečte, neplatný je jako chybějící čas a nic neshodí. */
public class UdajeFotkyCasTest {

	@Test
	public void platnyZapis() {
		assertThat(UdajeFotky.casPorizeni("2026:06:01 10:05:30")).isEqualTo(LocalDateTime.of(2026, 6, 1, 10, 5, 30));
		assertThat(UdajeFotky.casPorizeni("2026-06-01T10:05:30.123")).isEqualTo(LocalDateTime.of(2026, 6, 1, 10, 5, 30));
	}

	@Test
	public void neplatnyZapisJeBezCasu() {
		assertThat(UdajeFotky.casPorizeni(null)).isNull();
		assertThat(UdajeFotky.casPorizeni("")).isNull();
		assertThat(UdajeFotky.casPorizeni("0000:00:00 00:00:00")).isNull();
		assertThat(UdajeFotky.casPorizeni("2026:13:01 10:00:00")).isNull();
		assertThat(UdajeFotky.casPorizeni("2026:06:01 24:61:99")).isNull();
		assertThat(UdajeFotky.casPorizeni("٢٠٢٦:06:01 10:00:00")).isNull();
		assertThat(UdajeFotky.casPorizeni("    :  :     :  :  ")).isNull();
	}
}
