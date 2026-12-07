package game.ships;

import be.imgn.ecs.Component;

@Component
public interface Hull {
    int strength();

    void strength(int strength);
}
