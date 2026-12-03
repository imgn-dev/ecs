package be.imgn.ecs.spi;

public abstract class ComponentDescriptor {
    private final Class<?> type;
    private final ColumnKind[] columns;

    protected ComponentDescriptor(Class<?> type, ColumnKind... columns) {
        this.type = type;
        this.columns = columns.clone();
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

    public abstract Object[] newReferenceColumn(int column, int capacity);
}
