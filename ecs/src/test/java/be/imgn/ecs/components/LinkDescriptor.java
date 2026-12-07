package be.imgn.ecs.components;

import be.imgn.ecs.OnTargetDestroyed;
import be.imgn.ecs.Store;
import be.imgn.ecs.spi.ColumnKind;
import be.imgn.ecs.spi.ComponentDescriptor;
import be.imgn.ecs.spi.StoreSupport;
import be.imgn.ecs.spi.Table;
import java.util.function.Supplier;

/// The descriptor of a test relationship, hand-written in the generated shape: columns `target` (`long`, the
/// target) and `weight` (`float`).
public final class LinkDescriptor<L extends Link> extends ComponentDescriptor {

    private final Class<L> type;
    private final Supplier<L> factory;

    public LinkDescriptor(Class<L> type, OnTargetDestroyed policy, Supplier<L> factory) {
        super(type, new ColumnKind[] {ColumnKind.LONG, ColumnKind.FLOAT}, new boolean[] {true, false}, 0, policy);
        this.type = type;
        this.factory = factory;
    }

    @Override
    public long layoutHash() {
        return 0x5eed000000000004L;
    }

    public static LinkDescriptor<Leash> leash() {
        return new LinkDescriptor<>(Leash.class, OnTargetDestroyed.REMOVE, Leash::new);
    }

    public static LinkDescriptor<Bond> bond() {
        return new LinkDescriptor<>(Bond.class, OnTargetDestroyed.DESTROY_SOURCE, Bond::new);
    }

    public static LinkDescriptor<Grudge> grudge() {
        return new LinkDescriptor<>(Grudge.class, OnTargetDestroyed.NONE, Grudge::new);
    }

    @Override
    public Object newValue() {
        return factory.get();
    }

    @Override
    public void copyIn(Object value, Table table, int column, int row) {
        var link = type.cast(value);
        table.longs(column)[row] = link.target;
        table.floats(column + 1)[row] = link.weight;
    }

    @Override
    public void copyOut(Table table, int column, int row, Object into) {
        var link = type.cast(into);
        link.target = table.longs(column)[row];
        link.weight = table.floats(column + 1)[row];
    }

    /// Copies every member but the target, as a generated `$copyInBack` does.
    void copyInBack(L value, Table table, int column, int row) {
        table.floats(column + 1)[row] = value.weight;
    }

    @Override
    public Store<?> newStore(StoreSupport support, int componentId) {
        return new LinkStore<>(support, componentId, false, null, this);
    }

    @Override
    public Object[] newReferenceColumn(int column, int capacity) {
        throw new IllegalArgumentException("Not a reference column: " + column);
    }
}
