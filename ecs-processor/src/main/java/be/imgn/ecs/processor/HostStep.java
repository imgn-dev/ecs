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
import java.util.Optional;
import java.util.Set;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.ElementFilter;
import org.jspecify.annotations.Nullable;

/// Checks the classes declaring systems, methods annotated with a group or a phase annotation or `@Standalone`, or
/// observers, methods annotated `@OnAdd`, `@OnRemove`, `@OnCreate` or `@OnDestroy`: the hosts. Generates a system class
/// per system method, an observer class per observer method and a contribution per host. Reports `@Flush`,
/// `@Interval`, `@Before` and `@After` on a method that is neither, and aspect annotations and change filters outside
/// systems, observers and their `Query` parameters. Once the rounds are over, reports the ordering cycles of the hosts
/// it generated systems for, provider edges included, and the values two unconditional hosts of this compilation both
/// provide.
///
/// A host whose components of this compilation are not processed yet, such as one held back for a type another
/// processor generates, is given back, to be processed in a later round; so is a host one of whose reusable aspects
/// names a class that does not resolve yet, reported once the rounds are over if it never does.
///
/// @param context the processing context
/// @param components the components of this compilation processed so far
/// @param waiting the hosts given back for an unresolved class of a reusable aspect, by qualified name, each with the
/// qualified names of those aspects
/// @param ordering the ordering graph, which this step adds the hosts it generates systems for to
/// @param values the value annotations of this compilation, and the providers of the hosts generated so far
record HostStep(
        ProcessingContext context,
        Components components,
        Map<String, Set<String>> waiting,
        Ordering ordering,
        ValueRegistry values)
        implements Step {

    @Override
    public Set<String> annotations() {
        return Set.of(
                Names.FLUSH,
                Names.WITH,
                Names.WITHOUT,
                Names.WITH_ANY,
                Names.INTERVAL,
                Names.BEFORE,
                Names.AFTER,
                Names.BEFORE_LIST,
                Names.AFTER_LIST,
                Names.STANDALONE,
                Names.READS,
                Names.WRITES,
                Names.PARALLEL,
                Names.CHANGED,
                Names.ADDED,
                Names.ON_ADD,
                Names.ON_REMOVE,
                Names.ON_CREATE,
                Names.ON_DESTROY);
    }

    @Override
    public Set<String> metaAnnotations() {
        return Set.of(Names.GROUPING_ANNOTATION, Names.PHASE_ANNOTATION, Names.ASPECT_ANNOTATION);
    }

    @Override
    public Set<? extends Element> process(AnnotatedElements elements) {
        checkMisplaced(elements);
        checkAspectAnnotations(elements);
        var hosts = new LinkedHashSet<TypeElement>();
        var annotated = new ArrayList<Element>();
        for (var meta : List.of(Names.GROUPING_ANNOTATION, Names.PHASE_ANNOTATION)) {
            annotated.addAll(elements.withAnnotationsAnnotatedWith(meta));
        }
        annotated.addAll(elements.annotatedWith(Names.STANDALONE));
        for (var annotation : List.of(Names.ON_ADD, Names.ON_REMOVE, Names.ON_CREATE, Names.ON_DESTROY)) {
            annotated.addAll(elements.annotatedWith(annotation));
        }
        for (var element : annotated) {
            if (element.getKind() == ElementKind.METHOD) {
                hosts.add(MoreElements.enclosingType(element).orElseThrow());
            }
        }
        var deferred = new LinkedHashSet<Element>();
        for (var host : hosts) {
            var methods = members(host);
            var name = host.getQualifiedName().toString();
            var unresolved = unresolvedAspects(methods);
            if (unresolved.isEmpty()) {
                waiting.remove(name);
                deferred.addAll(processHost(host, methods));
            } else {
                waiting.put(name, unresolved);
                deferred.addAll(methods);
            }
        }
        return deferred;
    }

    // Javac no longer gives the values of a class file's annotation that names a missing class in the last round, so
    // the aspects found unresolved in the latest round are reported by name.
    @Override
    public void processingOver() {
        var aspects = new AspectReader(context);
        waiting.forEach((name, unresolved) -> {
            var host = context.elements().getTypeElement(name);
            if (host == null) {
                return;
            }
            for (var element : aspectTargets(members(host))) {
                for (var reader : context.annotationsAnnotatedWith(element, Names.ASPECT_ANNOTATION)) {
                    var type = MoreElements.asType(
                            reader.mirror().getAnnotationType().asElement());
                    if (unresolved.contains(type.getQualifiedName().toString())) {
                        aspects.reportUnresolved(element, reader.mirror());
                    }
                }
            }
        });
        waiting.clear();
        reportProviderConflicts();
        for (var cycle : ordering.systemCycles()) {
            var host = context.elements().getTypeElement(cycle.type());
            if (host == null) {
                continue;
            }
            systemMethods(host).stream()
                    .filter(method -> method.getSimpleName().contentEquals(Objects.requireNonNull(cycle.method())))
                    .findFirst()
                    .ifPresent(method -> context.diagnostics().on(method).error(cycle.message()));
        }
    }

    // The annotations that apply to systems only, on a method that is not one: @Flush, @Interval, @Before and @After,
    // the last two also in their containers.
    private void checkMisplaced(AnnotatedElements elements) {
        var methods = new LinkedHashSet<Element>();
        for (var annotation : List.of(
                Names.FLUSH,
                Names.INTERVAL,
                Names.BEFORE,
                Names.AFTER,
                Names.BEFORE_LIST,
                Names.AFTER_LIST,
                Names.READS,
                Names.WRITES,
                Names.PARALLEL)) {
            methods.addAll(elements.annotatedWith(annotation));
        }
        for (var method : methods) {
            if (isMember(method)) {
                continue;
            }
            for (var annotation : List.of(
                    Names.FLUSH,
                    Names.INTERVAL,
                    Names.BEFORE,
                    Names.AFTER,
                    Names.READS,
                    Names.WRITES,
                    Names.PARALLEL)) {
                for (var reader : context.annotations(method, annotation)) {
                    var name = "@"
                            + reader.mirror().getAnnotationType().asElement().getSimpleName();
                    context.diagnostics()
                            .on(method)
                            .annotation(reader.mirror())
                            .error(name + " applies to systems, and " + method.getSimpleName()
                                    + " has no group, phase or @Standalone annotation: add one, or remove " + name);
                }
            }
        }
    }

    private List<ExecutableElement> systemMethods(TypeElement host) {
        return ElementFilter.methodsIn(host.getEnclosedElements()).stream()
                .filter(this::isSystem)
                .toList();
    }

    // The systems and observers of a host, in declaration order.
    private List<ExecutableElement> members(TypeElement host) {
        return ElementFilter.methodsIn(host.getEnclosedElements()).stream()
                .filter(this::isMember)
                .toList();
    }

    // The methods and their parameters, where aspect annotations are written.
    private static List<Element> aspectTargets(List<ExecutableElement> methods) {
        var targets = new ArrayList<Element>();
        for (var method : methods) {
            targets.add(method);
            targets.addAll(method.getParameters());
        }
        return targets;
    }

    // The qualified names of the reusable aspects on the methods and their parameters that name a class that does not
    // resolve.
    private Set<String> unresolvedAspects(List<ExecutableElement> methods) {
        var aspects = new AspectReader(context);
        var unresolved = new LinkedHashSet<String>();
        for (var element : aspectTargets(methods)) {
            for (var annotation : aspects.unresolved(element)) {
                unresolved.add(
                        MoreElements.asType(annotation.getAnnotationType().asElement())
                                .getQualifiedName()
                                .toString());
            }
        }
        return unresolved;
    }

    // Returns the host's members if it waits for a component, else none.
    private List<ExecutableElement> processHost(TypeElement host, List<ExecutableElement> methods) {
        var members = checkMembers(host, methods);
        if (members == null) {
            return List.of();
        }
        var resolved = new LinkedHashMap<TypeElement, Generated>();
        // Every resolution runs, so that every error of the host is reported.
        var taken = resolveComponents(members, resolved);
        var stores = resolveStores(members);
        var filters = resolveFilters(members);
        var hashes = new LinkedHashMap<TypeElement, Long>();
        var layouts = resolveLayouts(members, hashes);
        var resolutions = List.of(taken, stores, filters, layouts);
        if (resolutions.contains(Resolution.FAILED)) {
            return List.of();
        }
        if (resolutions.contains(Resolution.WAITING)) {
            return methods;
        }
        members.forEach(member -> noteStoreWrites(member, resolved));
        generate(host, members, resolved, hashes);
        ordering.addHost(context, host);
        recordProviders(host, members);
        return List.of();
    }

    // Checks the host and its members, and returns their models, or null after reporting a problem.
    private @Nullable List<MemberModel> checkMembers(TypeElement host, List<ExecutableElement> methods) {
        var checker = new SystemChecker(context, this::isTag, values);
        boolean hasSystems = methods.stream().anyMatch(this::isSystem);
        boolean hasObservers = methods.stream().anyMatch(Placements::isObserver);
        boolean valid = checker.checkHost(
                host, hasSystems ? (hasObservers ? "systems and observers" : "systems") : "observers");
        var members = new ArrayList<MemberModel>();
        var names = new LinkedHashMap<String, ExecutableElement>();
        for (var method : methods) {
            var earlier = names.putIfAbsent(method.getSimpleName().toString(), method);
            if (earlier != null) {
                reportDuplicate(host, earlier, method);
                valid = false;
            }
            Optional<? extends MemberModel> member =
                    Placements.isObserver(method) ? checker.checkObserver(method) : checker.check(method);
            if (member.isPresent()) {
                members.add(member.get());
            } else {
                valid = false;
            }
        }
        var systems = members.stream()
                .filter(SystemModel.class::isInstance)
                .map(SystemModel.class::cast)
                .toList();
        valid &= checkProviders(host, systems);
        return valid ? members : null;
    }

    // A method name identifies one member of its host, systems and observers alike: the later of two is reported.
    private void reportDuplicate(TypeElement host, ExecutableElement earlier, ExecutableElement method) {
        boolean observers = Placements.isObserver(earlier) || Placements.isObserver(method);
        var what = Placements.isObserver(earlier) ? "an observer" : "a system";
        context.diagnostics()
                .on(method)
                .error("A class has one " + (observers ? "system or observer" : "system") + " per name, and "
                        + host.getSimpleName() + " already has " + what + " named " + method.getSimpleName()
                        + ": rename one of them");
    }

    // A value has one provider per engine, so a host never provides one twice, whatever its conditions. Reports each
    // later provider, naming the first; returns whether there is none.
    private boolean checkProviders(TypeElement host, List<SystemModel> systems) {
        var first = new LinkedHashMap<TypeElement, SystemModel>();
        var valid = true;
        for (var system : systems) {
            var provision = system.provision();
            if (provision == null) {
                continue;
            }
            var earlier = first.putIfAbsent(provision.value().annotation(), system);
            if (earlier != null) {
                context.diagnostics()
                        .on(system.method())
                        .error(provision.value().display() + " has one provider, and " + host.getSimpleName()
                                + " provides it with both " + earlier.method().getSimpleName() + " and "
                                + system.method().getSimpleName() + ": keep one");
                valid = false;
            }
        }
        return valid;
    }

    // The providers of a generated host, for the check across hosts once the rounds are over.
    private void recordProviders(TypeElement host, List<MemberModel> members) {
        var name = context.elements().getBinaryName(host).toString();
        boolean conditional = !context.annotationsAnnotatedWith(host, Names.CONDITIONING_ANNOTATION)
                .isEmpty();
        for (int index = 0; index < members.size(); index++) {
            var member = members.get(index);
            var provision = member.provision();
            if (provision != null) {
                values.provider(
                        provision.value().binaryName(context.elements()),
                        new ValueRegistry.Provider(
                                name,
                                host.getQualifiedName().toString(),
                                index,
                                member.method().getSimpleName().toString(),
                                conditional));
            }
        }
    }

    // Two unconditional providers of one value in this compilation would both be in every engine: each after the
    // first, by (host binary name, declaration index), is reported, naming the first.
    private void reportProviderConflicts() {
        values.conflicts().forEach((value, providers) -> {
            var first = providers.getFirst();
            for (var provider : providers.subList(1, providers.size())) {
                if (provider.host().equals(first.host())) {
                    continue;
                }
                var host = context.elements().getTypeElement(provider.qualifiedHost());
                if (host == null) {
                    continue;
                }
                var simpleName = value.substring(value.lastIndexOf('.') + 1).replace('$', '.');
                systemMethods(host).stream()
                        .filter(method -> method.getSimpleName().contentEquals(provider.method()))
                        .findFirst()
                        .ifPresent(method -> context.diagnostics()
                                .on(method)
                                .error("@" + simpleName + " has one provider per engine, and both "
                                        + first.display() + " and " + provider.display() + " provide it"
                                        + " unconditionally: remove one, or make its host conditional"));
            }
        });
    }

    // An aspect annotation or change filter outside a system: on a method without group or phase annotation, on a
    // parameter of one, or
    // on an element that is neither a method nor a parameter. A system's own are checked with the system.
    private void checkAspectAnnotations(AnnotatedElements elements) {
        var annotated = new LinkedHashSet<Element>();
        for (var annotation : List.of(Names.WITH, Names.WITHOUT, Names.WITH_ANY, Names.CHANGED, Names.ADDED)) {
            annotated.addAll(elements.annotatedWith(annotation));
        }
        annotated.addAll(elements.withAnnotationsAnnotatedWith(Names.ASPECT_ANNOTATION));
        var aspects = new AspectReader(context);
        for (var element : annotated) {
            var enclosing = element.getEnclosingElement();
            var method = element.getKind() == ElementKind.PARAMETER && enclosing != null ? enclosing : element;
            if (method.getKind() == ElementKind.METHOD && isMember(method)) {
                continue;
            }
            var where = element.getKind() == ElementKind.PARAMETER
                    ? ", and " + element.getSimpleName() + " is a parameter of "
                            + (method.getKind() == ElementKind.CONSTRUCTOR
                                    ? "a constructor"
                                    : method.getSimpleName() + ", which is not a system")
                            + ": remove it"
                    : element.getKind() == ElementKind.METHOD
                            ? ", and " + element.getSimpleName() + " has no group, phase or @Standalone annotation: add"
                                    + " one, or remove it"
                            : ": remove it";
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
        return new Placements(context).isSystem(method);
    }

    private boolean isMember(Element method) {
        return new Placements(context).isMember(method);
    }

    // Resolves the components of the component parameters into what was generated for each, and rejects tags.
    private Resolution resolveComponents(List<MemberModel> members, Map<TypeElement, Generated> resolved) {
        var resolution = Resolution.READY;
        for (var parameter :
                members.stream().flatMap(member -> member.components().stream()).toList()) {
            var outcome = outcome(parameter);
            if (outcome instanceof Generated generated && generated.tag()) {
                context.diagnostics()
                        .on(parameter.parameter())
                        .error(SystemChecker.tagParameter(parameter.component()));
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
    private Resolution resolveStores(List<MemberModel> members) {
        var resolution = Resolution.READY;
        for (var parameter :
                members.stream().flatMap(member -> member.stores().stream()).toList()) {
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

    // Waits for the components of this compilation that the change filters name, so that @Changed naming one that
    // turns out to be a tag is reported when the host is checked again.
    private Resolution resolveFilters(List<MemberModel> members) {
        var resolution = Resolution.READY;
        for (var member : members) {
            var named = new ArrayList<TypeElement>();
            var aspects = new ArrayList<AspectModel>();
            aspects.add(member.aspect());
            member.queries().forEach(query -> aspects.add(query.aspect()));
            for (var aspect : aspects) {
                named.addAll(aspect.changed());
                named.addAll(aspect.added());
            }
            for (var component : named.stream().filter(context::isFromSource).toList()) {
                var outcome = components.outcome(component);
                if (outcome instanceof Failed) {
                    resolution = Resolution.FAILED;
                } else if (outcome == null && resolution == Resolution.READY) {
                    resolution = Resolution.WAITING;
                }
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
        var layout = layout(component);
        if (layout == null) {
            context.diagnostics()
                    .on(parameter.parameter())
                    .error("The component " + component.getQualifiedName() + " has no descriptor with its layout, $"
                            + component.getSimpleName() + "$$Component: compile it with ecs-processor");
            return new Failed();
        }
        boolean hasFields = layout.lines().anyMatch(line -> line.startsWith("F "));
        boolean hasAccessors = layout.lines().anyMatch(line -> line.startsWith("A "));
        return new Generated(
                ClassName.of(component).generatedName("Impl"),
                hasFields,
                hasAccessors,
                layout.isEmpty(),
                classFileHash(component, layout));
    }

    // Whether a component is known to be a tag: one of this compilation processed so far, or one of another
    // compilation whose descriptor has an empty layout.
    private boolean isTag(TypeElement component) {
        if (context.isFromSource(component)) {
            return components.outcome(component) instanceof Generated generated && generated.tag();
        }
        var layout = layout(component);
        return layout != null && layout.isEmpty();
    }

    // The descriptor of a component of another compilation, or null without one.
    private @Nullable TypeElement descriptor(TypeElement component) {
        return context.elements()
                .getTypeElement(
                        ClassName.of(component).generatedName("Component").canonicalName());
    }

    // The layout of a component of another compilation, from its descriptor, or null without one.
    private @Nullable String layout(TypeElement component) {
        var descriptor = descriptor(component);
        return descriptor == null
                ? null
                : ElementFilter.fieldsIn(descriptor.getEnclosedElements()).stream()
                        .filter(field -> field.getSimpleName().contentEquals("LAYOUT"))
                        .map(field -> field.getConstantValue())
                        .filter(String.class::isInstance)
                        .map(String.class::cast)
                        .findFirst()
                        .orElse(null);
    }

    // The layout hash of a component of another compilation: its descriptor's LAYOUT_HASH, or, for a descriptor
    // generated before layout hashes existed, the hash of its LAYOUT.
    private long classFileHash(TypeElement component, String layout) {
        var descriptor = descriptor(component);
        if (descriptor != null) {
            for (var field : ElementFilter.fieldsIn(descriptor.getEnclosedElements())) {
                if (field.getSimpleName().contentEquals("LAYOUT_HASH")
                        && field.getConstantValue() instanceof Long hash) {
                    return hash;
                }
            }
        }
        var relation = component.getAnnotationMirrors().stream()
                .anyMatch(
                        mirror -> MoreElements.asType(mirror.getAnnotationType().asElement())
                                .getQualifiedName()
                                .contentEquals(Names.RELATION));
        return LayoutHash.of(relation, layout);
    }

    // The layout hash of every component the members use, by component: from the component step for a component of
    // this compilation, waiting for one not processed yet, and from its descriptor for one of another compilation. A
    // component of another compilation without descriptor is left out: a component parameter reports it, and engine
    // build reports any other use.
    private Resolution resolveLayouts(List<MemberModel> members, Map<TypeElement, Long> hashes) {
        var resolution = Resolution.READY;
        for (var component : members.stream()
                .flatMap(member -> member.usedComponents().stream())
                .distinct()
                .toList()) {
            if (!context.isFromSource(component)) {
                var layout = layout(component);
                if (layout != null) {
                    hashes.put(component, classFileHash(component, layout));
                }
                continue;
            }
            var outcome = components.outcome(component);
            if (outcome instanceof Generated generated) {
                hashes.put(component, generated.layoutHash());
            } else if (outcome instanceof Failed) {
                resolution = Resolution.FAILED;
            } else if (resolution == Resolution.READY) {
                resolution = Resolution.WAITING;
            }
        }
        return resolution;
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
    private void noteStoreWrites(MemberModel member, Map<TypeElement, Generated> resolved) {
        for (var store : member.stores()) {
            if (store.read()) {
                continue;
            }
            for (var parameter : member.components()) {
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

    private void generate(
            TypeElement host,
            List<MemberModel> members,
            Map<TypeElement, Generated> resolved,
            Map<TypeElement, Long> hashes) {
        for (var member : members) {
            var source = switch (member) {
                case SystemModel system -> SystemGenerator.generate(context.elements(), host, system, resolved);
                case ObserverModel observer -> ObserverGenerator.generate(host, observer, resolved);
            };
            context.sources().write(source, host);
        }
        context.sources().write(ContributionGenerator.generate(context, host, members, hashes), host);
    }

    /// Whether the components a host's systems take are all generated, one of this compilation is not processed
    /// yet, or one has an error, already reported.
    private enum Resolution {
        READY,
        WAITING,
        FAILED
    }
}
