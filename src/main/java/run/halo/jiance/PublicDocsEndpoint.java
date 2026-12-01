package run.halo.jiance;

import java.time.Instant;
import java.util.Comparator;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;
import run.halo.app.core.extension.endpoint.CustomEndpoint;
import run.halo.app.extension.GroupVersion;

@Component
public class PublicDocsEndpoint implements CustomEndpoint {
    private final DocsService docs;
    public PublicDocsEndpoint(DocsService docs) { this.docs = docs; }

    Mono<DocProject> visibleProject(String slug) {
        return docs.projects().filter(p -> p.getSpec().isPublished() && slug.equals(p.getSpec().getSlug())).next()
            .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "产品不存在或未公开")));
    }

    @Override
    public RouterFunction<ServerResponse> endpoint() {
        return RouterFunctions.route()
            .GET("/projects", r -> docs.projects().filter(p -> p.getSpec().isPublished())
                .concatMap(p -> docs.pages(p.getMetadata().getName()).filter(page -> page.getSpec().getPublished() != null)
                    .count().map(count -> projectView(p, count))).collectList()
                .flatMap(v -> ServerResponse.ok().bodyValue(v)))
            .GET("/projects/{slug}", r -> visibleProject(r.pathVariable("slug"))
                .flatMap(p -> docs.pages(p.getMetadata().getName()).filter(page -> page.getSpec().getPublished() != null)
                    .sort(Comparator.comparingInt(page -> page.getSpec().getPublished().getOrder()))
                    .map(PublicDocsEndpoint::summary).collectList()
                    .map(pages -> new ProjectView(projectView(p, pages.size()), pages)))
                .flatMap(v -> ServerResponse.ok().bodyValue(v)))
            .GET("/projects/{slug}/pages/{page}", r -> visibleProject(r.pathVariable("slug"))
                .flatMapMany(p -> docs.pages(p.getMetadata().getName()))
                .filter(p -> p.getSpec().getPublished() != null
                    && r.pathVariable("page").equals(p.getSpec().getPublished().getSlug()))
                .next().switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "文档不存在或尚未发布")))
                .map(p -> new PublishedPage(summary(p), p.getSpec().getPublished().getMarkdown(), p.getSpec().getPublished().getFormat()))
                .flatMap(v -> ServerResponse.ok().bodyValue(v)))
            .GET("/projects/{slug}/search", r -> {
                var query = DocRules.text(r.queryParam("q").orElse(""), 100, "搜索关键词").toLowerCase(Locale.ROOT);
                return visibleProject(r.pathVariable("slug"))
                    .flatMapMany(p -> docs.pages(p.getMetadata().getName()))
                    .filter(p -> p.getSpec().getPublished() != null)
                    .filter(p -> !query.isBlank() && (p.getSpec().getPublished().getTitle().toLowerCase(Locale.ROOT).contains(query)
                        || p.getSpec().getPublished().getMarkdown().toLowerCase(Locale.ROOT).contains(query)))
                    .take(50).map(PublicDocsEndpoint::summary).collectList()
                    .flatMap(v -> ServerResponse.ok().bodyValue(v));
            })
            .build();
    }

    static ProjectSummary projectView(DocProject project, long count) {
        var spec = project.getSpec();
        return new ProjectSummary(spec.getTitle(), spec.getSlug(), spec.getDescription(), spec.getIcon(),
            spec.getIconUrl(), spec.getBackgroundColor(), spec.getBackgroundImage(), spec.getRepository(), spec.getDownload(), count);
    }

    static PageSummary summary(DocPage page) {
        var content = page.getSpec().getPublished();
        return new PageSummary(page.getMetadata().getName(), content.getTitle(), content.getSlug(),
            content.getParentId(), content.getOrder(), content.getSummary(), page.getSpec().getPublishedAt());
    }

    public record ProjectSummary(String title, String slug, String description, String icon, String iconUrl,
        String backgroundColor, String backgroundImage, String repository, String download, long count) { }
    public record PageSummary(String id, String title, String slug, String parentId, int order,
        String summary, Instant publishedAt) { }
    public record ProjectView(ProjectSummary project, java.util.List<PageSummary> pages) { }
    public record PublishedPage(PageSummary page, String markdown, String format) { }

    @Override
    public GroupVersion groupVersion() { return new GroupVersion("api.docs.jiance.run", "v1alpha1"); }
}
