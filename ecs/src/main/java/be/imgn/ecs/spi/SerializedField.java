package be.imgn.ecs.spi;

import static be.imgn.gaia.core.base.Preconditions.checkArgument;
import static java.util.Objects.requireNonNull;

import org.jspecify.annotations.Nullable;

/// A serialized column of a component, as its descriptor lists it in [ComponentDescriptor#serializedFields()] and a
/// snapshot's catalogue records it.
///
/// @param name the field's name, or the accessor pair's
/// @param kind what the column stores
/// @param column the column's index among the component's columns in layout order, `transient` ones counted
/// @param enumType the enum's binary name for an [FieldKind#ENUM] column, else `null`
/// @since 0.1.0
public record SerializedField(
        String name, FieldKind kind, int column, @Nullable String enumType) {

    /// Creates a serialized column.
    ///
    /// @throws NullPointerException if `name` or `kind` is `null`
    /// @throws IllegalArgumentException if `column` is negative, or if `enumType` is `null` for an enum column
    /// or set for another kind
    /// @since 0.1.0
    public SerializedField {
        requireNonNull(name, "name");
        requireNonNull(kind, "kind");
        checkArgument(column >= 0, "column must not be negative");
        checkArgument(
                (enumType != null) == (kind == FieldKind.ENUM), "enumType must be set exactly for an enum column");
    }
}
