package be.imgn.ecs.tests.relations;

import be.imgn.ecs.tests.relations.components.Clasp;
import be.imgn.ecs.tests.relations.components.Targets;
import be.imgn.ecs.tests.relations.components.Tether;

/// Systems that write every member of a relationship, its target included: the write-back leaves the target as it
/// is. `Targets` and `Tether` are tracked (`Kinsfolk` filters on them), `Clasp` is not.
public final class Rewriter {

    @Rewrite
    void rewriteTargets(Targets targets) {
        targets.target = 0L;
        targets.lockedFor += 1;
    }

    @Rewrite
    void rewriteTether(Tether tether) {
        tether.anchor = 0L;
        tether.length += 1;
        tether.slack(tether.slack() + 1);
    }

    @Rewrite
    void rewriteClasp(Clasp clasp) {
        clasp.hook = 0L;
        clasp.strength += 1;
        clasp.grip(clasp.grip() + 1);
    }
}
