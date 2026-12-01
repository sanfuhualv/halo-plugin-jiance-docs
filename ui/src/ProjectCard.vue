<script setup lang="ts">
import Icon from './Icon.vue';
import ProductIcon from './ProductIcon.vue';
import { cardStyle, type ProjectSpec } from './model';
defineProps<{ project: Pick<ProjectSpec, 'title' | 'description' | 'icon' | 'iconUrl' | 'backgroundColor' | 'backgroundImage'>; count: number; href?: string }>();
const emit = defineEmits<{ navigate: [event: MouseEvent] }>();
</script>
<template>
  <component :is="href ? 'a' : 'div'" :href="href" class="jc-project-card jc-reader-card" :style="cardStyle(project)" @click="emit('navigate', $event)">
    <ProductIcon :title="project.title || '产品'" :icon="project.icon" :icon-url="project.iconUrl" />
    <h2>{{ project.title || '产品名称' }}</h2>
    <p>{{ project.description || '查看产品介绍、使用教程与部署指南。' }}</p>
    <footer><span>{{ count }} 篇文档</span><span class="jc-text-link">开始阅读 <Icon name="arrow" :size="16" /></span></footer>
  </component>
</template>
