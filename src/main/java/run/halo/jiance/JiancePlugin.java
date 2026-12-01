package run.halo.jiance;

import org.springframework.stereotype.Component;
import run.halo.app.extension.Scheme;
import run.halo.app.extension.SchemeManager;
import run.halo.app.extension.index.IndexSpecs;
import run.halo.app.plugin.BasePlugin;
import run.halo.app.plugin.PluginContext;

@Component
public class JiancePlugin extends BasePlugin {
    private final SchemeManager schemes;

    public JiancePlugin(PluginContext context, SchemeManager schemes) {
        super(context);
        this.schemes = schemes;
    }

    @Override
    public void start() {
        schemes.register(DocProject.class, indexes -> indexes.add(IndexSpecs.<DocProject, String>single("spec.slug", String.class)
            .unique(true).indexFunc(project -> project.getSpec().getSlug())));
        schemes.register(DocPage.class, indexes -> {
            indexes.add(IndexSpecs.<DocPage, String>single("spec.projectId", String.class)
                .indexFunc(page -> page.getSpec().getProjectId()));
            indexes.add(IndexSpecs.<DocPage, String>single("spec.draftKey", String.class).unique(true)
                .indexFunc(page -> page.getSpec().getProjectId() + "/" + page.getSpec().getDraft().getSlug()));
        });
    }

    @Override
    public void stop() {
        schemes.unregister(Scheme.buildFromType(DocPage.class));
        schemes.unregister(Scheme.buildFromType(DocProject.class));
    }
}
