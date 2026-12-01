package run.halo.jiance;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;
import run.halo.app.core.extension.endpoint.CustomEndpoint;
import run.halo.app.extension.GroupVersion;

@Component
public class DocsEndpoint implements CustomEndpoint {
    private final DocsService docs;
    public DocsEndpoint(DocsService docs) { this.docs = docs; }

    @Override
    public RouterFunction<ServerResponse> endpoint() {
        return RouterFunctions.route()
            .GET("/projects", r -> docs.projects().collectList().flatMap(v -> ServerResponse.ok().bodyValue(v)))
            .POST("/projects", r -> r.bodyToMono(DocsService.ProjectInput.class)
                .flatMap(v -> docs.saveProject(null, v)).flatMap(v -> ServerResponse.ok().bodyValue(v)))
            .PUT("/projects/{id}", r -> r.bodyToMono(DocsService.ProjectInput.class)
                .flatMap(v -> docs.saveProject(r.pathVariable("id"), v)).flatMap(v -> ServerResponse.ok().bodyValue(v)))
            .DELETE("/projects/{id}", r -> docs.deleteProject(r.pathVariable("id"), version(r.queryParam("version").orElse("")))
                .then(ServerResponse.noContent().build()))
            .GET("/projects/{id}/pages", r -> docs.project(r.pathVariable("id")).thenMany(docs.pages(r.pathVariable("id")))
                .map(DocsService::index)
                .collectList().flatMap(v -> ServerResponse.ok().bodyValue(v)))
            .GET("/pages/{id}", r -> docs.page(r.pathVariable("id"))
                .flatMap(v -> ServerResponse.ok().bodyValue(v)))
            .GET("/projects/{id}/export", r -> docs.export(r.pathVariable("id"))
                .flatMap(v -> ServerResponse.ok().header("Content-Disposition", "attachment; filename=jiance-docs.json").bodyValue(v)))
            .POST("/pages", r -> r.bodyToMono(DocsService.PageInput.class)
                .flatMap(v -> docs.savePage(null, v)).flatMap(v -> ServerResponse.ok().bodyValue(v)))
            .PUT("/pages/{id}", r -> r.bodyToMono(DocsService.PageInput.class)
                .flatMap(v -> docs.savePage(r.pathVariable("id"), v)).flatMap(v -> ServerResponse.ok().bodyValue(v)))
            .POST("/pages/{id}/publish", r -> r.bodyToMono(PublishInput.class)
                .flatMap(v -> docs.publish(r.pathVariable("id"), v.resourceVersion(), v.published()))
                .flatMap(v -> ServerResponse.ok().bodyValue(v)))
            .DELETE("/pages/{id}", r -> docs.deletePage(r.pathVariable("id"), version(r.queryParam("version").orElse("")))
                .then(ServerResponse.noContent().build()))
            .build()
            .filter((request, next) -> requireAdmin().then(Mono.defer(() -> next.handle(request))));
    }

    static Mono<Void> requireAdmin() {
        return ReactiveSecurityContextHolder.getContext().map(c -> c.getAuthentication())
            .filter(a -> a != null && a.isAuthenticated() && a.getAuthorities().stream()
                .anyMatch(role -> "ROLE_super-role".equals(role.getAuthority())))
            .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.FORBIDDEN, "仅站点管理员可以管理文档")))
            .then();
    }

    private static Long version(String value) {
        try { return Long.valueOf(value); }
        catch (NumberFormatException error) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "缺少资源版本"); }
    }

    public record PublishInput(Long resourceVersion, boolean published) { }

    @Override
    public GroupVersion groupVersion() { return new GroupVersion("console.api.docs.jiance.run", "v1alpha1"); }
}
