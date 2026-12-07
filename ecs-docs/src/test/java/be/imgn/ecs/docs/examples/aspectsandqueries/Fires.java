package be.imgn.ecs.docs.examples.aspectsandqueries;

import be.imgn.ecs.Query;
import be.imgn.ecs.Read;
import be.imgn.ecs.Store;
import be.imgn.ecs.With;
import be.imgn.ecs.World;
import be.imgn.inject.Inject;

public class Fires {
    private final Position fire;

    @Inject
    public Fires(World world) {
        fire = world.newValue(Position.class);
    }

    @Heat
    void heat(
            Temperature temperature,
            @Read Position position,
            @With(Burning.class) Query fires,
            @Read Store<Position> positions) {
        for (var cursor = fires.cursor(); cursor.next(); ) {
            positions.read(cursor, fire);
            if (Math.abs(fire.x() - position.x()) <= 1 && Math.abs(fire.y() - position.y()) <= 1) {
                temperature.degrees(temperature.degrees() + 5);
            }
        }
    }
}
