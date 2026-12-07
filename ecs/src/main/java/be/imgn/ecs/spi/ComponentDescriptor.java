package be.imgn.ecs.spi;

import static be.imgn.gaia.core.base.Preconditions.checkArgument;
import static java.util.Objects.checkIndex;
import static java.util.Objects.requireNonNull;

import be.imgn.ecs.OnTargetDestroyed;
import be.imgn.ecs.Store;
import java.io.DataOutput;
import java.io.IOException;
import java.util.List;
import org.jspecify.annotations.Nullable;

/// The description of a component, generated as `$C$$Component` and contributed to `Set<ComponentDescriptor>`.
///
/// It gives the component's columns in layout order, its default values, the copies of a value into and out of a
/// row, and the component's store. A tag, a component storing nothing, has no column.
///
/// @since 0.1.0
public abstract class ComponentDescriptor {

    private final Class<?> type;
    private final ColumnKind[] columns;
    private final boolean[] entityRefs;
    private final int relationTarget;
    private final @Nullable OnTargetDestroyed onTargetDestroyed;

    /// Creates the descriptor of a component without [be.imgn.ecs.EntityRef] members.
    ///
    /// @param type the component type
    /// @param columns the kind of each column, in layout order
    /// @throws NullPointerException if `type`, `columns` or one of its elements is `null`
    /// @since 0.1.0
    protected ComponentDescriptor(Class<?> type, ColumnKind... columns) {
        this.type = requireNonNull(type, "type");
        this.columns = checkedColumns(columns);
        entityRefs = new boolean[this.columns.length];
        relationTarget = -1;
        onTargetDestroyed = null;
    }

    /// Creates the descriptor of a component with [be.imgn.ecs.EntityRef] members, a relationship or not.
    ///
    /// @param type the component type
    /// @param columns the kind of each column, in layout order
    /// @param entityRefs for each column, whether it is an entity reference
    /// @param relationTarget the target's column if the component is a [be.imgn.ecs.Relation], else `-1`
    /// @param onTargetDestroyed the relationship's policy, or `null` if the component is not a relationship
    /// @throws NullPointerException if `type`, `columns`, one of its elements or `entityRefs` is `null`
    /// @throws IllegalArgumentException if `entityRefs` and `columns` differ in length, if a reference column
    /// is not a `long` column, if `relationTarget` is neither `-1` nor a reference column, or if
    /// `onTargetDestroyed` is `null` for a relationship or set for a component that is not one
    /// @since 0.1.0
    protected ComponentDescriptor(
            Class<?> type,
            ColumnKind[] columns,
            boolean[] entityRefs,
            int relationTarget,
            @Nullable OnTargetDestroyed onTargetDestroyed) {
        this.type = requireNonNull(type, "type");
        this.columns = checkedColumns(columns);
        this.entityRefs = requireNonNull(entityRefs, "entityRefs").clone();
        checkArgument(
                this.entityRefs.length == this.columns.length,
                "entityRefs has %s elements for %s columns",
                this.entityRefs.length,
                this.columns.length);
        for (var column = 0; column < this.columns.length; column++) {
            checkArgument(
                    !this.entityRefs[column] || this.columns[column] == ColumnKind.LONG,
                    "Column %s is an entity reference but not a long column",
                    column);
        }
        checkArgument(
                relationTarget == -1
                        || (relationTarget >= 0
                                && relationTarget < this.columns.length
                                && this.entityRefs[relationTarget]),
                "relationTarget %s is neither -1 nor an entity reference column",
                relationTarget);
        checkArgument(
                (onTargetDestroyed == null) == (relationTarget == -1),
                "onTargetDestroyed must be set exactly for a relationship");
        this.relationTarget = relationTarget;
        this.onTargetDestroyed = onTargetDestroyed;
    }

    private static ColumnKind[] checkedColumns(ColumnKind[] columns) {
        var copy = requireNonNull(columns, "columns").clone();
        for (var column : copy) {
            requireNonNull(column, "columns contains null");
        }
        return copy;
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

    /// Tells whether a column is an entity reference, a `long` member marked [be.imgn.ecs.EntityRef].
    ///
    /// @param column the column's index in layout order
    /// @return `true` for a reference column
    /// @throws IndexOutOfBoundsException if `column` is not a column index of this component
    /// @since 0.1.0
    public final boolean entityRef(int column) {
        checkIndex(column, columns.length);
        return entityRefs[column];
    }

    /// Returns the target's column of a [be.imgn.ecs.Relation] component.
    ///
    /// @return the target's index in layout order, or `-1` if the component is not a relationship
    /// @since 0.1.0
    public final int relationTarget() {
        return relationTarget;
    }

    /// Returns what happens to a relationship's sources when their target is destroyed.
    ///
    /// @return the policy, or `null` if the component is not a relationship
    /// @since 0.1.0
    public final @Nullable OnTargetDestroyed onTargetDestroyed() {
        return onTargetDestroyed;
    }

    /// Returns the hash of the component's published layout, which engine build compares with the hash every
    /// system and observer was compiled against (see [SystemContribution#layouts()]).
    ///
    /// ecs-processor generates it: 64-bit FNV-1a over the UTF-8 bytes of `relation\n` or `component\n`
    /// followed by the descriptor's `LAYOUT` constant, one line per column in layout order (shape, member
    /// name, kind, `ref` flag and type). Descriptors generated before layout hashes existed have no hash.
    ///
    /// @return the layout hash
    /// @throws UnsupportedOperationException if the descriptor has no hash
    /// @since 0.1.0
    public long layoutHash() {
        throw new UnsupportedOperationException(
                "Component " + type.getName() + " has no layout hash: recompile it with ecs-processor");
    }

    /// Tells whether the component is written to snapshots: `false` under `@Component(serialized = false)`.
    ///
    /// The default, kept by descriptors generated before serialization existed, is `false`.
    ///
    /// @return `true` if snapshots carry the component
    /// @since 0.1.0
    public boolean serialized() {
        return false;
    }

    /// Returns the component's serialized columns in layout order: every column except `transient` fields.
    ///
    /// The default is an empty list.
    ///
    /// @return the serialized columns, an immutable list built once
    /// @since 0.1.0
    public List<SerializedField> serializedFields() {
        return List.of();
    }

    /// Returns the constants of an enum column's type in ordinal order; called at setup only.
    ///
    /// @param column the column's index in layout order
    /// @return the enum's `values()`
    /// @throws IllegalArgumentException if the column is not an enum column; always, by default
    /// @since 0.1.0
    public Enum<?>[] enumConstants(int column) {
        throw new IllegalArgumentException("Not an enum column: " + column);
    }

    /// Writes the serialized columns of a range of rows, column by column in layout order.
    ///
    /// @param out the stream
    /// @param table the table holding the rows
    /// @param first the component's first column in that table
    /// @param from the first row
    /// @param to the row past the last one
    /// @throws IOException if the stream fails
    /// @throws UnsupportedOperationException always, by default
    /// @since 0.1.0
    public void writeColumns(DataOutput out, Table table, int first, int from, int to) throws IOException {
        throw new UnsupportedOperationException(
                type.getName() + " has no snapshot codec: compile it with ecs-processor");
    }

    /// Reads the serialized columns of a range of rows written with the same layout, column by column in layout
    /// order; the other columns are the caller's.
    ///
    /// @param in the input of the load
    /// @param table the table holding the rows
    /// @param first the component's first column in that table
    /// @param from the first row
    /// @param to the row past the last one
    /// @throws IOException if the stream fails, or if a value cannot be read
    /// @throws UnsupportedOperationException always, by default
    /// @since 0.1.0
    public void readColumns(SnapshotInput in, Table table, int first, int from, int to) throws IOException {
        throw new UnsupportedOperationException(
                type.getName() + " has no snapshot codec: compile it with ecs-processor");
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
