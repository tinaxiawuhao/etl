<script lang="ts" setup>
/**
 * CodeEditor — 基于 CodeMirror 6 的代码编辑器组件
 *
 * 支持 SQL / JavaScript / Java 语法高亮，自适应浅色/深色主题。
 * 用法：
 *   <CodeEditor v-model="code" language="sql" />
 *   <CodeEditor v-model="code" language="javascript" />
 *   <CodeEditor v-model="code" language="java" />
 */
import { computed, type PropType } from 'vue';
import { Codemirror } from 'vue-codemirror';

import { usePreferences } from '@vben/preferences';

import { java } from '@codemirror/lang-java';
import { javascript } from '@codemirror/lang-javascript';
import { sql } from '@codemirror/lang-sql';
import { oneDark } from '@codemirror/theme-one-dark';
import { EditorView } from '@codemirror/view';

type Language = 'java' | 'javascript' | 'sql';

defineOptions({
  inheritAttrs: false,
});

const props = defineProps({
  modelValue: { type: String as PropType<null | string>, default: '' },
  language: { type: String as PropType<Language>, default: 'sql' },
  placeholder: { type: String, default: '' },
  disabled: { type: Boolean, default: false },
  minHeight: { type: String, default: '100px' },
  maxHeight: { type: String, default: '200px' },
});

const emit = defineEmits<{
  'update:modelValue': [value: string];
}>();

const { isDark } = usePreferences();

/** 确保传给 CodeMirror 的始终是 string */
const codeValue = computed(() => props.modelValue ?? '');

/** 语言扩展 */
const languageExtension = computed(() => {
  switch (props.language) {
    case 'java': {
      return java();
    }
    case 'javascript': {
      return javascript();
    }
    case 'sql': {
      return sql();
    }
    default: {
      return sql();
    }
  }
});

/** 主题 + 基础样式扩展 */
const extensions = computed(() => {
  const base = [
    languageExtension.value,
    EditorView.theme({
      '&': {
        height: '100%',
        minHeight: props.minHeight,
        maxHeight: props.maxHeight,
        fontSize: '13px',
        border: '1px solid var(--el-border-color, #dcdfe6)',
        borderRadius: '4px',
      },
      '.cm-scroller': {
        height: '100%',
        minHeight: props.minHeight,
        maxHeight: props.maxHeight,
        fontFamily: '"JetBrains Mono", "Fira Code", "Consolas", monospace',
      },
      '.cm-content': {
        padding: '4px 0',
      },
      '&.cm-focused': {
        outline: 'none',
        borderColor: 'var(--el-color-primary, #409eff)',
      },
    }),
  ];

  if (isDark.value) {
    base.push(oneDark);
  }

  return base;
});
</script>

<template>
  <div v-bind="$attrs">
    <Codemirror
      :disabled="disabled"
      :extensions="extensions"
      :model-value="codeValue"
      :placeholder="placeholder"
      :tab-size="2"
      class="h-full w-full"
      @update:model-value="(v: string) => emit('update:modelValue', v)"
    />
  </div>
</template>
