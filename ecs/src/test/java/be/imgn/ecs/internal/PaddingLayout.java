package be.imgn.ecs.internal;

import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.systems.MoveSystem;
import be.imgn.ecs.systems.ParallelSystem;
import java.util.ArrayList;
import java.util.List;
import org.openjdk.jol.info.ClassLayout;

/// The padding layout check, by JOL's field offsets: every field of a padded class declared between its padding
/// superclass and its padding subclass lies at least 128 bytes from the object's start and from its end, and every
/// field of a system class, `GeneratedSystem` included, at least 128 bytes from the start, and every field of the guard
/// task, a `FutureTask`, at least 128 bytes from its end. Run in the test's JVM and, through [#main(String\[\])], in a
/// child JVM with another object header.
final class PaddingLayout {

    private static final int LINE_PAIR = 128;

    private PaddingLayout() {}

    /// Returns the violations of the padding layout in this JVM: none when the padding holds.
    static List<String> violations() throws ClassNotFoundException {
        var violations = new ArrayList<String>();
        for (var name : List.of(
                "be.imgn.ecs.internal.PaddedInt",
                "be.imgn.ecs.internal.PaddedJoin",
                "be.imgn.ecs.internal.PaddedCommandBuffer",
                "be.imgn.ecs.internal.PaddedQueryState",
                "be.imgn.ecs.internal.PaddedStep",
                "be.imgn.ecs.spi.PaddedCounter")) {
            padded(Class.forName(name), violations);
        }
        for (var system : List.<Class<?>>of(GeneratedSystem.class, MoveSystem.class, ParallelSystem.class)) {
            started(system, violations);
        }
        ended(Class.forName("be.imgn.ecs.internal.PaddedGuardTask"), violations);
        return violations;
    }

    // The hot fields: neither the left padding (unusedL...) nor the right padding (unusedR...).
    private static void padded(Class<?> type, List<String> violations) {
        var layout = ClassLayout.parseClass(type);
        var size = layout.instanceSize();
        var hot = 0;
        for (var field : layout.fields()) {
            if (field.name().startsWith("unusedL") || field.name().startsWith("unusedR")) {
                continue;
            }
            hot++;
            if (field.offset() < LINE_PAIR) {
                violations.add(type.getName() + "." + field.name() + " at " + field.offset() + " from the start");
            }
            if (size - (field.offset() + field.size()) < LINE_PAIR) {
                violations.add(type.getName() + "." + field.name() + " ends " + (size - field.offset() - field.size())
                        + " bytes before the end");
            }
        }
        if (hot == 0) {
            violations.add(type.getName() + " has no field between its paddings");
        }
    }

    // A class whose superclass is not ours: its fields, the superclass's first, end at least 128 bytes before its end.
    private static void ended(Class<?> type, List<String> violations) {
        var layout = ClassLayout.parseClass(type);
        var size = layout.instanceSize();
        for (var field : layout.fields()) {
            if (!field.name().startsWith("unusedR") && size - (field.offset() + field.size()) < LINE_PAIR) {
                violations.add(type.getName() + "." + field.name() + " ends " + (size - field.offset() - field.size())
                        + " bytes before the end");
            }
        }
    }

    private static void started(Class<?> type, List<String> violations) {
        for (var field : ClassLayout.parseClass(type).fields()) {
            if (!field.name().startsWith("unusedL") && field.offset() < LINE_PAIR) {
                violations.add(type.getName() + "." + field.name() + " at " + field.offset() + " from the start");
            }
        }
    }

    /// Checks the layout in this JVM; the violations, if any, fail it with an [AssertionError], so a non-zero exit.
    public static void main(String[] args) throws ClassNotFoundException {
        var violations = violations();
        if (!violations.isEmpty()) {
            throw new AssertionError(String.join("\n", violations));
        }
    }
}
