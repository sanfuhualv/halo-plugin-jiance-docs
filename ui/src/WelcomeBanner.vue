<script setup lang="ts">
import Icon from './Icon.vue';
withDefaults(defineProps<{ showCreate?: boolean }>(), { showCreate: true });
defineEmits<{ create: [] }>();
</script>

<template>
  <section class="jc-welcome">
    <div>
      <h2>使用简册一站式管理文档<br />把复杂步骤讲的简单一点</h2>
      <button v-if="showCreate" class="jc-text-link" @click="$emit('create')">
        创建一个文档空间 <Icon name="arrow" :size="16" />
      </button>
    </div>
    <div class="jc-book-art" aria-hidden="true">
      <div class="jc-art-note"><span /><span /><span /></div>
      <div class="jc-art-book">
        <Icon name="book" :size="43" /><span>DOCS</span><small>从这里开始</small>
      </div>
    </div>
  </section>
</template>
