package cz.geokuk.plugins.kesoid.data;

import static com.google.common.truth.Truth.assertThat;

import java.util.Arrays;
import java.util.stream.Collectors;

import org.junit.Test;

/** Pořadí druhů je priorita uchopení myší: nový druh patří na konec, stávající se nesmí posunout. */
public class EKesoidKindTest {

	@Test
	public void poradiDruhu() {
		assertThat(Arrays.stream(EKesoidKind.values()).map(Enum::name).collect(Collectors.toList()))
				.containsExactly("KES", "MUNZEE", "WAYMARK", "CGP", "SIMPLEWAYPOINT", "PHOTO", "ZNAMKA", "PRODEJNI_MISTO").inOrder();
	}
}
