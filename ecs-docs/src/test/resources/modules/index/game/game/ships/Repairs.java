package game.ships;

import be.imgn.ecs.Update;

public class Repairs {
    public Repairs() {}

    @Update
    void repair(Hull hull) {
        hull.strength(Math.min(hull.strength() + 1, 100));
    }
}
