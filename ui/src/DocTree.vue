<script setup lang="ts">
import { computed, ref, watch } from "vue";
import DocTreeBranch from "./DocTreeBranch.vue";
import {
  ancestorIds,
  chapterForest,
  matchingChapters,
  type Chapter,
} from "./chapters";
const props = withDefaults(
  defineProps<{
    items: Chapter[];
    activeId?: string;
    filter?: string;
    storageKey: string;
    hrefPrefix?: string;
    label?: string;
  }>(),
  { filter: "", label: "文档目录" },
);
const emit = defineEmits<{ select: [id: string, event: MouseEvent] }>();
const closed = ref(new Set<string>());
const roots = computed(() => chapterForest(props.items));
const visible = computed(() => matchingChapters(props.items, props.filter));
function persist() {
  try {
    localStorage.setItem(props.storageKey, JSON.stringify([...closed.value]));
  } catch {
    /* Folding remains available without local storage. */
  }
}
watch(
  () => props.storageKey,
  () => {
    try {
      const stored = JSON.parse(localStorage.getItem(props.storageKey) || "[]");
      closed.value = new Set(
        Array.isArray(stored)
          ? stored.filter((value) => typeof value === "string")
          : [],
      );
    } catch {
      closed.value = new Set();
    }
  },
  { immediate: true },
);
watch(
  [() => props.activeId, () => props.items, () => props.storageKey],
  () => {
    const next = new Set(closed.value);
    for (const id of ancestorIds(props.items, props.activeId || ""))
      next.delete(id);
    if (next.size !== closed.value.size) {
      closed.value = next;
      persist();
    }
  },
  { immediate: true },
);
function toggle(id: string) {
  const next = new Set(closed.value);
  if (next.has(id)) next.delete(id);
  else next.add(id);
  closed.value = next;
  persist();
}
</script>
<template>
  <nav class="jc-chapter-tree" :aria-label="label">
    <ul class="jc-chapter-list">
      <DocTreeBranch
        v-for="node in roots"
        :key="node.id"
        :node="node"
        :active-id="activeId"
        :closed="closed"
        :visible="visible"
        :filtering="!!filter.trim()"
        :href-prefix="hrefPrefix"
        @toggle="toggle"
        @select="(id, event) => emit('select', id, event)"
      />
    </ul>
  </nav>
</template>
