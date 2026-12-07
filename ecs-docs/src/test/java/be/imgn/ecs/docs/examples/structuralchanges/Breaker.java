package be.imgn.ecs.docs.examples.structuralchanges;

import be.imgn.ecs.Commands;

public class Breaker {
    private boolean broken = true;

    @Faults
    void spawnThenFail(Commands commands) {
        commands.create();
        if (broken) {
            broken = false;
            throw new IllegalStateException("broken");
        }
    }
}
