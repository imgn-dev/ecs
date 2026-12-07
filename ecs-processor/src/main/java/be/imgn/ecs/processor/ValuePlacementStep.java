package be.imgn.ecs.processor;

import be.imgn.gaia.processing.AnnotatedElements;
import be.imgn.gaia.processing.ProcessingContext;
import be.imgn.gaia.processing.Step;
import java.util.Locale;
import java.util.Set;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;

/// Rejects a value annotation on an element other than a system method, which provides the value, or a parameter of a
/// system or an observer, which consumes it: a field, a type, a constructor's parameter, a method that is neither a
/// system nor an observer or its parameter. One on an observer method is reported with the observer.
///
/// @param context the processing context
record ValuePlacementStep(ProcessingContext context) implements Step {

    @Override
    public Set<String> annotations() {
        return Set.of();
    }

    @Override
    public Set<String> metaAnnotations() {
        return Set.of(Names.VALUE_ANNOTATION);
    }

    @Override
    public Set<? extends Element> process(AnnotatedElements elements) {
        var placements = new Placements(context);
        for (var element : elements.withAnnotationsAnnotatedWith(Names.VALUE_ANNOTATION)) {
            var enclosing = element.getEnclosingElement();
            var method = element.getKind() == ElementKind.PARAMETER && enclosing != null ? enclosing : element;
            if (method.getKind() == ElementKind.METHOD && placements.isMember(method)) {
                continue;
            }
            var where = switch (element.getKind()) {
                case PARAMETER ->
                    element.getSimpleName() + " is a parameter of "
                            + (method.getKind() == ElementKind.METHOD
                                    ? method.getSimpleName() + ", which is not a system"
                                    : "a constructor");
                case METHOD ->
                    element.getSimpleName() + " has no group, phase or @Standalone annotation, so it is not a system";
                default ->
                    element.getSimpleName() + " is a "
                            + element.getKind().name().toLowerCase(Locale.ROOT);
            };
            for (var reader : context.annotationsAnnotatedWith(element, Names.VALUE_ANNOTATION)) {
                context.diagnostics()
                        .on(element)
                        .annotation(reader.mirror())
                        .error("@"
                                + reader.mirror()
                                        .getAnnotationType()
                                        .asElement()
                                        .getSimpleName()
                                + " goes on the system that provides its value and on the system parameters that"
                                + " consume it, and " + where + ": remove it");
            }
        }
        return Set.of();
    }
}
