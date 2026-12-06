package be.imgn.ecs.benchmarks.cursorscan;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.Commands;
import be.imgn.ecs.Query;
import be.imgn.ecs.Store;
import be.imgn.ecs.World;
import be.imgn.ecs.benchmarks.components.Frozen;
import be.imgn.ecs.benchmarks.components.TemperatureFields;
import java.util.ArrayList;
import java.util.List;

/// `field`: the field-shape scan through a world query's pooled cursor, reading each row with
/// `Store.read(cursor, into)`, and recording the toggles into `world.commands()`, applied when the cursor returns.
final class FieldScan extends Toggling {
    private final Query query;
    private final Store<TemperatureFields> temperatures;
    private final Store<Frozen> frozen;
    private final Commands commands;
    private final TemperatureFields temperature;

    FieldScan(World world) {
        query = world.query(Aspect.with(TemperatureFields.class));
        temperatures = world.store(TemperatureFields.class);
        frozen = world.store(Frozen.class);
        commands = world.commands();
        temperature = world.newValue(TemperatureFields.class);
    }

    @Override
    void run() {
        var sum = 0.0;
        var countdown = countdown();
        for (var cursor = query.cursor(); cursor.next(); ) {
            temperatures.read(cursor, temperature);
            sum += temperature.celsius;
            if (--countdown == 0) {
                countdown = PERIOD;
                var entity = cursor.entity();
                if (frozen.has(entity)) {
                    frozen.remove(commands, entity);
                } else {
                    frozen.add(commands, entity);
                }
            }
        }
        scanned(sum);
    }

    /// The scanned entities in scan order, each with its tag and temperature.
    List<String> rows() {
        var rows = new ArrayList<String>();
        for (var cursor = query.cursor(); cursor.next(); ) {
            temperatures.read(cursor, temperature);
            rows.add(ScanStorage.row(cursor.entity(), frozen.has(cursor.entity()), temperature.celsius));
        }
        return rows;
    }
}
