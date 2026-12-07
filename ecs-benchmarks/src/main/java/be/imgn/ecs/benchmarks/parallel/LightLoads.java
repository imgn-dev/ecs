package be.imgn.ecs.benchmarks.parallel;

import static be.imgn.ecs.benchmarks.Harness.DELTA;

import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.benchmarks.Harness;

/// `FalseSharingBenchmark`'s `independentLight`: `independentSystems` with a light body, one member write per entity,
/// in each shape (`Load0` to `Load15`, `LoadFields0` to `LoadFields15`), against hand-written loops of the same
/// shape, loop `i` on crew thread `i mod P`.
final class LightLoads extends Participants {

    private static final int SYSTEMS = 16;

    private SystemGroup accessor = Harness.NO_GROUP;
    private SystemGroup field = Harness.NO_GROUP;
    private float delta;
    private float[][] columns = new float[0][];
    private float[][] fieldColumns = new float[0][];
    private LoadView[] views = new LoadView[0];
    private LoadFieldsView[] fieldViews = new LoadFieldsView[0];
    private final Crew.Job accessorJob = this::accessorSystem;
    private final Crew.Job fieldJob = this::fieldSystem;

    /// Creates the workload; [#setUp(int, int)] builds it.
    LightLoads() {}

    void setUp(int entities, int participants) {
        var rig = new Rig(participants);
        rig(rig);
        Loads.spawn(rig.engine().world(), Loads.LOADS, entities);
        Loads.spawn(rig.engine().world(), Loads.LOAD_FIELDS, entities);
        accessor = rig.engine().systems(IndependentLight.class);
        field = rig.engine().systems(IndependentLightFields.class);
        columns = Loads.columns(SYSTEMS, entities);
        fieldColumns = Loads.columns(SYSTEMS, entities);
        views = new LoadView[SYSTEMS];
        fieldViews = new LoadFieldsView[SYSTEMS];
        for (var i = 0; i < SYSTEMS; i++) {
            views[i] = new LoadView.Padded();
            views[i].attach(columns[i]);
            fieldViews[i] = new LoadFieldsView.Padded();
            fieldViews[i].attach(fieldColumns[i]);
        }
    }

    void accessor() {
        accessor.tick(DELTA);
    }

    void accessorBaseline() {
        delta = DELTA;
        rig().crew().tasks(accessorJob, SYSTEMS);
    }

    void field() {
        field.tick(DELTA);
    }

    void fieldBaseline() {
        delta = DELTA;
        rig().crew().tasks(fieldJob, SYSTEMS);
    }

    private void accessorSystem(int participant, int system, int end) {
        var load = views[system];
        var step = delta;
        for (int row = 0, n = columns[system].length; row < n; row++) {
            load.row(row);
            load.v(load.v() + step);
        }
    }

    private void fieldSystem(int participant, int system, int end) {
        var load = fieldViews[system];
        var step = delta;
        for (int row = 0, n = fieldColumns[system].length; row < n; row++) {
            load.load(row);
            load.v(load.v() + step);
            load.store();
        }
    }

    float[] column(int system) {
        return columns[system];
    }

    float[] fieldColumn(int system) {
        return fieldColumns[system];
    }
}
