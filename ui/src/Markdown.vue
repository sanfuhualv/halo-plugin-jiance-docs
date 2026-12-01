<script setup lang="ts">
import { computed, nextTick, ref, watch } from "vue";
import { marked } from "marked";
import DOMPurify from "dompurify";
import hljs from "highlight.js/lib/core";
import bash from "highlight.js/lib/languages/bash";
import yaml from "highlight.js/lib/languages/yaml";
import json from "highlight.js/lib/languages/json";
import javascript from "highlight.js/lib/languages/javascript";
import xml from "highlight.js/lib/languages/xml";
import css from "highlight.js/lib/languages/css";
hljs.registerLanguage("bash", bash);
hljs.registerLanguage("shell", bash);
hljs.registerLanguage("yaml", yaml);
hljs.registerLanguage("yml", yaml);
hljs.registerLanguage("json", json);
hljs.registerLanguage("javascript", javascript);
hljs.registerLanguage("js", javascript);
hljs.registerLanguage("html", xml);
hljs.registerLanguage("xml", xml);
hljs.registerLanguage("css", css);
const props = defineProps<{ text: string; format?: string }>();
const emit = defineEmits<{
  outline: [items: { id: string; text: string; level: number }[]];
}>();
const root = ref<HTMLElement>();
const html = computed(() =>
  DOMPurify.sanitize(
    props.format === "html"
      ? props.text
      : (marked.parse(props.text, { async: false }) as string),
    {
      USE_PROFILES: { html: true },
    },
  ),
);
watch(
  html,
  async () => {
    await nextTick();
    const headings = Array.from(root.value?.querySelectorAll("h2,h3") || []);
    const ids = new Map<string, number>();
    emit(
      "outline",
      headings.map((heading, index) => {
        const base =
          (heading.textContent || "")
            .normalize("NFKC")
            .toLowerCase()
            .replace(/[^\p{Letter}\p{Number}]+/gu, "-")
            .replace(/^-|-$/g, "") || String(index + 1);
        const count = (ids.get(base) || 0) + 1;
        ids.set(base, count);
        const id = `section-${base}${count > 1 ? "-" + count : ""}`;
        heading.id = id;
        return {
          id,
          text: heading.textContent || "",
          level: Number(heading.tagName.slice(1)),
        };
      }),
    );
    root.value?.querySelectorAll("table").forEach((table) => {
      const wrapper = document.createElement("div");
      wrapper.className = "jc-table-wrap";
      table.before(wrapper);
      wrapper.append(table);
    });
    root.value?.querySelectorAll("pre").forEach((pre) => {
      const code = pre.querySelector("code");
      const language =
        code?.className.match(/language-([\w-]+)/)?.[1] || "text";
      pre.setAttribute("data-language", language);
      if (code && hljs.getLanguage(language))
        code.innerHTML = hljs.highlight(code.textContent || "", {
          language,
        }).value;
      const button = document.createElement("button");
      button.type = "button";
      button.className = "jc-copy";
      button.textContent = "复制";
      button.setAttribute("aria-label", "复制代码");
      button.addEventListener("click", async () => {
        try {
          await navigator.clipboard.writeText(code?.textContent || "");
          button.textContent = "已复制";
        } catch {
          button.textContent = "请选中代码复制";
        }
        setTimeout(() => {
          button.textContent = "复制";
        }, 1800);
      });
      pre.append(button);
    });
  },
  { immediate: true, flush: "post" },
);
</script>
<template><div ref="root" class="jc-prose" v-html="html" /></template>
