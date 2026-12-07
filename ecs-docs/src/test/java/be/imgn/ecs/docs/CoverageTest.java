package be.imgn.ecs.docs;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/// Every feature of the [milestone index](../docs/milestones/index.md), Milestones 1 to 13, has its section in the
/// guide. Each page lists the features it covers in `src/test/resources/coverage/<page>.txt`, one `feature =>
/// heading` per line, and every heading exists. No page still holds a placeholder.
class CoverageTest {

    private static final Path INDEX = Path.of("../docs/milestones/index.md");
    private static final Path COVERAGE = Path.of("src/test/resources/coverage");
    private static final int LAST_MILESTONE = 13;

    @Test
    void everyFeatureIsMappedOnceToAHeadingThatExists() {
        var features = features();
        var mapped = new LinkedHashMap<String, String>();
        var problems = new ArrayList<String>();
        for (var file : Guide.files(COVERAGE)) {
            map(file, mapped, problems);
        }
        for (var feature : features) {
            if (!mapped.containsKey(feature)) {
                problems.add("not mapped: " + feature);
            }
        }
        for (var feature : mapped.keySet()) {
            if (!features.contains(feature)) {
                problems.add("not a feature of the index: " + feature);
            }
        }
        assertThat(problems).isEmpty();
    }

    // Reads one page's map, checking that every heading exists.
    private static void map(Path file, Map<String, String> mapped, List<String> problems) {
        var name = file.getFileName().toString();
        var page = name.substring(0, name.length() - ".txt".length()) + ".md";
        if (!Guide.pages().contains(page)) {
            problems.add(name + ": no page " + page);
            return;
        }
        for (var line : Guide.lines(file)) {
            if (line.isBlank() || line.startsWith("#")) {
                continue;
            }
            var parts = line.split(" => ", -1);
            var target = page + "#" + parts[1].strip();
            if (mapped.put(parts[0].strip(), target) != null) {
                problems.add(name + ": " + parts[0].strip() + " is mapped twice");
            }
            if (!Guide.page(page).hasAnchor(parts[1].strip())) {
                problems.add(name + ": no heading " + target);
            }
        }
    }

    // The two feature columns of the index's table, Milestones 1 to 13: the brief's features, separated by semicolons,
    // and what else each delivers, separated by commas outside parentheses.
    private static List<String> features() {
        var features = new ArrayList<String>();
        for (var line : Guide.lines(INDEX)) {
            var cells = line.split("\\|", -1);
            if (cells.length < 5 || !cells[1].strip().matches("\\d+")) {
                continue;
            }
            if (Integer.parseInt(cells[1].strip()) > LAST_MILESTONE) {
                continue;
            }
            for (var feature : cells[3].split(";", -1)) {
                add(features, feature);
            }
            var depth = 0;
            var start = 0;
            var also = cells[4];
            for (var i = 0; i < also.length(); i++) {
                var c = also.charAt(i);
                if (c == '(') {
                    depth++;
                } else if (c == ')') {
                    depth--;
                } else if (c == ',' && depth == 0) {
                    add(features, also.substring(start, i));
                    start = i + 1;
                }
            }
            add(features, also.substring(start));
        }
        return features;
    }

    private static void add(List<String> features, String feature) {
        var stripped = feature.strip();
        if (!stripped.isEmpty() && !stripped.equals("—")) {
            features.add(stripped);
        }
    }

    @Test
    void noPageHoldsAPlaceholder() {
        var placeholders = new ArrayList<String>();
        for (var page : Guide.pages()) {
            for (var text : Guide.placeholders(page)) {
                placeholders.add(page + ": " + text);
            }
        }

        assertThat(placeholders).isEmpty();
    }

    @Test
    void readsTheFeaturesOfTheIndex() {
        Map<String, Boolean> some = Map.of(
                "cache-friendly storage", true,
                "component-model spike (§10.1)", true,
                "`@Standalone`", true,
                "`ecs-testing`", true,
                "`ecs-docs`: the user guide at imgn.dev/ecs", false);

        var features = features();

        some.forEach((feature, present) ->
                assertThat(features.contains(feature)).as(feature).isEqualTo(present));
    }
}
