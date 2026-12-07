package be.imgn.ecs.docs;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import org.junit.jupiter.api.Test;

/// Every `java invalid` block of the guide fails to compile with the message the `text` block after it shows: the
/// block occurs verbatim in a complete source under its page's directory of invalid examples, which the test compiles
/// through both processors; every invalid example serves exactly one block.
class InvalidBlocksTest {

    @Test
    void everyInvalidBlockFailsWithTheMessageShown() {
        var problems = new ArrayList<String>();
        var used = new HashMap<Path, String>();
        for (var block : Guide.blocks()) {
            if (!block.info().equals("java invalid")) {
                continue;
            }
            var message = block.next();
            if (message == null) {
                problems.add(block + ": no text block with the message follows");
                continue;
            }
            var sources = Guide.files(Guide.INVALID.resolve(Guide.examplePackage(block.page()))).stream()
                    .filter(file -> Guide.occursIn(block.lines(), Guide.lines(file)))
                    .toList();
            if (sources.size() != 1) {
                problems.add(block + ": found in " + sources.size() + " invalid examples, not one");
                continue;
            }
            var source = sources.getFirst();
            var previous = used.put(source, block.toString());
            if (previous != null) {
                problems.add(source + " serves both " + previous + " and " + block);
            }
            var outcome = Compilations.onClassPath(source);
            if (outcome.compiled()) {
                problems.add(block + ": " + source + " compiles");
            } else if (!outcome.errors().contains(message.strip())) {
                problems.add(block + ": no error '" + message.strip() + "' in " + outcome.errors());
            }
        }
        for (var file : Guide.files(Guide.INVALID)) {
            if (!used.containsKey(file)) {
                problems.add(file + " serves no block");
            }
        }
        assertThat(problems).isEmpty();
        assertThat(used).isNotEmpty();
    }

    @Test
    void aValidSourceCompiles() {
        var outcome =
                Compilations.onClassPath(Path.of("src/test/java/be/imgn/ecs/docs/examples/systems/Teleports.java"));

        assertThat(outcome.errors()).isEmpty();
        assertThat(outcome.compiled()).isTrue();
    }
}
