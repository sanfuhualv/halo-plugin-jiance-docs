<script setup lang="ts">
import { watch } from "vue";
import {
  RichTextEditor,
  ExtensionsKit,
  useEditor,
} from "@halo-dev/richtext-editor";
import { marked } from "marked";
import DOMPurify from "dompurify";
import { uploadAttachment } from "./attachments";
const props = defineProps<{ content: string; format?: string }>();
const emit = defineEmits<{ update: [html: string] }>();
const initial = () =>
  DOMPurify.sanitize(
    props.format === "html"
      ? props.content
      : (marked.parse(props.content, { async: false }) as string),
  );
const editor = useEditor({
  extensions: [
    ExtensionsKit.configure({
      upload: {
        upload: async (file) => {
          if (typeof file === "string") throw new Error("请先下载图片再上传");
          return uploadAttachment(file);
        },
      },
      image: { uploadImage: uploadAttachment },
    }),
  ],
  content: initial(),
  onUpdate: ({ editor }) =>
    emit("update", editor.isEmpty ? "" : editor.getHTML()),
});
watch(
  () => [props.content, props.format],
  () => {
    if (editor.value && editor.value.getHTML() !== props.content) {
      const html = initial();
      if (editor.value.getHTML() !== html)
        editor.value.commands.setContent(html, { emitUpdate: false });
    }
  },
);
</script>
<template>
  <div v-if="editor" class="jc-halo-editor">
    <RichTextEditor
      :editor="editor"
      locale="zh-CN"
      :content-styles="{ minHeight: '420px', padding: '24px' }"
    />
  </div>
</template>
