package be.imgn.ecs.docs.examples.parallelism;

import be.imgn.inject.Singleton;

@Singleton
public class ScoreBoard {
    private int running;
    private int published;

    void add(int points) {
        running += points;
    }

    void publish() {
        published = running;
        running = 0;
    }

    int published() {
        return published;
    }
}
