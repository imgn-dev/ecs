package be.imgn.ecs.processor;

import be.imgn.gaia.processing.AnnotatedElements;
import be.imgn.gaia.processing.AnnotationReader;
import be.imgn.gaia.processing.MoreElements;
import be.imgn.gaia.processing.MoreTypes;
import be.imgn.gaia.processing.ProcessingContext;
import be.imgn.gaia.processing.Step;
import be.imgn.gaia.processing.source.Annotation;
import be.imgn.gaia.processing.source.ClassName;
import be.imgn.gaia.processing.source.Field;
import be.imgn.gaia.processing.source.JavaFile;
import be.imgn.gaia.processing.source.Method;
import be.imgn.gaia.processing.source.Type;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import javax.lang.model.element.Element;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.ArrayType;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import org.jspecify.annotations.Nullable;

/// Checks each value annotation of the compilation, an annotation type marked `@ValueAnnotation`, used or not, and
/// generates its descriptor, `$V$$Value`, which owns the value's slot. Records the value annotations it rejects, so
/// that the host step reports nothing more on their uses.
///
/// @param context the processing context
/// @param values the value annotations of this compilation, which this step records those with errors in
record ValueStep(ProcessingContext context, ValueRegistry values) implements Step {

    private static final List<String> NOT_VALUES =
            List.of(Names.STORE, Names.RELATION_STORE, Names.QUERY, Names.WORLD, Names.COMMANDS);

    @Override
    public Set<String> annotations() {
        return Set.of(Names.VALUE_ANNOTATION);
    }

    @Override
    public Set<? extends Element> process(AnnotatedElements elements) {
        for (var element : elements.annotatedWith(Names.VALUE_ANNOTATION)) {
            var annotation = MoreElements.asType(element);
            var declaration =
                    context.annotation(annotation, Names.VALUE_ANNOTATION).orElseThrow();
            var marks = checkMarks(annotation, declaration);
            var target = checkTarget(annotation);
            var value = ValueModel.of(context, annotation);
            var type = checkType(annotation, declaration);
            if (marks && target && type && value != null) {
                context.sources().write(generate(value), annotation);
            } else {
                values.invalid(annotation);
            }
        }
        return Set.of();
    }

    // An annotation type is a value annotation or a group, phase or aspect annotation, never two of them.
    private boolean checkMarks(TypeElement annotation, AnnotationReader declaration) {
        var valid = true;
        for (var mark : List.of(Names.GROUPING_ANNOTATION, Names.PHASE_ANNOTATION, Names.ASPECT_ANNOTATION)) {
            if (MoreElements.isAnnotatedWith(annotation, mark)) {
                context.diagnostics()
                        .on(annotation)
                        .annotation(declaration.mirror())
                        .error("@" + annotation.getSimpleName() + " is marked both @ValueAnnotation and @"
                                + mark.substring(mark.lastIndexOf('.') + 1) + ": an annotation names a value, a"
                                + " group, a phase or an aspect, so keep one");
                valid = false;
            }
        }
        return valid;
    }

    // A value annotation goes on its providers, methods, and its consumers, parameters: a @Target, if any, names both.
    private boolean checkTarget(TypeElement annotation) {
        var target = annotation.getAnnotation(Target.class);
        if (target == null) {
            return true;
        }
        var types = Arrays.asList(target.value());
        if (types.contains(ElementType.METHOD) && types.contains(ElementType.PARAMETER)) {
            return true;
        }
        context.diagnostics()
                .on(annotation)
                .annotation(Target.class.getCanonicalName())
                .error("@" + annotation.getSimpleName() + " goes on the system that provides its value and on the"
                        + " parameters that consume it, and its @Target excludes "
                        + (types.contains(ElementType.METHOD)
                                ? "parameters"
                                : types.contains(ElementType.PARAMETER) ? "methods" : "methods and parameters")
                        + ": add ElementType.METHOD and ElementType.PARAMETER");
        return false;
    }

    // T is a primitive or a non-generic reference type, other than a component, Store, Query, World or Commands,
    // accessible from the annotation's package. A class that does not resolve is javac's.
    private boolean checkType(TypeElement annotation, AnnotationReader declaration) {
        if (!(declaration.raw("value").getValue() instanceof TypeMirror type) || type.getKind() == TypeKind.ERROR) {
            return false;
        }
        var problem = problem(annotation, type);
        if (problem == null) {
            return true;
        }
        context.diagnostics()
                .on(annotation)
                .annotation(declaration.mirror())
                .attribute("value")
                .error(problem);
        return false;
    }

    private @Nullable String problem(TypeElement annotation, TypeMirror type) {
        if (type.getKind() == TypeKind.VOID) {
            return "@" + annotation.getSimpleName()
                    + " has no value with void: name the type of its value, a primitive or a class";
        }
        var element = element(type);
        return element == null ? null : classProblem(annotation, element, SystemChecker.display(type));
    }

    // A class T names, or that its array type names, is not a component or an ecs type, not generic, and accessible.
    private @Nullable String classProblem(TypeElement annotation, TypeElement element, String display) {
        var name = "@" + annotation.getSimpleName();
        if (isComponent(element) || NOT_VALUES.stream().anyMatch(not -> MoreTypes.isType(element.asType(), not))) {
            return "The value of " + name + ", " + display + ", is "
                    + (isComponent(element) ? "a component" : "an ecs type")
                    + ", which systems take as a parameter of their own: name another type";
        }
        if (isGeneric(element)) {
            return "The value of " + name + ", " + display + ", is generic, and a class literal names its raw type"
                    + " only: wrap it in a non-generic class";
        }
        var packageName = MoreElements.packageOf(annotation).getQualifiedName().toString();
        if (!MoreElements.isAccessible(element, packageName)) {
            return "The value of " + name + ", " + display + ", is not accessible from " + packageName + ", where its"
                    + " descriptor is generated: make it accessible there";
        }
        return null;
    }

    // The class a reference type, or an array's element type, names; null for a primitive or an array of one.
    private static @Nullable TypeElement element(TypeMirror type) {
        var element = type;
        while (element.getKind() == TypeKind.ARRAY) {
            element = ((ArrayType) element).getComponentType();
        }
        return element.getKind() == TypeKind.DECLARED
                ? MoreElements.asType(((DeclaredType) element).asElement())
                : null;
    }

    // A class with type parameters, or an inner class of one, at any depth.
    private static boolean isGeneric(TypeElement type) {
        if (!type.getTypeParameters().isEmpty()) {
            return true;
        }
        return MoreElements.isInnerClass(type)
                && MoreElements.enclosingType(type).map(ValueStep::isGeneric).orElse(false);
    }

    private boolean isComponent(TypeElement type) {
        return MoreElements.isAnnotatedWith(type, Names.COMPONENT)
                || context.elements()
                                .getTypeElement(ClassName.of(type)
                                        .generatedName("Component")
                                        .canonicalName())
                        != null;
    }

    // The descriptor: a singleton of the engine's injector, owning the value's one slot, with its exact type.
    private JavaFile generate(ValueModel value) {
        var name = value.descriptor();
        var slot = value.slotType();
        var type = Type.newClassBuilder(name)
                .addAnnotation(Names.SINGLETON)
                .addAnnotation(Annotation.newBuilder(Names.INTO_SET)
                        .addMember("value", "$T.class", Names.VALUE_DESCRIPTOR)
                        .build())
                .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
                .superclass(Names.VALUE_DESCRIPTOR)
                .addField(Field.newBuilder(slot, "slot", Modifier.PRIVATE, Modifier.FINAL)
                        .initializer("new $T()", slot)
                        .build())
                .addMethod(Method.newConstructorBuilder()
                        .addAnnotation(Names.INJECT)
                        .addModifiers(Modifier.PUBLIC)
                        .addStatement(
                                "super($S, $T.$L, $S)",
                                value.binaryName(context.elements()),
                                Names.COLUMN_KIND,
                                value.kind().name(),
                                value.typeName(context.elements()))
                        .build())
                .addMethod(Method.newBuilder("slot")
                        .addModifiers(Modifier.PUBLIC)
                        .returns(slot)
                        .addStatement("return slot")
                        .build())
                .build();
        return JavaFile.newBuilder(name.packageName(), type).build();
    }
}
