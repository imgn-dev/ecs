package be.imgn.ecs.processor;

import be.imgn.gaia.processing.AnnotationReader;
import be.imgn.gaia.processing.MoreElements;
import be.imgn.gaia.processing.ProcessingContext;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import org.jspecify.annotations.Nullable;

/// Reads the aspect annotations of an element, `@With`, `@Without`, `@WithAny`, the change filters `@Changed` and
/// `@Added`, and the reusable aspects (annotations meta-annotated `@AspectAnnotation`, from source or from a class
/// file), reporting each problem of their contents on the annotation.
final class AspectReader {

    private final ProcessingContext context;

    AspectReader(ProcessingContext context) {
        this.context = context;
    }

    /// Returns the aspect annotations written on an element: `@With`, `@Without`, `@WithAny`, `@Changed` and `@Added`
    /// first, then the reusable aspects.
    List<AnnotationMirror> annotations(Element element) {
        var annotations = new ArrayList<AnnotationMirror>();
        for (var kind : Kind.values()) {
            context.annotations(element, kind.annotation).forEach(reader -> annotations.add(reader.mirror()));
        }
        context.annotationsAnnotatedWith(element, Names.ASPECT_ANNOTATION)
                .forEach(reader -> annotations.add(reader.mirror()));
        return annotations;
    }

    /// Returns the reusable aspects written on an element whose `@AspectAnnotation` names a class that does not
    /// resolve: one missing from the class path, or one another processor generates in a later round. Javac reports
    /// none of them: those values belong to the annotation type's declaration, not to the element.
    List<AnnotationMirror> unresolved(Element element) {
        var unresolved = new ArrayList<AnnotationMirror>();
        for (var reader : context.annotationsAnnotatedWith(element, Names.ASPECT_ANNOTATION)) {
            var type = MoreElements.asType(reader.mirror().getAnnotationType().asElement());
            var declaration = context.annotations(type, Names.ASPECT_ANNOTATION).getFirst();
            if (types(declaration, "with") == null
                    || types(declaration, "without") == null
                    || types(declaration, "withAny") == null) {
                unresolved.add(reader.mirror());
            }
        }
        return unresolved;
    }

    /// Reports a reusable aspect whose `@AspectAnnotation` still names a class that does not resolve once every round
    /// is over.
    void reportUnresolved(Element element, AnnotationMirror annotation) {
        report(
                element,
                annotation,
                "@" + annotation.getAnnotationType().asElement().getSimpleName()
                        + " names a class that cannot be resolved in its @AspectAnnotation: put it on the class path");
    }

    /// Reads the aspect annotations of an element, and returns the components they name, or `null` after reporting
    /// their problems: an empty array, a reusable aspect naming no component, or a class that is not a component.
    @Nullable
    Sources read(Element element) {
        var sources = new Sources(
                new LinkedHashMap<>(),
                new LinkedHashMap<>(),
                new LinkedHashMap<>(),
                new LinkedHashMap<>(),
                new LinkedHashMap<>());
        var valid = true;
        for (var kind : Kind.values()) {
            for (var reader : context.annotations(element, kind.annotation)) {
                var types = types(reader, "value");
                if (types == null) {
                    valid = false;
                    continue;
                }
                if (types.isEmpty()) {
                    report(element, reader.mirror(), kind.empty);
                    valid = false;
                    continue;
                }
                valid &= collect(
                        element, reader.mirror(), "@" + kind.simpleName + " names ", "", types, kind.of(sources));
            }
        }
        for (var reader : context.annotationsAnnotatedWith(element, Names.ASPECT_ANNOTATION)) {
            valid &= reusable(element, reader.mirror(), sources);
        }
        return valid ? sources : null;
    }

    // A reusable aspect: the components its @AspectAnnotation names.
    private boolean reusable(Element element, AnnotationMirror annotation, Sources sources) {
        var type = MoreElements.asType(annotation.getAnnotationType().asElement());
        var declaration = context.annotations(type, Names.ASPECT_ANNOTATION).getFirst();
        var with = types(declaration, "with");
        var without = types(declaration, "without");
        var withAny = types(declaration, "withAny");
        if (with == null || without == null || withAny == null) {
            return false;
        }
        var name = "@" + type.getSimpleName();
        if (with.isEmpty() && without.isEmpty() && withAny.isEmpty()) {
            report(
                    element,
                    annotation,
                    "The aspect annotation " + name + " names no component: give its @AspectAnnotation a with,"
                            + " without or withAny");
            return false;
        }
        var prefix = name + " names ";
        var suffix = " in its @AspectAnnotation";
        var valid = collect(element, annotation, prefix, suffix, with, sources.with());
        valid &= collect(element, annotation, prefix, suffix, without, sources.without());
        valid &= collect(element, annotation, prefix, suffix, withAny, sources.withAny());
        return valid;
    }

    // Adds the components of a list to a set of sources, reporting each class that is not a component.
    private boolean collect(
            Element element,
            AnnotationMirror annotation,
            String prefix,
            String suffix,
            List<TypeMirror> types,
            Map<String, TypeElement> target) {
        var valid = true;
        for (var type : types) {
            var component = SystemChecker.componentOf(type);
            if (component == null) {
                report(
                        element,
                        annotation,
                        prefix + type + suffix + ", which is not a component: annotate it @Component, or remove it");
                valid = false;
            } else {
                target.putIfAbsent(component.getQualifiedName().toString(), component);
            }
        }
        return valid;
    }

    // The classes of a Class<?>[] attribute, or null if one does not resolve: javac reports a value written on the
    // element itself, and the host step waits for, or reports, one of a reusable aspect's declaration.
    private static @Nullable List<TypeMirror> types(AnnotationReader reader, String name) {
        if (!(reader.raw(name).getValue() instanceof List<?> values)) {
            return null;
        }
        var types = new ArrayList<TypeMirror>();
        for (var value : values) {
            if (!(value instanceof AnnotationValue annotationValue)
                    || !(annotationValue.getValue() instanceof TypeMirror type)
                    || type.getKind() == TypeKind.ERROR) {
                return null;
            }
            types.add(type);
        }
        return types;
    }

    private void report(Element element, AnnotationMirror annotation, String message) {
        context.diagnostics().on(element).annotation(annotation).error(message);
    }

    /// The components the aspect annotations of an element name, by qualified name, in the order written.
    ///
    /// @param with the required components
    /// @param without the excluded components
    /// @param withAny the alternatives
    /// @param changed the components of `@Changed`, one of which changed for an entity to pass
    /// @param added the components of `@Added`, one of which was added for an entity to pass
    record Sources(
            Map<String, TypeElement> with,
            Map<String, TypeElement> without,
            Map<String, TypeElement> withAny,
            Map<String, TypeElement> changed,
            Map<String, TypeElement> added) {}

    // The annotations with a Class<?>[] value, and the error for an empty one.
    private enum Kind {
        WITH(Names.WITH, "With", "An empty @With requires nothing: name at least one component, or remove it"),
        WITHOUT(
                Names.WITHOUT,
                "Without",
                "An empty @Without excludes nothing: name at least one component, or remove it"),
        WITH_ANY(
                Names.WITH_ANY,
                "WithAny",
                "An empty @WithAny offers no alternative: name at least one component, or remove it"),
        CHANGED(
                Names.CHANGED,
                "Changed",
                "An empty @Changed filters nothing: name at least one component, or remove it"),
        ADDED(Names.ADDED, "Added", "An empty @Added filters nothing: name at least one component, or remove it");

        private final String annotation;
        private final String simpleName;
        private final String empty;

        Kind(String annotation, String simpleName, String empty) {
            this.annotation = annotation;
            this.simpleName = simpleName;
            this.empty = empty;
        }

        Map<String, TypeElement> of(Sources sources) {
            return switch (this) {
                case WITH -> sources.with();
                case WITHOUT -> sources.without();
                case WITH_ANY -> sources.withAny();
                case CHANGED -> sources.changed();
                case ADDED -> sources.added();
            };
        }
    }
}
