<script lang="ts" setup>
/**
 * ETL Designer — 在线设计入口页
 *
 * 展示 Shell 文件浏览器，用户在此管理项目下的目录和脚本文件。
 * 点击 ktr/kjb 文件后，路由跳转到画布页面。
 */
import ShellBrowser from '#/components/etl-designer/ShellBrowser.vue';
</script>

<template>
  <div class="h-[calc(100vh-80px)]">
    <ShellBrowser />
  </div>
</template>
