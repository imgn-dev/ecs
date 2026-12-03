package be.imgn.ecs.processor;

import be.imgn.gaia.processing.source.ArrayTypeName;
import be.imgn.gaia.processing.source.ClassName;
import be.imgn.gaia.processing.source.CodeBlock;
import be.imgn.gaia.processing.source.ParameterizedTypeName;
import be.imgn.gaia.processing.source.PrimitiveTypeName;
import be.imgn.gaia.processing.source.TypeName;
import be.imgn.gaia.processing.source.WildcardTypeName;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.ArrayType;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.type.WildcardType;
import javax.lang.model.util.Types;
import org.jspecify.annotations.Nullable;

/// Names and forms of member types in generated code: without type annotations, which have no place in casts, array
/// creations or the layout constant.
final class TypeNames {

    private TypeNames() {}

    /// Returns the name of a type, without its type annotations at any depth.
    static TypeName name(TypeMirror type) {
        return switch (type.getKind()) {
            case BOOLEAN -> PrimitiveTypeName.BOOLEAN;
            case BYTE -> PrimitiveTypeName.BYTE;
            case SHORT -> PrimitiveTypeName.SHORT;
            case CHAR -> PrimitiveTypeName.CHAR;
            case INT -> PrimitiveTypeName.INT;
            case LONG -> PrimitiveTypeName.LONG;
            case FLOAT -> PrimitiveTypeName.FLOAT;
            case DOUBLE -> PrimitiveTypeName.DOUBLE;
            case ARRAY -> ArrayTypeName.of(name(((ArrayType) type).getComponentType()));
            case DECLARED -> declaredName((DeclaredType) type);
            case WILDCARD -> wildcardName((WildcardType) type);
            default -> TypeName.of(type).withoutAnnotations();
        };
    }

    private static TypeName declaredName(DeclaredType type) {
        var raw = ClassName.of((TypeElement) type.asElement());
        var arguments = type.getTypeArguments().stream().map(TypeNames::name).toList();
        var enclosing = type.getEnclosingType();
        if (enclosing.getKind() == TypeKind.DECLARED
                && !((DeclaredType) enclosing).getTypeArguments().isEmpty()) {
            return new ParameterizedTypeName(name(enclosing), raw, arguments, List.of());
        }
        return arguments.isEmpty() ? raw : ParameterizedTypeName.of(raw, arguments);
    }

    private static TypeName wildcardName(WildcardType type) {
        var upper = type.getExtendsBound();
        if (upper != null) {
            return WildcardTypeName.subtypeOf(name(upper));
        }
        var lower = type.getSuperBound();
        return lower == null ? WildcardTypeName.unbounded() : WildcardTypeName.supertypeOf(name(lower));
    }

    /// Returns the erasure of a type with each generic class given unbounded wildcards: `List<?>` for `List<Item>` or
    /// the raw `List`, `List<?>[]` for `List<Item>[]`. Arrays of that type can be created, and it takes raw values
    /// with no warning.
    static TypeName wildcardForm(TypeMirror type, Types types) {
        var erased = types.erasure(type);
        if (erased.getKind() == TypeKind.ARRAY) {
            return ArrayTypeName.of(wildcardForm(((ArrayType) erased).getComponentType(), types));
        }
        if (erased.getKind() != TypeKind.DECLARED) {
            return name(erased);
        }
        var element = (TypeElement) ((DeclaredType) erased).asElement();
        var raw = ClassName.of(element);
        int parameters = element.getTypeParameters().size();
        if (parameters == 0) {
            return raw;
        }
        return ParameterizedTypeName.of(raw, Collections.nCopies(parameters, WildcardTypeName.unbounded()));
    }

    /// Returns the erasure of a type as written in a class literal: `List` for `List<Item>`.
    static TypeName rawForm(TypeMirror type, Types types) {
        return name(types.erasure(type));
    }

    /// Returns whether a type is reifiable (JLS 4.7): its arrays can be created and cast to without a warning.
    static boolean isReifiable(TypeMirror type) {
        return switch (type.getKind()) {
            case ARRAY -> isReifiable(((ArrayType) type).getComponentType());
            case DECLARED -> {
                var declared = (DeclaredType) type;
                var enclosing = declared.getEnclosingType();
                yield declared.getTypeArguments().stream().allMatch(TypeNames::isUnboundedWildcard)
                        && (enclosing.getKind() != TypeKind.DECLARED || isReifiable(enclosing));
            }
            case TYPEVAR, WILDCARD, INTERSECTION, UNION -> false;
            default -> true;
        };
    }

    private static boolean isUnboundedWildcard(TypeMirror type) {
        return type.getKind() == TypeKind.WILDCARD
                && ((WildcardType) type).getExtendsBound() == null
                && ((WildcardType) type).getSuperBound() == null;
    }

    /// Returns whether a type contains a type variable, at any depth.
    static boolean containsTypeVariable(TypeMirror type) {
        return switch (type.getKind()) {
            case TYPEVAR -> true;
            case ARRAY -> containsTypeVariable(((ArrayType) type).getComponentType());
            case DECLARED -> {
                var declared = (DeclaredType) type;
                yield declared.getTypeArguments().stream().anyMatch(TypeNames::containsTypeVariable)
                        || containsTypeVariable(declared.getEnclosingType());
            }
            case WILDCARD -> {
                var wildcard = (WildcardType) type;
                yield isTypeVariableIn(wildcard.getExtendsBound()) || isTypeVariableIn(wildcard.getSuperBound());
            }
            default -> false;
        };
    }

    private static boolean isTypeVariableIn(@Nullable TypeMirror type) {
        return type != null && containsTypeVariable(type);
    }

    /// Calls an action with each class or interface a type names: itself, its type arguments, wildcard bounds, array
    /// components and enclosing types.
    static void forEachDeclared(TypeMirror type, Consumer<TypeElement> action) {
        switch (type.getKind()) {
            case ARRAY -> forEachDeclared(((ArrayType) type).getComponentType(), action);
            case DECLARED -> {
                var declared = (DeclaredType) type;
                action.accept((TypeElement) declared.asElement());
                declared.getTypeArguments().forEach(argument -> forEachDeclared(argument, action));
                forEachDeclared(declared.getEnclosingType(), action);
            }
            case WILDCARD -> {
                var wildcard = (WildcardType) type;
                if (wildcard.getExtendsBound() != null) {
                    forEachDeclared(wildcard.getExtendsBound(), action);
                }
                if (wildcard.getSuperBound() != null) {
                    forEachDeclared(wildcard.getSuperBound(), action);
                }
            }
            default -> {
                // Primitives, type variables (an error reported elsewhere) and no type name no class.
            }
        }
    }

    /// Returns a type as the layout constant prints it: canonical names, type arguments, wildcards and arrays, without
    /// annotations, such as `java.util.List<? extends com.example.Item>[]`.
    static String layoutName(TypeMirror type) {
        return switch (type.getKind()) {
            case ARRAY -> layoutName(((ArrayType) type).getComponentType()) + "[]";
            case DECLARED -> declaredLayoutName((DeclaredType) type);
            case WILDCARD -> wildcardLayoutName((WildcardType) type);
            default -> name(type).toString();
        };
    }

    private static String declaredLayoutName(DeclaredType type) {
        var element = (TypeElement) type.asElement();
        var enclosing = type.getEnclosingType();
        var name = enclosing.getKind() == TypeKind.DECLARED
                        && !((DeclaredType) enclosing).getTypeArguments().isEmpty()
                ? layoutName(enclosing) + "." + element.getSimpleName()
                : element.getQualifiedName().toString();
        if (type.getTypeArguments().isEmpty()) {
            return name;
        }
        return type.getTypeArguments().stream()
                .map(TypeNames::layoutName)
                .collect(Collectors.joining(", ", name + "<", ">"));
    }

    private static String wildcardLayoutName(WildcardType type) {
        var upper = type.getExtendsBound();
        if (upper != null) {
            return "? extends " + layoutName(upper);
        }
        var lower = type.getSuperBound();
        return lower == null ? "?" : "? super " + layoutName(lower);
    }

    /// Returns an array creation of a given length: `new List<?>[length][]` for the array type `List<?>[][]`.
    static CodeBlock newArray(TypeName arrayType, String length) {
        var element = ((ArrayTypeName) arrayType).componentType();
        int dimensions = 0;
        while (element instanceof ArrayTypeName array) {
            element = array.componentType();
            dimensions++;
        }
        return CodeBlock.of("new $T[$L]" + "[]".repeat(dimensions), element, length);
    }
}
