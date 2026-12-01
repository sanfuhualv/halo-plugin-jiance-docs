<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from "vue";
import HaloEditor from "./HaloEditor.vue";
import { uploadAttachment } from "./attachments";
import Icon from "./Icon.vue";
import WelcomeBanner from "./WelcomeBanner.vue";
import Markdown from "./Markdown.vue";
import Modal from "./Modal.vue";
import ProjectCard from "./ProjectCard.vue";
import ProductIcon from "./ProductIcon.vue";
import DocTree from "./DocTree.vue";
import {
  cardStyle,
  adminApi,
  download,
  flatten,
  request,
  templates,
  type Content,
  type Page,
  type Project,
  type ProjectSpec,
} from "./model";
import "./style.css";

const projects = ref<Project[]>([]);
const current = ref<Project | null>(null);
const pages = ref<Page[]>([]);
const active = ref<Page | null>(null);
const draft = ref<Content | null>(null);
const saved = ref("");
const loading = ref(true);
const saving = ref(false);
const working = ref(false);
const notice = ref("");
const error = ref("");
const filter = ref("");
const nativeMode = ref(true);
const uploading = ref(false);
const mode = ref<"split" | "edit" | "preview">("split");
const dialog = ref<
  "" | "project" | "page" | "history" | "delete" | "templates"
>("");
const editingProject = ref<Project | null>(null);
const projectForm = ref<ProjectSpec>({
  title: "",
  slug: "",
  description: "",
  icon: "册",
  iconUrl: "",
  backgroundColor: "",
  backgroundImage: "",
  repository: "",
  download: "",
  published: true,
});
const pageForm = ref<Content>({
  title: "",
  slug: "",
  parentId: "",
  order: 100,
  markdown: "",
  summary: "",
});
const creatingPage = ref(false);
const deleteKind = ref<"page" | "project">("page");
const fileInput = ref<HTMLInputElement>();
const editor = ref<HTMLTextAreaElement>();
const recovery = ref<Content | null>(null);
let saveTimer: ReturnType<typeof setTimeout> | undefined;
let noticeTimer: ReturnType<typeof setTimeout> | undefined;
let pending: Promise<void> | undefined;
let navigationToken = 0;

const dirty = computed(
  () => !!draft.value && JSON.stringify(draft.value) !== saved.value,
);
const tree = computed(() =>
  flatten(
    pages.value.map((p) => ({ id: p.metadata.name, ...p.spec.draft, page: p })),
  ),
);
const visibleTree = computed(() =>
  tree.value.filter((p) =>
    p.title.toLowerCase().includes(filter.value.toLowerCase()),
  ),
);
const chapters = computed(() =>
  pages.value.map((p) => ({
    id: p.metadata.name,
    ...p.spec.draft,
    published: !!p.spec.published,
  })),
);
function selectChapter(id: string) {
  const selected = pages.value.find((p) => p.metadata.name === id);
  if (selected) void openPage(selected);
}
const filteredProjects = computed(() =>
  projects.value.filter((p) =>
    (p.spec.title + p.spec.description)
      .toLowerCase()
      .includes(filter.value.toLowerCase()),
  ),
);
const publishedCount = computed(
  () => pages.value.filter((p) => p.spec.published).length,
);
const words = computed(
  () => draft.value?.markdown.replace(/<[^>]*>/g, "").replace(/\s/g, "").length || 0,
);
const liveChanged = computed(
  () =>
    active.value?.spec.published &&
    JSON.stringify(active.value.spec.published) !== JSON.stringify(draft.value),
);
const slugPattern = "[a-z0-9]+(-[a-z0-9]+)*";

async function uploadProjectImage(
  event: Event,
  field: "iconUrl" | "backgroundImage",
) {
  const input = event.target as HTMLInputElement;
  const file = input.files?.[0];
  if (!file) return;
  uploading.value = true;
  error.value = "";
  try {
    const attachment = await uploadAttachment(file);
    projectForm.value[field] = attachment.status!.permalink!;
    toast("已上传到 Halo 附件的简册分类");
  } catch (cause) {
    fail(cause);
  } finally {
    uploading.value = false;
    input.value = "";
  }
}
function updateNative(html: string) {
  if (draft.value) {
    draft.value.markdown = html;
    draft.value.format = "html";
  }
}
function toast(text: string) {
  notice.value = text;
  clearTimeout(noticeTimer);
  noticeTimer = setTimeout(() => (notice.value = ""), 3500);
}
function fail(cause: unknown) {
  error.value = cause instanceof Error ? cause.message : "操作失败，请重试";
}
function freshSlug(prefix: string) {
  return `${prefix}-${crypto.randomUUID().slice(0, 8)}`;
}
function copy<T>(value: T): T {
  return JSON.parse(JSON.stringify(value));
}
function cacheKey(id: string) {
  return `jiance-draft:${location.host}:${id}`;
}
function cacheWrite() {
  if (active.value && dirty.value) {
    try {
      localStorage.setItem(
        cacheKey(active.value.metadata.name),
        JSON.stringify(draft.value),
      );
    } catch {
      /* Server saving continues if local storage is full. */
    }
  }
}
function cacheRemove(id: string) {
  try {
    localStorage.removeItem(cacheKey(id));
  } catch {
    /* Storage can be disabled. */
  }
}

watch(
  draft,
  () => {
    clearTimeout(saveTimer);
    if (!dirty.value || !active.value || recovery.value) return;
    cacheWrite();
    saveTimer = setTimeout(() => {
      void flush().catch(fail);
    }, 1800);
  },
  { deep: true },
);

async function flush(): Promise<void> {
  clearTimeout(saveTimer);
  if (pending) {
    await pending;
    if (dirty.value) return flush();
    return;
  }
  if (!active.value || !draft.value || !dirty.value) return;
  const page = active.value;
  const snapshot = copy(draft.value);
  saving.value = true;
  pending = (async () => {
    const result = await request<Page>(
      `${adminApi}/pages/${page.metadata.name}`,
      "PUT",
      {
        resourceVersion: page.metadata.version,
        projectId: page.spec.projectId,
        content: snapshot,
      },
    );
    active.value = result;
    saved.value = JSON.stringify(snapshot);
    const index = pages.value.findIndex(
      (p) => p.metadata.name === result.metadata.name,
    );
    if (index >= 0) pages.value[index] = result;
    if (!dirty.value) cacheRemove(result.metadata.name);
  })();
  try {
    await pending;
  } finally {
    pending = undefined;
    saving.value = false;
  }
}

function activate(page: Page) {
  clearTimeout(saveTimer);
  recovery.value = null;
  active.value = page;
  draft.value = copy(page.spec.draft);
  saved.value = JSON.stringify(draft.value);
  try {
    const cached = localStorage.getItem(cacheKey(page.metadata.name));
    if (cached && cached !== saved.value) {
      const value = JSON.parse(cached);
      if (
        typeof value.markdown === "string" &&
        typeof value.title === "string" &&
        typeof value.slug === "string"
      )
        recovery.value = value;
    }
  } catch {
    /* Invalid local recovery data is ignored. */
  }
}

async function openPage(page: Page) {
  const token = ++navigationToken;
  try {
    await flush();
    if (token !== navigationToken) return;
    const data = await request<Page>(`${adminApi}/pages/${page.metadata.name}`);
    if (token === navigationToken) {
      activate(data);
      error.value = "";
    }
  } catch (cause) {
    fail(cause);
  }
}
async function openProject(project: Project | null) {
  const token = ++navigationToken;
  try {
    await flush();
    if (token !== navigationToken) return;
    current.value = project;
    active.value = null;
    draft.value = null;
    pages.value = [];
    recovery.value = null;
    filter.value = "";
    error.value = "";
    if (project) {
      loading.value = true;
      const list = await request<Page[]>(
        `${adminApi}/projects/${project.metadata.name}/pages`,
      );
      if (token !== navigationToken) return;
      pages.value = list;
      if (list[0]) {
        const detail = await request<Page>(
          `${adminApi}/pages/${list[0].metadata.name}`,
        );
        if (token === navigationToken) activate(detail);
      }
    }
  } catch (cause) {
    if (token === navigationToken) fail(cause);
  } finally {
    if (token === navigationToken) loading.value = false;
  }
}
async function reloadProjects() {
  projects.value = await request<Project[]>(`${adminApi}/projects`);
}
onMounted(async () => {
  try {
    await reloadProjects();
  } catch (cause) {
    fail(cause);
  } finally {
    loading.value = false;
  }
});

const previewCount = ref(0);
function showProject(project: Project | null) {
  previewCount.value = 0;
  if (project) {
    void request<Page[]>(`${adminApi}/projects/${project.metadata.name}/pages`).then(items => {
      if (editingProject.value?.metadata.name === project.metadata.name) previewCount.value = items.filter(item => !!item.spec.published).length;
    }).catch(fail);
  }
  editingProject.value = project;
  projectForm.value = project
    ? copy(project.spec)
    : {
        title: "",
        slug: freshSlug("project"),
        description: "",
        icon: "册",
        iconUrl: "",
        backgroundColor: "",
        backgroundImage: "",
        repository: "",
        download: "",
        published: true,
      };
  dialog.value = "project";
}
async function saveProject() {
  working.value = true;
  error.value = "";
  try {
    const project = await request<Project>(
      `${adminApi}/projects${editingProject.value ? "/" + editingProject.value.metadata.name : ""}`,
      editingProject.value ? "PUT" : "POST",
      {
        resourceVersion: editingProject.value?.metadata.version,
        spec: projectForm.value,
      },
    );
    await reloadProjects();
    dialog.value = "";
    if (
      !editingProject.value ||
      current.value?.metadata.name === project.metadata.name
    )
      await openProject(project);
    toast(
      editingProject.value
        ? "产品信息已更新"
        : "产品已创建，开始编写第一篇教程吧",
    );
  } catch (cause) {
    fail(cause);
  } finally {
    working.value = false;
  }
}

function newPage(template?: keyof typeof templates) {
  creatingPage.value = true;
  pageForm.value = {
    title: template ? templates[template].name : "",
    slug: freshSlug("page"),
    parentId: "",
    order: Math.max(0, ...pages.value.map((p) => p.spec.draft.order)) + 100,
    markdown: template ? templates[template].markdown : "",
    summary: "",
  };
  dialog.value = "page";
}
function editPage() {
  if (draft.value) {
    creatingPage.value = false;
    pageForm.value = copy(draft.value);
    dialog.value = "page";
  }
}
async function savePageSettings() {
  if (!current.value) return;
  working.value = true;
  error.value = "";
  try {
    await flush();
    if (creatingPage.value) {
      const result = await request<Page>(`${adminApi}/pages`, "POST", {
        projectId: current.value.metadata.name,
        content: pageForm.value,
      });
      pages.value.push(result);
      activate(result);
    } else {
      draft.value = {
        ...pageForm.value,
        markdown: draft.value?.markdown || "",
        format: draft.value?.format || "markdown",
      };
      await flush();
    }
    dialog.value = "";
    toast(creatingPage.value ? "文档已创建" : "文档设置已保存");
  } catch (cause) {
    fail(cause);
  } finally {
    working.value = false;
  }
}
async function publish(published = true) {
  working.value = true;
  error.value = "";
  try {
    await flush();
    if (!active.value) return;
    const result = await request<Page>(
      `${adminApi}/pages/${active.value.metadata.name}/publish`,
      "POST",
      { resourceVersion: active.value.metadata.version, published },
    );
    pages.value = pages.value.map((p) =>
      p.metadata.name === result.metadata.name ? result : p,
    );
    activate(result);
    toast(
      published ? "文档已发布，访客可以阅读了" : "文档已撤回，草稿仍然保留",
    );
  } catch (cause) {
    fail(cause);
  } finally {
    working.value = false;
  }
}
function insert(text: string) {
  if (!draft.value) return;
  const area = editor.value;
  const start = area?.selectionStart ?? draft.value.markdown.length;
  const end = area?.selectionEnd ?? start;
  draft.value.markdown =
    draft.value.markdown.slice(0, start) +
    text +
    draft.value.markdown.slice(end);
  area?.focus();
}
function editorKey(event: KeyboardEvent) {
  if (event.key === "Tab") {
    event.preventDefault();
    insert("  ");
  }
}
function hotkey(event: KeyboardEvent) {
  if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === "s") {
    event.preventDefault();
    void flush()
      .then(() => toast("草稿已保存"))
      .catch(fail);
  }
}
function unload(event: BeforeUnloadEvent) {
  if (dirty.value) {
    cacheWrite();
    event.preventDefault();
    event.returnValue = "";
  }
}
onMounted(() => {
  window.addEventListener("keydown", hotkey);
  window.addEventListener("beforeunload", unload);
});
onBeforeUnmount(() => {
  cacheWrite();
  clearTimeout(saveTimer);
  clearTimeout(noticeTimer);
  window.removeEventListener("keydown", hotkey);
  window.removeEventListener("beforeunload", unload);
});

async function exportProject() {
  if (!current.value) return;
  try {
    await flush();
    const data = await request<unknown>(
      `${adminApi}/projects/${current.value.metadata.name}/export`,
    );
    download(
      `${current.value.spec.slug}-backup.json`,
      JSON.stringify(data, null, 2),
      "application/json;charset=utf-8",
    );
    toast("已导出正文、目录和修订记录；外链附件请单独备份");
  } catch (cause) {
    fail(cause);
  }
}
async function importFile(event: Event) {
  const input = event.target as HTMLInputElement;
  const file = input.files?.[0];
  if (!file) return;
  working.value = true;
  error.value = "";
  try {
    await flush();
    if (file.size > 20_000_000) throw new Error("文件超过 20 MB，请拆分后导入");
    const text = await file.text();
    if (/\.json$/i.test(file.name)) {
      const backup = JSON.parse(text);
      if (
        backup.format !== "jiance-docs/1" ||
        !backup.project?.spec ||
        !Array.isArray(backup.pages) ||
        backup.pages.length > 500
      )
        throw new Error("请选择简册导出的 JSON 备份文件（最多 500 篇）");
      const ids = new Set(backup.pages.map((p: Page) => p.metadata?.name));
      const slugs = new Set<string>();
      for (const page of backup.pages as Page[]) {
        const content = page.spec?.draft;
        if (
          !page.metadata?.name ||
          !content ||
          typeof content.markdown !== "string" ||
          content.markdown.length > 100000 ||
          !content.title ||
          !new RegExp(`^${slugPattern}$`).test(content.slug) ||
          slugs.has(content.slug) ||
          (content.parentId && !ids.has(content.parentId))
        )
          throw new Error("备份中的标题、访问标识或目录关系不正确");
        slugs.add(content.slug);
      }
      const project = await request<Project>(`${adminApi}/projects`, "POST", {
        spec: {
          ...backup.project.spec,
          title: `${backup.project.spec.title}（导入）`,
          slug: freshSlug(backup.project.spec.slug.slice(0, 70)),
          published: false,
        },
      });
      const mapped = new Map<string, Page>();
      for (const page of backup.pages as Page[]) {
        const result = await request<Page>(`${adminApi}/pages`, "POST", {
          projectId: project.metadata.name,
          content: { ...page.spec.draft, parentId: "" },
        });
        mapped.set(page.metadata.name, result);
      }
      for (const page of backup.pages as Page[]) {
        const result = mapped.get(page.metadata.name)!;
        if (page.spec.draft.parentId)
          await request(`${adminApi}/pages/${result.metadata.name}`, "PUT", {
            resourceVersion: result.metadata.version,
            projectId: project.metadata.name,
            content: {
              ...page.spec.draft,
              parentId: mapped.get(page.spec.draft.parentId)!.metadata.name,
            },
          });
      }
      await reloadProjects();
      await openProject(project);
      toast("已导入为新的私有产品，正文以草稿保留，请检查后发布");
    } else {
      if (!current.value) throw new Error("请先进入一个产品，再导入 Markdown");
      if (text.length > 100000)
        throw new Error("单篇文档最多支持 100,000 个字符");
      const result = await request<Page>(`${adminApi}/pages`, "POST", {
        projectId: current.value.metadata.name,
        content: {
          title: file.name.replace(/\.(md|markdown)$/i, "").slice(0, 160),
          slug: freshSlug("import"),
          parentId: "",
          order:
            Math.max(0, ...pages.value.map((p) => p.spec.draft.order)) + 100,
          markdown: text,
          summary: "",
        },
      });
      pages.value.push(result);
      activate(result);
      toast("Markdown 已导入为草稿");
    }
  } catch (cause) {
    fail(cause);
    await reloadProjects().catch(() => {});
  } finally {
    working.value = false;
    input.value = "";
  }
}
async function remove() {
  working.value = true;
  try {
    await flush();
    if (deleteKind.value === "page" && active.value) {
      const id = active.value.metadata.name;
      await request(
        `${adminApi}/pages/${id}?version=${active.value.metadata.version}`,
        "DELETE",
      );
      cacheRemove(id);
      pages.value = pages.value.filter((p) => p.metadata.name !== id);
      active.value = null;
      draft.value = null;
      if (pages.value[0])
        activate(
          await request<Page>(
            `${adminApi}/pages/${pages.value[0].metadata.name}`,
          ),
        );
    } else if (current.value) {
      await request(
        `${adminApi}/projects/${current.value.metadata.name}?version=${current.value.metadata.version}`,
        "DELETE",
      );
      await reloadProjects();
      await openProject(null);
    }
    dialog.value = "";
    toast("已删除");
  } catch (cause) {
    fail(cause);
  } finally {
    working.value = false;
  }
}
</script>

<template>
  <div class="jc jc-workspace" :aria-busy="working || loading">
    <div class="jc-workspace-top">
      <div class="jc-breadcrumb">
        <Icon name="book" /><span>内容工作台</span
        ><span class="jc-muted">/</span><strong>简册文档</strong>
      </div>
      <a class="jc-text-link" href="/docs" target="_blank" rel="noopener"
        >访问文档中心 <Icon name="external" :size="14"
      /></a>
    </div>
    <div v-if="notice" class="jc-toast" role="status">
      <Icon name="check" />{{ notice }}
    </div>
    <div v-if="error" class="jc-error" role="alert">
      <span>{{ error }}</span
      ><button
        class="jc-icon-button"
        aria-label="关闭错误提示"
        @click="error = ''"
      >
        <Icon name="close" :size="16" />
      </button>
    </div>
    <div class="jc-workspace-body">
      <aside v-if="!current" class="jc-workspace-side">
        <button class="jc-brand" @click="openProject(null)">
          <span class="jc-brand-mark"><Icon name="book" :size="22" /></span
          ><span>简册 <small>让文档井然有序</small></span>
        </button>
        <div class="jc-side-label">工作空间</div>
        <button
          class="jc-side-item"
          :class="{ 'is-active': !current }"
          @click="openProject(null)"
        >
          <Icon name="grid" />全部产品<span class="jc-count">{{
            projects.length
          }}</span>
        </button>
        <div class="jc-side-label jc-side-label-project">
          我的产品
          <button
            class="jc-icon-button"
            aria-label="新建产品"
            @click="showProject(null)"
          >
            <Icon name="plus" :size="16" />
          </button>
        </div>
        <button
          v-for="project in projects"
          :key="project.metadata.name"
          class="jc-side-item"
          @click="openProject(project)"
        >
          <ProductIcon
            class="jc-mini-icon"
            :title="project.spec.title"
            :icon="project.spec.icon"
            :icon-url="project.spec.iconUrl"
          /><span class="jc-truncate">{{ project.spec.title }}</span
          ><span
            v-if="!project.spec.published"
            class="jc-private-dot"
            title="未公开"
          />
        </button>
        <div class="jc-side-bottom">
          <button
            class="jc-text-link"
            :disabled="working"
            @click="fileInput?.click()"
          >
            <Icon name="upload" :size="15" />导入文档 / 备份
          </button>
        </div>
      </aside>
      <main class="jc-main">
        <template v-if="!current">
          <div class="jc-page-heading">
            <div>
              <h1>你的产品，值得一份好文档<span>。</span></h1>
            </div>
            <button class="jc-button jc-primary" @click="showProject(null)">
              <Icon name="plus" />新建产品
            </button>
          </div>
          <WelcomeBanner @create="showProject(null)" />
          <div class="jc-section-toolbar">
            <h2>
              所有产品 <span class="jc-count">{{ projects.length }}</span>
            </h2>
            <label class="jc-search"
              ><Icon name="search" :size="17" /><input
                v-model="filter"
                placeholder="查找产品…"
                aria-label="查找产品"
            /></label>
          </div>
          <div v-if="loading" class="jc-empty">正在加载文档空间…</div>
          <div v-else-if="!projects.length" class="jc-empty">
            <span class="jc-empty-icon"><Icon name="book" :size="32" /></span>
            <h3>从你的第一个产品开始</h3>
            <p>为软件或插件创建专属文档空间，再逐步添加使用教程。</p>
            <button class="jc-button jc-primary" @click="showProject(null)">
              <Icon name="plus" />创建产品
            </button>
          </div>
          <div v-else class="jc-project-grid">
            <article
              v-for="project in filteredProjects"
              :key="project.metadata.name"
              class="jc-project-card"
              :style="cardStyle(project.spec)"
            >
              <div class="jc-project-card-top">
                <ProductIcon
                  :title="project.spec.title"
                  :icon="project.spec.icon"
                  :icon-url="project.spec.iconUrl"
                /><span
                  class="jc-status"
                  :class="{ 'is-published': project.spec.published }"
                  ><i />{{
                    project.spec.published ? "公开空间" : "未公开"
                  }}</span
                >
              </div>
              <button class="jc-card-title" @click="openProject(project)">
                {{ project.spec.title }}<Icon name="arrow" />
              </button>
              <p>
                {{
                  project.spec.description ||
                  "添加产品介绍，让用户快速了解这个项目。"
                }}
              </p>
              <div class="jc-card-path">/docs/{{ project.spec.slug }}</div>
              <footer>
                <button class="jc-text-link" @click="openProject(project)">
                  管理文档 <Icon name="chevron" :size="14" /></button
                ><button
                  class="jc-icon-button"
                  :aria-label="'设置 ' + project.spec.title"
                  @click="showProject(project)"
                >
                  <Icon name="settings" :size="17" />
                </button>
              </footer>
            </article>
            <button class="jc-add-card" @click="showProject(null)">
              <span><Icon name="plus" :size="25" /></span
              ><strong>创建新文档</strong>
            </button>
          </div>
          <p
            v-if="projects.length && !filteredProjects.length"
            class="jc-empty"
          >
            没有找到符合条件的产品。
          </p>
        </template>
        <template v-else>
          <div class="jc-project-heading">
            <div>
              <button
                class="jc-text-link"
                :disabled="working || loading"
                @click="openProject(null)"
              >
                返回全部产品
              </button>
              <h1>{{ current.spec.title }}</h1>
              <p class="jc-subtitle">
                {{ pages.length }} 篇文档 <span>·</span>
                {{ publishedCount }} 篇已发布 <span>·</span>
                {{ current.spec.published ? "公开空间" : "未公开空间" }}
              </p>
            </div>
            <div class="jc-actions">
              <button
                class="jc-button"
                :disabled="working"
                @click="exportProject"
              >
                <Icon name="download" />导出</button
              ><button class="jc-button" @click="showProject(current)">
                <Icon name="settings" />产品设置</button
              ><button
                class="jc-button jc-primary"
                :disabled="working"
                @click="newPage()"
              >
                <Icon name="plus" />新建文档
              </button>
            </div>
          </div>
          <div class="jc-editor-shell">
            <aside class="jc-doc-tree">
              <div class="jc-tree-title">
                <strong>文档目录</strong
                ><button
                  class="jc-icon-button"
                  aria-label="从模板新建文档"
                  @click="dialog = 'templates'"
                >
                  <Icon name="plus" :size="16" />
                </button>
              </div>
              <label class="jc-search jc-tree-search"
                ><Icon name="search" :size="15" /><input
                  v-model="filter"
                  placeholder="查找章节…"
                  aria-label="查找章节"
              /></label>
              <DocTree
                :items="chapters"
                :active-id="active?.metadata.name"
                :filter="filter"
                :storage-key="`jiance-console-tree:${current.metadata.name}`"
                @select="selectChapter"
              />
              <p v-if="!visibleTree.length" class="jc-tree-empty">
                {{ filter ? "没有匹配的章节" : "还没有文档，先添加一篇吧。" }}
              </p>
              <button class="jc-tree-add" @click="newPage()">
                <Icon name="plus" :size="16" />添加文档
              </button>
              <div class="jc-tree-footer">
                <button class="jc-text-link" @click="fileInput?.click()">
                  <Icon name="upload" :size="14" />导入 Markdown
                </button>
              </div>
            </aside>
            <section v-if="active && draft" class="jc-editor-content">
              <div v-if="recovery" class="jc-recovery">
                <span>发现此浏览器中尚未保存的内容。</span
                ><button
                  @click="
                    draft = recovery;
                    recovery = null;
                  "
                >
                  恢复内容</button
                ><button
                  @click="
                    cacheRemove(active.metadata.name);
                    recovery = null;
                  "
                >
                  忽略
                </button>
              </div>
              <div class="jc-editor-top">
                <div class="jc-actions">
                  <span
                    class="jc-status"
                    :class="{ 'is-published': active.spec.published }"
                    ><i />{{
                      active.spec.published
                        ? liveChanged
                          ? "有未发布修改"
                          : "已发布"
                        : "草稿"
                    }}</span
                  ><span class="jc-save-hint">{{
                    saving ? "正在保存…" : dirty ? "等待保存" : "修改已保存"
                  }}</span>
                </div>
                <div class="jc-actions">
                  <button
                    class="jc-icon-button"
                    aria-label="修订记录"
                    title="修订记录"
                    @click="dialog = 'history'"
                  >
                    <Icon name="clock" /></button
                  ><button
                    class="jc-icon-button"
                    aria-label="文档设置与目录位置"
                    title="文档设置与目录位置"
                    @click="editPage"
                  >
                    <Icon name="settings" /></button
                  ><button
                    class="jc-button jc-small"
                    :disabled="saving || working || !dirty"
                    @click="flush().catch(fail)"
                  >
                    保存</button
                  ><button
                    class="jc-button jc-primary jc-small"
                    :disabled="working || saving"
                    @click="publish(true)"
                  >
                    {{ active.spec.published ? "更新发布" : "发布文档"
                    }}<Icon name="arrow" :size="14" />
                  </button>
                </div>
              </div>
              <div class="jc-document-heading">
                <input
                  v-model="draft.title"
                  class="jc-title-input"
                  placeholder="给文档一个清晰的标题"
                  aria-label="文档标题"
                  maxlength="160"
                /><span class="jc-doc-path"
                  >/{{ current.spec.slug }}/{{ draft.slug }}</span
                >
              </div>
              <div class="jc-editor-choice">
                <button
                  type="button"
                  class="jc-button"
                  @click="nativeMode = !nativeMode"
                >
                  {{
                    nativeMode
                      ? draft.format === "html"
                        ? "查看 HTML 源码"
                        : "编辑 Markdown 源码"
                      : "使用 Halo 编辑器"
                  }}
                </button>
              </div>
              <HaloEditor
                v-if="nativeMode"
                :key="active.metadata.name"
                :content="draft.markdown"
                :format="draft.format"
                @update="updateNative"
              />
              <div
                v-if="!nativeMode && draft.format !== 'html'"
                class="jc-editor-toolbar"
              >
                <div class="jc-actions">
                  <button
                    class="jc-tool"
                    title="二级标题"
                    aria-label="插入二级标题"
                    @click="insert('\n## 标题\n')"
                  >
                    H₂</button
                  ><button
                    class="jc-tool"
                    title="加粗"
                    aria-label="插入加粗文字"
                    @click="insert('**重点内容**')"
                  >
                    <b>B</b></button
                  ><button
                    class="jc-tool"
                    title="代码块"
                    aria-label="插入代码块"
                    @click="insert('\n```bash\n# 填写命令\n```\n')"
                  >
                    <Icon name="code" :size="17" /></button
                  ><button
                    class="jc-tool"
                    title="提示块"
                    aria-label="插入提示块"
                    @click="insert('\n> 💡 提示：填写需要提醒用户的内容。\n')"
                  >
                    ⓘ</button
                  ><button
                    class="jc-tool"
                    title="插入图片链接"
                    aria-label="插入图片链接"
                    @click="
                      insert('![图片说明](https://example.com/image.png)')
                    "
                  >
                    ▧
                  </button>
                </div>
                <div class="jc-segment" aria-label="编辑模式">
                  <button
                    :class="{ 'is-active': mode === 'edit' }"
                    @click="mode = 'edit'"
                  >
                    编辑</button
                  ><button
                    :class="{ 'is-active': mode === 'split' }"
                    @click="mode = 'split'"
                  >
                    分栏</button
                  ><button
                    :class="{ 'is-active': mode === 'preview' }"
                    @click="mode = 'preview'"
                  >
                    预览
                  </button>
                </div>
              </div>
              <div
                v-if="!nativeMode"
                class="jc-edit-panes"
                :class="'jc-mode-' + mode"
              >
                <div v-if="mode !== 'preview'" class="jc-source-pane">
                  <textarea
                    ref="editor"
                    v-model="draft.markdown"
                    aria-label="Markdown 正文"
                    spellcheck="false"
                    placeholder="从一个清晰的步骤开始…&#10;&#10;支持 Markdown，输入 ## 添加章节标题。"
                    @keydown="editorKey"
                  />
                </div>
                <div v-if="mode !== 'edit'" class="jc-preview-pane">
                  <span class="jc-pane-label">阅读预览</span
                  ><Markdown :text="draft.markdown" :format="draft.format" />
                  <p v-if="!draft.markdown" class="jc-preview-empty">
                    你写下的内容，会在这里呈现。
                  </p>
                </div>
              </div>
              <footer class="jc-editor-footer">
                <span
                  >{{ words.toLocaleString() }} 字符 <span>·</span> 约
                  {{ Math.max(1, Math.ceil(words / 500)) }} 分钟阅读</span
                >
                <div class="jc-actions">
                  <button
                    class="jc-text-link"
                    @click="
                      download(
                        draft.slug +
                          (draft.format === 'html' ? '.html' : '.md'),
                        draft.format === 'html'
                          ? draft.markdown
                          : '# ' + draft.title + '\n\n' + draft.markdown,
                      )
                    "
                  >
                    下载正文</button
                  ><a
                    v-if="active.spec.published && current.spec.published"
                    class="jc-text-link"
                    :href="`/docs/${current.spec.slug}/${active.spec.published.slug}`"
                    target="_blank"
                    rel="noopener"
                    >查看已发布页面 <Icon name="external" :size="13"
                  /></a>
                </div>
              </footer>
            </section>
            <div v-else class="jc-editor-empty jc-empty">
              <span class="jc-empty-icon"><Icon name="file" :size="34" /></span>
              <h2>{{ loading ? "正在加载文档…" : "把第一步，写清楚" }}</h2>
              <p>选择一个模板，开始整理你的产品文档。</p>
              <div class="jc-template-list">
                <button
                  v-for="(template, key) in templates"
                  :key="key"
                  class="jc-button"
                  @click="newPage(key)"
                >
                  <Icon name="file" />{{ template.name
                  }}<Icon name="arrow" :size="15" />
                </button>
              </div>
            </div>
          </div>
        </template>
        <div class="jc-workspace-footer">
          <span
            >简册文档
            <span class="jc-muted">/</span>
            每一份好文档，都让产品更近一步。</span
          ><span>v0.3.0</span>
        </div>
      </main>
    </div>
    <input
      ref="fileInput"
      type="file"
      accept=".md,.markdown,.json"
      class="jc-sr-only"
      aria-label="导入文档文件"
      @change="importFile"
    />
    <Modal
      v-if="dialog === 'project'"
      :title="editingProject ? '产品设置' : '创建产品空间'"
      @close="!working && (dialog = '')"
      ><form @submit.prevent="saveProject">
        <div class="jc-form-grid">
          <label
            >产品名称<input
              v-model="projectForm.title"
              required
              maxlength="100"
              placeholder="例如：Halo Agent MCP" /></label
          ><label class="jc-icon-field"
            >备用图标文字<input
              v-model="projectForm.icon"
              maxlength="8"
              placeholder="册"
          /></label>
        </div>
        <label
          >软件图标地址<input
            v-model="projectForm.iconUrl"
            maxlength="2000"
            placeholder="https://… 或 /upload/…"
          /><small
            >可使用 Halo 附件中的图片地址；设置后用于顶部标识和产品卡片。</small
          ></label
        >
        <label class="jc-upload-field"
          >上传软件图标<input
            type="file"
            accept="image/*"
            :disabled="uploading"
            @change="uploadProjectImage($event, 'iconUrl')"
        /></label>
        <div class="jc-icon-preview">
          <ProductIcon
            :title="projectForm.title || '产品'"
            :icon="projectForm.icon"
            :icon-url="projectForm.iconUrl"
          /><span>图标预览；图片无法加载时显示备用文字。</span>
        </div>
        <fieldset class="jc-background-settings">
          <legend>卡片背景</legend>
          <label
            >背景颜色<input
              type="color"
              :value="projectForm.backgroundColor || '#ffffff'"
              @input="
                projectForm.backgroundColor = (
                  $event.target as HTMLInputElement
                ).value
              "
          /></label>
          <button
            type="button"
            class="jc-text-link"
            @click="
              projectForm.backgroundColor = '';
              projectForm.backgroundImage = '';
            "
          >
            恢复默认背景
          </button>
          <label
            >背景图片地址<input
              v-model="projectForm.backgroundImage"
              maxlength="2000"
              placeholder="https://… 或 /upload/…"
          /></label>
          <label
            >上传背景图片<input
              type="file"
              accept="image/*"
              :disabled="uploading"
              @change="uploadProjectImage($event, 'backgroundImage')"
          /></label>
          <ProjectCard :project="projectForm" :count="previewCount" />
          <small v-if="uploading">正在上传到 Halo 附件…</small>
        </fieldset>
        <label
          >访问标识<input
            v-model="projectForm.slug"
            required
            :pattern="slugPattern"
            maxlength="100"
          /><small
            >/docs/{{ projectForm.slug }} · 修改后原有链接会失效</small
          ></label
        ><label
          >产品简介<textarea
            v-model="projectForm.description"
            rows="3"
            maxlength="500"
            placeholder="用一两句话介绍产品及其用途。"
          /></label
        ><label
          >源码仓库<input
            v-model="projectForm.repository"
            type="url"
            placeholder="https://github.com/…" /></label
        ><label
          >下载地址<input
            v-model="projectForm.download"
            type="url"
            placeholder="https://…" /></label
        ><label class="jc-checkbox"
          ><input
            v-model="projectForm.published"
            type="checkbox"
          />公开此产品空间<small>关闭后，访客无法访问其中的文档。</small></label
        >
        <div v-if="error" class="jc-inline-error" role="alert">{{ error }}</div>
        <div class="jc-modal-actions">
          <button
            v-if="
              editingProject &&
              current?.metadata.name === editingProject.metadata.name
            "
            type="button"
            class="jc-button jc-danger"
            :disabled="working"
            @click="
              deleteKind = 'project';
              dialog = 'delete';
            "
          >
            删除产品</button
          ><span class="jc-spacer" /><button
            type="button"
            class="jc-button"
            :disabled="working"
            @click="dialog = ''"
          >
            取消</button
          ><button
            class="jc-button jc-primary"
            :disabled="working || uploading"
          >
            {{ working ? "保存中…" : editingProject ? "保存设置" : "创建空间" }}
          </button>
        </div>
      </form></Modal
    >
    <Modal
      v-if="dialog === 'page'"
      :title="creatingPage ? '新建文档' : '文档设置'"
      @close="!working && (dialog = '')"
      ><form @submit.prevent="savePageSettings">
        <label
          >文档标题<input
            v-model="pageForm.title"
            required
            maxlength="160"
            placeholder="例如：使用 Docker Compose 部署" /></label
        ><label
          >访问标识<input
            v-model="pageForm.slug"
            required
            :pattern="slugPattern"
            maxlength="100"
          /><small>建议使用简短的英文，例如 docker-compose。</small></label
        >
        <div class="jc-form-grid">
          <label
            >所属上级章节<select v-model="pageForm.parentId">
              <option value="">顶级文档</option>
              <option
                v-for="item in tree.filter(
                  (p) => creatingPage || p.id !== active?.metadata.name,
                )"
                :key="item.id"
                :value="item.id"
              >
                {{ "　".repeat(Math.min(item.depth, 8)) + item.title }}
              </option></select
            ><small>选择上级章节后会缩进显示，并可折叠收起。</small></label
          ><label
            >排序权重<input
              v-model.number="pageForm.order"
              type="number"
              min="-1000000"
              max="1000000"
              required
            /><small>数字越小越靠前。</small></label
          >
        </div>
        <label
          >文档摘要<textarea
            v-model="pageForm.summary"
            rows="2"
            maxlength="500"
            placeholder="简要说明这篇文档解决什么问题。"
          />
        </label>
        <div v-if="error" class="jc-inline-error" role="alert">{{ error }}</div>
        <div class="jc-modal-actions">
          <button
            v-if="!creatingPage"
            type="button"
            class="jc-button jc-danger"
            :disabled="working"
            @click="
              deleteKind = 'page';
              dialog = 'delete';
            "
          >
            删除文档</button
          ><button
            v-if="!creatingPage && active?.spec.published"
            type="button"
            class="jc-button"
            :disabled="working"
            @click="
              publish(false).then(() => {
                if (!error) dialog = '';
              })
            "
          >
            撤回发布</button
          ><span class="jc-spacer" /><button
            type="button"
            class="jc-button jc-primary"
            :disabled="working"
            @click="
              ($event.currentTarget as HTMLButtonElement).form?.requestSubmit()
            "
          >
            {{ working ? "保存中…" : creatingPage ? "创建文档" : "保存设置" }}
          </button>
        </div>
      </form></Modal
    >
    <Modal
      v-if="dialog === 'templates'"
      title="从模板开始"
      subtitle="先搭好内容骨架，再补充产品细节。"
      @close="dialog = ''"
      ><div class="jc-template-list">
        <button
          v-for="(template, key) in templates"
          :key="key"
          class="jc-button"
          @click="newPage(key)"
        >
          <Icon name="file" />{{ template.name }}<Icon name="arrow" /></button
        ><button class="jc-button" @click="newPage()">
          <Icon name="plus" />空白文档
        </button>
      </div></Modal
    >
    <Modal
      v-if="dialog === 'history'"
      title="修订记录"
      subtitle="保留最近 10 次保存前的内容。恢复后先成为草稿，再由你决定发布。"
      @close="dialog = ''"
      ><div v-if="!active?.spec.revisions.length" class="jc-empty">
        还没有历史修订，编辑并保存后会出现在这里。
      </div>
      <div
        v-for="revision in active?.spec.revisions"
        :key="revision.id"
        class="jc-revision"
      >
        <div>
          <strong>{{ revision.content.title }}</strong
          ><small>{{
            new Date(revision.savedAt).toLocaleString("zh-CN")
          }}</small>
        </div>
        <button
          class="jc-button jc-small"
          @click="
            draft = copy(revision.content);
            dialog = '';
            toast('已恢复到编辑区，正在保存为草稿');
          "
        >
          恢复到草稿
        </button>
      </div></Modal
    >
    <Modal
      v-if="dialog === 'delete'"
      :title="deleteKind === 'page' ? '删除这篇文档？' : '删除这个产品？'"
      subtitle="此操作无法撤销。需要保留内容时，请先导出备份。"
      @close="!working && (dialog = '')"
      ><p class="jc-delete-note">
        {{
          deleteKind === "page"
            ? active?.spec.draft.title
            : current?.spec.title
        }}<br />{{
          deleteKind === "page"
            ? "若章节下还有子文档，请先调整它们的目录位置。"
            : "仅允许删除已经清空文档的产品。"
        }}
      </p>
      <div v-if="error" class="jc-inline-error" role="alert">{{ error }}</div>
      <div class="jc-modal-actions">
        <button class="jc-button" :disabled="working" @click="dialog = ''">
          取消</button
        ><button
          class="jc-button jc-danger"
          :disabled="working"
          @click="remove"
        >
          {{ working ? "删除中…" : "确认删除" }}
        </button>
      </div></Modal
    >
  </div>
</template>


