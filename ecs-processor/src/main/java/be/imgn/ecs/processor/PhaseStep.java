package be.imgn.ecs.processor;

import be.imgn.gaia.processing.AnnotatedElements;
import be.imgn.gaia.processing.AnnotationReader;
import be.imgn.gaia.processing.MoreElements;
import be.imgn.gaia.processing.ProcessingContext;
import be.imgn.gaia.processing.Step;
import java.util.List;
import java.util.Set;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import org.jspecify.annotations.Nullable;

/// Checks each phase annotation of the compilation, an annotation type marked `@PhaseAnnotation`, and generates its
/// descriptor, `$P$$Phase`; once the rounds are over, reports the cycles its phases form.
///
/// @param context the processing context
/// @param ordering the ordering graph, which this step adds the phases to
record PhaseStep(ProcessingContext context, Ordering ordering) implements Step {

    @Override
    public Set<String> annotations() {
        return Set.of(Names.PHASE_ANNOTATION);
    }

    @Override
    public Set<? extends Element> process(AnnotatedElements elements) {
        for (var element : elements.annotatedWith(Names.PHASE_ANNOTATION)) {
            var phase = MoreElements.asType(element);
            var declaration = context.annotation(phase, Names.PHASE_ANNOTATION).orElseThrow();
            if (check(phase, declaration)) {
                var group = Placements.typeOf(declaration, "group");
                var before = Placements.typesOf(declaration, "before");
                var after = Placements.typesOf(declaration, "after");
                if (group != null && before != null && after != null) {
                    context.sources()
                            .write(PhaseGenerator.generate(context.elements(), phase, group, before, after), phase);
                    ordering.addPhase(context, phase);
                }
            }
        }
        return Set.of();
    }

    @Override
    public void processingOver() {
        for (var cycle : ordering.phaseCycles()) {
            var phase = context.elements().getTypeElement(cycle.type());
            if (phase != null) {
                context.diagnostics()
                        .on(phase)
                        .annotation(Names.PHASE_ANNOTATION)
                        .error(cycle.message() + ": remove or change one of their before or after entries");
            }
        }
    }

    // Reports the problems of a phase; returns whether it has none. A class that does not resolve is javac's.
    private boolean check(TypeElement phase, AnnotationReader declaration) {
        if (Placements.isGroup(phase)) {
            report(
                    phase,
                    declaration,
                    null,
                    "@" + phase.getSimpleName() + " is marked both @GroupingAnnotation and @PhaseAnnotation: an"
                            + " annotation is a group or a phase of one, so keep one");
            return false;
        }
        var group = Placements.typeOf(declaration, "group");
        var before = Placements.typesOf(declaration, "before");
        var after = Placements.typesOf(declaration, "after");
        if (group == null || before == null || after == null) {
            return false;
        }
        if (!checkGroup(phase, declaration, group, before.isEmpty() && after.isEmpty())) {
            return false;
        }
        // Both lists are checked, so that every wrong entry is reported.
        var valid = checkEntries(phase, declaration, group, "before", before);
        return checkEntries(phase, declaration, group, "after", after) && valid;
    }

    // The group is a group annotation, and the phase has an entry.
    private boolean checkGroup(TypeElement phase, AnnotationReader declaration, TypeElement group, boolean noEntry) {
        var name = "@" + phase.getSimpleName();
        if (!Placements.isGroup(group)) {
            report(
                    phase,
                    declaration,
                    "group",
                    "The group of " + name + ", @" + group.getSimpleName() + ", is "
                            + (Placements.isPhase(group) ? "a phase" : "not a group annotation")
                            + ": name an annotation marked @GroupingAnnotation");
            return false;
        }
        if (noEntry) {
            report(
                    phase,
                    declaration,
                    null,
                    name + " orders nothing: give it a before or an after entry, naming its group @"
                            + group.getSimpleName() + " or another of its phases");
            return false;
        }
        return true;
    }

    // An entry names the phase's group or one of its phases.
    private boolean checkEntries(
            TypeElement phase,
            AnnotationReader declaration,
            TypeElement group,
            String attribute,
            List<TypeElement> entries) {
        var valid = true;
        var expected = ": name its group @" + group.getSimpleName() + " or one of its phases";
        for (var entry : entries) {
            if (entry.equals(group)) {
                continue;
            }
            var prefix = "@" + phase.getSimpleName() + " has @" + entry.getSimpleName() + " in its " + attribute + ", ";
            String problem = null;
            if (Placements.isPhase(entry) && !Placements.isGroup(entry)) {
                var owner = new Placements(context).groupOf(entry);
                if (owner != null && !owner.equals(group)) {
                    problem = prefix + "a phase of @" + owner.getSimpleName() + expected;
                }
            } else if (Placements.isGroup(entry)) {
                problem = prefix + "another group" + expected;
            } else {
                problem = prefix + "which is neither a group nor a phase" + expected;
            }
            if (problem != null) {
                report(phase, declaration, attribute, problem);
                valid = false;
            }
        }
        return valid;
    }

    private void report(TypeElement phase, AnnotationReader declaration, @Nullable String attribute, String message) {
        var report = context.diagnostics().on(phase).annotation(declaration.mirror());
        if (attribute != null) {
            report = report.attribute(attribute);
        }
        report.error(message);
    }
}
