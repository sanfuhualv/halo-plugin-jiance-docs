<script setup lang="ts">
import Icon from "./Icon.vue";
import type { ChapterNode } from "./chapters";
defineProps<{
  node: ChapterNode;
  activeId?: string;
  closed: Set<string>;
  visible: Set<string>;
  filtering: boolean;
  hrefPrefix?: string;
}>();
const emit = defineEmits<{
  toggle: [id: string];
  select: [id: string, event: MouseEvent];
}>();
</script>
<template>
  <li v-if="visible.has(node.id)" class="jc-chapter-node">
    <div
      class="jc-chapter-row"
      :class="{
        'is-active': activeId === node.id,
        'is-group': node.children.length,
      }"
    >
      <button
        v-if="node.children.length"
        class="jc-chapter-toggle"
        :aria-label="`${closed.has(node.id) && !filtering ? '展开' : '折叠'} ${node.title}`"
        :aria-expanded="filtering || !closed.has(node.id)"
        @click="emit('toggle', node.id)"
      >
        <Icon
          name="chevron"
          :size="13"
          :class="{ 'is-open': filtering || !closed.has(node.id) }"
        />
      </button>
      <span v-else class="jc-chapter-leaf" aria-hidden="true"
        ><Icon name="file" :size="14"
      /></span>
      <a
        v-if="hrefPrefix && node.slug"
        class="jc-chapter-label"
        :href="hrefPrefix + node.slug"
        :aria-current="activeId === node.id ? 'page' : undefined"
        @click="emit('select', node.id, $event)"
        >{{ node.title }}</a
      >
      <button
        v-else
        class="jc-chapter-label"
        :aria-current="activeId === node.id ? 'page' : undefined"
        @click="emit('select', node.id, $event)"
      >
        {{ node.title }}
      </button>
      <i
        v-if="node.published !== undefined"
        class="jc-chapter-status"
        :class="{ 'is-published': node.published }"
        :title="node.published ? '已发布' : '草稿'"
      />
    </div>
    <ul
      v-if="node.children.length && (filtering || !closed.has(node.id))"
      class="jc-chapter-children"
    >
      <DocTreeBranch
        v-for="child in node.children"
        :key="child.id"
        :node="child"
        :active-id="activeId"
        :closed="closed"
        :visible="visible"
        :filtering="filtering"
        :href-prefix="hrefPrefix"
        @toggle="emit('toggle', $event)"
        @select="(id, event) => emit('select', id, event)"
      />
    </ul>
  </li>
</template>
