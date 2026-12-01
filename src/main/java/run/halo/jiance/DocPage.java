package run.halo.jiance;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;
import run.halo.app.extension.AbstractExtension;
import run.halo.app.extension.GVK;

@Data
@EqualsAndHashCode(callSuper = true)
@GVK(group = "docs.jiance.run", version = "v1alpha1", kind = "DocPage",
    plural = "docpages", singular = "docpage")
public class DocPage extends AbstractExtension {
    private Spec spec = new Spec();

    @Data
    public static class Spec {
        private String projectId;
        private Content draft = new Content();
        private Content published;
        private Instant updatedAt;
        private Instant publishedAt;
        private List<Revision> revisions = new ArrayList<>();
    }

    @Data
    public static class Content {
        private String title = "";
        private String slug = "";
        private String parentId = "";
        private int order;
        private String markdown = "";
        private String format = "markdown";
        private String summary = "";
    }

    public record Revision(String id, Instant savedAt, Content content) { }
}
