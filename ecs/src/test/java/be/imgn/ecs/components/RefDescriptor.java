package be.imgn.ecs.components;

import be.imgn.ecs.Store;
import be.imgn.ecs.spi.ColumnKind;
import be.imgn.ecs.spi.ComponentDescriptor;
import be.imgn.ecs.spi.StoreSupport;
import be.imgn.ecs.spi.Table;

/// `Ref`'s descriptor, hand-written in the generated shape: columns `owner` (`long`, a reference) and `tag` (`int`).
public final class RefDescriptor extends ComponentDescriptor {

    public RefDescriptor() {
        super(Ref.class, new ColumnKind[] {ColumnKind.LONG, ColumnKind.INT}, new boolean[] {true, false}, -1, null);
    }

    @Override
    public long layoutHash() {
        return 0x5eed000000000005L;
    }

    @Override
    public Object newValue() {
        return new Ref();
    }

    @Override
    public void copyIn(Object value, Table table, int column, int row) {
        var ref = (Ref) value;
        table.longs(column)[row] = ref.owner;
        table.ints(column + 1)[row] = ref.tag;
    }

    @Override
    public void copyOut(Table table, int column, int row, Object into) {
        var ref = (Ref) into;
        ref.owner = table.longs(column)[row];
        ref.tag = table.ints(column + 1)[row];
    }

    @Override
    public Store<?> newStore(StoreSupport support, int componentId) {
        throw new UnsupportedOperationException("The tests use no store of Ref");
    }

    @Override
    public Object[] newReferenceColumn(int column, int capacity) {
        throw new IllegalArgumentException("Not a reference column: " + column);
    }
}
