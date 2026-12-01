<script setup lang="ts">
import { onMounted, ref } from 'vue';
import Icon from './Icon.vue';
import HaloMenuItem from './HaloMenuItem.vue';
import type { HaloMenuItem as MenuItem } from './halo-menu';
const items = ref<MenuItem[]>([]);
const expanded = ref(false);
onMounted(async () => {
  try {
    const response = await fetch('/apis/api.halo.run/v1alpha1/menus/-');
    if (!response.ok) throw new Error('Menu unavailable');
    const menu = await response.json();
    items.value = menu.menuItems || [];
  } catch {
    items.value = [{ metadata: { name: 'home' }, status: { displayName: '首页', href: '/' }, spec: {} }];
  }
});
</script>

<template>
  <nav class="jc-halo-navigation" aria-label="站点主导航" @keydown.esc="expanded = false">
    <button class="jc-icon-button jc-site-menu-toggle" aria-label="切换站点导航"
      :aria-expanded="expanded" aria-controls="jc-site-menu" @click="expanded = !expanded"><Icon name="menu" /></button>
    <ul id="jc-site-menu" class="jc-site-menu" :class="{ 'is-open': expanded }">
      <HaloMenuItem v-for="item in items" :key="item.metadata.name" :item="item" />
    </ul>
  </nav>
</template>
