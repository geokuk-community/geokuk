package cz.geokuk.plugins.kesoid.kind.znamka;

import static com.google.common.truth.Truth.assertThat;

import org.junit.Test;

public class JKartaZnamek0Test {

	@Test
	public void webovyOdkazJenHttpAHttps() {
		assertThat(JKartaZnamek0.jeWebovyOdkaz("https://example.test/chata")).isTrue();
		assertThat(JKartaZnamek0.jeWebovyOdkaz("http://example.test/ic")).isTrue();
	}

	@Test
	public void jineOdkazyNejsouWebove() {
		assertThat(JKartaZnamek0.jeWebovyOdkaz("ftp://example.test/kiosek")).isFalse();
		assertThat(JKartaZnamek0.jeWebovyOdkaz("file:///etc/passwd")).isFalse();
		assertThat(JKartaZnamek0.jeWebovyOdkaz("javascript:alert(1)")).isFalse();
		assertThat(JKartaZnamek0.jeWebovyOdkaz("mailto:prodejce@example.test")).isFalse();
		assertThat(JKartaZnamek0.jeWebovyOdkaz("")).isFalse();
		assertThat(JKartaZnamek0.jeWebovyOdkaz(null)).isFalse();
		assertThat(JKartaZnamek0.jeWebovyOdkaz("neplatný odkaz")).isFalse();
	}
}
