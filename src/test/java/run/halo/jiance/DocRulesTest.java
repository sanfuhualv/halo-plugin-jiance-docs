package run.halo.jiance;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class DocRulesTest {
    @Test void preservesNativeEditorFormatAndLegacyMarkdown() {
        var input = page("a", "install", "").getSpec().getDraft();
        assertEquals("markdown", DocRules.content(input).getFormat());
        input.setFormat("html");
        input.setMarkdown("<h2>Install</h2><p>Hello</p>");
        var output = DocRules.content(input);
        assertEquals("html", output.getFormat());
        assertEquals(input.getMarkdown(), output.getMarkdown());
        input.setFormat("unknown");
        assertThrows(ResponseStatusException.class, () -> DocRules.content(input));
    }
    static DocPage page(String id, String slug, String parent) {
        var page = new DocPage();
        var metadata = DocsService.metadata(); metadata.setName(id); metadata.setVersion(1L);
        page.setMetadata(metadata); page.getSpec().setProjectId("project");
        page.getSpec().getDraft().setTitle(slug);
        page.getSpec().getDraft().setSlug(slug);
        page.getSpec().getDraft().setParentId(parent);
        return page;
    }

    @Test void rejectsCycles() {
        var a = page("a", "one", ""); var b = page("b", "two", "a");
        var proposed = DocRules.content(a.getSpec().getDraft()); proposed.setParentId("b");
        assertThrows(ResponseStatusException.class, () -> DocRules.validateTree("a", proposed, List.of(a, b)));
    }

    @Test void rejectsCrossProjectAndMissingParents() {
        var proposed = page("a", "one", "other-project-page").getSpec().getDraft();
        assertThrows(ResponseStatusException.class, () -> DocRules.validateTree("a", proposed, List.of()));
    }

    @Test void publicationCannotIntroduceCycleAcrossSeparateDrafts() {
        var a = page("a", "one", ""); var b = page("b", "two", "a");
        a.getSpec().setPublished(DocRules.content(a.getSpec().getDraft()));
        a.getSpec().getPublished().setParentId("b");
        b.getSpec().setPublished(DocRules.content(b.getSpec().getDraft()));
        b.getSpec().getPublished().setParentId("");
        assertDoesNotThrow(() -> DocRules.validateTree("b", b.getSpec().getDraft(), List.of(a, b)));
        assertThrows(ResponseStatusException.class, () -> DocRules.validatePublishedTree("b", b.getSpec().getDraft(), List.of(a, b)));
    }

    @Test void reservesPublishedSlugWhileDraftIsRenamed() {
        var a = page("a", "new-name", "");
        var published = DocRules.content(a.getSpec().getDraft()); published.setSlug("old-name");
        a.getSpec().setPublished(published);
        assertThrows(ResponseStatusException.class, () -> DocRules.validateTree("b", page("b", "old-name", "").getSpec().getDraft(), List.of(a)));
    }

    @Test void rejectsUnsafeLinksAndInvalidSlugs() {
        assertThrows(ResponseStatusException.class, () -> DocRules.url("javascript:alert(1)"));
        assertThrows(ResponseStatusException.class, () -> DocRules.url("https:///missing-host"));
        assertThrows(ResponseStatusException.class, () -> DocRules.slug("../admin"));
        assertEquals("https://example.com/download", DocRules.url("https://example.com/download"));
    }

    @Test void preservesWhitespaceAndCopiesContent() {
        var input = page("a", "install", "").getSpec().getDraft();
        input.setMarkdown("  indented\n\n```yaml\n  value: 1\n```\n\n");
        var output = DocRules.content(input);
        assertNotSame(input, output);
        assertEquals(input.getMarkdown(), output.getMarkdown());
    }

    @Test void acceptsPublicAndLocalProductImages() {
        assertEquals("", DocRules.imageUrl(null));
        assertEquals("/upload/product-logo.svg", DocRules.imageUrl("/upload/product-logo.svg"));
        assertEquals("https://example.com/logo.png", DocRules.imageUrl("https://example.com/logo.png"));
    }

    @Test void rejectsExecutableAndAmbiguousProductImages() {
        for (var value : List.of("javascript:alert(1)", "data:image/svg+xml,test", "//example.com/logo.svg",
            "/\\example.com/logo.svg", "https://user:pass@example.com/icon.svg", "relative.svg")) {
            assertThrows(ResponseStatusException.class, () -> DocRules.imageUrl(value), value);
        }
    }

    @Test void rejectsStaleAndAbsentVersions() {
        assertThrows(ResponseStatusException.class, () -> DocRules.version(null, 2L));
        assertThrows(ResponseStatusException.class, () -> DocRules.version(1L, 2L));
        assertDoesNotThrow(() -> DocRules.version(2L, 2L));
    }

    @Test void chapterIndexDoesNotTransferBodiesOrRevisions() {
        var page = page("a", "one", ""); page.getSpec().getDraft().setMarkdown("private draft body");
        page.getSpec().setPublished(DocRules.content(page.getSpec().getDraft()));
        page.getSpec().setRevisions(List.of(new DocPage.Revision("r", java.time.Instant.now(), page.getSpec().getDraft())));
        var index = DocsService.index(page);
        assertEquals("", index.getSpec().getDraft().getMarkdown());
        assertEquals("", index.getSpec().getPublished().getMarkdown());
        assertTrue(index.getSpec().getRevisions().isEmpty());
        assertEquals("private draft body", page.getSpec().getDraft().getMarkdown());
    }
}
