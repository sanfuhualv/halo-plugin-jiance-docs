<script setup lang="ts">
import {
  computed,
  nextTick,
  onBeforeUnmount,
  onMounted,
  ref,
  watch,
} from "vue";
import Icon from "./Icon.vue";
import HaloNavigation from "./HaloNavigation.vue";
import WelcomeBanner from "./WelcomeBanner.vue";
import Markdown from "./Markdown.vue";
import Modal from "./Modal.vue";
import ProjectCard from "./ProjectCard.vue";
import ProductIcon from "./ProductIcon.vue";
import DocTree from "./DocTree.vue";
import {
  flatten,
  publicApi,
  request,
  type PageSummary,
  type PublicProject,
} from "./model";

const themed = document.documentElement.dataset.jianceTheme === "true";
const projects = ref<PublicProject[]>([]);
const project = ref<PublicProject | null>(null);
const pages = ref<PageSummary[]>([]);
const page = ref<PageSummary | null>(null);
const markdown = ref("");
const format = ref("markdown");
const loading = ref(true);
const error = ref("");
const dark = ref(false);
const mobileMenu = ref(false);
const searching = ref(false);
const query = ref("");
const results = ref<PageSummary[]>([]);
const searchBusy = ref(false);
const searchError = ref("");
const outline = ref<{ id: string; text: string; level: number }[]>([]);
const activeHeading = ref("");
const contentRoot = ref<HTMLElement>();
const outlineRoot = ref<HTMLElement>();
let loadToken = 0;
let searchToken = 0;
let searchTimer: ReturnType<typeof setTimeout> | undefined;
let observer: IntersectionObserver | undefined;
let loadedPath = "";
const tree = computed(() => flatten(pages.value));
const index = computed(() =>
  tree.value.findIndex((p) => p.id === page.value?.id),
);
const prev = computed(() => tree.value[index.value - 1]);
const next = computed(() => tree.value[index.value + 1]);
const minutes = computed(() =>
  Math.max(1, Math.ceil(markdown.value.replace(/<[^>]*>/g, "").replace(/\s/g, "").length / 500)),
);
const pathname = computed(() =>
  page.value && project.value
    ? `/docs/${project.value.slug}/${page.value.slug}`
    : "/docs",
);

async function load() {
  loadedPath = location.pathname;
  const token = ++loadToken;
  loading.value = true;
  error.value = "";
  mobileMenu.value = false;
  const route = location.pathname.replace(/\/$/, "").split("/").filter(Boolean);
  try {
    if (!route[1]) {
      const data = await request<PublicProject[]>(`${publicApi}/projects`);
      if (token !== loadToken) return;
      projects.value = data;
      project.value = null;
      pages.value = [];
      page.value = null;
      markdown.value = "";
      outline.value = [];
      document.title = "文档中心 · 简册";
    } else {
      const data = await request<{
        project: PublicProject;
        pages: PageSummary[];
      }>(`${publicApi}/projects/${encodeURIComponent(route[1])}`);
      if (token !== loadToken) return;
      const slug = route[2] || flatten(data.pages)[0]?.slug;
      if (slug) {
        const detail = await request<{
          page: PageSummary;
          markdown: string;
          format?: string;
        }>(
          `${publicApi}/projects/${encodeURIComponent(route[1])}/pages/${encodeURIComponent(slug)}`,
        );
        if (token !== loadToken) return;
        // Commit the loaded document together to avoid a blank frame during navigation.
        project.value = data.project;
        pages.value = data.pages;
        page.value = detail.page;
        markdown.value = detail.markdown;
        format.value = detail.format || "markdown";
        if (!route[2])
          history.replaceState(
            null,
            "",
            `/docs/${data.project.slug}/${detail.page.slug}`,
          );
        document.title = `${detail.page.title} · ${data.project.title}`;
      } else {
        project.value = data.project;
        pages.value = data.pages;
        page.value = null;
        markdown.value = "";
        outline.value = [];
        document.title = `${data.project.title} · 文档中心`;
      }
    }
    const description = document.querySelector<HTMLMetaElement>(
      'meta[name="description"]',
    );
    if (description)
      description.content =
        page.value?.summary ||
        project.value?.description ||
        "产品使用教程、安装部署与配置指南";
    await nextTick();
    if (token === loadToken) window.scrollTo({ top: 0 });
  } catch (cause) {
    if (token === loadToken)
      error.value = cause instanceof Error ? cause.message : "文档暂时无法加载";
  } finally {
    if (token === loadToken) loading.value = false;
  }
}
function go(path: string) {
  history.pushState(null, "", path);
  searching.value = false;
  query.value = "";
  void load();
}
function navigate(event: MouseEvent, path: string) {
  if (
    event.ctrlKey ||
    event.metaKey ||
    event.shiftKey ||
    event.altKey ||
    event.button !== 0
  )
    return;
  event.preventDefault();
  go(path);
}
function pagePath(slug: string) {
  return `/docs/${project.value?.slug}/${slug}`;
}
function selectChapter(id: string, event: MouseEvent) {
  const selected = pages.value.find((item) => item.id === id);
  if (selected) navigate(event, pagePath(selected.slug));
}
function scrollTop() {
  window.scrollTo({ top: 0, behavior: "smooth" });
}
function scrollToFragment() {
  try {
    const id = decodeURIComponent(location.hash.slice(1));
    if (!id || id === "top") return scrollTop();
    const target = document.getElementById(id);
    if (!target) return;
    activeHeading.value = id;
    target.scrollIntoView({
      behavior: matchMedia("(prefers-reduced-motion: reduce)").matches ? "auto" : "smooth",
      block: "start",
    });
  } catch {
    /* Ignore malformed URL fragments. */
  }
}
function navigateHeading(event: MouseEvent, id: string) {
  if (event.button !== 0 || event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;
  event.preventDefault();
  if (location.hash !== "#" + encodeURIComponent(id)) {
    history.pushState(null, "", "#" + encodeURIComponent(id));
  }
  scrollToFragment();
}
function restoreLocation() {
  if (location.pathname === loadedPath) scrollToFragment();
  else void load();
}
function toggleTheme() {
  if (themed) { document.getElementById("color-scheme-toggle")?.click(); return; }
  dark.value = !dark.value;
  try {
    localStorage.setItem("jiance-theme", dark.value ? "dark" : "light");
  } catch {
    /* Theme still works without storage. */
  }
}
function shortcut(event: KeyboardEvent) {
  if (
    (event.metaKey || event.ctrlKey) &&
    event.key.toLowerCase() === "k" &&
    project.value
  ) {
    event.preventDefault();
    searching.value = !searching.value;
  }
  if (event.key === "Escape") mobileMenu.value = false;
}
watch(query, () => {
  clearTimeout(searchTimer);
  const token = ++searchToken;
  results.value = [];
  searchError.value = "";
  if (!project.value || !query.value.trim()) {
    searchBusy.value = false;
    return;
  }
  searchBusy.value = true;
  searchTimer = setTimeout(async () => {
    try {
      const data = await request<PageSummary[]>(
        `${publicApi}/projects/${project.value?.slug}/search?q=${encodeURIComponent(query.value.trim())}`,
      );
      if (token === searchToken) results.value = data;
    } catch (cause) {
      if (token === searchToken)
        searchError.value =
          cause instanceof Error ? cause.message : "搜索失败，请重试";
    } finally {
      if (token === searchToken) searchBusy.value = false;
    }
  }, 220);
});
watch(activeHeading, async () => {
  await nextTick();
  const container = outlineRoot.value;
  const item = container?.querySelector<HTMLElement>("a.is-active");
  if (!container || !item || container.clientHeight === 0) return;
  const bounds = container.getBoundingClientRect();
  const entry = item.getBoundingClientRect();
  const padding = 12;
  const offset = entry.top < bounds.top + padding
    ? entry.top - bounds.top - padding
    : entry.bottom > bounds.bottom - padding
      ? entry.bottom - bounds.bottom + padding
      : 0;
  if (offset) container.scrollTo({
    top: container.scrollTop + offset,
    behavior: matchMedia("(prefers-reduced-motion: reduce)").matches ? "auto" : "smooth",
  });
});
watch(outline, async () => {
  observer?.disconnect();
  activeHeading.value = outline.value[0]?.id || "";
  await nextTick();
  observer = new IntersectionObserver(
    (entries) => {
      for (const entry of entries)
        if (entry.isIntersecting) activeHeading.value = entry.target.id;
    },
    { rootMargin: "-100px 0px -65% 0px" },
  );
  contentRoot.value
    ?.querySelectorAll("h2,h3")
    .forEach((element) => observer?.observe(element));
  if (location.hash) {
    try {
      document
        .getElementById(decodeURIComponent(location.hash.slice(1)))
        ?.scrollIntoView();
    } catch {
      /* Ignore malformed fragments. */
    }
  }
});
onMounted(() => {
  try {
    const theme = localStorage.getItem("jiance-theme");
    dark.value = theme
      ? theme === "dark"
      : matchMedia("(prefers-color-scheme: dark)").matches;
  } catch {
    /* Use light theme when storage is unavailable. */
  }
  window.addEventListener("popstate", restoreLocation);
  window.addEventListener("keydown", shortcut);
  void load();
});
onBeforeUnmount(() => {
  ++loadToken;
  ++searchToken;
  clearTimeout(searchTimer);
  observer?.disconnect();
  window.removeEventListener("popstate", restoreLocation);
  window.removeEventListener("keydown", shortcut);
});
</script>

<template>
  <div class="jc jc-reader" :class="{ 'jc-dark': dark, 'jc-reader-project': project }">
    <header v-if="!themed" class="jc-reader-header">
      <div class="jc-reader-header-inner">
        <HaloNavigation />
        <div class="jc-actions">
          <button
            v-if="project"
            class="jc-reader-search"
            @click="searching = true"
          >
            <Icon name="search" :size="17" /><span>搜索文档…</span
            ><kbd>⌘ / Ctrl K</kbd></button
          ><button
            class="jc-icon-button"
            :aria-label="dark ? '切换浅色模式' : '切换深色模式'"
            @click="toggleTheme"
          >
            <Icon :name="dark ? 'sun' : 'moon'" /></button
          ><button
            v-if="project"
            class="jc-icon-button jc-mobile-menu"
            aria-label="切换章节目录"
            :aria-expanded="mobileMenu"
            @click="mobileMenu = !mobileMenu"
          >
            <Icon name="menu" />
          </button>
        </div>
      </div>
    </header>
    <div class="jc-reader-context">
        <a href="/docs" class="jc-brand" @click="navigate($event, '/docs')"
          ><ProductIcon
            brand
            :title="project?.title"
            :icon="project?.icon"
            :icon-url="project?.iconUrl"
          /><span
            >{{ project?.title || "文档中心"
            }}<small>{{
              project ? "产品使用指南" : "从这里，开始了解产品"
            }}</small></span
          ></a
        >
        <nav v-if="project" class="jc-reader-context-nav" aria-label="文档导航">
          <a href="/docs" @click="navigate($event, '/docs')">所有文档</a
          ><a
            v-if="project?.repository"
            :href="project.repository"
            target="_blank"
            rel="noopener"
            >源码 <Icon name="external" :size="13"
          /></a>
        </nav>
    </div>
    <main v-if="!project && !loading && !error" class="jc-reader-home">
      <WelcomeBanner :show-create="false" />
      <div id="docs-projects" class="jc-home-divider">
        <span>探索产品文档</span><span>{{ projects.length }} 个产品</span>
      </div>
      <div class="jc-project-grid">
        <ProjectCard v-for="item in projects" :key="item.slug" :project="item" :count="item.count" :href="`/docs/${item.slug}`" @navigate="navigate($event, `/docs/${item.slug}`)" />
      </div>
      <div v-if="!projects.length" class="jc-empty">
        <Icon name="book" :size="36" />
        <h2>好内容，正在准备中</h2>
        <p>产品文档发布后会出现在这里。</p>
      </div>
    </main>
    <div v-if="project" class="jc-reader-layout" :aria-busy="loading">
      <aside class="jc-reader-sidebar" :class="{ 'is-open': mobileMenu }">
        <div class="jc-side-label">
          全部文档 <span>{{ pages.length }}</span>
        </div>
        <DocTree
          :items="pages"
          :active-id="page?.id"
          :storage-key="`jiance-reader-tree:${project.slug}`"
          :href-prefix="`/docs/${project.slug}/`"
          label="文档章节"
          @select="selectChapter"
        />
        <a
          v-if="project.download"
          class="jc-button jc-download-button"
          :href="project.download"
          target="_blank"
          rel="noopener"
          ><Icon name="download" :size="16" />获取 {{ project.title
          }}<Icon name="external" :size="13"
        /></a>
        <div class="jc-reader-side-footer">
          <Icon name="book" :size="15" />文档由简册整理呈现
        </div>
      </aside>
      <article
        v-if="page"
        ref="contentRoot"
        class="jc-reader-article"
      >
        <div class="jc-reading-breadcrumb">
          <span>{{ project.title }}</span
          ><Icon name="chevron" :size="13" /><span>使用文档</span>
        </div>
        <h1>{{ page.title }}</h1>
        <p v-if="page.summary" class="jc-article-summary">{{ page.summary }}</p>
        <div class="jc-article-meta">
          <span class="jc-status is-published"><i />使用指南</span
          ><span>{{ minutes }} 分钟阅读</span
          ><span
            >更新于
            {{ new Date(page.publishedAt).toLocaleDateString("zh-CN") }}</span
          >
        </div>
        <Markdown
          :text="markdown"
          :format="format"
          @outline="outline = $event"
        />
        <div class="jc-article-end">
          <span>这篇文档的内容到这里就结束了。</span
          ><a :href="pathname + '#top'" @click.prevent="scrollTop()"
            >回到顶部 ↑</a
          >
        </div>
        <nav class="jc-page-neighbors" aria-label="连续阅读">
          <a
            v-if="prev"
            :href="pagePath(prev.slug)"
            @click="navigate($event, pagePath(prev.slug))"
            ><small><Icon name="back" :size="14" />上一篇</small
            ><strong>{{ prev.title }}</strong></a
          ><span v-else /><a
            v-if="next"
            class="jc-next-page"
            :href="pagePath(next.slug)"
            @click="navigate($event, pagePath(next.slug))"
            ><small>下一篇<Icon name="arrow" :size="14" /></small
            ><strong>{{ next.title }}</strong></a
          >
        </nav>
      </article>
      <aside ref="outlineRoot" v-if="page" class="jc-reader-outline">
        <strong>本页内容</strong>
        <nav aria-label="本页目录">
          <a
            v-for="heading in outline"
            :key="heading.id"
            :href="'#' + heading.id"
            @click="navigateHeading($event, heading.id)"
            :class="{
              'is-active': activeHeading === heading.id,
              'is-sub': heading.level === 3,
            }"
            >{{ heading.text }}</a
          >
        </nav>
      </aside>
      <div
        v-if="!pages.length && !loading && !error"
        class="jc-reader-article jc-empty"
      >
        <Icon name="file" :size="36" />
        <h2>教程正在整理中</h2>
        <p>这个产品还没有已发布的文档，请稍后再来。</p>
      </div>
    </div>
    <div v-if="loading && !page" class="jc-reader-loading" role="status">
      <div class="jc-loading-line" />
      <div class="jc-loading-line" />
      <div class="jc-loading-line" />
      <span>正在打开文档…</span>
    </div>
    <div v-if="error" class="jc-reader-error jc-empty" role="alert">
      <Icon name="book" :size="38" />
      <h2>这份文档暂时无法打开</h2>
      <p>{{ error }}</p>
      <div class="jc-actions">
        <button class="jc-button" @click="load">重新加载</button
        ><a
          href="/docs"
          class="jc-button jc-primary"
          @click="navigate($event, '/docs')"
          >返回文档中心</a
        >
      </div>
    </div>
    <footer v-if="!themed && !project && !loading" class="jc-reader-home-footer">
      <span class="jc-brand-mark"><Icon name="book" :size="16" /></span>简册文档
      <span>让每一步，都有迹可循。</span>
    </footer>
    <Modal
      v-if="searching && project"
      title="搜索产品文档"
      :subtitle="project.title + ' · 仅搜索已发布内容'"
      @close="searching = false"
      ><label class="jc-search jc-search-large"
        ><Icon name="search" /><input
          v-model="query"
          autofocus
          maxlength="100"
          placeholder="输入问题、配置项或错误信息…"
          aria-label="搜索关键词"
      /></label>
      <p v-if="searchBusy" class="jc-search-note" role="status">正在搜索…</p>
      <p v-else-if="searchError" class="jc-inline-error" role="alert">
        {{ searchError }}
      </p>
      <p v-else-if="query.trim() && !results.length" class="jc-search-note">
        没有找到相关文档，试试更短的关键词。
      </p>
      <p v-else-if="!query.trim()" class="jc-search-note">
        试着搜索“部署”“配置”或具体的报错信息。
      </p>
      <div class="jc-search-results">
        <a
          v-for="result in results"
          :key="result.id"
          :href="pagePath(result.slug)"
          @click="navigate($event, pagePath(result.slug))"
          ><Icon name="file" />
          <div>
            <strong>{{ result.title }}</strong>
            <p>{{ result.summary || "查看这篇文档中的详细说明。" }}</p>
          </div>
          <Icon name="arrow" :size="16"
        /></a>
      </div>
      <p v-if="results.length === 50" class="jc-search-note">
        最多显示 50 条结果，请补充关键词缩小范围。
      </p></Modal
    >
  </div>
</template>
