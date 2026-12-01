package run.halo.jiance;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class DocsWeb {
    private final run.halo.app.theme.TemplateNameResolver templates;
    private final String assets;

    public DocsWeb(run.halo.app.theme.TemplateNameResolver templates) throws IOException {
        this.templates = templates;
        try (var stream = new ClassPathResource("site/index.html", getClass().getClassLoader()).getInputStream()) {
            var reader = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            assets = reader.lines().filter(line -> line.contains("<script type=\"module\"") || line.contains("<link rel=\"stylesheet\""))
                .collect(java.util.stream.Collectors.joining("\n"));
        }
    }

    @GetMapping(value = {"/docs", "/docs/", "/docs/{project}", "/docs/{project}/{page}"},
        produces = MediaType.TEXT_HTML_VALUE)
    public reactor.core.publisher.Mono<org.springframework.web.reactive.result.view.Rendering> reader(
        org.springframework.web.server.ServerWebExchange exchange) {
        return templates.resolveTemplateNameOrDefault(exchange, "jiance-docs")
            .map(name -> org.springframework.web.reactive.result.view.Rendering.view(name)
                .modelAttribute("jianceReaderAssets", assets)
                .modelAttribute("_templateId", "jiance-docs")
                .build());
    }

    @GetMapping({"/guidebook", "/guidebook/", "/guidebook/{project}", "/guidebook/{project}/{page}"})
    public ResponseEntity<Void> legacy(org.springframework.web.server.ServerWebExchange exchange) {
        var path = exchange.getRequest().getURI().getRawPath();
        return ResponseEntity.status(308).header("Location", "/docs" + path.substring(10)).build();
    }
}
