package be.imgn.ecs.processor;

import be.imgn.gaia.processing.AnnotatedElements;
import be.imgn.gaia.processing.MoreElements;
import be.imgn.gaia.processing.ProcessingContext;
import be.imgn.gaia.processing.Step;
import java.util.Set;
import javax.lang.model.element.Element;

/// Checks each `@Component` type of the compilation and generates its `$C$$Impl`, `$C$$Component` and `$C$$Store`.
///
/// @param context the processing context
/// @param components the components processed so far, which this step adds to
record ComponentStep(ProcessingContext context, Components components) implements Step {

    @Override
    public Set<String> annotations() {
        return Set.of(Names.COMPONENT);
    }

    @Override
    public Set<? extends Element> process(AnnotatedElements elements) {
        var modeler = new ComponentModeler(context);
        var impls = new ImplGenerator(context.types());
        for (var element : elements.annotatedWith(Names.COMPONENT)) {
            var component = MoreElements.asType(element);
            var model = modeler.model(component);
            if (model.isEmpty()) {
                components.failed(component);
                continue;
            }
            context.sources().write(impls.generate(model.get()), component);
            context.sources().write(DescriptorGenerator.generate(model.get()), component);
            context.sources().write(StoreGenerator.generate(model.get()), component);
            components.generated(model.get());
        }
        return Set.of();
    }
}
