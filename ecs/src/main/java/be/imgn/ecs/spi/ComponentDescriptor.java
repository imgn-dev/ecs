package be.imgn.ecs.spi;

import static java.util.Objects.checkIndex;
import static java.util.Objects.requireNonNull;

import be.imgn.ecs.Store;

/// The description of a component, generated as `$C$$Component` and contributed to `Set<ComponentDescriptor>`.
///
/// It gives the component's columns in layout order, its default values, the copies of a value into and out of a
/// row, and the component's store. A tag, a component storing nothing, has no column.
///
/// @since 0.1.0
public abstract class ComponentDescriptor {

    private final Class<?> type;
    private final ColumnKind[] columns;

    /// Creates a descriptor.
    ///
    /// @param type the component type
    /// @param columns the kind of each column, in layout order
    /// @throws NullPointerException if `type`, `columns` or one of its elements is `null`
    /// @since 0.1.0
    protected ComponentDescriptor(Class<?> type, ColumnKind... columns) {
        this.type = requireNonNull(type, "type");
        this.columns = columns.clone();
        for (var column : this.columns) {
            requireNonNull(column, "columns contains null");
        }
    }

    /// Returns the component type.
    ///
    /// @return the component type
    /// @since 0.1.0
    public final Class<?> type() {
        return type;
    }

    /// Returns the number of columns of the component.
    ///
    /// @return the number of columns, one per stored member
    /// @since 0.1.0
    public final int columnCount() {
        return columns.length;
    }

    /// Returns the kind of a column.
    ///
    /// @param column the column's index in layout order
    /// @return the column's kind
    /// @throws IndexOutOfBoundsException if `column` is not a column index of this component
    /// @since 0.1.0
    public final ColumnKind kind(int column) {
        checkIndex(column, columns.length);
        return columns[column];
    }

    /// Returns a new detached value of the component (its generated implementation on storage of its own), holding
    /// the default values.
    ///
    /// The world calls it once when it is built, for the component's default instance, then for each
    /// `World.newValue` call.
    ///
    /// @return a new value holding the defaults
    /// @since 0.1.0
    public abstract Object newValue();

    /// Copies a value's stored members into a row, reading the value through the component's own members.
    ///
    /// @param value an instance of the component type
    /// @param table the table holding the row
    /// @param column the component's first column in that table
    /// @param row the row
    /// @throws ClassCastException if `value` is not an instance of the component type
    /// @since 0.1.0
    public abstract void copyIn(Object value, Table table, int column, int row);

    /// Copies a row into a value's stored members, writing the value through the component's own members.
    ///
    /// @param table the table holding the row
    /// @param column the component's first column in that table
    /// @param row the row
    /// @param into an instance of the component type
    /// @throws ClassCastException if `into` is not an instance of the component type
    /// @since 0.1.0
    public abstract void copyOut(Table table, int column, int row, Object into);

    /// Creates the component's store for `World.store`, which belongs to no system.
    ///
    /// @param support the world's store support
    /// @param componentId the component's id in that world
    /// @return a new writable `$C$$Store` without owner
    /// @since 0.1.0
    public abstract Store<?> newStore(StoreSupport support, int componentId);

    /// Creates a reference column: an array of the member's type, or of its erasure for a parameterized type.
    ///
    /// @param column the column's index in layout order
    /// @param capacity the array's length
    /// @return a new array of that type and length
    /// @throws IllegalArgumentException if the column is not a reference column
    /// @since 0.1.0
    public abstract Object[] newReferenceColumn(int column, int capacity);
}
