package be.imgn.ecs.spi;

import org.jspecify.annotations.Nullable;

/// The column arrays of a table at one point in time, immutable: the table builds a new holder whenever it replaces
/// its arrays (growth, trimming, a component it starts tracking), so a holder identifies a table and the arrays it
/// has now. Besides the field columns it holds the stamp columns of the tracked components.
///
/// Code reading a table through a cursor caches the arrays of the holder it last read with, and compares holders by
/// identity to know when to fetch them again.
///
/// @since 0.1.0
public final class Columns {

    private final Object[] arrays;
    // Indexed by component id: the stamp columns of tracked components, null elsewhere, and null as a whole while
    // the table tracks nothing. A tag has no changed column.
    private final int @Nullable [] @Nullable [] changed;
    private final int @Nullable [] @Nullable [] added;

    Columns(Object[] arrays, int @Nullable [] @Nullable [] changed, int @Nullable [] @Nullable [] added) {
        this.arrays = arrays;
        this.changed = changed;
        this.added = added;
    }

    // The arrays themselves, for the table's row copies; never modified.
    Object[] arrays() {
        return arrays;
    }

    int @Nullable [] @Nullable [] changed() {
        return changed;
    }

    int @Nullable [] @Nullable [] added() {
        return added;
    }

    /// Returns a `boolean` column.
    ///
    /// @param column the column's index
    /// @return the column's array
    /// @throws ClassCastException if the column is not a `boolean` column
    /// @since 0.1.0
    public boolean[] booleans(int column) {
        return (boolean[]) arrays[column];
    }

    /// Returns a `byte` column.
    ///
    /// @param column the column's index
    /// @return the column's array
    /// @throws ClassCastException if the column is not a `byte` column
    /// @since 0.1.0
    public byte[] bytes(int column) {
        return (byte[]) arrays[column];
    }

    /// Returns a `short` column.
    ///
    /// @param column the column's index
    /// @return the column's array
    /// @throws ClassCastException if the column is not a `short` column
    /// @since 0.1.0
    public short[] shorts(int column) {
        return (short[]) arrays[column];
    }

    /// Returns a `char` column.
    ///
    /// @param column the column's index
    /// @return the column's array
    /// @throws ClassCastException if the column is not a `char` column
    /// @since 0.1.0
    public char[] chars(int column) {
        return (char[]) arrays[column];
    }

    /// Returns an `int` column.
    ///
    /// @param column the column's index
    /// @return the column's array
    /// @throws ClassCastException if the column is not an `int` column
    /// @since 0.1.0
    public int[] ints(int column) {
        return (int[]) arrays[column];
    }

    /// Returns a `long` column.
    ///
    /// @param column the column's index
    /// @return the column's array
    /// @throws ClassCastException if the column is not a `long` column
    /// @since 0.1.0
    public long[] longs(int column) {
        return (long[]) arrays[column];
    }

    /// Returns a `float` column.
    ///
    /// @param column the column's index
    /// @return the column's array
    /// @throws ClassCastException if the column is not a `float` column
    /// @since 0.1.0
    public float[] floats(int column) {
        return (float[]) arrays[column];
    }

    /// Returns a `double` column.
    ///
    /// @param column the column's index
    /// @return the column's array
    /// @throws ClassCastException if the column is not a `double` column
    /// @since 0.1.0
    public double[] doubles(int column) {
        return (double[]) arrays[column];
    }

    /// Returns a reference column, whose runtime type is the member's array type (`String[]`, `List<?>[]`), so
    /// generated code casts it to that type.
    ///
    /// @param column the column's index
    /// @return the column's array
    /// @throws ClassCastException if the column is a primitive column
    /// @since 0.1.0
    public Object[] references(int column) {
        return (Object[]) arrays[column];
    }
}
