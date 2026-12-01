package run.halo.jiance;

import lombok.Data;
import lombok.EqualsAndHashCode;
import run.halo.app.extension.AbstractExtension;
import run.halo.app.extension.GVK;

@Data
@EqualsAndHashCode(callSuper = true)
@GVK(group = "docs.jiance.run", version = "v1alpha1", kind = "DocProject",
    plural = "docprojects", singular = "docproject")
public class DocProject extends AbstractExtension {
    private Spec spec = new Spec();

    @Data
    public static class Spec {
        private String title;
        private String slug;
        private String description = "";
        private String icon = "册";
        private String iconUrl = "";
        private String backgroundColor = "";
        private String backgroundImage = "";
        private String repository = "";
        private String download = "";
        private boolean published = true;
    }
}
