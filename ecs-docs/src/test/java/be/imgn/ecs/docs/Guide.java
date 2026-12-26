package be.imgn.ecs.docs;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.node.AbstractVisitor;
import org.commonmark.node.Code;
import org.commonmark.node.FencedCodeBlock;
import org.commonmark.node.Heading;
import org.commonmark.node.Link;
import org.commonmark.node.Node;
import org.commonmark.node.Paragraph;
import org.commonmark.node.Text;
import org.commonmark.parser.IncludeSourceSpans;
import org.commonmark.parser.Parser;
import org.jspecify.annotations.Nullable;

/// The guide's pages as the tests read them: their code blocks, their sections, and where their examples live.
final class Guide {

    /// The pages, with `pages.txt`.
    static final Path MARKDOWN = Path.of("src/main/markdown");

    /// The example sources, one package per page.
    static final Path EXAMPLES = Path.of("src/test/java/be/imgn/ecs/docs/examples");

    /// The invalid examples, one directory per page.
    static final Path INVALID = Path.of("src/test/resources/invalid");

    /// The paragraph a page held while it was being written; no page of the finished guide holds it.
    static final String BEING_WRITTEN = "This page is being written.";

    /// How a paragraph standing in for numbers or text still to come starts; no page of the finished guide holds one.
    static final String PENDING = "Pending:";

    private static final Parser PARSER = Parser.builder()
            .extensions(List.of(TablesExtension.create()))
            .includeSourceSpans(IncludeSourceSpans.BLOCKS)
            .build();

    private Guide() {}

    /// Returns the pages, in the order of `pages.txt`.
    static List<String> pages() {
        try {
            return Files.readAllLines(MARKDOWN.resolve("pages.txt"), UTF_8).stream()
                    .map(String::strip)
                    .filter(line -> !line.isEmpty() && !line.startsWith("#"))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /// Returns a page parsed.
    static Page page(String name) {
        try {
            return Page.parse(PARSER, MARKDOWN.resolve(name));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /// Returns the name of a page's example package: its file name without `.md` and hyphens.
    static String examplePackage(String page) {
        return page.substring(0, page.length() - ".md".length()).replace("-", "");
    }

    /// Returns the paragraphs of a page that stand in for what is still to come: the [#BEING_WRITTEN] paragraph, or
    /// one starting with [#PENDING].
    static List<String> placeholders(String page) {
        var found = new ArrayList<String>();
        page(page).document().accept(new AbstractVisitor() {
            @Override
            public void visit(Paragraph paragraph) {
                var text = text(paragraph).strip();
                if (text.equals(BEING_WRITTEN) || text.startsWith(PENDING)) {
                    found.add(text);
                }
            }
        });
        return found;
    }

    /// Returns the fenced code blocks of every page.
    static List<Block> blocks() {
        var blocks = new ArrayList<Block>();
        for (var name : pages()) {
            page(name).document().accept(new AbstractVisitor() {
                @Override
                public void visit(FencedCodeBlock block) {
                    var next = block.getNext() instanceof FencedCodeBlock following
                                    && following.getInfo().strip().equals("text")
                            ? following.getLiteral()
                            : null;
                    blocks.add(new Block(
                            name,
                            block.getSourceSpans().getFirst().getLineIndex() + 1,
                            block.getInfo().strip(),
                            block.getLiteral().lines().toList(),
                            next));
                }
            });
        }
        return blocks;
    }

    /// Returns the section under a heading.
    ///
    /// @throws AssertionError if the page has no such heading
    static Section section(String name, String id) {
        var page = page(name);
        for (var child = page.document().getFirstChild(); child != null; child = child.getNext()) {
            if (child instanceof Heading heading && id.equals(page.id(heading))) {
                var text = new StringBuilder();
                var links = new ArrayList<String>();
                for (var part = child.getNext();
                        part != null && !(part instanceof Heading next && next.getLevel() <= heading.getLevel());
                        part = part.getNext()) {
                    part.accept(new AbstractVisitor() {
                        @Override
                        public void visit(Text node) {
                            text.append(node.getLiteral());
                        }

                        @Override
                        public void visit(Code node) {
                            text.append(node.getLiteral());
                        }

                        @Override
                        public void visit(Link link) {
                            links.add(link.getDestination());
                            visitChildren(link);
                        }
                    });
                    text.append('\n');
                }
                return new Section(text.toString(), links);
            }
        }
        throw new AssertionError(name + " has no heading " + id);
    }

    /// Returns whether a block's lines occur in a file, as a run of consecutive lines, each side with its common
    /// leading indentation removed; blank lines count, as empty lines.
    static boolean occursIn(List<String> block, List<String> file) {
        var wanted = unindent(block);
        for (var start = 0; start + wanted.size() <= file.size(); start++) {
            if (unindent(file.subList(start, start + wanted.size())).equals(wanted)) {
                return true;
            }
        }
        return false;
    }

    /// Returns the files under a directory, none if it does not exist.
    static List<Path> files(Path directory) {
        if (!Files.isDirectory(directory)) {
            return List.of();
        }
        try (Stream<Path> walk = Files.walk(directory)) {
            return walk.filter(Files::isRegularFile).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /// Returns a file's lines.
    static List<String> lines(Path file) {
        try {
            return Files.readAllLines(file, UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static List<String> unindent(List<String> lines) {
        var indent = lines.stream()
                .filter(line -> !line.isBlank())
                .mapToInt(line -> line.length() - line.stripLeading().length())
                .min()
                .orElse(0);
        return lines.stream()
                .map(line -> line.isBlank() ? "" : line.substring(indent).stripTrailing())
                .toList();
    }

    private static String text(Node node) {
        var text = new StringBuilder();
        node.accept(new AbstractVisitor() {
            @Override
            public void visit(Text node) {
                text.append(node.getLiteral());
            }

            @Override
            public void visit(Code node) {
                text.append(node.getLiteral());
            }
        });
        return text.toString();
    }

    /// A fenced code block of a page.
    ///
    /// @param page the page's file name
    /// @param line the 1-based line of its opening fence
    /// @param info its info string
    /// @param lines its lines
    /// @param next the content of the block right after it whose info string is "text", if it has one
    record Block(
            String page,
            int line,
            String info,
            List<String> lines,
            @Nullable String next) {

        @Override
        public String toString() {
            return page + ":" + line;
        }
    }

    /// A section of a page: the text and link destinations from its heading to the next heading of its level or
    /// above.
    ///
    /// @param text the text, code spans included
    /// @param links the link destinations
    record Section(String text, List<String> links) {}
}
