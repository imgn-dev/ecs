package be.imgn.ecs.processor;

import be.imgn.gaia.processing.AnnotatedElements;
import be.imgn.gaia.processing.MoreElements;
import be.imgn.gaia.processing.ProcessingContext;
import be.imgn.gaia.processing.Step;
import java.util.Set;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.type.TypeKind;
import javax.lang.model.util.ElementFilter;
import org.jspecify.annotations.Nullable;

/// Rejects a misplaced `@EntityRef` or `@Relation` of the compilation, on the element at fault. `@EntityRef` marks a
/// stored member of a component holding an entity handle: a `long` instance field, or the getter of a `long` accessor
/// pair, of a component or of a type a component can extend. `@Relation` marks a component. What a `@Relation`
/// component needs, one `@EntityRef` field as its target, is checked with the component.
///
/// @param context the processing context
record ReferenceStep(ProcessingContext context) implements Step {

    @Override
    public Set<String> annotations() {
        return Set.of(Names.ENTITY_REF, Names.RELATION);
    }

    @Override
    public Set<? extends Element> process(AnnotatedElements elements) {
        for (var element : elements.annotatedWith(Names.ENTITY_REF)) {
            var problem = problem(element);
            if (problem == null && element.getKind() == ElementKind.FIELD) {
                problem = hostProblem(element);
            }
            if (problem != null) {
                report(element, Names.ENTITY_REF, problem);
            }
        }
        for (var element : elements.annotatedWith(Names.RELATION)) {
            if (!MoreElements.isAnnotatedWith(element, Names.COMPONENT)) {
                report(
                        element,
                        Names.RELATION,
                        "@Relation marks a component, and " + element.getSimpleName()
                                + " is not one: add @Component, or remove @Relation");
            }
        }
        return Set.of();
    }

    /// Returns why `@EntityRef` cannot mark an element, or `null` if it can.
    static @Nullable String problem(Element element) {
        return element.getKind() == ElementKind.FIELD
                ? fieldProblem(element)
                : methodProblem((ExecutableElement) element);
    }

    private static @Nullable String fieldProblem(Element field) {
        var name = field.getSimpleName();
        String problem = null;
        if (field.getModifiers().contains(Modifier.STATIC)) {
            problem = "@EntityRef marks a stored member of a component, and the static field " + name + " is not one";
        } else if (!canBeComponentType(field)) {
            problem = "@EntityRef marks a stored member of a component, and " + name + " is a field of "
                    + enclosingName(field) + ", which is neither a component nor a type a component extends";
        } else if (field.asType().getKind() != TypeKind.LONG) {
            problem = "@EntityRef marks a long member, which holds an entity handle, and the field " + name + " is a "
                    + SystemChecker.display(field.asType());
        }
        return problem;
    }

    private static @Nullable String methodProblem(ExecutableElement method) {
        var name = method.getSimpleName();
        var parameters = method.getParameters();
        String problem = null;
        if (!method.getModifiers().contains(Modifier.ABSTRACT)) {
            problem = "@EntityRef marks a stored member of a component, and " + name + "() is not an accessor: only an"
                    + " abstract getter is";
        } else if (parameters.size() == 1 && method.getReturnType().getKind() == TypeKind.VOID) {
            problem = "@EntityRef goes on the getter of an accessor pair, and " + name + "("
                    + SystemChecker.display(parameters.getFirst().asType()) + ") is its setter: move it to " + name
                    + "()";
        } else if (!parameters.isEmpty()) {
            problem = "@EntityRef marks a stored member of a component, and " + name + " is not an accessor";
        } else if (method.getReturnType().getKind() != TypeKind.LONG) {
            problem = "@EntityRef marks a long member, which holds an entity handle, and the getter " + name
                    + "() returns " + SystemChecker.display(method.getReturnType());
        }
        return problem;
    }

    // A field of a host (a class declaring a system or an observer) is no component member: hosts are not extended by
    // components, so the reference would never be stored, checked or remapped.
    private @Nullable String hostProblem(Element field) {
        var type = MoreElements.enclosingType(field).orElse(null);
        if (type == null || MoreElements.isAnnotatedWith(type, Names.COMPONENT)) {
            return null;
        }
        var placements = new Placements(context);
        var host = ElementFilter.methodsIn(type.getEnclosedElements()).stream().anyMatch(placements::isMember);
        return host
                ? "@EntityRef marks a stored member of a component, and " + field.getSimpleName() + " is a field of "
                        + type.getSimpleName() + ", which declares systems or observers: keep the handle in a"
                        + " component"
                : null;
    }

    // A component, or a type a component can extend or implement: a class that is not final, or an interface.
    private static boolean canBeComponentType(Element member) {
        var type = MoreElements.enclosingType(member).orElse(null);
        if (type == null) {
            return false;
        }
        if (MoreElements.isAnnotatedWith(type, Names.COMPONENT)) {
            return true;
        }
        return switch (type.getKind()) {
            case CLASS -> !type.getModifiers().contains(Modifier.FINAL);
            case INTERFACE -> true;
            default -> false;
        };
    }

    private static String enclosingName(Element member) {
        return MoreElements.enclosingType(member)
                .map(type -> type.getSimpleName().toString())
                .orElse("its type");
    }

    private void report(Element element, String annotation, String message) {
        var mirror = context.annotation(element, annotation).orElseThrow().mirror();
        context.diagnostics().on(element).annotation(mirror).error(message);
    }
}
