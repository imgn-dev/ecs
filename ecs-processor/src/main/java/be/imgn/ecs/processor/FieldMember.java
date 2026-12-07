package be.imgn.ecs.processor;

import be.imgn.gaia.processing.MoreElements;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.TypeMirror;

/// An instance field of a component or of one of its supertypes, copied into the instance before a system call and
/// written back after it.
///
/// @param index the position of the field in layout order
/// @param field the field
/// @param type its type as a member of the component
/// @param column its column
/// @param handle whether generated code reaches the field through a `VarHandle` rather than directly
/// @param entityRef whether the field is marked `@EntityRef`
record FieldMember(int index, VariableElement field, TypeMirror type, Column column, boolean handle, boolean entityRef)
        implements Member {

    @Override
    public String name() {
        return field.getSimpleName().toString();
    }

    @Override
    public TypeElement declaring() {
        return MoreElements.enclosingType(field).orElseThrow();
    }

    @Override
    public Element element() {
        return field;
    }

    @Override
    public String shape() {
        return "F";
    }
}
