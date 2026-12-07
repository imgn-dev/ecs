package be.imgn.ecs.spi;

/// The kind of a serialized column of a component: what a snapshot stores for it.
///
/// @since 0.1.0
public enum FieldKind {
    /// A `boolean` member.
    ///
    /// @since 0.1.0
    BOOLEAN,
    /// A `byte` member.
    ///
    /// @since 0.1.0
    BYTE,
    /// A `short` member.
    ///
    /// @since 0.1.0
    SHORT,
    /// A `char` member.
    ///
    /// @since 0.1.0
    CHAR,
    /// An `int` member.
    ///
    /// @since 0.1.0
    INT,
    /// A `long` member that is not an entity reference.
    ///
    /// @since 0.1.0
    LONG,
    /// A `float` member.
    ///
    /// @since 0.1.0
    FLOAT,
    /// A `double` member.
    ///
    /// @since 0.1.0
    DOUBLE,
    /// A `String` member, stored as its UTF-16 code units.
    ///
    /// @since 0.1.0
    STRING,
    /// An enum member, stored as the index of its constant's name in the snapshot's catalogue.
    ///
    /// @since 0.1.0
    ENUM,
    /// A `long` member marked [be.imgn.ecs.EntityRef], remapped when loaded into a world that is not empty.
    ///
    /// @since 0.1.0
    ENTITY_REF;

    /// Returns the kind of the table column a member of this kind is stored in.
    ///
    /// @return the column kind
    /// @since 0.1.0
    public ColumnKind columnKind() {
        return switch (this) {
            case BOOLEAN -> ColumnKind.BOOLEAN;
            case BYTE -> ColumnKind.BYTE;
            case SHORT -> ColumnKind.SHORT;
            case CHAR -> ColumnKind.CHAR;
            case INT -> ColumnKind.INT;
            case LONG, ENTITY_REF -> ColumnKind.LONG;
            case FLOAT -> ColumnKind.FLOAT;
            case DOUBLE -> ColumnKind.DOUBLE;
            case STRING, ENUM -> ColumnKind.REFERENCE;
        };
    }
}
