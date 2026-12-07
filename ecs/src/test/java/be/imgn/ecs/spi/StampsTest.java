package be.imgn.ecs.spi;

import static java.util.Objects.requireNonNull;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.components.FrozenDescriptor;
import be.imgn.ecs.components.HealthDescriptor;
import be.imgn.ecs.components.PositionDescriptor;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/// Stamp comparisons, and the stamp columns of tables: tracking, moves, removals, growth, trimming and the clamp.
class StampsTest {

    // Ids: Health 0, Position 1, Frozen 2 (a tag).
    private static final ComponentDescriptor[] DESCRIPTORS = {
        new HealthDescriptor(), new PositionDescriptor(), new FrozenDescriptor()
    };

    private static Table table(int id, int... components) {
        return new Table(id, DESCRIPTORS, components, 2);
    }

    @Test
    void newerAndWithinHoldAcrossTheIntOverflow() {
        assertThat(Stamps.newer(1, 0)).isTrue();
        assertThat(Stamps.newer(0, 0)).isFalse();
        assertThat(Stamps.newer(0, 1)).isFalse();
        assertThat(Stamps.newer(Integer.MIN_VALUE, Integer.MAX_VALUE)).isTrue();
        assertThat(Stamps.newer(Integer.MAX_VALUE, Integer.MIN_VALUE)).isFalse();

        assertThat(Stamps.within(5, 4, 6)).isTrue();
        assertThat(Stamps.within(4, 4, 6)).isFalse();
        assertThat(Stamps.within(6, 4, 6)).isFalse();
        assertThat(Stamps.within(3, 4, 6)).isFalse();
        assertThat(Stamps.within(Integer.MIN_VALUE, Integer.MAX_VALUE - 1, Integer.MIN_VALUE + 1))
                .isTrue();
        assertThat(Stamps.within(Integer.MAX_VALUE, Integer.MAX_VALUE - 1, Integer.MIN_VALUE + 1))
                .isTrue();
        assertThat(Stamps.within(Integer.MIN_VALUE + 1, Integer.MAX_VALUE - 1, Integer.MIN_VALUE + 1))
                .isFalse();
    }

    @Test
    void anUntrackedTableHasNoStampColumns() {
        var table = table(0, 0, 1);

        assertThat(table.tracksAny()).isFalse();
        assertThat(table.changedStamps(0)).isNull();
        assertThat(table.addedStamps(0)).isNull();
    }

    @Test
    void trackingFillsTheColumnsAndBuildsANewHolder() {
        var table = table(0, 0, 2);
        table.append(1);
        var holder = table.columns();

        table.track(0, 7);
        table.track(2, 8);

        assertThat(table.columns()).isNotSameAs(holder);
        assertThat(table.changedStamps(0)).containsExactly(7, 7);
        assertThat(table.addedStamps(0)).containsExactly(7, 7);
        assertThat(table.latestStamp(0)).isEqualTo(7);
        assertThat(table.changedStamps(2)).as("a tag has no changed column").isNull();
        assertThat(table.addedStamps(2)).containsExactly(8, 8);
        assertThat(table.tracks(1)).isFalse();
        assertThatThrownBy(() -> table.track(1, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void anAppendedRowStartsAtTheLatestStamp() {
        var table = table(0, 0);
        table.track(0, 3);
        table.raiseLatestStamp(0, 9);

        var row = table.append(1);

        assertThat(requireStamps(table.changedStamps(0))[row]).isEqualTo(9);
        assertThat(requireStamps(table.addedStamps(0))[row]).isEqualTo(9);
    }

    @Test
    void raisingTheLatestStampKeepsTheNewest() {
        var table = table(0, 0);
        table.track(0, 10);

        table.raiseLatestStamp(0, 5);
        assertThat(table.latestStamp(0)).isEqualTo(10);
        table.raiseLatestStamp(0, 11);
        assertThat(table.latestStamp(0)).isEqualTo(11);
    }

    @Test
    void movedRowsCarryTheirStampsAndRaiseTheTargetsLatestStamp() {
        var source = table(0, 0, 2);
        var target = table(1, 0, 1, 2);
        source.track(0, 1);
        source.track(2, 1);
        target.track(0, 1);
        target.track(2, 1);
        var row = source.append(5);
        requireStamps(source.changedStamps(0))[row] = 20;
        requireStamps(source.addedStamps(0))[row] = 15;
        requireStamps(source.addedStamps(2))[row] = 30;
        var targetRow = target.append(5);

        source.moveRow(row, target, targetRow);

        assertThat(requireStamps(target.changedStamps(0))[targetRow]).isEqualTo(20);
        assertThat(requireStamps(target.addedStamps(0))[targetRow]).isEqualTo(15);
        assertThat(requireStamps(target.addedStamps(2))[targetRow]).isEqualTo(30);
        assertThat(target.latestStamp(0)).isEqualTo(20);
        assertThat(target.latestStamp(2)).isEqualTo(30);
    }

    @Test
    void aSwapRemoveMovesTheLastRowsStamps() {
        var table = table(0, 0);
        table.track(0, 0);
        for (var entity = 1; entity <= 3; entity++) {
            var row = table.append(entity);
            requireStamps(table.changedStamps(0))[row] = 10 * entity;
            requireStamps(table.addedStamps(0))[row] = entity;
        }

        table.swapRemove(0);

        assertThat(table.entities()).startsWith(3, 2);
        assertThat(table.changedStamps(0)).startsWith(30, 20);
        assertThat(table.addedStamps(0)).startsWith(3, 2);
    }

    @Test
    void growthAndTrimmingKeepTheStampsAlignedWithTheRows() {
        var table = table(0, 0, 1);
        table.track(0, 0);
        for (var entity = 1; entity <= 5; entity++) {
            var row = table.append(entity);
            requireStamps(table.changedStamps(0))[row] = entity;
        }
        assertThat(table.changedStamps(0)).hasSize(table.capacity()).startsWith(1, 2, 3, 4, 5);

        table.swapRemove(4);
        table.trim();

        assertThat(table.capacity()).isEqualTo(4);
        assertThat(table.changedStamps(0)).containsExactly(1, 2, 3, 4);
        assertThat(table.addedStamps(0)).hasSize(4);
        assertThat(table.floats(table.column(1))).hasSize(4);
    }

    @Test
    void theClampRaisesOldStampsAndLatestStampsToTheFloor() {
        var table = table(0, 0, 2);
        table.track(0, 0);
        table.track(2, 0);
        var row = table.append(1);
        requireStamps(table.changedStamps(0))[row] = 100;
        requireStamps(table.addedStamps(0))[row] = 2;
        var other = table.append(2);
        requireStamps(table.changedStamps(0))[other] = 3;
        table.raiseLatestStamp(0, 100);

        table.clampStamps(50);

        assertThat(table.changedStamps(0)).startsWith(100, 50);
        assertThat(table.addedStamps(0)).startsWith(50, 50);
        assertThat(table.addedStamps(2)).startsWith(50, 50);
        assertThat(table.latestStamp(0)).isEqualTo(100);
        assertThat(table.latestStamp(2)).isEqualTo(50);
    }

    private static int[] requireStamps(int @Nullable [] stamps) {
        return requireNonNull(stamps, "stamps");
    }
}
