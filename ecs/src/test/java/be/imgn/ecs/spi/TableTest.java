package be.imgn.ecs.spi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.Store;
import be.imgn.ecs.components.FrozenDescriptor;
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

    // Ids: AllKinds 0, Health 1.
    private static final ComponentDescriptor[] ALL_KINDS_DESCRIPTORS = {new AllKindsDescriptor(), new HealthDescriptor()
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
    void copyComponentCopiesOneComponentsCells() {
        var source = table(0, 2);
        var target = new Table(1, DESCRIPTORS, new int[] {2}, 4);
        var row = source.append(7);
        source.ints(0)[row] = 1;
        source.floats(3)[row] = 2f;
        source.floats(4)[row] = 3f;
        target.append(8);
        var targetRow = target.append(7);

        target.copyComponent(2, targetRow, source, row);

        assertThat(target.floats(0)).startsWith(0f, 2f);
        assertThat(target.floats(1)).startsWith(0f, 3f);
        assertThatThrownBy(() -> target.copyComponent(0, targetRow, source, row))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> target.copyComponent(2, 2, source, row)).isInstanceOf(IndexOutOfBoundsException.class);
    }

    @Test
    void clearKeepsTheCapacityAndClearsReferences() {
        var table = table(0);
        for (var i = 0; i < 5; i++) {
            var row = table.append(10 + i);
            table.references(2)[row] = "t" + i;
        }

        table.clear();

        assertThat(table.size()).isZero();
        assertThat(table.capacity()).isEqualTo(8);
        assertThat(table.references(2)).containsOnlyNulls();
        assertThat(table.entities()).containsOnly(0L);
    }

    @Test
    void trimShrinksToTheRowsOrOneRow() {
        var table = table(0, 1);
        for (var i = 0; i < 5; i++) {
            var row = table.append(10 + i);
            table.ints(1)[row] = i;
        }
        table.swapRemove(4);

        table.trim();

        assertThat(table.capacity()).isEqualTo(4);
        assertThat(table.ints(1)).containsExactly(0, 1, 2, 3);
        assertThat(table.references(2)).isExactlyInstanceOf(String[].class).hasSize(4);
        assertThat(table.references(3)).isExactlyInstanceOf(List[].class).hasSize(4);
        assertThat(table.entities()).containsExactly(10, 11, 12, 13);

        while (table.size() > 0) {
            table.swapRemove(0);
        }
        table.trim();
        assertThat(table.capacity()).isEqualTo(1);
        table.append(1);
        table.append(2);
        assertThat(table.capacity()).isEqualTo(2);
    }

    @Test
    void aTagHasNoColumns() {
        var descriptors = new ComponentDescriptor[] {new FrozenDescriptor(), new PositionDescriptor()};
        var tag = new Table(0, descriptors, new int[] {0}, 4);
        var both = new Table(1, descriptors, new int[] {0, 1}, 4);

        assertThat(tag.contains(0)).isTrue();
        assertThat(tag.column(0)).isZero();
        assertThatThrownBy(() -> tag.references(0)).isInstanceOf(IndexOutOfBoundsException.class);
        assertThat(both.column(1)).isZero();
        var row = tag.append(5);
        var bothRow = both.append(5);
        tag.moveRow(row, both, bothRow);
        both.copyComponent(0, bothRow, tag, row);
        assertThat(both.floats(0)).hasSize(4);
    }

    @Test
    void matchesAspectMasks() {
        var table = table(0, 2);
        var none = new long[1];

        assertThat(table.matches(new long[] {0b101}, none, null)).isTrue();
        assertThat(table.matches(new long[] {0b001}, none, null)).isTrue();
        assertThat(table.matches(new long[] {0b011}, none, null)).isFalse();
        assertThat(table.matches(new long[] {0b001}, new long[] {0b010}, null)).isTrue();
        assertThat(table.matches(new long[] {0b001}, new long[] {0b100}, null)).isFalse();
        assertThat(table.matches(new long[1], none, new long[] {0b110})).isTrue();
        assertThat(table.matches(new long[1], none, new long[] {0b010})).isFalse();
        assertThat(table.matches(new long[1], none, new long[1])).isFalse();
        assertThatThrownBy(() -> table.matches(new long[2], none, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> table.matches(new long[1], new long[2], null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> table.matches(new long[1], none, new long[2]))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void replacesTheColumnHolderWhenTheArraysChange() {
        var table = table(0, 2);
        var initial = table.columns();
        assertThat(initial.floats(3)).isSameAs(table.floats(3));
        assertThat(initial.ints(1)).isSameAs(table.ints(1));
        assertThat(initial.references(2)).isSameAs(table.references(2));

        for (var i = 0; i < 4; i++) {
            table.append(i + 1);
        }
        assertThat(table.columns()).isSameAs(initial);
        table.append(5);
        var grown = table.columns();
        assertThat(grown).isNotSameAs(initial);
        assertThat(grown.floats(3)).isSameAs(table.floats(3)).hasSize(8);
        assertThat(initial.floats(3)).hasSize(4);

        table.trim();
        var trimmed = table.columns();
        assertThat(trimmed).isNotSameAs(grown);
        assertThat(trimmed.floats(3)).hasSize(5);
        table.trim();
        assertThat(table.columns()).isSameAs(trimmed);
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

    @Test
    void moveRowCopiesEveryColumnKind() {
        var source = new Table(0, ALL_KINDS_DESCRIPTORS, new int[] {0}, 4);
        var target = new Table(1, ALL_KINDS_DESCRIPTORS, new int[] {0, 1}, 4);
        var row = source.append(7);
        fillRow(source, row, 1);
        target.append(8);
        var targetRow = target.append(7);

        source.moveRow(row, target, targetRow);

        assertRow(target, targetRow, 1);
    }

    @Test
    void swapRemoveMovesEveryColumnKind() {
        var table = new Table(0, ALL_KINDS_DESCRIPTORS, new int[] {0}, 4);
        for (var i = 0; i < 3; i++) {
            fillRow(table, table.append(10 + i), i);
        }

        table.swapRemove(0);

        assertRow(table, 0, 2);
        assertRow(table, 1, 1);
        assertThat(table.references(8)[2]).isNull();
    }

    @Test
    void copyComponentCopiesEveryColumnKind() {
        var source = new Table(0, ALL_KINDS_DESCRIPTORS, new int[] {0, 1}, 4);
        var target = new Table(1, ALL_KINDS_DESCRIPTORS, new int[] {0}, 4);
        source.append(7);
        var row = source.append(8);
        fillRow(source, row, 1);
        var targetRow = target.append(8);

        target.copyComponent(0, targetRow, source, row);

        assertRow(target, targetRow, 1);
    }

    @Test
    void copyCellCopiesOneCellBetweenColumnsOfTheSameKind() {
        var source = new Table(0, DESCRIPTORS, new int[] {2}, 4);
        var target = table(0, 2);
        var row = source.append(7);
        source.floats(0)[row] = 2f;
        source.floats(1)[row] = 3f;
        target.append(8);
        var targetRow = target.append(7);

        target.copyCell(targetRow, 4, source, row, 0);

        assertThat(target.floats(4)).startsWith(0f, 2f);
        assertThat(target.floats(3)).startsWith(0f, 0f);
        assertThatThrownBy(() -> target.copyCell(2, 4, source, row, 0)).isInstanceOf(IndexOutOfBoundsException.class);
        assertThatThrownBy(() -> target.copyCell(targetRow, 4, source, 1, 0))
                .isInstanceOf(IndexOutOfBoundsException.class);
        assertThatThrownBy(() -> target.copyCell(targetRow, 5, source, row, 0))
                .isInstanceOf(IndexOutOfBoundsException.class);
        assertThatThrownBy(() -> target.copyCell(targetRow, 0, source, row, 0)).isInstanceOf(ClassCastException.class);
    }

    @Test
    void copyCellCopiesEveryColumnKind() {
        var source = new Table(0, ALL_KINDS_DESCRIPTORS, new int[] {0, 1}, 4);
        var target = new Table(1, ALL_KINDS_DESCRIPTORS, new int[] {0}, 4);
        source.append(7);
        var row = source.append(8);
        fillRow(source, row, 1);
        var targetRow = target.append(8);

        for (var column = 0; column < ColumnKind.values().length; column++) {
            target.copyCell(targetRow, column, source, row, column);
        }

        assertRow(target, targetRow, 1);
    }

    private static void fillRow(Table table, int row, int value) {
        table.booleans(0)[row] = value % 2 == 1;
        table.bytes(1)[row] = (byte) value;
        table.shorts(2)[row] = (short) (value + 1);
        table.chars(3)[row] = (char) ('a' + value);
        table.ints(4)[row] = value + 2;
        table.longs(5)[row] = value + 3L;
        table.floats(6)[row] = value + 4f;
        table.doubles(7)[row] = value + 5d;
        table.references(8)[row] = "v" + value;
    }

    private static void assertRow(Table table, int row, int value) {
        assertThat(table.booleans(0)[row]).isEqualTo(value % 2 == 1);
        assertThat(table.bytes(1)[row]).isEqualTo((byte) value);
        assertThat(table.shorts(2)[row]).isEqualTo((short) (value + 1));
        assertThat(table.chars(3)[row]).isEqualTo((char) ('a' + value));
        assertThat(table.ints(4)[row]).isEqualTo(value + 2);
        assertThat(table.longs(5)[row]).isEqualTo(value + 3L);
        assertThat(table.floats(6)[row]).isEqualTo(value + 4f);
        assertThat(table.doubles(7)[row]).isEqualTo(value + 5d);
        assertThat(table.references(8)[row]).isEqualTo("v" + value);
    }

    /// A descriptor with one column of each kind, in [ColumnKind] order; its reference column is a `String[]`.
    private static final class AllKindsDescriptor extends ComponentDescriptor {
        AllKindsDescriptor() {
            super(Object.class, ColumnKind.values());
        }

        @Override
        public long layoutHash() {
            return 0x5eed000000000008L;
        }

        @Override
        public Object newValue() {
            throw new UnsupportedOperationException("No values");
        }

        @Override
        public void copyIn(Object value, Table table, int column, int row) {
            throw new UnsupportedOperationException("No values");
        }

        @Override
        public void copyOut(Table table, int column, int row, Object into) {
            throw new UnsupportedOperationException("No values");
        }

        @Override
        public Store<?> newStore(StoreSupport support, int componentId) {
            throw new UnsupportedOperationException("No store");
        }

        @Override
        public Object[] newReferenceColumn(int column, int capacity) {
            return new String[capacity];
        }
    }
}
