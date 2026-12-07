package be.imgn.ecs.docs.examples.observers;

import be.imgn.ecs.OnCreate;
import be.imgn.ecs.OnDestroy;
import be.imgn.ecs.Read;
import be.imgn.inject.Singleton;

@Singleton
public class Census {
    private int born;
    private int fallen;

    @OnCreate
    void born(@Read Health health) {
        born++;
    }

    @OnDestroy
    void fallen(@Read Health health) {
        if (health.points() <= 0) {
            fallen++;
        }
    }

    int births() {
        return born;
    }

    int deaths() {
        return fallen;
    }
}
