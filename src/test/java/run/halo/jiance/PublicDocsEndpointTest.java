package run.halo.jiance;

import static org.mockito.Mockito.*;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;

class PublicDocsEndpointTest {
    DocsService docs;
    DocProject project;
    DocPage page;
    WebTestClient web;

    @BeforeEach void setUp() {
        docs = mock(DocsService.class);
        project = new DocProject(); project.setMetadata(DocsService.metadata()); project.getMetadata().setName("project");
        project.getSpec().setTitle("Example"); project.getSpec().setSlug("example");
        page = DocRulesTest.page("page", "install", "");
        page.getSpec().getDraft().setMarkdown("secret draft token");
        page.getSpec().setPublished(DocRules.content(page.getSpec().getDraft()));
        page.getSpec().getPublished().setMarkdown("public installation guide");
        page.getSpec().setPublishedAt(Instant.now());
        page.getSpec().setRevisions(List.of(new DocPage.Revision("revision", Instant.now(), page.getSpec().getDraft())));
        when(docs.projects()).thenReturn(Flux.just(project));
        when(docs.pages("project")).thenReturn(Flux.just(page));
        web = WebTestClient.bindToRouterFunction(new PublicDocsEndpoint(docs).endpoint()).build();
    }

    @Test void detailOnlyExposesPublishedSnapshot() {
        web.get().uri("/projects/example/pages/install").exchange().expectStatus().isOk()
            .expectBody().jsonPath("$.markdown").isEqualTo("public installation guide")
            .jsonPath("$.spec").doesNotExist().jsonPath("$.revisions").doesNotExist();
    }

    @Test void includesConfiguredProductImageInPublicSummary() {
        project.getSpec().setIconUrl("/upload/product-logo.svg");
        web.get().uri("/projects/example").exchange().expectStatus().isOk()
            .expectBody().jsonPath("$.project.iconUrl").isEqualTo("/upload/product-logo.svg");
    }

    @Test void draftIsNotReadableOrSearchable() {
        page.getSpec().setPublished(null);
        web.get().uri("/projects/example/pages/install").exchange().expectStatus().isNotFound();
        web.get().uri("/projects/example/search?q=secret").exchange().expectStatus().isOk().expectBody().json("[]");
    }

    @Test void privateProductCannotBeReadOrSearched() {
        project.getSpec().setPublished(false);
        web.get().uri("/projects").exchange().expectStatus().isOk().expectBody().json("[]");
        web.get().uri("/projects/example").exchange().expectStatus().isNotFound();
        web.get().uri("/projects/example/search?q=public").exchange().expectStatus().isNotFound();
    }

    @Test void searchNeverMatchesPrivateDraftText() {
        web.get().uri("/projects/example/search?q=secret").exchange().expectStatus().isOk().expectBody().json("[]");
        web.get().uri("/projects/example/search?q=installation").exchange().expectStatus().isOk()
            .expectBody().jsonPath("$[0].slug").isEqualTo("install").jsonPath("$[0].markdown").doesNotExist();
    }

    @Test void anonymousCallerCannotUseManagementEndpoints() {
        WebTestClient.bindToRouterFunction(new DocsEndpoint(docs).endpoint()).build()
            .get().uri("/projects").exchange().expectStatus().isForbidden();
    }
}
