import type { AiSseEvent } from './types';

export function createSseParser(onEvent: (event: AiSseEvent) => void) {
  let buffer = '';

  return {
    push(chunk: string) {
      buffer += chunk.replaceAll('\r\n', '\n');
      const frames = buffer.split('\n\n');
      buffer = frames.pop() ?? '';

      for (const frame of frames) {
        const data = frame
          .split('\n')
          .filter((line) => line.startsWith('data:'))
          .map((line) => line.slice(5).trim())
          .join('\n');
        if (data) {
          onEvent(JSON.parse(data) as AiSseEvent);
        }
      }
    },
  };
}
