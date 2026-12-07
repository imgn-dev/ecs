package be.imgn.ecs.processor;

import be.imgn.ecs.processor.SystemParameter.ComponentParameter;
import be.imgn.ecs.processor.SystemParameter.QueryParameter;
import be.imgn.ecs.processor.SystemParameter.StoreParameter;
import be.imgn.gaia.processing.AnnotationReader;
import be.imgn.gaia.processing.Diagnostics;
import be.imgn.gaia.processing.MoreElements;
import be.imgn.gaia.processing.ProcessingContext;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeKind;
import org.jspecify.annotations.Nullable;

/// Reads what a system reads and writes, from its parameters, its aspect and its `@Reads` and `@Writes`, and checks
/// those annotations and `@Parallel`, reporting each problem on the annotation or the parameter at fault.
final class AccessChecker {

    private final ProcessingContext context;
    private final Diagnostics diagnostics;

    /// Creates a checker.
    ///
    /// @param context the processing context
    AccessChecker(ProcessingContext context) {
        this.context = context;
        this.diagnostics = context.diagnostics();
    }

    /// Returns the access of a system, or `null` after reporting its problems.
    ///
    /// @param method the system method
    /// @param parameters its parameters
    /// @param aspect its aspect
    /// @param group its group annotation type, `null` for a standalone system
    /// @param provider whether it provides a value
    @Nullable
    AccessModel check(
            ExecutableElement method,
            List<SystemParameter> parameters,
            AspectModel aspect,
            @Nullable TypeElement group,
            boolean provider) {
        var readsAnnotation = context.annotation(method, Names.READS).orElse(null);
        var writesAnnotation = context.annotation(method, Names.WRITES).orElse(null);
        var readKeys = keys(method, readsAnnotation);
        var writeKeys = keys(method, writesAnnotation);
        if (readKeys == null || writeKeys == null) {
            return null;
        }
        var valid = checkBoth(method, writesAnnotation, readKeys, writeKeys);
        var writes = writes(parameters, writeKeys);
        var reads = reads(parameters, aspect, readKeys);
        reads.removeAll(writes);
        boolean declared = readsAnnotation != null || writesAnnotation != null;
        if (declared && group == null) {
            note(method, readsAnnotation);
            note(method, writesAnnotation);
        }
        boolean parallel = MoreElements.isAnnotatedWith(method, Names.PARALLEL);
        if (parallel) {
            valid &= checkParallel(method, parameters, aspect, provider, writes);
        }
        return valid
                ? new AccessModel(List.copyOf(reads), List.copyOf(writes), declared, groupParallel(group), parallel)
                : null;
    }

    // The keys of a @Reads or @Writes, each a class; null after reporting one that is not, or when one does not
    // resolve, which javac reports.
    private @Nullable List<TypeElement> keys(ExecutableElement method, @Nullable AnnotationReader reader) {
        if (reader == null) {
            return List.of();
        }
        var keys = new ArrayList<TypeElement>();
        var valid = true;
        var simpleName = "@" + reader.mirror().getAnnotationType().asElement().getSimpleName();
        for (var type : reader.types("value")) {
            switch (type.getKind()) {
                case DECLARED -> keys.add(MoreElements.asType(((DeclaredType) type).asElement()));
                case ERROR -> valid = false;
                default -> {
                    var kind = type.getKind() == TypeKind.ARRAY
                            ? "an array"
                            : type.getKind() == TypeKind.VOID ? "void" : "a primitive";
                    diagnostics
                            .on(method)
                            .annotation(reader.mirror())
                            .attribute("value")
                            .error("A key of " + simpleName + " is a class, and " + SystemChecker.display(type)
                                    + " is " + kind + ": name the class of what " + method.getSimpleName()
                                    + " shares, such as a component or a service");
                    valid = false;
                }
            }
        }
        return valid ? keys : null;
    }

    // A key both read and written: writing implies reading, so it belongs in @Writes alone.
    private boolean checkBoth(
            ExecutableElement method,
            @Nullable AnnotationReader writesAnnotation,
            List<TypeElement> readKeys,
            List<TypeElement> writeKeys) {
        var valid = true;
        for (var key : readKeys) {
            if (writesAnnotation != null && writeKeys.contains(key)) {
                diagnostics
                        .on(method)
                        .annotation(writesAnnotation.mirror())
                        .attribute("value")
                        .error("@Reads and @Writes both name " + key.getQualifiedName() + " on "
                                + method.getSimpleName() + ": writing implies reading, so keep it in @Writes only");
                valid = false;
            }
        }
        return valid;
    }

    // The component parameters without @Read, the writable stores' components, then the @Writes keys.
    private static Set<TypeElement> writes(List<SystemParameter> parameters, List<TypeElement> keys) {
        var writes = new LinkedHashSet<TypeElement>();
        for (var parameter : parameters) {
            if (parameter instanceof ComponentParameter component && !component.read()) {
                writes.add(component.component());
            }
        }
        for (var parameter : parameters) {
            if (parameter instanceof StoreParameter store && !store.read()) {
                writes.add(store.component());
            }
        }
        writes.addAll(keys);
        return writes;
    }

    // The @Read component parameters, the components the aspect requires that are not parameters, the components each
    // query requires, the @Read stores' components, then the @Reads keys. Excluded components are no access: the
    // structure is frozen during a tick.
    private static Set<TypeElement> reads(
            List<SystemParameter> parameters, AspectModel aspect, List<TypeElement> keys) {
        var reads = new LinkedHashSet<TypeElement>();
        var taken = new LinkedHashSet<TypeElement>();
        for (var parameter : parameters) {
            if (parameter instanceof ComponentParameter component) {
                taken.add(component.component());
                if (component.read()) {
                    reads.add(component.component());
                }
            }
        }
        for (var component : required(aspect)) {
            if (!taken.contains(component)) {
                reads.add(component);
            }
        }
        for (var parameter : parameters) {
            if (parameter instanceof QueryParameter query) {
                reads.addAll(required(query.aspect()));
            }
        }
        for (var parameter : parameters) {
            if (parameter instanceof StoreParameter store && store.read()) {
                reads.add(store.component());
            }
        }
        reads.addAll(keys);
        return reads;
    }

    private static List<TypeElement> required(AspectModel aspect) {
        var required = new ArrayList<TypeElement>(aspect.all());
        required.addAll(aspect.any());
        return required;
    }

    // A standalone system runs alone, when ticked through its handle, so nothing is ordered against its access.
    private void note(ExecutableElement method, @Nullable AnnotationReader reader) {
        if (reader == null) {
            return;
        }
        var simpleName = "@" + reader.mirror().getAnnotationType().asElement().getSimpleName();
        diagnostics
                .on(method)
                .annotation(reader.mirror())
                .note(simpleName + " on the standalone system " + method.getSimpleName() + " has no effect: a"
                        + " standalone system runs alone, when ticked through its handle, and conflicts with nothing");
    }

    // A @Parallel system splits its rows into chunks that run at once on several threads: it has rows, and nothing it
    // takes lets a chunk reach another chunk's rows.
    private boolean checkParallel(
            ExecutableElement method,
            List<SystemParameter> parameters,
            AspectModel aspect,
            boolean provider,
            Set<TypeElement> writes) {
        var name = method.getSimpleName();
        var annotation = context.annotation(method, Names.PARALLEL).orElseThrow();
        if (provider || !aspect.hasRequirement()) {
            diagnostics
                    .on(method)
                    .annotation(annotation.mirror())
                    .error("@Parallel splits a system's entities into chunks run on the workers, and " + name
                            + (provider ? " provides a value, once per tick" : " runs once per tick, over no entity")
                            + ": remove @Parallel");
            return false;
        }
        var valid = true;
        for (var parameter : parameters) {
            if (!(parameter instanceof StoreParameter store)) {
                continue;
            }
            var component = store.component().getSimpleName();
            var kind = MoreElements.isAnnotatedWith(store.component(), Names.RELATION) ? "RelationStore" : "Store";
            if (!store.read()) {
                diagnostics
                        .on(store.parameter())
                        .error("The chunks of the @Parallel system " + name + " run at once on several threads, and"
                                + " the writable " + kind + "<" + component + "> "
                                + store.parameter().getSimpleName()
                                + " would let them write any entity: make it @Read, or remove @Parallel");
                valid = false;
            } else if (writes.contains(store.component())) {
                diagnostics
                        .on(store.parameter())
                        .error("The chunks of the @Parallel system " + name + " run at once on several threads, and "
                                + store.parameter().getSimpleName() + " reads " + component + ", which " + name
                                + " writes: a chunk could read rows another chunk writes; remove the store, or"
                                + " remove @Parallel");
                valid = false;
            }
        }
        return valid;
    }

    // The parallel element of the group annotation, read from source or class file; true for a standalone system.
    private boolean groupParallel(@Nullable TypeElement group) {
        if (group == null) {
            return true;
        }
        return context.annotation(group, Names.GROUPING_ANNOTATION)
                .map(reader -> reader.value("parallel", Boolean.class))
                .orElse(true);
    }
}
