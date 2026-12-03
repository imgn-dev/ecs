package be.imgn.ecs.processor;

import javax.lang.model.type.TypeMirror;

/// The kind of a column, named as the runtime's `be.imgn.ecs.spi.ColumnKind` constants, with the `Table` method that
/// returns such a column.
enum ColumnKind {
    BOOLEAN("booleans"),
    BYTE("bytes"),
    SHORT("shorts"),
    CHAR("chars"),
    INT("ints"),
    LONG("longs"),
    FLOAT("floats"),
    DOUBLE("doubles"),
    REFERENCE("references");

    private final String accessor;

    ColumnKind(String accessor) {
        this.accessor = accessor;
    }

    /// Returns the kind of the column of a member type: its primitive kind, or `REFERENCE`.
    static ColumnKind of(TypeMirror type) {
        return switch (type.getKind()) {
            case BOOLEAN -> BOOLEAN;
            case BYTE -> BYTE;
            case SHORT -> SHORT;
            case CHAR -> CHAR;
            case INT -> INT;
            case LONG -> LONG;
            case FLOAT -> FLOAT;
            case DOUBLE -> DOUBLE;
            default -> REFERENCE;
        };
    }

    /// Returns the name of the `Table` method returning a column of this kind, such as `floats`.
    String accessor() {
        return accessor;
    }
}
