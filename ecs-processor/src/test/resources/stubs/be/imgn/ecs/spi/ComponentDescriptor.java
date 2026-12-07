package be.imgn.ecs.spi;

import be.imgn.ecs.Store;
import java.io.DataOutput;
import java.io.IOException;
import java.util.List;

public abstract class ComponentDescriptor {
    private final Class<?> type;
    private final ColumnKind[] columns;

    protected ComponentDescriptor(Class<?> type, ColumnKind... columns) {
        this.type = type;
        this.columns = columns.clone();
    }

    protected ComponentDescriptor(
            Class<?> type,
            ColumnKind[] columns,
            boolean[] entityRefs,
            int relationTarget,
            be.imgn.ecs.OnTargetDestroyed onTargetDestroyed) {
        this(type, columns);
    }

    public final Class<?> type() {
        return type;
    }

    public final int columnCount() {
        return columns.length;
    }

    public final ColumnKind kind(int column) {
        return columns[column];
    }

    public abstract Object newValue();

    public abstract void copyIn(Object value, Table table, int column, int row);

    public abstract void copyOut(Table table, int column, int row, Object into);

    public abstract Object[] newReferenceColumn(int column, int capacity);

    public abstract Store<?> newStore(StoreSupport support, int componentId);

    public long layoutHash() {
        throw new UnsupportedOperationException();
    }

    public boolean serialized() {
        return false;
    }

    public List<SerializedField> serializedFields() {
        return List.of();
    }

    public Enum<?>[] enumConstants(int column) {
        throw new IllegalArgumentException("Not an enum column: " + column);
    }

    public void writeColumns(DataOutput out, Table table, int first, int from, int to) throws IOException {
        throw new UnsupportedOperationException();
    }

    public void readColumns(SnapshotInput in, Table table, int first, int from, int to) throws IOException {
        throw new UnsupportedOperationException();
    }
}
