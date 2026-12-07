package be.imgn.ecs.processor;

import be.imgn.gaia.processing.MoreElements;
import be.imgn.gaia.processing.ProcessingContext;
import be.imgn.gaia.processing.source.ClassName;
import be.imgn.gaia.processing.source.ParameterizedTypeName;
import be.imgn.gaia.processing.source.TypeName;
import java.util.Locale;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.ArrayType;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.Elements;
import org.jspecify.annotations.Nullable;

/// A value annotation, an annotation type marked `@ValueAnnotation(T.class)`, with its type `T`.
///
/// @param annotation the annotation type
/// @param type its type `T`, a primitive or a non-generic reference type
record ValueModel(TypeElement annotation, TypeMirror type) {

    /// Returns whether a type is a value annotation.
    static boolean isValueAnnotation(TypeElement type) {
        return MoreElements.isAnnotatedWith(type, Names.VALUE_ANNOTATION);
    }

    /// Returns the value annotation a type marks, or `null` if its `T` does not resolve, which javac reports, or is
    /// `void`, which the value step reports.
    static @Nullable ValueModel of(ProcessingContext context, TypeElement annotation) {
        var reader = context.annotation(annotation, Names.VALUE_ANNOTATION).orElseThrow();
        if (!(reader.raw("value").getValue() instanceof TypeMirror type)
                || type.getKind() == TypeKind.ERROR
                || type.getKind() == TypeKind.VOID) {
            return null;
        }
        return new ValueModel(annotation, type);
    }

    /// Returns the name of the descriptor generated beside a value annotation, `$V$$Value`.
    static ClassName descriptor(TypeElement annotation) {
        return ClassName.of(annotation).generatedName("Value");
    }

    /// Returns the name of this value's descriptor.
    ClassName descriptor() {
        return descriptor(annotation);
    }

    /// Returns the value's binary name, its annotation's.
    String binaryName(Elements elements) {
        return elements.getBinaryName(annotation).toString();
    }

    /// Returns the value as written on a system, `@RenderAlpha`.
    String display() {
        return "@" + annotation.getSimpleName();
    }

    /// Returns the kind of the value, as the runtime's `ColumnKind`: its primitive kind, or `REFERENCE`.
    ColumnKind kind() {
        return ColumnKind.of(type);
    }

    /// Returns the name of the type as the runtime compares it: a primitive's name, a binary name, or an array's
    /// component name followed by `[]` per dimension.
    String typeName(Elements elements) {
        return typeName(elements, type);
    }

    private static String typeName(Elements elements, TypeMirror type) {
        return switch (type.getKind()) {
            case ARRAY -> typeName(elements, ((ArrayType) type).getComponentType()) + "[]";
            case DECLARED ->
                elements.getBinaryName(MoreElements.asType(((DeclaredType) type).asElement()))
                        .toString();
            default -> type.getKind().name().toLowerCase(Locale.ROOT);
        };
    }

    /// Returns the type of the value's slot: the primitive slot of its kind, such as `FloatValue`, or
    /// `ObjectValue<T>`.
    TypeName slotType() {
        if (type.getKind().isPrimitive()) {
            var kind = type.getKind().name();
            return ClassName.of(
                    "be.imgn.ecs.spi", kind.charAt(0) + kind.substring(1).toLowerCase(Locale.ROOT) + "Value");
        }
        return ParameterizedTypeName.of(Names.OBJECT_VALUE, TypeNames.name(type));
    }
}
