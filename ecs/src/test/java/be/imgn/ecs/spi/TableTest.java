package be.imgn.ecs.spi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.components.HealthDescriptor;
import be.imgn.ecs.components.InventoryDescriptor;
import be.imgn.ecs.components.PositionDescriptor;
import java.util.List;
import org.junit.jupiter.api.Test;

class TableTest {

    // Ids: Health 0, Inventory 1, Position 2.
    private static final ComponentDescriptor[] DESCRIPTORS = {
        new HealthDescriptor(), new InventoryDescriptor(), new PositionDescriptor()
    };

    private static Table table(int... components) {
        return new Table(0, DESCRIPTORS, components, 4);
    }

    @Test
    void laysColumnsOutByComponentIdThenLayout() {
        var table = table(0, 2);

        assertThat(table.column(0)).isZero();
        assertThat(table.column(1)).isEqualTo(-1);
        assertThat(table.column(2)).isEqualTo(3);
        assertThat(table.contains(0)).isTrue();
        assertThat(table.contains(1)).isFalse();
        assertThat(table.ints(0)).hasSize(4);
        assertThat(table.ints(1)).hasSize(4);
        assertThat(table.floats(3)).hasSize(4);
        assertThat(table.floats(4)).hasSize(4);
    }

    @Test
    void referenceColumnsKeepTheMemberArrayTypeAfterGrowth() {
        var table = table(0, 1);
        assertThat(table.references(2)).isExactlyInstanceOf(String[].class);
        assertThat(table.references(3)).isExactlyInstanceOf(List[].class);

        for (var i = 0; i < 5; i++) {
            table.append(i + 1);
        }

        assertThat(table.capacity()).isEqualTo(8);
        assertThat(table.references(2)).isExactlyInstanceOf(String[].class).hasSize(8);
        assertThat(table.references(3)).isExactlyInstanceOf(List[].class).hasSize(8);
    }

    @Test
    void growthDoublesTheCapacityAndKeepsTheRows() {
        var table = table(2);
        for (var i = 0; i < 4; i++) {
            var row = table.append(i + 1);
            table.floats(0)[row] = i;
        }
        assertThat(table.capacity()).isEqualTo(4);

        table.append(5);

        assertThat(table.capacity()).isEqualTo(8);
        assertThat(table.size()).isEqualTo(5);
        assertThat(table.entities()).startsWith(1, 2, 3, 4, 5);
        assertThat(table.floats(0)).startsWith(0f, 1f, 2f, 3f);
        assertThat(table.floats(1)).hasSize(8);

        while (table.size() > 0) {
            table.swapRemove(0);
        }

        assertThat(table.capacity()).isEqualTo(8);
        assertThat(table.floats(0)).hasSize(8);
    }

    @Test
    void swapRemoveMovesTheLastRowAndClearsVacatedReferences() {
        var table = table(0);
        for (var i = 0; i < 3; i++) {
            var row = table.append(10 + i);
            table.ints(1)[row] = i;
            table.references(2)[row] = "t" + i;
        }

        var moved = table.swapRemove(0);

        assertThat(moved).isEqualTo(12);
        assertThat(table.size()).isEqualTo(2);
        assertThat(table.entities()[0]).isEqualTo(12);
        assertThat(table.ints(1)[0]).isEqualTo(2);
        assertThat(table.references(2)).containsExactly("t2", "t1", null, null);
    }

    @Test
    void swapRemoveOfTheLastRowMovesNothing() {
        var table = table(0);
        table.append(10);
        var row = table.append(11);
        table.references(2)[row] = "last";

        assertThat(table.swapRemove(row)).isZero();
        assertThat(table.references(2)[row]).isNull();
        assertThatThrownBy(() -> table.swapRemove(1)).isInstanceOf(IndexOutOfBoundsException.class);
    }

    @Test
    void moveRowCopiesTheSharedComponents() {
        var source = table(0, 2);
        var target = new Table(1, DESCRIPTORS, new int[] {2}, 4);
        var row = source.append(7);
        source.ints(0)[row] = 1;
        source.floats(3)[row] = 2f;
        source.floats(4)[row] = 3f;
        var targetRow = target.append(7);

        source.moveRow(row, target, targetRow);

        assertThat(target.floats(0)[targetRow]).isEqualTo(2f);
        assertThat(target.floats(1)[targetRow]).isEqualTo(3f);
    }

    @Test
    void matchesComponentMasks() {
        var table = table(0, 2);

        assertThat(table.containsAll(new long[] {0b101})).isTrue();
        assertThat(table.containsAll(new long[] {0b001})).isTrue();
        assertThat(table.containsAll(new long[] {0b011})).isFalse();
        assertThatThrownBy(() -> table.containsAll(new long[2])).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void cachesTransitions() {
        var table = table(0);
        assertThat(table.addTarget(2)).isEqualTo(-1);
        assertThat(table.removeTarget(0)).isEqualTo(-1);

        table.cacheAddTarget(2, 5);
        table.cacheRemoveTarget(0, 6);

        assertThat(table.addTarget(2)).isEqualTo(5);
        assertThat(table.removeTarget(0)).isEqualTo(6);
    }

    @Test
    void rejectsComponentsOutOfOrder() {
        assertThatThrownBy(() -> table(2, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> table(3)).isInstanceOf(IndexOutOfBoundsException.class);
    }
}
