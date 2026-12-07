package be.imgn.ecs.docs.examples.components;

public class Regeneration {
    @Regen
    void heal(Health health) {
        health.current = Math.min(health.max, health.current + 5);
    }
}
