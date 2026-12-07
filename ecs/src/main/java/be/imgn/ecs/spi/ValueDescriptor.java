package be.imgn.ecs.spi;

import static java.util.Objects.requireNonNull;

/// The descriptor of a provided value, generated as `$Value$$Value` beside every annotation type marked
/// `@ValueAnnotation` and contributed to `Set<ValueDescriptor>`.
///
/// Its generated subclass is a singleton of the engine's injector and owns the value's slot as a final field of its
/// exact type, so each engine holds one slot per value. The engine reads the value's name, kind and type once, when
/// it is built, and compares them with the value uses its systems were compiled against.
///
/// @since 0.1.0
public abstract class ValueDescriptor {

    private final String value;
    private final ColumnKind kind;
    private final String type;

    /// Creates a value descriptor.
    ///
    /// @param value the value annotation's binary name
    /// @param kind the value's kind: a primitive kind, or [ColumnKind#REFERENCE] for any reference or array type
    /// @param type the value type's name: a binary name, a primitive's name (`float`), or an array's component name
    /// followed by `[]` per dimension (`int[]`, `com.example.Camera[]`)
    /// @throws NullPointerException if an argument is `null`
    /// @since 0.1.0
    protected ValueDescriptor(String value, ColumnKind kind, String type) {
        this.value = requireNonNull(value, "value");
        this.kind = requireNonNull(kind, "kind");
        this.type = requireNonNull(type, "type");
    }

    /// Returns the value annotation's binary name.
    ///
    /// @return the value's binary name
    /// @since 0.1.0
    public final String value() {
        return value;
    }

    /// Returns the value's kind.
    ///
    /// @return a primitive kind, or [ColumnKind#REFERENCE]
    /// @since 0.1.0
    public final ColumnKind kind() {
        return kind;
    }

    /// Returns the value type's name, in the form [#ValueDescriptor(String, ColumnKind, String)] documents.
    ///
    /// @return the type's name
    /// @since 0.1.0
    public final String type() {
        return type;
    }

    @Override
    public String toString() {
        return "ValueDescriptor[" + value + ", " + kind + " " + type + "]";
    }
}
