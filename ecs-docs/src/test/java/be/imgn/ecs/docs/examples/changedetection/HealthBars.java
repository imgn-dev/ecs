package be.imgn.ecs.docs.examples.changedetection;

import be.imgn.ecs.Changed;
import be.imgn.ecs.Read;

public class HealthBars {
    private int refreshed;

    @Display
    @Changed(Health.class)
    void refresh(@Read Health health, HealthBar bar) {
        bar.width(health.points() * 0.5f);
        refreshed++;
    }

    int refreshed() {
        return refreshed;
    }
}
