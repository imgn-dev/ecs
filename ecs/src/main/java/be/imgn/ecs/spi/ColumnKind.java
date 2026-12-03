package be.imgn.ecs.spi;

/// The kind of a column: the element type of its array.
///
/// @since 0.1.0
public enum ColumnKind {
    /// A `boolean[]` column.
    ///
    /// @since 0.1.0
    BOOLEAN,
    /// A `byte[]` column.
    ///
    /// @since 0.1.0
    BYTE,
    /// A `short[]` column.
    ///
    /// @since 0.1.0
    SHORT,
    /// A `char[]` column.
    ///
    /// @since 0.1.0
    CHAR,
    /// An `int[]` column.
    ///
    /// @since 0.1.0
    INT,
    /// A `long[]` column.
    ///
    /// @since 0.1.0
    LONG,
    /// A `float[]` column.
    ///
    /// @since 0.1.0
    FLOAT,
    /// A `double[]` column.
    ///
    /// @since 0.1.0
    DOUBLE,
    /// A reference column: an array of the member's type (its erasure for a parameterized type), created by
    /// [ComponentDescriptor#newReferenceColumn(int, int)].
    ///
    /// @since 0.1.0
    REFERENCE
}
