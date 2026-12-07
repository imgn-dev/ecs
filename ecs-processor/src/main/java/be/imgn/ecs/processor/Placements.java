package be.imgn.ecs.processor;

import be.imgn.gaia.processing.AnnotationReader;
import be.imgn.gaia.processing.MoreElements;
import be.imgn.gaia.processing.ProcessingContext;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.Element;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.ElementFilter;
import org.jspecify.annotations.Nullable;

/// Reads where systems run: a system method carries one group annotation (an annotation marked
/// `@GroupingAnnotation`), for its group's main phase, one phase annotation (an annotation marked `@PhaseAnnotation`),
/// for that phase of the phase's group, or `@Standalone`, for no group: it runs only when ticked through its handle.
/// Reads methods of source and of class files alike.
final class Placements {

    private static final List<String> OBSERVER_ANNOTATIONS =
            List.of(Names.ON_ADD, Names.ON_REMOVE, Names.ON_CREATE, Names.ON_DESTROY);

    private final ProcessingContext context;

    Placements(ProcessingContext context) {
        this.context = context;
    }

    /// Returns whether a type is a group annotation.
    static boolean isGroup(TypeElement type) {
        return MoreElements.isAnnotatedWith(type, Names.GROUPING_ANNOTATION);
    }

    /// Returns whether a type is a phase annotation.
    static boolean isPhase(TypeElement type) {
        return MoreElements.isAnnotatedWith(type, Names.PHASE_ANNOTATION);
    }

    /// Returns the group and phase annotations of a method, each once: the group annotations, then the phase ones.
    List<AnnotationMirror> annotations(Element method) {
        var annotations = new LinkedHashMap<TypeElement, AnnotationMirror>();
        for (var meta : List.of(Names.GROUPING_ANNOTATION, Names.PHASE_ANNOTATION)) {
            for (var reader : context.annotationsAnnotatedWith(method, meta)) {
                annotations.putIfAbsent(
                        MoreElements.asType(reader.mirror().getAnnotationType().asElement()), reader.mirror());
            }
        }
        return List.copyOf(annotations.values());
    }

    /// Returns whether a method is a system: it carries a group or a phase annotation, or `@Standalone`, and no
    /// observer
    /// annotation, which makes it an observer whatever else it carries.
    boolean isSystem(Element method) {
        return !isObserver(method)
                && (isStandalone(method) || !annotations(method).isEmpty());
    }

    /// Returns whether a method is an observer: it carries `@OnAdd`, `@OnRemove`, `@OnCreate` or `@OnDestroy`.
    static boolean isObserver(Element method) {
        return !observerAnnotations(method).isEmpty();
    }

    /// Returns the observer annotations of a method, in the order `@OnAdd`, `@OnRemove`, `@OnCreate`, `@OnDestroy`.
    static List<String> observerAnnotations(Element method) {
        return OBSERVER_ANNOTATIONS.stream()
                .filter(name -> MoreElements.isAnnotatedWith(method, name))
                .toList();
    }

    /// Returns whether a method is a member of its host: a system or an observer.
    boolean isMember(Element method) {
        return isObserver(method) || isSystem(method);
    }

    /// Returns whether a method is annotated `@Standalone`.
    static boolean isStandalone(Element method) {
        return MoreElements.isAnnotatedWith(method, Names.STANDALONE);
    }

    /// Returns where a group or phase annotation places a system, or `null` for a phase annotation whose group is
    /// not a group annotation, or an annotation marked both, which the phase step reports.
    @Nullable
    Placement placement(AnnotationMirror annotation) {
        var type = MoreElements.asType(annotation.getAnnotationType().asElement());
        boolean group = isGroup(type);
        boolean phase = isPhase(type);
        if (group && !phase) {
            return new Placement(type, type);
        }
        if (!phase || group) {
            return null;
        }
        var owner = groupOf(type);
        return owner == null ? null : new Placement(owner, type);
    }

    /// Returns the group of a phase annotation, or `null` if its `group` is not a group annotation.
    @Nullable
    TypeElement groupOf(TypeElement phase) {
        var declaration = context.annotation(phase, Names.PHASE_ANNOTATION).orElseThrow();
        var group = typeOf(declaration, "group");
        return group != null && isGroup(group) ? group : null;
    }

    /// Returns the class a `Class<?>` attribute names, or `null` if it names no declared type or does not resolve.
    static @Nullable TypeElement typeOf(AnnotationReader reader, String name) {
        return reader.raw(name).getValue() instanceof TypeMirror type && type instanceof DeclaredType declared
                ? MoreElements.asType(declared.asElement())
                : null;
    }

    /// Returns the classes a `Class<?>[]` attribute names, or `null` if one names no declared type or does not
    /// resolve.
    static @Nullable List<TypeElement> typesOf(AnnotationReader reader, String name) {
        if (!(reader.raw(name).getValue() instanceof List<?> values)) {
            return null;
        }
        var types = new ArrayList<TypeElement>();
        for (var value : values) {
            if (!(value instanceof AnnotationValue annotationValue)
                    || !(annotationValue.getValue() instanceof DeclaredType declared)) {
                return null;
            }
            types.add(MoreElements.asType(declared.asElement()));
        }
        return types;
    }

    /// Returns the systems a class declares, in declaration order, observers aside: its methods with exactly one group
    /// or phase annotation that places them, and its `@Standalone` methods with none, whose placement is `null`. A
    /// system's declaration index is its position among the class's members, systems and observers alike.
    List<SystemRef> systemsOf(TypeElement type) {
        var systems = new ArrayList<SystemRef>();
        int index = 0;
        for (var method : ElementFilter.methodsIn(type.getEnclosedElements())) {
            if (!isMember(method)) {
                continue;
            }
            int declarationIndex = index++;
            if (isObserver(method)) {
                continue;
            }
            var annotations = annotations(method);
            boolean standalone = isStandalone(method);
            if (annotations.isEmpty() && standalone) {
                systems.add(new SystemRef(method, null, declarationIndex));
                continue;
            }
            if (annotations.size() != 1 || standalone) {
                continue;
            }
            var placement = placement(annotations.getFirst());
            if (placement != null) {
                systems.add(new SystemRef(method, placement, declarationIndex));
            }
        }
        return systems;
    }

    /// Where a system runs.
    ///
    /// @param group its group annotation
    /// @param phase its phase annotation, or the group for the group's main phase
    record Placement(TypeElement group, TypeElement phase) {

        /// Returns the phase as written on a system, `@PreUpdate`, or the group for the main phase.
        String display() {
            return "@" + phase.getSimpleName();
        }
    }

    /// A system of a class.
    ///
    /// @param method its method
    /// @param placement where it runs, or `null` for a standalone system
    /// @param index its declaration index: its position among the class's members, systems and observers alike
    record SystemRef(ExecutableElement method, @Nullable Placement placement, int index) {

        /// Returns the system's name, its method's.
        String name() {
            return method.getSimpleName().toString();
        }
    }
}
