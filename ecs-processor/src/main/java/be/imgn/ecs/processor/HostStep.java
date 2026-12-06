package be.imgn.ecs.processor;

import be.imgn.ecs.processor.Components.Failed;
import be.imgn.ecs.processor.Components.Generated;
import be.imgn.ecs.processor.Components.Outcome;
import be.imgn.ecs.processor.SystemParameter.ComponentParameter;
import be.imgn.ecs.processor.SystemParameter.StoreParameter;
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
import java.util.Objects;
import java.util.Set;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.ElementFilter;
import org.jspecify.annotations.Nullable;

/// Checks the classes declaring methods annotated with a group annotation, the hosts, and generates a system class
/// per system method and a contribution per host. Reports `@Flush` on a method that is not a system, and aspect
/// annotations outside systems and their `Query` parameters.
///
/// A host whose components of this compilation are not processed yet, such as one held back for a type another
/// processor generates, is given back, to be processed in a later round.
///
/// @param context the processing context
/// @param components the components of this compilation processed so far
record HostStep(ProcessingContext context, Components components) implements Step {

    @Override
    public Set<String> annotations() {
        return Set.of(Names.FLUSH, Names.WITH, Names.WITHOUT, Names.WITH_ANY);
    }

    @Override
    public Set<String> metaAnnotations() {
        return Set.of(Names.GROUPING_ANNOTATION, Names.ASPECT_ANNOTATION);
    }

    @Override
    public Set<? extends Element> process(AnnotatedElements elements) {
        for (var method : elements.annotatedWith(Names.FLUSH)) {
            if (context.annotationsAnnotatedWith(method, Names.GROUPING_ANNOTATION)
                    .isEmpty()) {
                context.diagnostics()
                        .on(method)
                        .error("@Flush applies to systems, and " + method.getSimpleName()
                                + " has no group annotation: add one, or remove @Flush");
            }
        }
        checkAspectAnnotations(elements);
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
        // Both resolutions run, so that every error of the host is reported.
        var taken = resolveComponents(systems, resolved);
        var stores = resolveStores(systems);
        if (taken == Resolution.FAILED || stores == Resolution.FAILED) {
            return List.of();
        }
        if (taken == Resolution.WAITING || stores == Resolution.WAITING) {
            return methods;
        }
        systems.forEach(system -> noteStoreWrites(system, resolved));
        generate(host, systems, resolved);
        return List.of();
    }

    // An aspect annotation outside a system: on a method without group annotation, on a parameter of one, or on an
    // element that is neither a method nor a parameter. A system's own are checked with the system.
    private void checkAspectAnnotations(AnnotatedElements elements) {
        var annotated = new LinkedHashSet<Element>();
        for (var annotation : List.of(Names.WITH, Names.WITHOUT, Names.WITH_ANY)) {
            annotated.addAll(elements.annotatedWith(annotation));
        }
        annotated.addAll(elements.withAnnotationsAnnotatedWith(Names.ASPECT_ANNOTATION));
        var aspects = new AspectReader(context);
        for (var element : annotated) {
            var enclosing = element.getEnclosingElement();
            var method = element.getKind() == ElementKind.PARAMETER && enclosing != null ? enclosing : element;
            if (method.getKind() == ElementKind.METHOD && isSystem(method)) {
                continue;
            }
            var where = element.getKind() == ElementKind.PARAMETER
                    ? ", and " + element.getSimpleName() + " is a parameter of " + method.getSimpleName()
                            + ", which is not a system"
                    : element.getKind() == ElementKind.METHOD
                            ? ", and " + element.getSimpleName() + " has no group annotation"
                            : "";
            for (var annotation : aspects.annotations(element)) {
                context.diagnostics()
                        .on(element)
                        .annotation(annotation)
                        .error("@" + annotation.getAnnotationType().asElement().getSimpleName()
                                + " applies to system methods and their Query parameters" + where);
            }
        }
    }

    private boolean isSystem(Element method) {
        return !context.annotationsAnnotatedWith(method, Names.GROUPING_ANNOTATION)
                .isEmpty();
    }

    // Resolves the components of the component parameters into what was generated for each, and rejects tags.
    private Resolution resolveComponents(List<SystemModel> systems, Map<TypeElement, Generated> resolved) {
        var resolution = Resolution.READY;
        for (var parameter :
                systems.stream().flatMap(system -> system.components().stream()).toList()) {
            var outcome = outcome(parameter);
            if (outcome instanceof Generated generated && generated.tag()) {
                var name = parameter.component().getSimpleName();
                context.diagnostics()
                        .on(parameter.parameter())
                        .error(name + " is a tag, which has no value to pass to a system: use Store<" + name
                                + "> to test, add or remove it");
                resolution = Resolution.FAILED;
            } else if (outcome instanceof Generated generated) {
                resolved.put(parameter.component(), generated);
            } else if (outcome instanceof Failed) {
                resolution = Resolution.FAILED;
            } else if (resolution == Resolution.READY) {
                resolution = Resolution.WAITING;
            }
        }
        return resolution;
    }

    // Checks that the component of every store parameter has its $C$$Store, or will have it.
    private Resolution resolveStores(List<SystemModel> systems) {
        var resolution = Resolution.READY;
        for (var parameter :
                systems.stream().flatMap(system -> system.stores().stream()).toList()) {
            var component = parameter.component();
            if (!context.isFromSource(component)) {
                if (!hasStore(parameter)) {
                    resolution = Resolution.FAILED;
                }
                continue;
            }
            var outcome = components.outcome(component);
            if (outcome instanceof Failed) {
                resolution = Resolution.FAILED;
            } else if (outcome == null && resolution == Resolution.READY) {
                resolution = Resolution.WAITING;
            }
        }
        return resolution;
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
        return new Generated(ClassName.of(component).generatedName("Impl"), hasFields, layout.isEmpty());
    }

    // A component of another compilation has a store only if a processor that generates stores compiled it: one
    // that generated its descriptor alone did not.
    private boolean hasStore(StoreParameter parameter) {
        var component = parameter.component();
        var store = ClassName.of(component).generatedName("Store");
        if (context.elements().getTypeElement(store.canonicalName()) != null) {
            return true;
        }
        context.diagnostics()
                .on(parameter.parameter())
                .error("The component " + component.getQualifiedName() + " has no store, " + store.simpleName()
                        + ": compile it with an ecs-processor that generates stores");
        return false;
    }

    // A store write to the current entity's C and the system's writable C parameter both write the same row: a note,
    // never a warning, since such a system may well be correct and builds run with -Werror.
    private void noteStoreWrites(SystemModel system, Map<TypeElement, Generated> resolved) {
        for (var store : system.stores()) {
            if (store.read()) {
                continue;
            }
            for (var parameter : system.components()) {
                if (parameter.read() || !parameter.component().equals(store.component())) {
                    continue;
                }
                var name = parameter.parameter().getSimpleName();
                var effect = Objects.requireNonNull(resolved.get(parameter.component()))
                                .hasFields()
                        ? "a store write to the current entity is overwritten when " + name
                                + " is written back after the call"
                        : "store writes to the current entity mix with the writes through " + name;
                context.diagnostics()
                        .on(store.parameter())
                        .note("The store " + store.parameter().getSimpleName() + " and " + name + " both write "
                                + store.component().getSimpleName() + ": " + effect
                                + "; make one of them @Read if it only reads");
            }
        }
    }

    private void generate(TypeElement host, List<SystemModel> systems, Map<TypeElement, Generated> resolved) {
        for (var system : systems) {
            context.sources().write(SystemGenerator.generate(host, system, resolved), host);
        }
        context.sources().write(ContributionGenerator.generate(context.elements(), host, systems), host);
    }

    /// Whether the components a host's systems take are all generated, one of this compilation is not processed
    /// yet, or one has an error, already reported.
    private enum Resolution {
        READY,
        WAITING,
        FAILED
    }
}
