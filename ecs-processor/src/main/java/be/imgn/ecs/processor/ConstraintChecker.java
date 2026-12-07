package be.imgn.ecs.processor;

import be.imgn.ecs.processor.Placements.Placement;
import be.imgn.ecs.processor.Placements.SystemRef;
import be.imgn.gaia.processing.AnnotationReader;
import be.imgn.gaia.processing.MoreElements;
import be.imgn.gaia.processing.ProcessingContext;
import java.util.ArrayList;
import java.util.List;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import org.jspecify.annotations.Nullable;

/// Checks the ordering constraints of a system, `@Before` and `@After`, repeated or in their containers, against
/// the systems of their target classes, of source or of class files. Each problem is reported on the annotation, on
/// its `method` when the method is at fault.
final class ConstraintChecker {

    private final ProcessingContext context;
    private final Placements placements;

    ConstraintChecker(ProcessingContext context, Placements placements) {
        this.context = context;
        this.placements = placements;
    }

    /// Returns the constraints of a system, or `null` after reporting their problems.
    ///
    /// @param method the system method
    /// @param placement where it runs
    @Nullable
    List<ConstraintModel> check(ExecutableElement method, Placement placement) {
        var constraints = new ArrayList<ConstraintModel>();
        var valid = true;
        for (var before : List.of(true, false)) {
            for (var reader : context.annotations(method, before ? Names.BEFORE : Names.AFTER)) {
                var constraint = check(method, placement, before, reader);
                if (constraint == null) {
                    valid = false;
                } else {
                    constraints.add(constraint);
                }
            }
        }
        return valid ? constraints : null;
    }

    private @Nullable ConstraintModel check(
            ExecutableElement method, Placement placement, boolean before, AnnotationReader reader) {
        var name = before ? "@Before" : "@After";
        if (!(reader.raw("value").getValue() instanceof TypeMirror value) || value.getKind() == TypeKind.ERROR) {
            return null;
        }
        var target = reader.string("method");
        boolean ownClass = value.getKind() == TypeKind.VOID;
        if (!ownClass && !(value instanceof DeclaredType)) {
            return report(
                    method,
                    reader,
                    null,
                    name + " names " + SystemChecker.display(value) + ", which is not a class: name a host of systems");
        }
        var host = ownClass
                ? MoreElements.enclosingType(method).orElseThrow()
                : MoreElements.asType(((DeclaredType) value).asElement());
        if (!target.isEmpty()) {
            return precise(method, placement, before, reader, name, host);
        }
        return ownClass
                ? report(
                        method,
                        reader,
                        null,
                        name + " names neither a class nor a method: name a host with its class, one of its systems"
                                + " with method = \"...\", or both")
                : hostLevel(method, placement, before, reader, name, host);
    }

    // A constraint on one system of a host, in any phase of the constrained system's group.
    private @Nullable ConstraintModel precise(
            ExecutableElement method,
            Placement placement,
            boolean before,
            AnnotationReader reader,
            String name,
            TypeElement host) {
        var target = reader.string("method");
        var system = placements.systemsOf(host).stream()
                .filter(candidate -> candidate.name().equals(target))
                .findFirst()
                .orElse(null);
        var simpleName = host.getSimpleName();
        String problem = null;
        if (system == null) {
            problem = name + " names " + simpleName + "." + target + ", and " + simpleName + " has no system named "
                    + target + ": name one of its systems";
        } else if (host.equals(MoreElements.enclosingType(method).orElseThrow())
                && target.contentEquals(method.getSimpleName())) {
            problem = "The system " + target + " names itself in " + name + ": name another system";
        } else if (system.placement() == null) {
            problem = name + " names " + simpleName + "." + target + ", which is @Standalone: a standalone system runs"
                    + " only when ticked through its handle and is never ordered, so remove " + name;
        } else if (!system.placement().group().equals(placement.group())) {
            problem = name + " names " + simpleName + "." + target + ", which runs in @"
                    + system.placement().group().getSimpleName() + ", and " + method.getSimpleName() + " runs in @"
                    + placement.group().getSimpleName() + ": systems of different groups are never ordered";
        }
        return problem == null ? new ConstraintModel(before, host, target) : report(method, reader, "method", problem);
    }

    // A constraint on every system of a host in the constrained system's group and phase: there must be one.
    private @Nullable ConstraintModel hostLevel(
            ExecutableElement method,
            Placement placement,
            boolean before,
            AnnotationReader reader,
            String name,
            TypeElement host) {
        var simpleName = host.getSimpleName();
        var declaring = MoreElements.enclosingType(method).orElseThrow();
        if (host.equals(declaring)) {
            return report(
                    method,
                    reader,
                    null,
                    name + "(" + simpleName + ".class) names the class of " + method.getSimpleName()
                            + ": name one of its systems with method = \"...\"");
        }
        var systems = placements.systemsOf(host);
        if (systems.stream().map(SystemRef::placement).anyMatch(placement::equals)) {
            return new ConstraintModel(before, host, "");
        }
        boolean otherPhase = systems.stream()
                .map(SystemRef::placement)
                .anyMatch(other -> other != null && other.group().equals(placement.group()));
        return report(
                method,
                reader,
                null,
                simpleName + " has no " + placement.display() + " system for " + name + "(" + simpleName
                        + ".class) to order " + method.getSimpleName() + " against"
                        + (otherPhase
                                ? ": name one of its systems with method = \"...\""
                                : ": name a host with systems in " + placement.display()));
    }

    private @Nullable ConstraintModel report(
            ExecutableElement method, AnnotationReader reader, @Nullable String attribute, String message) {
        var report = context.diagnostics().on(method).annotation(reader.mirror());
        if (attribute != null) {
            report = report.attribute(attribute);
        }
        report.error(message);
        return null;
    }
}
