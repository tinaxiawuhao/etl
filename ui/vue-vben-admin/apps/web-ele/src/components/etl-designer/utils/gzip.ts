/**
 * GZIP 解压工具 — 对应后端 ZipUtils.compress()
 *
 * 后端压缩流程：String → UTF-8 bytes → GZIP → Base64
 * 前端解压流程：Base64 decode → GZIP decompress → UTF-8 String
 *
 * 使用浏览器原生 DecompressionStream API（Chrome 80+, Firefox 113+, Safari 16.4+）
 */
export async function gunzipBase64(compressed: string): Promise<string> {
  const binaryStr = atob(compressed);
  const bytes = new Uint8Array(binaryStr.length);
  for (let i = 0; i < binaryStr.length; i++) {
    bytes[i] = binaryStr.charCodeAt(i);
  }

  const ds = new DecompressionStream('gzip');
  const writer = ds.writable.getWriter();
  const reader = ds.readable.getReader();

  writer.write(bytes);
  writer.close();

  const chunks: Uint8Array[] = [];
  while (true) {
    const { done, value } = await reader.read();
    if (done) break;
    chunks.push(value);
  }

  const totalLength = chunks.reduce((sum, c) => sum + c.length, 0);
  const result = new Uint8Array(totalLength);
  let offset = 0;
  for (const chunk of chunks) {
    result.set(chunk, offset);
    offset += chunk.length;
  }

  return new TextDecoder().decode(result);
}
