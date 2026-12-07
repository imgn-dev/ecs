package be.imgn.ecs.processor;

import be.imgn.gaia.processing.AnnotatedElements;
import be.imgn.gaia.processing.ProcessingContext;
import be.imgn.gaia.processing.Step;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import javax.lang.model.element.Element;

/// Rejects the group, phase, aspect and value annotations with `SOURCE` retention, used or not: other modules read them
/// from class files, where such an annotation is gone.
///
/// @param context the processing context
record RetentionStep(ProcessingContext context) implements Step {

    private static final List<String> KINDS =
            List.of(Names.GROUPING_ANNOTATION, Names.PHASE_ANNOTATION, Names.ASPECT_ANNOTATION, Names.VALUE_ANNOTATION);

    @Override
    public Set<String> annotations() {
        return Set.copyOf(KINDS);
    }

    @Override
    public Set<? extends Element> process(AnnotatedElements elements) {
        var types = new LinkedHashSet<Element>();
        KINDS.forEach(kind -> types.addAll(elements.annotatedWith(kind)));
        for (var type : types) {
            var retention = type.getAnnotation(Retention.class);
            if (retention != null && retention.value() == RetentionPolicy.SOURCE) {
                context.diagnostics()
                        .on(type)
                        .annotation(Retention.class.getCanonicalName())
                        .error("@" + type.getSimpleName() + " has SOURCE retention, so other modules cannot see it on"
                                + " their class path: remove @Retention(SOURCE), or use CLASS");
            }
        }
        return Set.of();
    }
}
