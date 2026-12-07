package be.imgn.ecs.processor;

import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeMirror;

/// A stored member of a component: a column of its tables.
sealed interface Member permits FieldMember, AccessorMember {

    /// Returns the position of the member in layout order, from 0.
    int index();

    /// Returns the name of the member: the field's, or the accessors'.
    String name();

    /// Returns the type of the member as a member of the component, type variables of generic supertypes resolved.
    TypeMirror type();

    /// Returns the column of the member.
    Column column();

    /// Returns the class or interface that declares the member: the getter's, for an accessor pair.
    TypeElement declaring();

    /// Returns the element to report a problem of the member on.
    Element element();

    /// Returns the shape of the member in the layout constant: `F` for a field, `A` for an accessor pair.
    String shape();

    /// Returns whether the member holds an entity handle, marked `@EntityRef`: its column is flagged in the layout and
    /// the descriptor, and the runtime checks and remaps its handles.
    boolean entityRef();
}
