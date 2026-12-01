<script setup lang="ts">
import { computed, ref, watch } from "vue";
import Icon from "./Icon.vue";
const props = defineProps<{
  title?: string;
  icon?: string;
  iconUrl?: string;
  brand?: boolean;
}>();
const failed = ref(false);
const src = computed(() => {
  const value = props.iconUrl?.trim() || "";
  // Apply the same scheme restrictions while previewing unsaved settings.
  if (/^\/(?!\/)/.test(value) && !/[\\\u0000-\u0020]/.test(value)) return value;
  try {
    const url = new URL(value);
    if (
      ["http:", "https:"].includes(url.protocol) &&
      !url.username &&
      !url.password
    )
      return value;
  } catch {
    /* Fall back to the product initials. */
  }
  return "";
});
watch(src, () => (failed.value = false));
</script>
<template>
  <span
    :class="brand ? 'jc-brand-mark' : 'jc-project-icon'"
    class="jc-product-icon"
    :data-image="!!src && !failed"
    aria-hidden="true"
  >
    <img
      v-if="src && !failed"
      :src="src"
      alt=""
      decoding="async"
      @error="failed = true"
    />
    <span v-else-if="title">{{ icon || Array.from(title)[0] }}</span>
    <Icon v-else name="book" :size="22" />
  </span>
</template>
