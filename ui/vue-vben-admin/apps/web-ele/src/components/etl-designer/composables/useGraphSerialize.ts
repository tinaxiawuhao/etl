/**
 * ETL Designer — 图数据序列化 composable (mxGraph 版)
 *
 * 使用 mxGraph 原生 mxCodec 进行 XML 序列化/反序列化。
 * 与后端 jgraphx 完全兼容——前端用 mxCodec 编码，后端用 jgraphx 解码，
 * 格式完全一致，无需任何转换层。
 *
 * 压缩格式与旧框架保持一致：gzip + base64（通过 pako 库）。
 */
import pako from 'pako';
import type { ShallowRef } from 'vue';

import { driftCollidingVertices } from '../cellLayout';

// ─── composable ──────────────────────────────────────────────────────────────

/**
 * 画布数据的序列化与反序列化
 *
 * @param graphRef - mxGraph 实例引用
 */
export function useGraphSerialize(graphRef: ShallowRef<mxGraph | null>) {
  /**
   * 将当前画布导出为 mxGraph XML + gzip + base64
   * 对应旧框架 CanvasCom.vue submitForm() 中的 zip(xml)
   *
   * 使用 mxCodec 编码，与后端 jgraphx 完全兼容
   */
  function exportToCompressedXml(): string {
    const graph = graphRef.value;
    if (!graph) return '';

    const encoder = new window.mxCodec(window.mxUtils.createXmlDocument());
    const node = encoder.encode(graph.getModel());
    const xml = window.mxUtils.getPrettyXml(node);
    return compressXml(xml);
  }

  /**
   * 将当前画布导出为 mxGraph 格式化 XML 字符串（用于调试/预览）
   */
  function exportToXml(): string {
    const graph = graphRef.value;
    if (!graph) return '';

    const encoder = new window.mxCodec(window.mxUtils.createXmlDocument());
    const node = encoder.encode(graph.getModel());
    return window.mxUtils.getPrettyXml(node);
  }

  /**
   * 从 mxGraph XML 字符串导入图数据到画布
   * 对应旧框架 CanvasCom.vue 的 paint() 方法
   */
  function importFromXml(xml: string): void {
    const graph = graphRef.value;
    if (!graph || !xml) return;

    const trimmed = xml.trim();
    if (trimmed.includes('<mxGraphModel')) {
      graph.getModel().beginUpdate();
      try {
        const doc = window.mxUtils.parseXml(trimmed);
        const decoder = new window.mxCodec(doc);
        decoder.decode(doc.documentElement, graph.getModel());
        driftCollidingVertices(graph);
      } finally {
        graph.getModel().endUpdate();
      }
      graph.refresh();
    }
  }

  /**
   * 从 gzip + base64 编码的字符串导入
   * 对应旧框架的 unzipGraphXml()
   */
  function importFromCompressedXml(compressed: string): void {
    const xml = decompressXml(compressed);
    if (xml) {
      importFromXml(xml);
    }
  }

  return {
    exportToCompressedXml,
    exportToXml,
    importFromXml,
    importFromCompressedXml,
  };
}

// ─── 压缩工具函数（使用 pako，与旧框架 gzip 格式兼容） ─────────────────────────

/**
 * gzip 压缩 + base64 编码
 * 与旧框架的 zip(text) 函数行为一致
 */
function compressXml(text: string): string {
  const compressed = pako.gzip(text);
  let binary = '';
  for (let i = 0; i < compressed.length; i++) {
    binary += String.fromCharCode(compressed[i]!);
  }
  return btoa(binary);
}

/**
 * base64 解码 + gzip 解压
 * 与旧框架的 unzip(data) 函数完全一致
 */
export function decompressXml(compressed: string): string {
  const charData = atob(compressed)
    .split('')
    .map((x) => x.charCodeAt(0));
  const binData = new Uint8Array(charData);
  return pako.inflate(binData, { to: 'string' });
}
