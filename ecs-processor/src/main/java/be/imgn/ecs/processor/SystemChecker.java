package be.imgn.ecs.processor;

import be.imgn.ecs.processor.ObserverModel.Event;
import be.imgn.ecs.processor.Placements.Placement;
import be.imgn.ecs.processor.SystemParameter.CommandsParameter;
import be.imgn.ecs.processor.SystemParameter.ComponentParameter;
import be.imgn.ecs.processor.SystemParameter.DeltaParameter;
import be.imgn.ecs.processor.SystemParameter.EntityIdParameter;
import be.imgn.ecs.processor.SystemParameter.QueryParameter;
import be.imgn.ecs.processor.SystemParameter.StoreParameter;
import be.imgn.ecs.processor.SystemParameter.ValueParameter;
import be.imgn.ecs.processor.SystemParameter.WorldParameter;
import be.imgn.gaia.processing.AnnotationReader;
import be.imgn.gaia.processing.Diagnostics;
import be.imgn.gaia.processing.MoreElements;
import be.imgn.gaia.processing.MoreTypes;
import be.imgn.gaia.processing.ProcessingContext;
import be.imgn.gaia.processing.Visibility;
import be.imgn.gaia.processing.source.ClassName;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.ArrayType;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.type.WildcardType;
import org.jspecify.annotations.Nullable;

/// Checks hosts and their system methods, reporting each problem on the host, the method or the parameter.
final class SystemChecker {

    private final ProcessingContext context;
    private final Diagnostics diagnostics;
    private final AspectReader aspects;
    private final Placements placements;
    private final ConstraintChecker constraints;
    private final AccessChecker access;
    private final Predicate<TypeElement> tags;
    private final ValueRegistry values;

    /// Creates a checker.
    ///
    /// @param context the processing context
    /// @param tags tells whether a component is known to be a tag, so that a `@Nullable` tag parameter gets the
    /// tag-parameter error before any aspect check
    /// @param values the value annotations of this compilation, not to report again one with errors
    SystemChecker(ProcessingContext context, Predicate<TypeElement> tags, ValueRegistry values) {
        this.context = context;
        this.tags = tags;
        this.values = values;
        this.diagnostics = context.diagnostics();
        this.aspects = new AspectReader(context);
        this.placements = new Placements(context);
        this.constraints = new ConstraintChecker(context, placements);
        this.access = new AccessChecker(context);
    }

    /// Returns a type as written, without its type annotations, for messages: `java.lang.String` for
    /// `@Nullable String`.
    static String display(TypeMirror type) {
        return switch (type.getKind()) {
            case DECLARED -> {
                var declared = (DeclaredType) type;
                var name = MoreElements.asType(declared.asElement())
                        .getQualifiedName()
                        .toString();
                var arguments = declared.getTypeArguments();
                yield arguments.isEmpty()
                        ? name
                        : name
                                + arguments.stream()
                                        .map(SystemChecker::display)
                                        .collect(Collectors.joining(", ", "<", ">"));
            }
            case ARRAY -> display(((ArrayType) type).getComponentType()) + "[]";
            case WILDCARD -> {
                var wildcard = (WildcardType) type;
                var extendsBound = wildcard.getExtendsBound();
                var superBound = wildcard.getSuperBound();
                yield extendsBound != null
                        ? "? extends " + display(extendsBound)
                        : superBound != null ? "? super " + display(superBound) : "?";
            }
            case BOOLEAN, BYTE, SHORT, CHAR, INT, LONG, FLOAT, DOUBLE ->
                type.getKind().name().toLowerCase(Locale.ROOT);
            default -> type.toString();
        };
    }

    /// Returns the error for a tag taken as a component parameter.
    static String tagParameter(TypeElement tag) {
        var name = tag.getSimpleName();
        return name + " is a tag, which has no value to pass to a system: use Store<" + name + "> to test, add or"
                + " remove it";
    }

    /// Returns the component a type names, or `null` if it is not a component.
    static @Nullable TypeElement componentOf(TypeMirror type) {
        if (type.getKind() != TypeKind.DECLARED) {
            return null;
        }
        var element = MoreElements.asType(((DeclaredType) type).asElement());
        return MoreElements.isAnnotatedWith(element, Names.COMPONENT) ? element : null;
    }

    /// Returns whether a parameter's type is annotated `@Nullable`.
    static boolean isNullable(VariableElement parameter) {
        return isNullable(parameter.asType());
    }

    /// Returns whether a type is annotated `@Nullable`.
    static boolean isNullable(TypeMirror type) {
        return type.getAnnotationMirrors().stream()
                .anyMatch(annotation -> MoreTypes.isType(annotation.getAnnotationType(), Names.NULLABLE));
    }

    /// Checks a host class, and returns whether it is valid.
    ///
    /// @param host the host
    /// @param members what it declares, for messages: `systems`, `observers` or `systems and observers`
    boolean checkHost(TypeElement host, String members) {
        var problem = hostProblem(host);
        if (problem != null) {
            diagnostics.on(host).error(problem);
            return false;
        }
        var intercepting = context.elements().getAllAnnotationMirrors(host).stream()
                .filter(annotation -> MoreElements.isAnnotatedWith(
                        annotation.getAnnotationType().asElement(), Names.INTERCEPTING_ANNOTATION))
                .toList();
        intercepting.forEach(annotation -> diagnostics
                .on(host)
                .error("The intercepting annotation " + annotation
                        + " on the host " + host.getSimpleName() + " would intercept its " + members + ", and"
                        + " interception allocates on every call: remove it, or move the " + members
                        + " to another class"));
        return intercepting.isEmpty();
    }

    private static @Nullable String hostProblem(TypeElement host) {
        var name = host.getSimpleName();
        String problem = null;
        if (host.getKind() == ElementKind.INTERFACE || host.getModifiers().contains(Modifier.ABSTRACT)) {
            problem = "A host of systems cannot be abstract: inject creates " + name;
        } else if (!host.getTypeParameters().isEmpty()) {
            problem = "A host of systems cannot be generic";
        } else if (MoreElements.isInnerClass(host)) {
            problem = "A host of systems cannot be an inner class: make " + name + " static";
        } else if (MoreElements.effectiveVisibility(host) == Visibility.PRIVATE) {
            problem = "A host of systems cannot be private";
        }
        return problem;
    }

    /// Checks a system method, and returns its model, or empty after reporting its problems.
    Optional<SystemModel> check(ExecutableElement method) {
        boolean valid = checkMethod(method, "system");
        boolean standalone = Placements.isStandalone(method);
        Placement placement = null;
        if (standalone) {
            valid &= checkStandalone(method);
        } else {
            placement = placement(method);
            valid &= placement != null;
        }
        var interval = interval(method);
        valid &= interval >= 0;
        var models = parameters(method);
        var sources = aspects.read(method);
        var constraints = constraints(method, standalone, placement);
        var provision = provision(method);
        if (!valid || models == null || sources == null || constraints == null || !provision.valid()) {
            return Optional.empty();
        }
        var aspect = systemAspect(method, models, sources);
        if (aspect == null || !checkProvider(method, provision.provision(), aspect)) {
            return Optional.empty();
        }
        var group = placement == null ? null : placement.group();
        var accessModel = access.check(method, models, aspect, group, provision.provision() != null);
        if (accessModel == null) {
            return Optional.empty();
        }
        return Optional.of(new SystemModel(
                method,
                group,
                placement == null ? null : placement.phase(),
                models,
                MoreElements.isAnnotatedWith(method, Names.FLUSH),
                aspect,
                interval,
                constraints,
                provision.provision(),
                accessModel));
    }

    /// Checks an observer method, and returns its model, or empty after reporting its problems.
    Optional<ObserverModel> checkObserver(ExecutableElement method) {
        boolean valid = checkMethod(method, "observer");
        var annotations = Placements.observerAnnotations(method);
        var event = event(annotations.getFirst());
        if (annotations.size() > 1) {
            diagnostics
                    .on(method)
                    .error("An observer reacts to one event, and " + method.getSimpleName() + " has "
                            + annotations.stream()
                                    .map(SystemChecker::event)
                                    .map(Event::display)
                                    .collect(Collectors.joining(" and "))
                            + ": keep one, or split " + method.getSimpleName() + " into one observer per event");
            valid = false;
        }
        valid &= checkObserverOnly(method);
        valid &= checkObserverParameters(method, event);
        var models = parameters(method);
        var sources = aspects.read(method);
        if (!valid || models == null || sources == null) {
            return Optional.empty();
        }
        var observed = observed(method, event, models);
        if (!observed.valid()) {
            return Optional.empty();
        }
        var aspect = observerAspect(method, models, sources, observed.component());
        return aspect == null
                ? Optional.empty()
                : Optional.of(new ObserverModel(method, event, observed.component(), models, aspect));
    }

    private static Event event(String annotation) {
        for (var event : Event.values()) {
            if (event.annotation().equals(annotation)) {
                return event;
            }
        }
        throw new IllegalArgumentException(annotation);
    }

    // What makes a method a system has no meaning on an observer, which no group runs: a group or phase annotation,
    // @Standalone, @Interval, @Flush, @Before or @After; nor has a value annotation, since only a system provides a
    // value. Each is reported on its annotation; returns whether there is none.
    private boolean checkObserverOnly(ExecutableElement method) {
        var name = method.getSimpleName();
        var misplaced = new ArrayList<AnnotationMirror>(placements.annotations(method));
        for (var annotation : List.of(
                Names.STANDALONE,
                Names.INTERVAL,
                Names.FLUSH,
                Names.BEFORE,
                Names.AFTER,
                Names.READS,
                Names.WRITES,
                Names.PARALLEL)) {
            context.annotations(method, annotation).forEach(reader -> misplaced.add(reader.mirror()));
        }
        for (var annotation : misplaced) {
            var simpleName = "@" + annotation.getAnnotationType().asElement().getSimpleName();
            diagnostics
                    .on(method)
                    .annotation(annotation)
                    .error(simpleName + " applies to systems, and " + name + " is an observer, which runs when the"
                            + " changes it observes are applied, in no group: remove " + simpleName);
        }
        var values = context.annotationsAnnotatedWith(method, Names.VALUE_ANNOTATION);
        for (var reader : values) {
            var simpleName =
                    "@" + reader.mirror().getAnnotationType().asElement().getSimpleName();
            diagnostics
                    .on(method)
                    .annotation(reader.mirror())
                    .error(simpleName + " would make " + name + " provide a value, and an observer provides none:"
                            + " move the provision to a system, or remove " + simpleName);
        }
        return misplaced.isEmpty() && values.isEmpty();
    }

    // An observer has no delta, and a removal observer reads its components as they were before the change, so each
    // is @Read. Returns whether every parameter complies.
    private boolean checkObserverParameters(ExecutableElement method, Event event) {
        var valid = true;
        for (var parameter : method.getParameters()) {
            if (MoreElements.isAnnotatedWith(parameter, Names.DELTA)) {
                diagnostics
                        .on(parameter)
                        .error("An observer runs when the changes it observes are applied, not per tick, so it has no"
                                + " delta: remove @Delta " + parameter.getSimpleName());
                valid = false;
            } else if ((event == Event.REMOVE || event == Event.DESTROY)
                    && componentOf(parameter.asType()) != null
                    && !MoreElements.isAnnotatedWith(parameter, Names.READ)) {
                diagnostics
                        .on(parameter)
                        .error(event.display() + " observers read the values captured before the change, which they"
                                + " cannot write, and " + parameter.getSimpleName()
                                + " is not @Read: annotate it @Read");
                valid = false;
            }
        }
        return valid;
    }

    // The component an addition or removal observer observes: its annotation's value, or else its first component
    // parameter, never @Nullable. Null for a creation or destruction observer.
    private ObservedCheck observed(ExecutableElement method, Event event, List<SystemParameter> models) {
        if (!event.observesComponent()) {
            return new ObservedCheck(null, true);
        }
        var reader = context.annotation(method, event.annotation()).orElseThrow();
        var components = models.stream()
                .filter(ComponentParameter.class::isInstance)
                .map(ComponentParameter.class::cast)
                .toList();
        return reader.raw("value").getValue() instanceof TypeMirror type && type.getKind() != TypeKind.VOID
                ? named(method, event, reader, type, components)
                : firstParameter(method, event, reader, components);
    }

    // The component an observer's annotation names: a component, and no @Nullable parameter of the observer.
    private ObservedCheck named(
            ExecutableElement method,
            Event event,
            AnnotationReader reader,
            TypeMirror type,
            List<ComponentParameter> components) {
        var component = componentOf(type);
        if (component == null) {
            diagnostics
                    .on(method)
                    .annotation(reader.mirror())
                    .attribute("value")
                    .error(event.display() + " observes a component, and " + display(type) + " is not one: name a"
                            + " @Component class");
            return new ObservedCheck(null, false);
        }
        var valid = true;
        for (var parameter : components) {
            if (parameter.nullable() && parameter.component().equals(component)) {
                diagnostics
                        .on(parameter.parameter())
                        .error(method.getSimpleName() + " observes " + component.getSimpleName() + ", which every"
                                + " entity it sees has, so "
                                + parameter.parameter().getSimpleName() + " is never"
                                + " null: remove @Nullable");
                valid = false;
            }
        }
        return new ObservedCheck(valid ? component : null, valid);
    }

    // The component an observer's first component parameter takes, which is never @Nullable, when its annotation
    // names none.
    private ObservedCheck firstParameter(
            ExecutableElement method, Event event, AnnotationReader reader, List<ComponentParameter> components) {
        var name = method.getSimpleName();
        if (components.isEmpty()) {
            diagnostics
                    .on(method)
                    .annotation(reader.mirror())
                    .error(event.display() + " observes its first component parameter, or the component its value"
                            + " names, and " + name + " has neither: add a component parameter, or name the"
                            + " component, " + event.display() + "(C.class)");
            return new ObservedCheck(null, false);
        }
        var first = components.getFirst();
        if (first.nullable()) {
            diagnostics
                    .on(first.parameter())
                    .error(event.display() + " observes " + first.component().getSimpleName() + ", the type of "
                            + name + "'s first component parameter "
                            + first.parameter().getSimpleName()
                            + ", which is therefore never null: remove @Nullable, or name the observed component, "
                            + event.display() + "(C.class)");
            return new ObservedCheck(null, false);
        }
        return new ObservedCheck(first.component(), true);
    }

    // The aspect of an observer: its observed component first, then its non-null component parameters, its aspect
    // annotations and its change filters; null after reporting a parameter the aspect excludes or makes required, or
    // an aspect that can never match. An observer has no kind rule: it runs on events, whatever its aspect.
    private @Nullable AspectModel observerAspect(
            ExecutableElement method,
            List<SystemParameter> models,
            AspectReader.Sources sources,
            @Nullable TypeElement observed) {
        var components = models.stream()
                .filter(ComponentParameter.class::isInstance)
                .map(ComponentParameter.class::cast)
                .toList();
        var all = new LinkedHashMap<String, TypeElement>();
        if (observed != null) {
            all.put(observed.getQualifiedName().toString(), observed);
        }
        var taken = new HashSet<String>();
        var valid = requireComponents(components, sources, all, taken, "observer");
        sources.with().forEach(all::putIfAbsent);
        filters(sources).forEach(all::putIfAbsent);
        valid &= checkChangedTags(method, sources);
        valid &= checkPossible(method, "the observer " + method.getSimpleName(), all, sources, taken);
        return valid ? aspect(all, sources) : null;
    }

    // The value a system provides, from its value annotation, if any: one, with a return type of exactly its type, and
    // not consumed by the system itself.
    private ProvisionCheck provision(ExecutableElement method) {
        var annotations = context.annotationsAnnotatedWith(method, Names.VALUE_ANNOTATION);
        if (annotations.isEmpty()) {
            return new ProvisionCheck(null, true);
        }
        var name = method.getSimpleName();
        if (annotations.size() > 1) {
            diagnostics
                    .on(method)
                    .error("A system provides one value, and " + name + " has " + annotations.size()
                            + " value annotations: keep one");
            return new ProvisionCheck(null, false);
        }
        return provided(method, annotations.getFirst().mirror());
    }

    // The value a value annotation on a system makes it provide, checked.
    private ProvisionCheck provided(ExecutableElement method, AnnotationMirror mirror) {
        var name = method.getSimpleName();
        var value = value(method, mirror);
        if (value == null) {
            return new ProvisionCheck(null, false);
        }
        var returned = method.getReturnType();
        boolean nullable = isNullable(returned);
        String problem = null;
        if (!sameType(returned, value.type())) {
            problem = name + " provides " + value.display() + ", whose value is a " + display(value.type())
                    + ", and returns " + display(returned) + ": return exactly " + display(value.type());
        } else if (nullable && returned.getKind().isPrimitive()) {
            problem = name + " provides " + value.display() + ", whose value is a " + display(returned)
                    + ", which is never null: remove @Nullable";
        }
        if (problem != null) {
            diagnostics.on(method).annotation(mirror).error(problem);
            return new ProvisionCheck(null, false);
        }
        var valid = true;
        for (var parameter : method.getParameters()) {
            if (context.annotationsAnnotatedWith(parameter, Names.VALUE_ANNOTATION).stream()
                    .anyMatch(reader ->
                            reader.mirror().getAnnotationType().asElement().equals(value.annotation()))) {
                diagnostics
                        .on(parameter)
                        .error(name + " provides " + value.display() + " and takes it as " + parameter.getSimpleName()
                                + ", and a provider cannot consume the value it provides: remove the parameter");
                valid = false;
            }
        }
        return new ProvisionCheck(valid ? new SystemModel.Provision(value, nullable) : null, valid);
    }

    // A provider runs once per tick, with no entity: the kind rule makes it a no-entity system. Returns whether it is.
    private boolean checkProvider(
            ExecutableElement method, SystemModel.@Nullable Provision provision, AspectModel aspect) {
        if (provision == null || !aspect.hasRequirement()) {
            return true;
        }
        var name = method.getSimpleName();
        diagnostics
                .on(method)
                .error(name + " provides " + provision.value().display() + ", and a provider runs once per tick, with"
                        + " no entity, while " + name + " requires components and runs per entity: remove its"
                        + " component parameters and requirements, or move the provision to a system of its own");
        return false;
    }

    // The value of a value annotation on a method or a parameter, or null if it has errors: its declaration's,
    // reported by the value step, or, for one of a class file, a missing descriptor, reported here.
    private @Nullable ValueModel value(Element element, AnnotationMirror mirror) {
        var annotation = MoreElements.asType(mirror.getAnnotationType().asElement());
        if (context.isFromSource(annotation)) {
            return values.isInvalid(annotation) ? null : ValueModel.of(context, annotation);
        }
        var descriptor = ValueModel.descriptor(annotation);
        if (context.elements().getTypeElement(descriptor.canonicalName()) == null) {
            diagnostics
                    .on(element)
                    .annotation(mirror)
                    .error("The value annotation @" + annotation.getSimpleName() + " has no descriptor, "
                            + descriptor.simpleName() + ": compile it with ecs-processor");
            return null;
        }
        return ValueModel.of(context, annotation);
    }

    // Exactly the type of a value: the same primitive, or the same reference type, type annotations aside.
    private boolean sameType(TypeMirror type, TypeMirror valueType) {
        if (type.getKind().isPrimitive() || valueType.getKind().isPrimitive()) {
            return type.getKind() == valueType.getKind();
        }
        return type.getKind() != TypeKind.VOID && context.isSameType(type, valueType);
    }

    // The models of a method's parameters, or null after reporting a problem with one: every parameter is checked.
    private @Nullable List<SystemParameter> parameters(ExecutableElement method) {
        var parameters = new Parameters();
        var models = new ArrayList<SystemParameter>();
        var valid = true;
        for (var parameter : method.getParameters()) {
            var model = parameters.check(parameter);
            if (model == null) {
                valid = false;
            } else {
                models.add(model);
            }
        }
        return valid ? models : null;
    }

    // The ordering constraints of a system: none for a standalone system, which has none to check; null after
    // reporting a problem, or when the system has no placement to check them against.
    private @Nullable List<ConstraintModel> constraints(
            ExecutableElement method, boolean standalone, @Nullable Placement placement) {
        if (standalone) {
            return List.of();
        }
        return placement == null ? null : constraints.check(method, placement);
    }

    // A standalone system is in no group: a group or phase annotation, an ordering constraint or @Flush on it, each
    // reported on that annotation. Returns whether there is none.
    private boolean checkStandalone(ExecutableElement method) {
        var name = method.getSimpleName();
        var valid = true;
        for (var annotation : placements.annotations(method)) {
            var simpleName = annotation.getAnnotationType().asElement().getSimpleName();
            diagnostics
                    .on(method)
                    .annotation(annotation)
                    .error("@Standalone and @" + simpleName + " both annotate " + name + ", and a standalone system"
                            + " is in no group: keep one of them");
            valid = false;
        }
        for (var annotation : List.of(Names.BEFORE, Names.AFTER)) {
            for (var reader : context.annotations(method, annotation)) {
                var simpleName =
                        "@" + reader.mirror().getAnnotationType().asElement().getSimpleName();
                diagnostics
                        .on(method)
                        .annotation(reader.mirror())
                        .error(simpleName + " orders systems of a group, and " + name + " is @Standalone, which runs"
                                + " only when ticked through its handle: remove " + simpleName);
                valid = false;
            }
        }
        var flush = context.annotation(method, Names.FLUSH).orElse(null);
        if (flush != null) {
            diagnostics
                    .on(method)
                    .annotation(flush.mirror())
                    .error("@Flush places a flush point in a group's tick, and " + name + " is @Standalone, whose"
                            + " commands are applied at the end of its own tick: remove @Flush");
            valid = false;
        }
        return valid;
    }

    // Where a system runs, or null after reporting a method with several group or phase annotations, or one whose
    // phase cannot place it. A phase of this compilation that cannot is reported by the phase step; one of a class
    // file needs its descriptor, which a processor generated only if the phase is valid.
    private @Nullable Placement placement(ExecutableElement method) {
        var annotations = placements.annotations(method);
        if (annotations.size() > 1) {
            diagnostics
                    .on(method)
                    .error("A system has one group or phase, and " + method.getSimpleName() + " has "
                            + annotations.size() + " group or phase annotations: keep one");
            return null;
        }
        var annotation = annotations.getFirst();
        var type = MoreElements.asType(annotation.getAnnotationType().asElement());
        var placement = placements.placement(annotation);
        if (context.isFromSource(type) || (placement != null && !Placements.isPhase(type))) {
            return placement;
        }
        var descriptor = ClassName.of(type).generatedName("Phase");
        String problem = null;
        if (placement == null) {
            problem = "The phase @" + type.getSimpleName() + " cannot place " + method.getSimpleName()
                    + ": its group is not a @GroupingAnnotation, or it is marked both a group and a phase; recompile @"
                    + type.getSimpleName();
        } else if (context.elements().getTypeElement(descriptor.canonicalName()) == null) {
            problem = "The phase @" + type.getSimpleName() + " has no descriptor, " + descriptor.simpleName()
                    + ": compile it with ecs-processor";
        }
        if (problem != null) {
            diagnostics.on(method).annotation(annotation).error(problem);
            return null;
        }
        return placement;
    }

    // The amount of an @Interval, 0 without one, or -1 after reporting one that is not positive and finite.
    private float interval(ExecutableElement method) {
        var reader = context.annotation(method, Names.INTERVAL).orElse(null);
        if (reader == null) {
            return 0;
        }
        float amount = reader.value("value", Float.class);
        if (amount > 0 && Float.isFinite(amount)) {
            return amount;
        }
        diagnostics
                .on(method)
                .annotation(reader.mirror())
                .attribute("value")
                .error("An interval is a positive, finite amount of delta, and @Interval(" + amount + ") on "
                        + method.getSimpleName() + " is not: give it an amount above 0");
        return -1;
    }

    // The aspect of a system: its non-null component parameters and its aspect annotations; null after reporting a
    // parameter the aspect excludes or makes required, an aspect that can never match, or a system the kind rule
    // rejects.
    private @Nullable AspectModel systemAspect(
            ExecutableElement method, List<SystemParameter> models, AspectReader.Sources sources) {
        var components = models.stream()
                .filter(ComponentParameter.class::isInstance)
                .map(ComponentParameter.class::cast)
                .toList();
        var all = new LinkedHashMap<String, TypeElement>();
        var taken = new HashSet<String>();
        var valid = requireComponents(components, sources, all, taken, "system");
        sources.with().forEach(all::putIfAbsent);
        filters(sources).forEach(all::putIfAbsent);
        valid &= checkChangedTags(method, sources);
        var name = "the system " + method.getSimpleName();
        valid &= checkPossible(method, name, all, sources, taken);
        var aspect = aspect(all, sources);
        if (!aspect.hasRequirement()) {
            valid &= checkNoEntity(method, components, aspect);
        }
        return valid ? aspect : null;
    }

    // Adds the non-null component parameters to the required components and the names of all of them to taken;
    // reports a parameter the aspect excludes, and a @Nullable one it requires. Returns whether there is none. The kind
    // is "system" or "observer", for messages.
    private boolean requireComponents(
            List<ComponentParameter> components,
            AspectReader.Sources sources,
            Map<String, TypeElement> all,
            Set<String> taken,
            String kind) {
        var valid = true;
        for (var parameter : components) {
            var name = parameter.component().getQualifiedName().toString();
            var simpleName = parameter.component().getSimpleName();
            taken.add(name);
            if (!parameter.nullable()) {
                all.putIfAbsent(name, parameter.component());
            }
            if (sources.without().containsKey(name)) {
                diagnostics
                        .on(parameter.parameter())
                        .error(parameter.parameter().getSimpleName() + " takes " + simpleName
                                + ", which the aspect excludes, so the " + kind + " could never run: remove the"
                                + " parameter or the exclusion");
                valid = false;
            } else if (parameter.nullable() && sources.with().containsKey(name)) {
                diagnostics
                        .on(parameter.parameter())
                        .error(simpleName + " is required by the aspect, so "
                                + parameter.parameter().getSimpleName() + " is never null: remove @Nullable");
                valid = false;
            } else if (parameter.nullable() && filters(sources).containsKey(name)) {
                diagnostics
                        .on(parameter.parameter())
                        .error(simpleName + " is listed in @Changed or @Added, which imply @With, so "
                                + parameter.parameter().getSimpleName() + " is never null: remove @Nullable");
                valid = false;
            }
        }
        return valid;
    }

    // The kind rule: a system with no non-null component parameter and no requirement runs once per tick, with no
    // entity, so it takes no component, excludes nothing and has no entity handle. Returns whether it is valid.
    private boolean checkNoEntity(ExecutableElement method, List<ComponentParameter> components, AspectModel aspect) {
        var name = method.getSimpleName();
        var requirement = "require a component with @With, @WithAny or an aspect annotation";
        if (!components.isEmpty()) {
            diagnostics
                    .on(method)
                    .error("Every component parameter of " + name + " is @Nullable, and its aspect requires nothing,"
                            + " so " + name + " would be a no-entity system, which runs once per tick with no entity:"
                            + " make one parameter non-null, or " + requirement);
            return false;
        }
        if (!aspect.none().isEmpty()) {
            diagnostics
                    .on(method)
                    .error("The aspect of " + name + " requires nothing and only excludes, so " + name + " would be a"
                            + " no-entity system, which runs once per tick with no entity to exclude: " + requirement
                            + ", or remove the exclusions");
            return false;
        }
        var entityIds = method.getParameters().stream()
                .filter(parameter -> MoreElements.isAnnotatedWith(parameter, Names.ENTITY_ID))
                .toList();
        entityIds.forEach(parameter -> diagnostics
                .on(parameter)
                .error(name + " is a no-entity system, which runs once per tick with no entity, so @EntityId "
                        + parameter.getSimpleName() + " has no entity to take: remove it, or add a component"
                        + " parameter"));
        return entityIds.isEmpty();
    }

    // Reports, on an element, the classes both required and excluded (but those of the names already reported) and an
    // any whose alternatives are all excluded; returns whether the aspect can match.
    private boolean checkPossible(
            Element element,
            String name,
            Map<String, TypeElement> all,
            AspectReader.Sources sources,
            Set<String> reported) {
        var valid = true;
        for (var required : all.entrySet()) {
            if (sources.without().containsKey(required.getKey()) && !reported.contains(required.getKey())) {
                diagnostics
                        .on(element)
                        .error("The aspect of " + name + " both requires and excludes "
                                + required.getValue().getSimpleName() + ", so it can never match: keep one");
                valid = false;
            }
        }
        if (!sources.withAny().isEmpty()
                && sources.without().keySet().containsAll(sources.withAny().keySet())) {
            diagnostics
                    .on(element)
                    .error("The aspect of " + name + " excludes every @WithAny alternative, so it can never match:"
                            + " keep one alternative out of the exclusions");
            valid = false;
        }
        return valid;
    }

    private static AspectModel aspect(Map<String, TypeElement> all, AspectReader.Sources sources) {
        return new AspectModel(
                List.copyOf(all.values()),
                List.copyOf(sources.without().values()),
                List.copyOf(sources.withAny().values()),
                List.copyOf(sources.changed().values()),
                List.copyOf(sources.added().values()));
    }

    // The components of the change filters, @Changed then @Added, which each imply @With.
    private static Map<String, TypeElement> filters(AspectReader.Sources sources) {
        var filters = new LinkedHashMap<>(sources.changed());
        sources.added().forEach(filters::putIfAbsent);
        return filters;
    }

    // A tag has no value that can change: @Changed naming one is reported on the annotation. Returns whether there is
    // none. A tag of this compilation not processed yet is not known here: its host waits for it.
    private boolean checkChangedTags(Element element, AspectReader.Sources sources) {
        var valid = true;
        for (var component : sources.changed().values()) {
            if (!tags.test(component)) {
                continue;
            }
            var name = component.getSimpleName();
            var reader = context.annotation(element, Names.CHANGED).orElseThrow();
            diagnostics
                    .on(element)
                    .annotation(reader.mirror())
                    .attribute("value")
                    .error("@Changed names " + name + ", a tag, which has no value that can change: use @Added(" + name
                            + ".class) to see it added");
            valid = false;
        }
        return valid;
    }

    // The aspect of a Query parameter, or null after reporting one that can never match or that requires nothing.
    private @Nullable AspectModel queryAspect(VariableElement parameter, AspectReader.Sources sources) {
        var name = "the Query " + parameter.getSimpleName();
        var all = new LinkedHashMap<>(sources.with());
        filters(sources).forEach(all::putIfAbsent);
        var valid = checkPossible(parameter, name, all, sources, Set.of());
        valid &= checkChangedTags(parameter, sources);
        var aspect = aspect(all, sources);
        if (!aspect.hasRequirement()) {
            diagnostics
                    .on(parameter)
                    .error("The Query " + parameter.getSimpleName() + " needs an aspect that requires a component,"
                            + " with @With, @WithAny or an aspect annotation: without one, it would hold every"
                            + " entity");
            valid = false;
        }
        return valid ? aspect : null;
    }

    // The checks systems and observers share; kind is "system" or "observer", for messages.
    private boolean checkMethod(ExecutableElement method, String kind) {
        var problems = new ArrayList<String>();
        var modifiers = method.getModifiers();
        var article = "observer".equals(kind) ? "An " : "A ";
        if (modifiers.contains(Modifier.STATIC)) {
            problems.add(article + kind + " method cannot be static: it runs on its host");
        }
        if (modifiers.contains(Modifier.PRIVATE)) {
            problems.add(article + kind + " method cannot be private, since the generated " + kind + " calls it");
        }
        if (modifiers.contains(Modifier.ABSTRACT)) {
            problems.add(article + kind + " method cannot be abstract");
        }
        if (!method.getTypeParameters().isEmpty()) {
            problems.add(article + kind + " method cannot be generic");
        }
        if (method.getReturnType().getKind() != TypeKind.VOID) {
            if ("observer".equals(kind)) {
                problems.add("An observer method returns void, and " + method.getSimpleName() + " returns "
                        + display(method.getReturnType()) + ": return void");
            } else if (context.annotationsAnnotatedWith(method, Names.VALUE_ANNOTATION)
                    .isEmpty()) {
                problems.add("A system method returns void, unless it provides a value: return void, or annotate "
                        + method.getSimpleName() + " with the value annotation of the value it returns");
            }
        }
        if (method.getThrownTypes().stream().anyMatch(this::isChecked)) {
            problems.add(article + kind + " method cannot declare checked exceptions");
        }
        context.annotationsAnnotatedWith(method, Names.INTERCEPTING_ANNOTATION)
                .forEach(annotation -> problems.add("The intercepting annotation " + annotation.mirror()
                        + " would intercept the " + kind + " " + method.getSimpleName()
                        + ", and interception allocates on every call: remove it"));
        problems.forEach(problem -> diagnostics.on(method).error(problem));
        return problems.isEmpty();
    }

    private boolean isChecked(TypeMirror type) {
        return !context.isSubtype(type, RuntimeException.class) && !context.isSubtype(type, Error.class);
    }

    /// Checks the parameters of one method in turn, remembering what the earlier ones took.
    private final class Parameters {

        private final Set<String> components = new HashSet<>();
        private final Map<String, Boolean> stores = new HashMap<>();
        private boolean delta;
        private boolean entityId;
        private boolean world;
        private boolean commands;

        /// Returns the model of a parameter, or `null` after reporting its problem.
        @Nullable
        SystemParameter check(VariableElement parameter) {
            var type = parameter.asType();
            boolean read = MoreElements.isAnnotatedWith(parameter, Names.READ);
            boolean nullable = isNullable(parameter);
            var values = context.annotationsAnnotatedWith(parameter, Names.VALUE_ANNOTATION);
            if (!values.isEmpty()) {
                return value(parameter, values, nullable);
            }
            if (MoreTypes.isType(type, Names.QUERY)) {
                return query(parameter, read, nullable);
            }
            boolean isDelta = MoreElements.isAnnotatedWith(parameter, Names.DELTA);
            boolean isEntityId = MoreElements.isAnnotatedWith(parameter, Names.ENTITY_ID);
            if (misplaced(parameter, nullable, isDelta || isEntityId)) {
                return null;
            }
            return isDelta || isEntityId ? annotated(parameter, read, isDelta) : typed(parameter, read, nullable);
        }

        // Reports the aspect annotations of a parameter that is not a Query, and @Nullable on a parameter that is
        // never null; returns whether there was one.
        private boolean misplaced(VariableElement parameter, boolean nullable, boolean annotated) {
            var type = parameter.asType();
            var annotations = aspects.annotations(parameter);
            for (var annotation : annotations) {
                diagnostics
                        .on(parameter)
                        .annotation(annotation)
                        .error("@" + annotation.getAnnotationType().asElement().getSimpleName()
                                + " applies to system methods and their Query parameters, and "
                                + parameter.getSimpleName()
                                + " is a " + display(type)
                                + ": move it to the method or to a Query parameter, or remove it");
            }
            if (!annotations.isEmpty()) {
                return true;
            }
            if (nullable
                    && (annotated
                            || MoreTypes.isType(type, Names.WORLD)
                            || MoreTypes.isType(type, Names.COMMANDS)
                            || MoreTypes.isType(type, Names.STORE)
                            || MoreTypes.isType(type, Names.RELATION_STORE))) {
                report(
                        parameter,
                        "@Nullable applies to component parameters, null on the entities without the component, and "
                                + parameter.getSimpleName() + " is never null: remove @Nullable");
                return true;
            }
            return false;
        }

        // A Query, read-only and never null, with the aspect of its annotations.
        private @Nullable SystemParameter query(VariableElement parameter, boolean read, boolean nullable) {
            if (read) {
                return report(parameter, "A Query only reads: remove @Read from " + parameter.getSimpleName());
            }
            if (nullable) {
                return report(
                        parameter,
                        "A Query parameter is never null: remove @Nullable from " + parameter.getSimpleName());
            }
            var sources = aspects.read(parameter);
            if (sources == null) {
                return null;
            }
            var aspect = queryAspect(parameter, sources);
            return aspect == null ? null : new QueryParameter(parameter, aspect);
        }

        // A value parameter: one value annotation, alone but for @Nullable on a reference value, and exactly the
        // value's type.
        private @Nullable SystemParameter value(
                VariableElement parameter, List<AnnotationReader> annotations, boolean nullable) {
            var problem = annotationProblem(parameter, annotations);
            if (problem != null) {
                return report(parameter, problem);
            }
            var mirror = annotations.getFirst().mirror();
            var value = misplaced(parameter, false, false) ? null : SystemChecker.this.value(parameter, mirror);
            if (value == null) {
                return null;
            }
            problem = typeProblem(parameter, value, nullable);
            return problem == null ? new ValueParameter(parameter, value, nullable) : report(parameter, problem);
        }

        // Two value annotations, or one with @Delta, @EntityId or @Read.
        private static @Nullable String annotationProblem(
                VariableElement parameter, List<AnnotationReader> annotations) {
            var name = parameter.getSimpleName();
            if (annotations.size() > 1) {
                return "A value parameter takes one value, and " + name + " has " + annotations.size()
                        + " value annotations: keep one";
            }
            var display = "@"
                    + annotations
                            .getFirst()
                            .mirror()
                            .getAnnotationType()
                            .asElement()
                            .getSimpleName();
            for (var other : List.of(Names.DELTA, Names.ENTITY_ID, Names.READ)) {
                if (MoreElements.isAnnotatedWith(parameter, other)) {
                    var simpleName = "@" + other.substring(other.lastIndexOf('.') + 1);
                    return display + " and " + simpleName + " both annotate " + name + ", which takes the value only:"
                            + " remove " + simpleName;
                }
            }
            return null;
        }

        // A type other than exactly the value's, or @Nullable on a primitive value.
        private @Nullable String typeProblem(VariableElement parameter, ValueModel value, boolean nullable) {
            var type = parameter.asType();
            if (!sameType(type, value.type())) {
                return parameter.getSimpleName() + " consumes " + value.display() + ", whose value is a "
                        + display(value.type()) + ", and is a " + display(type) + ": declare it "
                        + display(value.type());
            }
            return nullable && type.getKind().isPrimitive()
                    ? "@Nullable applies to a reference value, and " + value.display() + "'s is a " + display(type)
                            + ", which is never null: remove @Nullable"
                    : null;
        }

        // A parameter without @Delta or @EntityId, known by its type.
        private @Nullable SystemParameter typed(VariableElement parameter, boolean read, boolean nullable) {
            var type = parameter.asType();
            if (MoreTypes.isType(type, Names.WORLD)) {
                return world(parameter, read);
            }
            if (MoreTypes.isType(type, Names.COMMANDS)) {
                return commands(parameter, read);
            }
            boolean relationStore = MoreTypes.isType(type, Names.RELATION_STORE);
            if (relationStore || MoreTypes.isType(type, Names.STORE)) {
                return store(parameter, (DeclaredType) type, read, relationStore);
            }
            var component = componentOf(type);
            return component == null
                    ? report(parameter, notComponent(parameter, read))
                    : component(parameter, component, read, nullable);
        }

        private static String notComponent(VariableElement parameter, boolean read) {
            var type = parameter.asType();
            if (type.getKind().isPrimitive()) {
                return "A primitive system parameter is the delta, @Delta float, the entity handle, @EntityId long, or"
                        + " a value, with its value annotation: annotate " + parameter.getSimpleName();
            }
            return read
                    ? "@Read applies to component and Store parameters, and " + display(type) + " is not a component"
                    : "A system parameter is a component, World, Commands, Store<C>, Query, @Delta float, @EntityId"
                            + " long or a value, @V T, and " + parameter.getSimpleName() + " is a " + display(type);
        }

        private @Nullable SystemParameter world(VariableElement parameter, boolean read) {
            if (read) {
                return report(parameter, "@Read applies to component and Store parameters, and World is neither");
            }
            boolean first = !world;
            world = true;
            return once(parameter, first, "World", new WorldParameter());
        }

        private @Nullable SystemParameter commands(VariableElement parameter, boolean read) {
            if (read) {
                return report(
                        parameter,
                        "@Read applies to component and Store parameters, and Commands is neither: a system's"
                                + " buffer is never read-only");
            }
            boolean first = !commands;
            commands = true;
            return once(parameter, first, "Commands", new CommandsParameter());
        }

        // A Store<C> or, for a relationship, a RelationStore<C>; a method takes one store per component.
        private @Nullable SystemParameter store(
                VariableElement parameter, DeclaredType type, boolean read, boolean relationStore) {
            var arguments = type.getTypeArguments();
            var argument = arguments.isEmpty() ? null : arguments.getFirst();
            var component = argument == null ? null : componentOf(argument);
            var kind = relationStore ? "RelationStore" : "Store";
            if (component == null) {
                return report(parameter, storeProblem(parameter, argument, kind));
            }
            var name = component.getQualifiedName().toString();
            if (relationStore && !MoreElements.isAnnotatedWith(component, Names.RELATION)) {
                return report(
                        parameter,
                        "A RelationStore holds a relationship, a @Relation component, and " + name
                                + " is not one: use Store<" + component.getSimpleName() + ">");
            }
            var earlier = stores.putIfAbsent(name, relationStore);
            if (earlier != null) {
                return report(
                        parameter,
                        earlier == relationStore
                                ? kind + "<" + name + "> appears twice among the parameters of a system, @Read or"
                                        + " not: one store reaches every entity's " + component.getSimpleName()
                                : "Store<" + name + "> and RelationStore<" + name + "> both appear among the"
                                        + " parameters of a system: keep the RelationStore, which is a Store too");
            }
            return new StoreParameter(component, parameter, read);
        }

        // Why a store's type argument, if any, names no component.
        private static String storeProblem(VariableElement parameter, @Nullable TypeMirror argument, String kind) {
            if (argument == null) {
                return "The raw " + kind + " " + parameter.getSimpleName() + " names no component: use " + kind + "<C>";
            }
            return argument.getKind() == TypeKind.WILDCARD
                    ? "The store " + parameter.getSimpleName() + " has the wildcard " + argument
                            + " for its component: name the component, " + kind + "<C>"
                    : "A " + kind + " holds a component, and " + display(argument) + " is not a component";
        }

        private @Nullable SystemParameter component(
                VariableElement parameter, TypeElement component, boolean read, boolean nullable) {
            if (nullable && tags.test(component)) {
                return report(parameter, tagParameter(component));
            }
            var name = component.getQualifiedName().toString();
            return once(
                    parameter,
                    components.add(name),
                    name,
                    new ComponentParameter(component, parameter, read, nullable));
        }

        private @Nullable SystemParameter annotated(VariableElement parameter, boolean read, boolean isDelta) {
            if (isDelta && MoreElements.isAnnotatedWith(parameter, Names.ENTITY_ID)) {
                return report(
                        parameter, "@Delta and @EntityId both annotate " + parameter.getSimpleName() + ": keep one");
            }
            var annotation = isDelta ? "@Delta" : "@EntityId";
            var expected = isDelta ? TypeKind.FLOAT : TypeKind.LONG;
            if (parameter.asType().getKind() != expected) {
                return report(
                        parameter,
                        annotation + " applies to a " + expected.name().toLowerCase(Locale.ROOT) + " parameter, and "
                                + parameter.getSimpleName() + " is a " + display(parameter.asType()));
            }
            if (read) {
                return report(parameter, "@Read applies to component and Store parameters, not to " + annotation);
            }
            boolean first = isDelta ? !delta : !entityId;
            if (isDelta) {
                delta = true;
            } else {
                entityId = true;
            }
            return once(parameter, first, annotation, isDelta ? new DeltaParameter() : new EntityIdParameter());
        }

        private @Nullable SystemParameter once(
                VariableElement parameter, boolean first, String what, SystemParameter model) {
            return first ? model : report(parameter, what + " appears twice among the parameters of a system");
        }

        private @Nullable SystemParameter report(VariableElement parameter, String message) {
            diagnostics.on(parameter).error(message);
            return null;
        }
    }

    /// The value a system provides, if any, and whether its value annotation, if any, is valid.
    ///
    /// @param provision the value it provides, or `null`
    /// @param valid whether no problem was reported
    private record ProvisionCheck(SystemModel.@Nullable Provision provision, boolean valid) {}

    /// The component an observer observes, if any, and whether it is valid.
    ///
    /// @param component the observed component, or `null`
    /// @param valid whether no problem was reported
    private record ObservedCheck(@Nullable TypeElement component, boolean valid) {}
}
