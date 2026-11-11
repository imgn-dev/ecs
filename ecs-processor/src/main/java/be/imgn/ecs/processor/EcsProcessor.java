package be.imgn.ecs.processor;

import be.imgn.gaia.processing.AnnotatedElements;
import be.imgn.gaia.processing.ProcessingContext;
import be.imgn.gaia.processing.Step;
import be.imgn.gaia.processing.StepProcessor;
import java.util.List;
import java.util.Set;
import javax.lang.model.element.Element;

/** Generates the descriptors of {@code @Component} classes. */
public final class EcsProcessor extends StepProcessor {

    private static final String COMPONENT = "be.imgn.ecs.Component";

    /** Creates the processor; called by the service loader. */
    public EcsProcessor() {}

    @Override
    protected Iterable<? extends Step> steps(ProcessingContext context) {
        return List.of(new ComponentStep(context));
    }

    private record ComponentStep(ProcessingContext context) implements Step {

        @Override
        public Set<String> annotations() {
            return Set.of(COMPONENT);
        }

        @Override
        public Set<? extends Element> process(AnnotatedElements elements) {
            for (var element : elements.annotatedWith(COMPONENT)) {
                context.diagnostics().on(element).note("ecs component: " + element);
            }
            return Set.of();
        }
    }
}
