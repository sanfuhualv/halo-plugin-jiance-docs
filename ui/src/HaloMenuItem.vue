<script setup lang="ts">
import Icon from './Icon.vue';
import { menuHref, type HaloMenuItem } from './halo-menu';
defineProps<{ item: HaloMenuItem }>();
</script>

<template>
  <li class="jc-halo-menu-item">
    <a :href="menuHref(item.status.href)" :target="item.spec.target || '_self'"
      :rel="item.spec.target === '_blank' ? 'noopener noreferrer' : undefined"
      :aria-current="item.status.href === '/docs' ? 'page' : undefined">
      {{ item.status.displayName }}
    </a>
    <details v-if="item.children?.length" class="jc-halo-submenu">
      <summary :aria-label="`展开${item.status.displayName}子菜单`"><Icon name="chevron" :size="13" /></summary>
      <ul><HaloMenuItem v-for="child in item.children" :key="child.metadata.name" :item="child" /></ul>
    </details>
  </li>
</template>
