package be.imgn.ecs.docs;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SiteGeneratorTest {

    @TempDir
    Path directory;

    private Path markdown;
    private Path theme;
    private Path output;

    @BeforeEach
    void createTheme() throws IOException {
        markdown = Files.createDirectories(directory.resolve("markdown"));
        theme = Files.createDirectories(directory.resolve("theme"));
        output = directory.resolve("output");
        write(theme.resolve("template.html"), "<title>{{title}}</title>\n<nav>{{navigation}}</nav>\n{{content}}");
        write(theme.resolve("style.css"), "body {}");
    }

    @Test
    void writesEachPageInTheTemplateInNavigationOrder() throws IOException {
        page("index.md", "# ecs\n\nAn entity component system.");
        page("world.md", "# Entities & components\n\nThe world.");
        page("systems.md", "# Systems\n\nMethods.");
        pages("index.md", "world.md", "systems.md");

        SiteGenerator.generate(markdown, theme, output);

        assertThat(output.resolve("index.html"))
                .content(UTF_8)
                .contains("<title>ecs</title>")
                .contains("""
                        <li><a href="index.html" aria-current="page">ecs</a></li>
                        <li><a href="world.html">Entities &amp; components</a></li>
                        <li><a href="systems.html">Systems</a></li>""")
                .contains("<p>An entity component system.</p>");
        assertThat(output.resolve("world.html"))
                .content(UTF_8)
                .contains("<title>Entities &amp; components · ecs</title>")
                .contains("<li><a href=\"world.html\" aria-current=\"page\">");
        assertThat(output.resolve("style.css")).hasContent("body {}");
        assertThat(output.resolve("template.html")).doesNotExist();
    }

    @Test
    void identifiesHeadingsAsGitHubDoes() throws IOException {
        page("index.md", """
                # ecs

                ## Where is `@System`?

                ## Where is `@System`?

                ### Über_alles
                """);
        pages("index.md");

        SiteGenerator.generate(markdown, theme, output);

        assertThat(output.resolve("index.html"))
                .content(UTF_8)
                .contains("<h1 id=\"ecs\">ecs</h1>")
                .contains("<h2 id=\"where-is-system\">")
                .contains("<h2 id=\"where-is-system-1\">")
                .contains("<h3 id=\"über_alles\">");
    }

    @Test
    void resolvesLinks() throws IOException {
        page("index.md", """
                # ecs

                [Systems](systems.md), [declaring](systems.md#declaring-systems), [above](#ecs), \
                [web](https://example.com/a.md), [World](api:be.imgn.ecs.World), \
                [Builder](api:be.imgn.ecs.Template.Builder), [info](api:be.imgn.ecs.spi.SystemInfo)
                """);
        page("systems.md", "# Systems\n\n## Declaring systems\n");
        pages("index.md", "systems.md");

        SiteGenerator.generate(markdown, theme, output);

        assertThat(output.resolve("index.html"))
                .content(UTF_8)
                .contains("<a href=\"systems.html\">Systems</a>")
                .contains("<a href=\"systems.html#declaring-systems\">declaring</a>")
                .contains("<a href=\"#ecs\">above</a>")
                .contains("<a href=\"https://example.com/a.md\">web</a>")
                .contains("<a href=\"api/latest/be.imgn.ecs/be/imgn/ecs/World.html\">World</a>")
                .contains("<a href=\"api/latest/be.imgn.ecs/be/imgn/ecs/Template.Builder.html\">Builder</a>")
                .contains("<a href=\"api/latest/be.imgn.ecs/be/imgn/ecs/spi/SystemInfo.html\">info</a>");
    }

    @Test
    void reportsEveryProblem() throws IOException {
        page("index.md", """
                # ecs

                [a](missing.md) [b](systems.md#nowhere) [c](#nowhere) [d](other.txt)
                [e](api:be.imgn.ecs.Nothing) [f](api:java.lang.String)
                [g](api:be.imgn.ecs.internal.WorldImpl) [h](api:be.imgn.gaia.core.base.Preconditions)
                ![i](picture.png)
                """);
        page("systems.md", "No title.");
        page("unlisted.md", "# Unlisted");
        pages("index.md", "systems.md", "systems.md", "absent.md", "notes.txt");

        assertThatIllegalStateException()
                .isThrownBy(() -> SiteGenerator.generate(markdown, theme, output))
                .withMessage("""
                        The guide has problems:
                          systems.md: no level-1 heading for the title
                          pages.txt: systems.md is listed twice
                          pages.txt: no page absent.md
                          pages.txt: no page notes.txt
                          unlisted.md: not listed in pages.txt
                          index.md: broken link to missing.md
                          index.md: no heading nowhere in systems.md
                          index.md: no heading nowhere in index.md
                          index.md: broken link to other.txt
                          index.md: no API documentation for be.imgn.ecs.Nothing
                          index.md: no API documentation for java.lang.String
                          index.md: no API documentation for be.imgn.ecs.internal.WorldImpl
                          index.md: no API documentation for be.imgn.gaia.core.base.Preconditions
                          index.md: images are not supported: picture.png""");
        assertThat(output).doesNotExist();
    }

    @Test
    void reportsASecondTitleAnInsecureLinkAndAnEmptyLink() throws IOException {
        page("index.md", """
                # ecs

                [web](http://example.com) [nothing]()

                # Another title
                """);
        pages("index.md");

        assertThatIllegalStateException()
                .isThrownBy(() -> SiteGenerator.generate(markdown, theme, output))
                .withMessage("""
                        The guide has problems:
                          index.md: 2 level-1 headings; a page has one, its title
                          index.md: insecure link, use https: http://example.com
                          index.md: empty link destination""");
    }

    @Test
    void reportsRawHtml() throws IOException {
        page("index.md", """
                # ecs

                <div class="note">
                Raw.
                </div>

                Some <b>bold</b> text.

                ```xml
                <div>In a code block.</div>
                ```

                In code: `<b>`.
                """);
        pages("index.md");

        assertThatIllegalStateException()
                .isThrownBy(() -> SiteGenerator.generate(markdown, theme, output))
                .withMessage("""
                        The guide has problems:
                          index.md: HTML is not supported: <div class="note">
                          index.md: HTML is not supported: <b>
                          index.md: HTML is not supported: </b>""");
    }

    @Test
    void acceptsTheKnownFencesOnly() throws IOException {
        page("index.md", """
                # ecs

                ```java
                class A {}
                ```

                ```java invalid
                class B
                ```

                ```text
                error
                ```

                ```xml
                <a/>
                ```

                ```shell
                ./mvnw verify
                ```

                ```kotlin
                class C
                ```

                ```
                untagged
                ```

                    indented code
                """);
        pages("index.md");

        assertThatIllegalStateException()
                .isThrownBy(() -> SiteGenerator.generate(markdown, theme, output))
                .withMessage("""
                        The guide has problems:
                          index.md: unknown code block info string 'kotlin', not one of \
                        [java, java invalid, shell, text, xml]
                          index.md: unknown code block info string '', not one of \
                        [java, java invalid, shell, text, xml]
                          index.md: indented code is not supported, fence it: indented code""");
    }

    @Test
    void marksCodeThatDoesNotCompile() throws IOException {
        page("index.md", """
                # ecs

                ```java
                class Valid {}
                ```

                ```java invalid
                class Invalid
                ```
                """);
        pages("index.md");

        SiteGenerator.generate(markdown, theme, output);

        assertThat(output.resolve("index.html"))
                .content(UTF_8)
                .contains("<pre><code class=\"language-java\">class Valid {}")
                .contains("<pre class=\"invalid\"><code class=\"language-java\">class Invalid");
    }

    @Test
    void copiesTheThemeWithItsDirectories() throws IOException {
        write(Files.createDirectories(theme.resolve("fonts/latin")).resolve("text.woff2"), "font");
        page("index.md", "# ecs");
        pages("index.md");

        SiteGenerator.generate(markdown, theme, output);

        assertThat(output.resolve("fonts/latin/text.woff2")).hasContent("font");
        assertThat(output.resolve("style.css")).hasContent("body {}");
    }

    @Test
    void requiresAHomePage() throws IOException {
        page("systems.md", "# Systems");
        pages("systems.md");

        assertThatIllegalStateException()
                .isThrownBy(() -> SiteGenerator.generate(markdown, theme, output))
                .withMessage("The guide has problems:\n  pages.txt: no index.md");
    }

    private void page(String name, String content) throws IOException {
        write(markdown.resolve(name), content);
    }

    private void pages(String... names) throws IOException {
        write(markdown.resolve("pages.txt"), "# The pages, in order\n\n" + String.join("\n", names) + "\n");
    }

    private static void write(Path file, String content) throws IOException {
        Files.writeString(file, content, UTF_8);
    }
}
