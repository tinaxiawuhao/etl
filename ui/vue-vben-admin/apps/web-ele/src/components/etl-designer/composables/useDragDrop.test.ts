import { shallowRef } from 'vue';

import { beforeEach, describe, expect, it, vi } from 'vitest';

import { useDragDrop } from './useDragDrop';

type MxEventWithRelease = {
  release: unknown;
} & typeof window.mxEvent;

type ListenerEntry = {
  handler: EventListener;
  name: string;
};

function createGraph() {
  const inserted: any[] = [];
  const container = document.createElement('div');

  return {
    autoscroll: true,
    container,
    getDefaultParent: vi.fn(() => ({})),
    getModel: vi.fn(() => ({
      beginUpdate: vi.fn(),
      endUpdate: vi.fn(),
    })),
    insertVertex: vi.fn((...args: any[]) => {
      const vertex = { args };
      inserted.push(vertex);
      return vertex;
    }),
    inserted,
    setSelectionCell: vi.fn(),
  };
}

describe('useDragDrop', () => {
  beforeEach(() => {
    vi.stubGlobal('mxEvent', {
      addListener: vi.fn(
        (
          element: { mxListenerList?: ListenerEntry[] } & HTMLElement,
          name: string,
          handler: EventListener,
        ) => {
          element.addEventListener(name, handler);
          element.mxListenerList ??= [];
          element.mxListenerList.push({ name, handler });
        },
      ),
      release: vi.fn(
        (element: { mxListenerList?: ListenerEntry[] } & HTMLElement) => {
          for (const listener of element.mxListenerList ?? []) {
            element.removeEventListener(listener.name, listener.handler);
          }
          element.mxListenerList = [];
        },
      ),
    });
    vi.stubGlobal('mxUtils', {
      createXmlDocument: () =>
        document.implementation.createDocument('', '', null),
      makeDraggable: vi.fn((element, graph, dropHandler) => {
        const dragSource = {
          element,
          mouseDown(event: Event) {
            dropHandler(graph, event, null, 10, 20);
          },
          mouseDownHandler: undefined,
          mouseMoveHandler: undefined,
          mouseUpHandler: undefined,
        };
        const sourceMouseDownHandler = (event: Event) => {
          dragSource.mouseDown(event);
        };
        window.mxEvent.addListener(
          element,
          'mousedown',
          sourceMouseDownHandler,
        );
        return dragSource;
      }),
    });
  });

  it('replacing drag sources removes the previous drop handler from the same element', () => {
    const graph = createGraph();
    const graphRef = shallowRef(graph as unknown as mxGraph);
    const element = document.createElement('div');
    const { bindDragSource, destroyDragSources } = useDragDrop(graphRef);

    bindDragSource(element, 'TableInput', '表输入');
    destroyDragSources();
    bindDragSource(element, 'TableInput', '表输入');

    element.dispatchEvent(new MouseEvent('mousedown'));

    expect(graph.insertVertex).toHaveBeenCalledOnce();
  });

  it('binding the same element twice replaces the previous drag source', () => {
    const graph = createGraph();
    const graphRef = shallowRef(graph as unknown as mxGraph);
    const element = document.createElement('div');
    const { bindDragSource } = useDragDrop(graphRef);

    bindDragSource(element, 'TableInput', '表输入');
    bindDragSource(element, 'TableInput', '表输入');

    element.dispatchEvent(new MouseEvent('mousedown'));

    expect((window.mxEvent as MxEventWithRelease).release).toHaveBeenCalledWith(
      element,
    );
    expect(graph.insertVertex).toHaveBeenCalledOnce();
  });
});
