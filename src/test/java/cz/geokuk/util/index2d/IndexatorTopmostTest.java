package cz.geokuk.util.index2d;

import static com.google.common.truth.Truth.assertThat;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.Test;

/** Výběr objektu, který je při kreslení v pořadí proudu nahoře. */
public class IndexatorTopmostTest {

	private record Obj(String name, int x, int y, int drawOrder) {}

	private static final Comparator<Obj> DRAW_ORDER = Comparator.comparingInt(Obj::drawOrder);
	private static final BoundingRect BR = new BoundingRect(0, 0, 1000, 1000);

	private static Indexator<Obj> postupne(final Obj... objs) {
		Indexator<Obj> ind = new Indexator<>(BR);
		for (final Obj o : objs) {
			ind = ind.add(o.x(), o.y(), o);
		}
		return ind;
	}

	private static Indexator<Obj> najednou(final Obj... objs) {
		return Indexator.postav(BR, List.of(objs), Obj::x, Obj::y);
	}

	private static String nahore(final Indexator<Obj> ind, final int x, final int y) {
		return ind.locateNearestTopmost(x, y, DRAW_ORDER).map(Obj::name).orElse(null);
	}

	@Test
	public void sameSpotPicksLastInStream() {
		final Obj a = new Obj("A", 10, 10, 0);
		final Obj b = new Obj("B", 10, 10, 0);
		for (final Indexator<Obj> ind : List.of(postupne(a, b), najednou(a, b))) {
			assertThat(ind.stream().map(Obj::name).collect(Collectors.toList())).containsExactly("B", "A").inOrder();
			assertThat(nahore(ind, 10, 10)).isEqualTo("A");
			assertThat(nahore(ind, 12, 9)).isEqualTo("A");
		}
	}

	@Test
	public void higherDrawOrderWinsRegardlessOfInsertion() {
		final Obj a = new Obj("A", 10, 10, 3);
		final Obj b = new Obj("B", 10, 10, 0);
		assertThat(nahore(postupne(a, b), 10, 10)).isEqualTo("A");
		assertThat(nahore(postupne(b, a), 10, 10)).isEqualTo("A");
		assertThat(nahore(najednou(b, a), 10, 10)).isEqualTo("A");
	}

	@Test
	public void nearerWinsOverHigherDrawOrder() {
		final Obj blizko = new Obj("blízko", 10, 10, 0);
		final Obj daleko = new Obj("daleko", 14, 10, 3);
		assertThat(nahore(postupne(blizko, daleko), 11, 10)).isEqualTo("blízko");
		assertThat(nahore(postupne(daleko, blizko), 11, 10)).isEqualTo("blízko");
	}

	@Test
	public void emptyIndex() {
		assertThat(new Indexator<Obj>(BR).locateNearestTopmost(1, 1, DRAW_ORDER).isPresent()).isFalse();
		assertThat(postupne(new Obj("A", 10, 10, 0)).bound(new BoundingRect(500, 500, 600, 600)).locateNearestTopmost(1, 1, DRAW_ORDER).isPresent()).isFalse();
	}

	@Test
	public void sameResultAfterBound() {
		final Obj a = new Obj("A", 100, 100, 0);
		final Obj b = new Obj("B", 100, 100, 0);
		final Obj c = new Obj("C", 900, 900, 0);
		final Obj d = new Obj("D", 101, 100, 0);
		final Indexator<Obj> ind = najednou(a, b, c, d);
		assertThat(nahore(ind, 100, 100)).isEqualTo("A");
		assertThat(nahore(ind.bound(new BoundingRect(90, 90, 110, 110)), 100, 100)).isEqualTo("A");
	}
}
