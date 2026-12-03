package be.imgn.ecs.processor;

import be.imgn.gaia.processing.source.ArrayTypeName;
import be.imgn.gaia.processing.source.TypeName;

/// How generated code declares and creates the column of a stored member.
///
/// @param kind the kind of the column
/// @param element the element type of the column field in `$C$$Impl`: the member type, or its wildcard form
///     (`List<?>`) for a raw member type and for a field reached through a `VarHandle`
/// @param creation the element type of the array the runtime creates: the member type's wildcard form, which can be
///     created and cast to without a warning
/// @param view whether the column field needs the typed view helper, the only unchecked cast of generated code: for a
///     member type that is not reifiable, when generated code reads or writes it with its own type
record Column(ColumnKind kind, TypeName element, TypeName creation, boolean view) {

    /// Returns the type of the column field, an array of the element type.
    ArrayTypeName fieldType() {
        return ArrayTypeName.of(element);
    }

    /// Returns the type of the array the runtime creates.
    ArrayTypeName creationType() {
        return ArrayTypeName.of(creation);
    }
}
