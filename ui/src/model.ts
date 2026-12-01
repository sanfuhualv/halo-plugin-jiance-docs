export interface Content {
  title: string;
  slug: string;
  parentId: string;
  order: number;
  markdown: string;
  format?: "markdown" | "html";
  summary: string;
}
export interface Metadata {
  name: string;
  version: number;
  creationTimestamp: string;
}
export interface ProjectSpec {
  title: string;
  slug: string;
  description: string;
  icon: string;
  iconUrl?: string;
  backgroundColor?: string;
  backgroundImage?: string;
  repository: string;
  download: string;
  published: boolean;
}
export interface Project {
  metadata: Metadata;
  spec: ProjectSpec;
}
export interface Revision {
  id: string;
  savedAt: string;
  content: Content;
}
export interface Page {
  metadata: Metadata;
  spec: {
    projectId: string;
    draft: Content;
    published: Content | null;
    updatedAt: string;
    publishedAt: string | null;
    revisions: Revision[];
  };
}
export interface PageSummary {
  id: string;
  title: string;
  slug: string;
  parentId: string;
  order: number;
  summary: string;
  publishedAt: string;
}
export interface PublicProject {
  title: string;
  slug: string;
  description: string;
  icon: string;
  iconUrl?: string;
  backgroundColor?: string;
  backgroundImage?: string;
  repository: string;
  download: string;
  count: number;
}

export const adminApi = "/apis/console.api.docs.jiance.run/v1alpha1";
export const publicApi = "/apis/api.docs.jiance.run/v1alpha1";

export async function request<T>(
  path: string,
  method = "GET",
  body?: unknown,
): Promise<T> {
  const response = await fetch(path, {
    method,
    credentials: "same-origin",
    headers:
      body === undefined
        ? { Accept: "application/json" }
        : { Accept: "application/json", "Content-Type": "application/json" },
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  if (
    response.redirected &&
    new URL(response.url).pathname.startsWith("/login")
  ) {
    throw new Error(
      path.startsWith(adminApi)
        ? "登录状态已失效，请重新登录 Halo 后重试，未保存内容仍保留在当前浏览器。"
        : "这份文档暂时无法公开访问。",
    );
  }
  if (!response.ok) {
    const error = await response.json().catch(() => ({}));
    throw new Error(
      error.detail ||
        error.message ||
        (response.status === 403
          ? "请使用站点管理员账号登录"
          : `请求失败（${response.status}）`),
    );
  }
  if (response.status === 204) return undefined as T;
  return response.json();
}

export function download(
  name: string,
  content: string,
  type = "text/markdown;charset=utf-8",
) {
  const url = URL.createObjectURL(new Blob([content], { type }));
  const anchor = Object.assign(document.createElement("a"), {
    href: url,
    download: name,
  });
  anchor.click();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}

export function flatten<
  T extends { id: string; parentId: string; order: number },
>(items: T[]) {
  const ids = new Set(items.map((p) => p.id));
  const result: (T & { depth: number })[] = [];
  const visited = new Set<string>();
  function walk(parent: string, depth: number) {
    for (const item of items
      .filter((p) => (ids.has(p.parentId) ? p.parentId : "") === parent)
      .sort((a, b) => a.order - b.order || a.id.localeCompare(b.id))) {
      if (visited.has(item.id)) continue;
      visited.add(item.id);
      result.push({ ...item, depth });
      walk(item.id, depth + 1);
    }
  }
  walk("", 0);
  return result;
}

export const templates = {
  quickstart: {
    name: "快速开始",
    markdown:
      "## 开始之前\n\n介绍这个产品能帮助你完成什么，以及需要准备的环境。\n\n> 💡 提示：第一次使用，建议按顺序完成以下步骤。\n\n## 1. 安装\n\n```bash\n# 在这里填写安装命令\n```\n\n## 2. 完成配置\n\n填写必要的配置项。\n\n## 3. 验证结果\n\n描述成功后应该看到的页面或输出。\n\n## 下一步\n\n链接到更详细的使用教程。\n",
  },
  deploy: {
    name: "部署指南",
    markdown:
      "## 环境要求\n\n| 项目 | 要求 |\n| --- | --- |\n| 操作系统 | 按实际支持情况填写 |\n| 运行环境 | 填写版本要求 |\n| 内存与存储 | 填写最低配置 |\n\n## 部署前准备\n\n1. 准备安装文件。\n2. 备份已有数据。\n3. 确认网络和端口。\n\n## 安装步骤\n\n```yaml\n# compose.yaml 示例，请替换为你的服务配置\nservices:\n  app:\n    image: your-image:version\n    restart: unless-stopped\n```\n\n```bash\ndocker compose up -d\ndocker compose logs -f\n```\n\n## 验证部署\n\n说明访问地址、健康检查方法和预期输出。\n\n## 常见问题\n\n### 服务无法启动\n\n描述排查步骤和日志位置。\n\n## 升级与回退\n\n> ⚠️ 注意：升级前请备份配置与数据。\n\n填写升级步骤、兼容性变化和失败后的恢复方法。\n",
  },
  config: {
    name: "配置参考",
    markdown:
      "## 配置文件\n\n```yaml\n# 示例配置\nport: 8080\nlogLevel: info\n```\n\n## 参数说明\n\n| 参数 | 类型 | 默认值 | 必填 | 说明 |\n| --- | --- | --- | --- | --- |\n| port | number | 8080 | 否 | 服务监听端口 |\n| logLevel | string | info | 否 | 日志级别 |\n\n## 环境变量\n\n说明环境变量与配置文件的覆盖顺序。\n",
  },
};

export function cardStyle(spec: {
  backgroundColor?: string;
  backgroundImage?: string;
}) {
  return {
    backgroundColor: spec.backgroundColor || undefined,
    backgroundImage: spec.backgroundImage
      ? `linear-gradient(#ffffffd9, #ffffffed), url(${JSON.stringify(spec.backgroundImage)})`
      : undefined,
    backgroundSize: "cover",
    backgroundPosition: "center",
  };
}
