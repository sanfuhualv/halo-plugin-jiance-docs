package run.halo.jiance;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import run.halo.app.extension.ExtensionUtil;
import run.halo.app.extension.ListOptions;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.ReactiveExtensionClient;
import run.halo.app.extension.index.query.QueryFactory;
import run.halo.app.extension.router.selector.FieldSelector;

@Component
public class DocsService {
    private final ReactiveExtensionClient client;

    public DocsService(ReactiveExtensionClient client) { this.client = client; }

    Flux<DocProject> projects() {
        return client.listAll(DocProject.class, new ListOptions(), Sort.by("metadata.creationTimestamp"))
            .filter(project -> !ExtensionUtil.isDeleted(project));
    }

    Mono<DocProject> project(String id) {
        return client.fetch(DocProject.class, id).filter(p -> !ExtensionUtil.isDeleted(p))
            .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "产品不存在")));
    }

    Flux<DocPage> pages(String projectId) {
        var options = new ListOptions().setFieldSelector(FieldSelector.of(QueryFactory.equal("spec.projectId", projectId)));
        return client.listAll(DocPage.class, options, Sort.unsorted())
            .filter(p -> !ExtensionUtil.isDeleted(p) && projectId.equals(p.getSpec().getProjectId()))
            .sort(Comparator.comparingInt((DocPage p) -> p.getSpec().getDraft().getOrder())
                .thenComparing(p -> p.getMetadata().getName()));
    }

    Mono<DocPage> page(String id) {
        return client.fetch(DocPage.class, id).filter(p -> !ExtensionUtil.isDeleted(p))
            .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "文档不存在")));
    }

    Mono<DocProject> saveProject(String id, ProjectInput input) {
        return Mono.defer(() -> {
            if (input == null || input.spec() == null) DocRules.bad("请填写产品信息");
            var spec = new DocProject.Spec();
            spec.setTitle(DocRules.required(input.spec().getTitle(), 100, "产品名称"));
            spec.setSlug(DocRules.slug(input.spec().getSlug()));
            spec.setDescription(DocRules.text(input.spec().getDescription(), 500, "产品简介"));
            spec.setIcon(DocRules.text(input.spec().getIcon(), 8, "图标"));
            spec.setIconUrl(DocRules.imageUrl(input.spec().getIconUrl()));
            var color = DocRules.text(input.spec().getBackgroundColor(), 7, "背景颜色");
            if (!color.isEmpty() && !color.matches("#[a-fA-F0-9]{6}")) DocRules.bad("背景颜色请使用六位十六进制颜色");
            spec.setBackgroundColor(color);
            spec.setBackgroundImage(DocRules.imageUrl(input.spec().getBackgroundImage()));
            spec.setRepository(DocRules.url(input.spec().getRepository()));
            spec.setDownload(DocRules.url(input.spec().getDownload()));
            spec.setPublished(input.spec().isPublished());
            return projects().any(p -> p.getSpec().getSlug().equals(spec.getSlug())
                    && !p.getMetadata().getName().equals(id))
                .flatMap(exists -> {
                    if (exists) DocRules.conflict("此产品访问标识已存在");
                    if (id == null) {
                        var p = new DocProject();
                        p.setMetadata(metadata()); p.setSpec(spec);
                        return client.create(p);
                    }
                    return project(id).flatMap(p -> {
                        DocRules.version(input.resourceVersion(), p.getMetadata().getVersion());
                        p.setSpec(spec);
                        return client.update(p);
                    });
                });
        });
    }

    Mono<DocPage> savePage(String id, PageInput input) {
        return Mono.defer(() -> {
            if (input == null) DocRules.bad("请填写文档");
            DocRules.required(input.projectId(), 100, "所属产品");
            var content = DocRules.content(input.content());
            var source = id == null ? Mono.fromSupplier(() -> {
                var page = new DocPage(); page.setMetadata(metadata());
                page.getSpec().setProjectId(input.projectId()); return page;
            }) : page(id);
            return project(input.projectId()).then(source).flatMap(page -> {
                if (!input.projectId().equals(page.getSpec().getProjectId())) DocRules.bad("不能跨产品移动文档");
                if (id != null) DocRules.version(input.resourceVersion(), page.getMetadata().getVersion());
                return pages(input.projectId()).collectList().flatMap(all -> {
                    DocRules.validateTree(page.getMetadata().getName(), content, all);
                    if (id != null && !page.getSpec().getDraft().equals(content)) {
                        var revisions = new ArrayList<>(page.getSpec().getRevisions());
                        revisions.addFirst(new DocPage.Revision(UUID.randomUUID().toString(),
                            page.getSpec().getUpdatedAt(), page.getSpec().getDraft()));
                        page.getSpec().setRevisions(new ArrayList<>(revisions.subList(0, Math.min(10, revisions.size()))));
                    }
                    page.getSpec().setDraft(content);
                    page.getSpec().setUpdatedAt(Instant.now());
                    return id == null ? client.create(page) : client.update(page);
                });
            });
        });
    }

    Mono<DocPage> publish(String id, Long version, boolean published) {
        return page(id).flatMap(page -> {
            DocRules.version(version, page.getMetadata().getVersion());
            if (published && page.getSpec().getDraft().getMarkdown().isBlank()) DocRules.bad("请先填写正文再发布");
            return pages(page.getSpec().getProjectId()).collectList().flatMap(all -> {
                DocRules.validateTree(id, page.getSpec().getDraft(), all);
                if (published) DocRules.validatePublishedTree(id, page.getSpec().getDraft(), all);
                page.getSpec().setPublished(published ? DocRules.content(page.getSpec().getDraft()) : null);
                page.getSpec().setPublishedAt(published ? Instant.now() : null);
                return client.update(page);
            });
        });
    }

    Mono<Void> deletePage(String id, Long version) {
        return page(id).flatMap(page -> {
            DocRules.version(version, page.getMetadata().getVersion());
            return pages(page.getSpec().getProjectId())
                .any(p -> id.equals(p.getSpec().getDraft().getParentId())
                    || (p.getSpec().getPublished() != null && id.equals(p.getSpec().getPublished().getParentId())))
                .flatMap(children -> {
                    if (children) DocRules.conflict("请先移动或删除此章节下的子文档");
                    return client.delete(page);
                });
        }).then();
    }

    Mono<Void> deleteProject(String id, Long version) {
        return project(id).flatMap(project -> {
            DocRules.version(version, project.getMetadata().getVersion());
            return pages(id).hasElements().flatMap(hasPages -> {
                if (hasPages) DocRules.conflict("此产品仍有文档，请先导出并清空文档后删除");
                return client.delete(project);
            });
        }).then();
    }

    Mono<Export> export(String id) {
        return project(id).flatMap(p -> pages(id).collectList()
            .map(pages -> new Export("jiance-docs/1", Instant.now(), p, pages)));
    }

    static Metadata metadata() {
        var metadata = new Metadata(); metadata.setName(UUID.randomUUID().toString()); return metadata;
    }

    // The chapter list does not transfer Markdown bodies or revision history.
    static DocPage index(DocPage page) {
        var result = new DocPage();
        result.setMetadata(page.getMetadata());
        result.getSpec().setProjectId(page.getSpec().getProjectId());
        var draft = DocRules.content(page.getSpec().getDraft());
        draft.setMarkdown("");
        result.getSpec().setDraft(draft);
        if (page.getSpec().getPublished() != null) {
            var published = DocRules.content(page.getSpec().getPublished());
            published.setMarkdown("");
            result.getSpec().setPublished(published);
        }
        result.getSpec().setUpdatedAt(page.getSpec().getUpdatedAt());
        result.getSpec().setPublishedAt(page.getSpec().getPublishedAt());
        return result;
    }

    public record ProjectInput(Long resourceVersion, DocProject.Spec spec) { }
    public record PageInput(Long resourceVersion, String projectId, DocPage.Content content) { }
    public record Export(String format, Instant exportedAt, DocProject project, List<DocPage> pages) { }
}
