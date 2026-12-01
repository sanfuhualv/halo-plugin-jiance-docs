package run.halo.jiance;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import run.halo.app.extension.ListOptions;
import run.halo.app.extension.ReactiveExtensionClient;

class DocsServiceTest {
    ReactiveExtensionClient client;
    DocsService service;
    DocPage page;
    DocProject project;

    @BeforeEach void setUp() {
        client = mock(ReactiveExtensionClient.class); service = new DocsService(client);
        page = DocRulesTest.page("page", "install", "");
        page.getSpec().getDraft().setMarkdown("original published content");
        page.getSpec().setPublished(DocRules.content(page.getSpec().getDraft()));
        project = new DocProject(); project.setMetadata(DocsService.metadata()); project.getMetadata().setName("project");
        when(client.fetch(DocPage.class, "page")).thenAnswer(i -> Mono.just(page));
        when(client.fetch(DocProject.class, "project")).thenReturn(Mono.just(project));
        when(client.listAll(eq(DocPage.class), any(ListOptions.class), any(Sort.class))).thenAnswer(i -> Flux.just(page));
        when(client.update(any(DocPage.class))).thenAnswer(i -> { DocPage saved = i.getArgument(0); saved.getMetadata().setVersion(saved.getMetadata().getVersion() + 1); return Mono.just(saved); });
    }

    @Test void savingDraftKeepsPublishedSnapshot() {
        var draft = DocRules.content(page.getSpec().getDraft()); draft.setMarkdown("new private draft");
        var updated = service.savePage("page", new DocsService.PageInput(1L, "project", draft)).block();
        assertEquals("new private draft", updated.getSpec().getDraft().getMarkdown());
        assertEquals("original published content", updated.getSpec().getPublished().getMarkdown());
        assertEquals("original published content", updated.getSpec().getRevisions().getFirst().content().getMarkdown());
    }

    @Test void publishesAnIndependentSnapshot() {
        var result = service.publish("page", 1L, true).block();
        result.getSpec().getDraft().setMarkdown("later edit");
        assertEquals("original published content", result.getSpec().getPublished().getMarkdown());
        assertNotNull(result.getSpec().getPublishedAt());
    }

    @Test void preventsLostUpdates() {
        assertThrows(ResponseStatusException.class, () -> service.savePage("page", new DocsService.PageInput(0L, "project", page.getSpec().getDraft())).block());
        verify(client, never()).update(any(DocPage.class));
    }

    @Test void refusesDeletingAParentOfPublishedChildren() {
        var child = DocRulesTest.page("child", "child", "");
        child.getSpec().setPublished(DocRules.content(child.getSpec().getDraft()));
        child.getSpec().getPublished().setParentId("page");
        when(client.listAll(eq(DocPage.class), any(ListOptions.class), any(Sort.class))).thenReturn(Flux.just(page, child));
        assertThrows(ResponseStatusException.class, () -> service.deletePage("page", 1L).block());
        verify(client, never()).delete(any());
    }

    @Test void historyIsBoundedToTenSnapshots() {
        for (int index = 0; index < 15; index++) {
            var draft = DocRules.content(page.getSpec().getDraft()); draft.setMarkdown("revision " + index);
            service.savePage("page", new DocsService.PageInput(page.getMetadata().getVersion(), "project", draft)).block();
        }
        assertEquals(10, page.getSpec().getRevisions().size());
        assertEquals("revision 13", page.getSpec().getRevisions().getFirst().content().getMarkdown());
    }
}
