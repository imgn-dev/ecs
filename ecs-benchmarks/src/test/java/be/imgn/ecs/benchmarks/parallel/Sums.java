package be.imgn.ecs.benchmarks.parallel;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.World;
import java.util.function.ToDoubleFunction;

/// Sums of component values over a world and over a baseline's columns, for the equivalence tests.
final class Sums {

    private Sums() {}

    /// Returns the sum of a value of a component over every entity holding it.
    static <C> double of(World world, Class<C> component, ToDoubleFunction<C> value) {
        var store = world.store(component);
        var into = world.newValue(component);
        var sum = 0.0;
        try (var cursor = world.query(Aspect.with(component)).cursor()) {
            while (cursor.next()) {
                store.read(cursor, into);
                sum += value.applyAsDouble(into);
            }
        }
        return sum;
    }

    /// Returns the sum of a column.
    static double of(float[] column) {
        var sum = 0.0;
        for (var value : column) {
            sum += value;
        }
        return sum;
    }
}
