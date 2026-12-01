package run.halo.jiance;

import java.net.URI;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

final class DocRules {
    private DocRules() { }

    static String text(String value, int limit, String field) {
        var result = value == null ? "" : value.strip();
        if (result.length() > limit) bad(field + "过长，最多 " + limit + " 个字符");
        return result;
    }

    static String required(String value, int limit, String field) {
        var result = text(value, limit, field);
        if (result.isBlank()) bad("请填写" + field);
        return result;
    }

    static String slug(String value) {
        var result = required(value, 100, "访问标识");
        if (!result.matches("[a-z0-9]+(?:-[a-z0-9]+)*")) bad("访问标识只能包含小写字母、数字和中划线");
        return result;
    }

    static String url(String value) {
        var result = text(value, 1000, "链接");
        if (result.isEmpty()) return result;
        try {
            var uri = URI.create(result);
            if (!("https".equals(uri.getScheme()) || "http".equals(uri.getScheme())) || uri.getHost() == null) {
                bad("链接必须是完整的 http 或 https 地址");
            }
        } catch (IllegalArgumentException error) { bad("链接格式不正确"); }
        return result;
    }

    static String imageUrl(String value) {
        var result = text(value, 2000, "图标地址");
        if (result.isEmpty()) return result;
        try {
            var uri = URI.create(result);
            if (result.startsWith("/") && !result.startsWith("//")
                && !result.contains("\\") && uri.getHost() == null && uri.getScheme() == null) {
                return result;
            }
            if (("https".equals(uri.getScheme()) || "http".equals(uri.getScheme()))
                && uri.getHost() != null && uri.getUserInfo() == null) return result;
        } catch (IllegalArgumentException ignored) { }
        bad("图标地址请使用 http、https 或以 / 开头的本站附件地址");
        return "";
    }

    static DocPage.Content content(DocPage.Content input) {
        if (input == null) bad("文档内容不能为空");
        var result = new DocPage.Content();
        result.setTitle(required(input.getTitle(), 160, "文档标题"));
        result.setSlug(slug(input.getSlug()));
        result.setSummary(text(input.getSummary(), 500, "文档摘要"));
        result.setParentId(text(input.getParentId(), 100, "父级章节"));
        result.setOrder(input.getOrder());
        // Preserve meaningful Markdown whitespace, including fenced code indentation.
        var markdown = input.getMarkdown() == null ? "" : input.getMarkdown();
        if (markdown.length() > 100_000) bad("单篇文档最多支持 100,000 个字符，请拆分为多个章节");
        result.setMarkdown(markdown);
        var format = input.getFormat() == null ? "markdown" : input.getFormat();
        if (!format.equals("markdown") && !format.equals("html")) bad("不支持的正文格式");
        result.setFormat(format);
        return result;
    }

    static void validateTree(String pageId, DocPage.Content proposed, List<DocPage> pages) {
        var parents = new HashMap<String, String>();
        for (var page : pages) {
            var id = page.getMetadata().getName();
            if (!id.equals(pageId)) {
                if (Objects.equals(page.getSpec().getDraft().getSlug(), proposed.getSlug())
                    || (page.getSpec().getPublished() != null
                        && Objects.equals(page.getSpec().getPublished().getSlug(), proposed.getSlug()))) {
                    conflict("此产品中已存在相同的文档访问标识");
                }
            }
            parents.put(id, page.getSpec().getDraft().getParentId());
        }
        parents.put(pageId, proposed.getParentId());
        var visited = new HashSet<String>();
        var cursor = pageId;
        while (cursor != null && !cursor.isEmpty()) {
            if (!visited.add(cursor)) bad("目录不能循环嵌套");
            if (!parents.containsKey(cursor)) bad("父级章节不存在或不属于此产品");
            cursor = parents.get(cursor);
        }
    }

    static void version(Long expected, Long actual) {
        if (expected == null || !expected.equals(actual)) conflict("文档已在其他窗口更新，请重新加载后再编辑");
    }

    static void validatePublishedTree(String pageId, DocPage.Content proposed, List<DocPage> pages) {
        var parents = new HashMap<String, String>();
        for (var page : pages) {
            if (page.getSpec().getPublished() != null) {
                parents.put(page.getMetadata().getName(), page.getSpec().getPublished().getParentId());
            }
        }
        parents.put(pageId, proposed.getParentId());
        var visited = new HashSet<String>();
        var cursor = pageId;
        while (cursor != null && !cursor.isBlank() && parents.containsKey(cursor)) {
            if (!visited.add(cursor)) bad("已发布的目录会形成循环，请先发布父级章节的位置调整");
            cursor = parents.get(cursor);
        }
    }

    static void bad(String message) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }
    static void conflict(String message) { throw new ResponseStatusException(HttpStatus.CONFLICT, message); }
}
