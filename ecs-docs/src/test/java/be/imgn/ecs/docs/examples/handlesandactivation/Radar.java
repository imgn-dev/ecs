package be.imgn.ecs.docs.examples.handlesandactivation;

public class Radar {
    private int sweeps;
    private int reports;

    int sweeps() {
        return sweeps;
    }

    int reports() {
        return reports;
    }

    @Sim
    void sweep() {
        sweeps++;
    }

    @PostSim
    void report() {
        reports++;
    }
}
