package be.imgn.ecs.processor;

import be.imgn.ecs.processor.Components.Failed;
import be.imgn.ecs.processor.Components.Generated;
import be.imgn.ecs.processor.Components.Outcome;
import be.imgn.ecs.processor.SystemParameter.ComponentParameter;
import be.imgn.gaia.processing.AnnotatedElements;
import be.imgn.gaia.processing.MoreElements;
import be.imgn.gaia.processing.ProcessingContext;
import be.imgn.gaia.processing.Step;
import be.imgn.gaia.processing.source.ClassName;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.ElementFilter;
import org.jspecify.annotations.Nullable;

/// Checks the classes declaring methods annotated with a group annotation, the hosts, and generates a system class
/// per system method and a contribution per host.
///
/// A host whose components of this compilation are not processed yet, such as one held back for a type another
/// processor generates, is given back, to be processed in a later round.
///
/// @param context the processing context
/// @param components the components of this compilation processed so far
record HostStep(ProcessingContext context, Components components) implements Step {

    @Override
    public Set<String> annotations() {
        return Set.of();
    }

    @Override
    public Set<String> metaAnnotations() {
        return Set.of(Names.GROUPING_ANNOTATION);
    }

    @Override
    public Set<? extends Element> process(AnnotatedElements elements) {
        var hosts = new LinkedHashSet<TypeElement>();
        for (var element : elements.withAnnotationsAnnotatedWith(Names.GROUPING_ANNOTATION)) {
            if (element.getKind() == ElementKind.METHOD) {
                hosts.add(MoreElements.enclosingType(element).orElseThrow());
            }
        }
        var deferred = new LinkedHashSet<Element>();
        for (var host : hosts) {
            deferred.addAll(process(host));
        }
        return deferred;
    }

    // Returns the host's system methods if it waits for a component, else none.
    private List<ExecutableElement> process(TypeElement host) {
        var methods = ElementFilter.methodsIn(host.getEnclosedElements()).stream()
                .filter(method -> !context.annotationsAnnotatedWith(method, Names.GROUPING_ANNOTATION)
                        .isEmpty())
                .toList();
        var checker = new SystemChecker(context);
        boolean valid = checker.checkHost(host);
        var systems = new ArrayList<SystemModel>();
        for (var method : methods) {
            var system = checker.check(method);
            if (system.isPresent()) {
                systems.add(system.get());
            } else {
                valid = false;
            }
        }
        if (!valid) {
            return List.of();
        }
        var resolved = new LinkedHashMap<TypeElement, Generated>();
        boolean waiting = false;
        for (var parameter :
                systems.stream().flatMap(system -> system.components().stream()).toList()) {
            var outcome = outcome(parameter);
            if (outcome instanceof Generated generated) {
                resolved.put(parameter.component(), generated);
            } else if (outcome == null) {
                waiting = true;
            } else {
                valid = false;
            }
        }
        if (!valid) {
            return List.of();
        }
        if (waiting) {
            return methods;
        }
        generate(host, systems, resolved);
        return List.of();
    }

    // Null while a component of this compilation is not processed yet.
    private @Nullable Outcome outcome(ComponentParameter parameter) {
        var component = parameter.component();
        if (context.isFromSource(component)) {
            return components.outcome(component);
        }
        var descriptor = context.elements()
                .getTypeElement(
                        ClassName.of(component).generatedName("Component").canonicalName());
        var layout = descriptor == null
                ? null
                : ElementFilter.fieldsIn(descriptor.getEnclosedElements()).stream()
                        .filter(field -> field.getSimpleName().contentEquals("LAYOUT"))
                        .map(field -> field.getConstantValue())
                        .filter(String.class::isInstance)
                        .map(String.class::cast)
                        .findFirst()
                        .orElse(null);
        if (layout == null) {
            context.diagnostics()
                    .on(parameter.parameter())
                    .error("The component " + component.getQualifiedName() + " has no descriptor with its layout, $"
                            + component.getSimpleName() + "$$Component: compile it with ecs-processor");
            return new Failed();
        }
        boolean hasFields = layout.lines().anyMatch(line -> line.startsWith("F "));
        return new Generated(ClassName.of(component).generatedName("Impl"), hasFields);
    }

    private void generate(TypeElement host, List<SystemModel> systems, Map<TypeElement, Generated> resolved) {
        for (var system : systems) {
            context.sources().write(SystemGenerator.generate(host, system, resolved), host);
        }
        context.sources().write(ContributionGenerator.generate(context.elements(), host, systems), host);
    }
}
