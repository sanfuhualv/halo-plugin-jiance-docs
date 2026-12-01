<script setup lang="ts">
import { onMounted, ref, useId } from "vue";
import Icon from "./Icon.vue";
defineProps<{ title: string; subtitle?: string; wide?: boolean }>();
const emit = defineEmits<{ close: [] }>();
const element = ref<HTMLDialogElement>();
const titleId = useId();
onMounted(() => element.value?.showModal());
</script>
<template>
  <dialog
    ref="element"
    class="jc-modal"
    :aria-labelledby="titleId"
    :class="{ 'jc-wide': wide }"
    @cancel.prevent="emit('close')"
  >
    <div class="jc-modal-heading">
      <div>
        <h2 :id="titleId">{{ title }}</h2>
        <p v-if="subtitle">{{ subtitle }}</p>
      </div>
      <button
        class="jc-icon-button"
        aria-label="关闭对话框"
        @click="emit('close')"
      >
        <Icon name="close" />
      </button>
    </div>
    <slot />
  </dialog>
</template>
