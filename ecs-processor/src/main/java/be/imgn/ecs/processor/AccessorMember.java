package be.imgn.ecs.processor;

import be.imgn.gaia.processing.MoreElements;
import javax.lang.model.element.Element;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeMirror;

/// An abstract accessor pair of a component, `T x()` with `void x(T)`, implemented by `$C$$Impl` on its column.
///
/// @param index the position of the pair in layout order
/// @param getter the getter
/// @param setter the setter
/// @param type the type of the pair as a member of the component
/// @param column its column
/// @param handles whether the value copy calls the pair through `MethodHandle`s rather than directly
/// @param entityRef whether the getter is marked `@EntityRef`
record AccessorMember(
        int index,
        ExecutableElement getter,
        ExecutableElement setter,
        TypeMirror type,
        Column column,
        boolean handles,
        boolean entityRef)
        implements Member {

    @Override
    public String name() {
        return getter.getSimpleName().toString();
    }

    @Override
    public TypeElement declaring() {
        return MoreElements.enclosingType(getter).orElseThrow();
    }

    @Override
    public Element element() {
        return getter;
    }

    @Override
    public String shape() {
        return "A";
    }
}
