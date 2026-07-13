/**
 * mxGraph 全局类型声明
 *
 * mxGraph 通过 CDN (mxClient.min.js) 引入，所有 mx* 类挂载在 window 上。
 * 本文件为 TypeScript 提供全局类型声明。
 */

/* eslint-disable @typescript-eslint/no-explicit-any */

// ─── mxCell ──────────────────────────────────────────────────────────────────

declare class mxCell {
  id: string | null;
  value: any;
  style: string;
  vertex: boolean;
  edge: boolean;
  parent: mxCell | null;
  source: mxCell | null;
  target: mxCell | null;
  children: mxCell[] | null;
  edges: mxCell[] | null;
  geometry: mxGeometry | null;
  data: any;

  constructor(value?: any, geometry?: mxGeometry | null, style?: string);

  getId(): string | null;
  setId(id: string): void;
  getStyle(): string;
  setStyle(style: string): void;
  isVertex(): boolean;
  isEdge(): boolean;
  getAttribute(name: string, defaultValue?: string): string | null;
  setAttribute(name: string, value: string): void;
  getTerminal(isSource: boolean): mxCell | null;
  setTerminal(terminal: mxCell | null, isSource: boolean): void;
  getChildAt(index: number): mxCell;
  getChildCount(): number;
  getChildren(): mxCell[] | null;
  getParent(): mxCell | null;
  insert(child: mxCell, index?: number): mxCell;
  remove(index: number): mxCell;
  clone(): mxCell;
}

// ─── mxGeometry ──────────────────────────────────────────────────────────────

declare class mxGeometry extends mxRectangle {
  points: mxPoint[] | null;
  offset: mxPoint | null;
  relative: boolean;
  sourcePoint: mxPoint | null;
  targetPoint: mxPoint | null;

  constructor(x?: number, y?: number, width?: number, height?: number);

  clone(): mxGeometry;
  swap(): void;
}

// ─── mxPoint ─────────────────────────────────────────────────────────────────

declare class mxPoint {
  x: number;
  y: number;

  constructor(x?: number, y?: number);

  clone(): mxPoint;
  equals(obj: any): boolean;
}

// ─── mxRectangle ─────────────────────────────────────────────────────────────

declare class mxRectangle extends mxPoint {
  width: number;
  height: number;

  constructor(x?: number, y?: number, width?: number, height?: number);

  clone(): mxRectangle;
  grow(amount: number): void;
  getCenterX(): number;
  getCenterY(): number;
  add(rect: mxRectangle): void;
}

// ─── mxGraphModel ────────────────────────────────────────────────────────────

declare class mxGraphModel {
  root: mxCell;
  cells: Record<string, mxCell>;
  updateLevel: number;

  constructor(root?: mxCell | null);

  beginUpdate(): void;
  endUpdate(): void;
  getRoot(): mxCell;
  setRoot(root: mxCell): mxCell;
  getCell(id: string): mxCell | null;
  getCells(parent?: mxCell): Record<string, mxCell>;
  getChildCount(cell: mxCell): number;
  getChildAt(parent: mxCell, index: number): mxCell;
  getChildren(cell: mxCell): mxCell[] | null;
  getParent(cell: mxCell): mxCell | null;
  isVertex(cell: mxCell): boolean;
  isEdge(cell: mxCell): boolean;
  getValue(cell: mxCell): any;
  setValue(cell: mxCell, value: any): any;
  getStyle(cell: mxCell): string;
  setStyle(cell: mxCell, style: string): string;
  getGeometry(cell: mxCell): mxGeometry | null;
  setGeometry(cell: mxCell, geometry: mxGeometry): mxGeometry;
  getIncomingEdges(cell: mxCell, parent?: mxCell): mxCell[];
  getOutgoingEdges(cell: mxCell, parent?: mxCell): mxCell[];
  getEdges(
    cell: mxCell,
    parent?: mxCell,
    incoming?: boolean,
    outgoing?: boolean,
    includeLoops?: boolean,
    recursive?: boolean,
  ): mxCell[];
  addListener(name: string, funct: (...args: any[]) => void): void;
  removeListener(funct: (...args: any[]) => void, name?: string): void;
  fireEvent(evt: mxEventObject, sender?: any): void;
}

// ─── mxGraph ─────────────────────────────────────────────────────────────────

declare class mxGraph {
  container: HTMLElement;
  model: mxGraphModel;
  view: mxGraphView;
  stylesheet: mxStylesheet;
  selectionModel: mxGraphSelectionModel;
  cellEditor: mxCellEditor;
  connectionHandler: mxConnectionHandler;
  graphHandler: mxGraphHandler;
  panningHandler: mxPanningHandler;
  rubberband: mxRubberband | null;
  undoManager: mxUndoManager | null;
  enabled: boolean;
  pageVisible: boolean;
  pageScale: number;
  pageFormat: mxRectangle;
  scrollTileSize: mxRectangle;
  autoscroll: boolean;
  centerZoom: boolean;
  keepEdgesInBackground: boolean;
  edgeLabelsMovable: boolean;
  foldingEnabled: boolean;
  transparentBackground: boolean;
  preferPageSize: boolean;

  constructor(
    container?: HTMLElement,
    model?: mxGraphModel | null,
    renderHint?: string | null,
    stylesheet?: mxStylesheet | null,
  );

  // 核心方法
  getModel(): mxGraphModel;
  getView(): mxGraphView;
  getStylesheet(): mxStylesheet;
  getSelectionModel(): mxGraphSelectionModel;
  getDefaultParent(): mxCell;
  getContainer(): HTMLElement;
  isEnabled(): boolean;
  setEnabled(enabled: boolean): void;

  // 单元格操作
  insertVertex(
    parent: mxCell,
    id: string | null,
    value: any,
    x: number,
    y: number,
    width: number,
    height: number,
    style?: string,
    relative?: boolean,
  ): mxCell;

  insertEdge(
    parent: mxCell,
    id: string | null,
    value: any,
    source: mxCell,
    target: mxCell,
    style?: string,
  ): mxCell;

  createEdge(
    parent: mxCell,
    id: string | null,
    value: any,
    source: mxCell,
    target: mxCell,
    style?: string,
  ): mxCell;
  removeCells(cells: mxCell[], includeEdges?: boolean): mxCell[];
  addCells(
    cells: mxCell[],
    target?: mxCell | null,
    index?: number | null,
    source?: mxCell | null,
    evt?: MouseEvent | null,
  ): mxCell[];
  importCells(
    cells: mxCell[],
    dx: number,
    dy: number,
    target?: mxCell | null,
  ): mxCell[];

  // 单元格查询
  getChildCells(parent: mxCell, vertices?: boolean, edges?: boolean): mxCell[];
  getChildEdges(parent: mxCell): mxCell[];

  // 选择
  getSelectionCells(): mxCell[];
  getSelectionCell(): mxCell | null;
  setSelectionCell(cell: mxCell): void;
  setSelectionCells(cells: mxCell[]): void;
  selectAll(parent?: mxCell | null): void;
  isSelectionEmpty(): boolean;
  clearSelection(): void;

  // 配置
  setConnectable(connectable: boolean): void;
  setMultigraph(multigraph: boolean): void;
  setCellsResizable(resizable: boolean): void;
  setAllowDanglingEdges(allow: boolean): void;
  setDisconnectOnMove(disconnect: boolean): void;
  setHtmlLabels(html: boolean): void;
  setPanning(panning: boolean): void;
  setCellsBendable(bendable: boolean): void;
  setEnterStopsCellEditing(enterStops: boolean): void;
  isCellMovable(cell: mxCell): boolean;
  isCellSelectable(cell: mxCell): boolean;
  isCellsSelectable(): boolean;
  setCellsSelectable(selectable: boolean): void;
  isCellLocked(cell: mxCell): boolean;

  // 缩放
  zoomIn(): void;
  zoomOut(): void;
  zoom(factor: number): void;
  zoomTo(scale: number, center?: boolean): void;
  fit(
    border?: number,
    keepOrigin?: boolean,
    margin?: number,
    enabled?: boolean,
    ignoreWidth?: boolean,
    ignoreHeight?: boolean,
  ): number;
  getGraphBounds(): mxRectangle;
  refresh(cell?: mxCell | null): void;

  // 事件
  addListener(name: string, funct: (...args: any[]) => void): void;
  removeListener(funct: (...args: any[]) => void, name?: string): void;
  fireEvent(evt: mxEventObject, sender?: any): void;

  // 样式
  getCellStyle(cell: mxCell): Record<string, any>;
  setCellStyles(key: string, value: any, cells: mxCell[]): void;
  getCellLabel(cell: mxCell): string;
  convertValueToString(cell: mxCell): string;
  getLabel(cell: mxCell): string;

  // 坐标转换
  getPointForEvent(evt: MouseEvent, addOffset?: boolean, state?: any): mxPoint;
  snap(value: number): number;

  // 工具
  scrollCellToVisible(cell: mxCell, center?: boolean): void;
  scrollRectToVisible(rect: mxRectangle): boolean;
  isPart(cell: mxCell): boolean;

  // 销毁
  destroy(): void;
}

// ─── mxGraphView ─────────────────────────────────────────────────────────────

declare class mxGraphView {
  graph: mxGraph;
  translate: mxPoint;
  scale: number;

  getState(cell: mxCell, create?: boolean): any;
  validate(): void;
  validateBackground(): void;
  validateBackgroundPage(): void;
  addListener(name: string, funct: (...args: any[]) => void): void;
  removeListener(funct: (...args: any[]) => void, name?: string): void;
  setTranslate(dx: number, dy: number): void;
  setScale(scale: number): void;
  setScaleAndTranslate(scale: number, dx: number, dy: number): void;
}

// ─── mxStylesheet ────────────────────────────────────────────────────────────

declare class mxStylesheet {
  styles: Record<string, Record<string, any>>;

  putCellStyle(name: string, style: Record<string, any>): void;
  getCellStyle(
    style: string,
    defaultStyle?: Record<string, any> | null,
  ): Record<string, any>;
  getDefaultVertexStyle(): Record<string, any>;
  getDefaultEdgeStyle(): Record<string, any>;
}

// ─── mxCodec ─────────────────────────────────────────────────────────────────

declare class mxCodec {
  document: XMLDocument;

  constructor(document?: XMLDocument | null);

  encode(obj: any): Element;
  decode(node: Element, into?: any): any;
}

// ─── mxEventObject ───────────────────────────────────────────────────────────

declare class mxEventObject {
  name: string;
  properties: Record<string, any>;
  consumed: boolean;

  constructor(name: string, ...args: any[]);

  getName(): string;
  getProperty(key: string): any;
  isConsumed(): boolean;
  consume(): void;
}

// ─── mxEvent ─────────────────────────────────────────────────────────────────

declare namespace mxEvent {
  // 图事件
  const CLICK: string;
  const DOUBLE_CLICK: string;
  const CELL_CONNECTED: string;
  const CELLS_ADDED: string;
  const CELLS_REMOVED: string;
  const REMOVE_CELLS: string;
  const ADD_CELLS: string;
  const UNDO: string;
  const REDO: string;
  const EDITING_STARTED: string;
  const EDITING_STOPPED: string;
  const REFRESH: string;
  const SIZE: string;
  const MOVE_CELLS: string;
  const RESIZE_CELLS: string;
  const CONNECT_CELL: string;
  const CELL_DOUBLE_CLICK: string;
  const FOLD_CELLS: string;
  const LABEL_CHANGED: string;
  const GROUP_CELLS: string;
  const UNGROUP_CELLS: string;
  const ROOT: string;
  const NOTIFY: string;
  const FIRED: string;
  const PAN_START: string;
  const PAN: string;
  const PAN_END: string;
  const MINIMIZE: string;
  const NORMALIZE: string;
  const MAXIMIZE: string;
  const HIDE: string;
  const SHOW: string;
  const CLOSE: string;
  const DESTROY: string;
  const START_EDITING: string;
  const CHANGE: string;

  // DOM 事件辅助
  function addListener(
    element: any,
    eventName: string,
    funct: (...args: any[]) => void,
  ): void;
  function removeListener(
    element: any,
    eventName: string,
    funct: (...args: any[]) => void,
  ): void;
  function disableContextMenu(element: HTMLElement): void;
  function consume(evt: Event): void;
  function isConsumed(evt: Event): boolean;
  function getSource(evt: Event): any;
  function isLeftMouseButton(evt: MouseEvent): boolean;
  function isShiftDown(evt: MouseEvent | KeyboardEvent): boolean;
  function isControlDown(evt: MouseEvent | KeyboardEvent): boolean;
  function getClientX(evt: MouseEvent): number;
  function getClientY(evt: MouseEvent): number;
}

// ─── mxUtils ─────────────────────────────────────────────────────────────────

declare namespace mxUtils {
  function createXmlDocument(): XMLDocument;
  function parseXml(xml: string): XMLDocument;
  function getXml(node: Element, linefeed?: string): string;
  function getPrettyXml(
    node: Element,
    tab?: string,
    indent?: string,
    newline?: string,
  ): string;
  function makeDraggable(
    element: HTMLElement,
    graphF: mxGraph,
    funct: (...args: any[]) => void,
    dragElement?: HTMLElement | null,
    dx?: number | null,
    dy?: number | null,
    autoscroll?: boolean,
    scalePreview?: boolean,
    highlightDropTargets?: boolean,
    getDropTarget?:
      | ((graph: mxGraph, x: number, y: number) => mxCell | null)
      | null,
  ): any;
  function hasScrollbars(container: HTMLElement): boolean;
  function getValue(
    style: Record<string, any>,
    key: string,
    defaultValue?: any,
  ): any;
}

// ─── mxConstants ─────────────────────────────────────────────────────────────

declare namespace mxConstants {
  // 形状
  const SHAPE_RECTANGLE: string;
  const SHAPE_ELLIPSE: string;
  const SHAPE_DOUBLE_ELLIPSE: string;
  const SHAPE_RHOMBUS: string;
  const SHAPE_LINE: string;
  const SHAPE_IMAGE: string;
  const SHAPE_LABEL: string;
  const SHAPE_CYLINDER: string;
  const SHAPE_SWIMLANE: string;
  const SHAPE_CONNECTOR: string;
  const SHAPE_ACTOR: string;
  const SHAPE_CLOUD: string;
  const SHAPE_TRIANGLE: string;
  const SHAPE_HEXAGON: string;

  // 对齐
  const ALIGN_LEFT: string;
  const ALIGN_CENTER: string;
  const ALIGN_RIGHT: string;
  const ALIGN_TOP: string;
  const ALIGN_MIDDLE: string;
  const ALIGN_BOTTOM: string;

  // 样式键
  const STYLE_SHAPE: string;
  const STYLE_PERIMETER: string;
  const STYLE_STROKECOLOR: string;
  const STYLE_FILLCOLOR: string;
  const STYLE_FONTCOLOR: string;
  const STYLE_FONTSIZE: string;
  const STYLE_FONTFAMILY: string;
  const STYLE_FONTSTYLE: string;
  const STYLE_ALIGN: string;
  const STYLE_VERTICAL_ALIGN: string;
  const STYLE_SPACING: string;
  const STYLE_SPACING_TOP: string;
  const STYLE_SPACING_BOTTOM: string;
  const STYLE_SPACING_LEFT: string;
  const STYLE_SPACING_RIGHT: string;
  const STYLE_IMAGE: string;
  const STYLE_IMAGE_WIDTH: string;
  const STYLE_IMAGE_HEIGHT: string;
  const STYLE_IMAGE_ALIGN: string;
  const STYLE_IMAGE_VERTICAL_ALIGN: string;
  const STYLE_ROUNDED: string;
  const STYLE_ARCSIZE: string;
  const STYLE_EDGE: string;
  const STYLE_NOEDGESTYLE: string;
  const STYLE_EDGE_STYLE: string;
  const STYLE_ENDARROW: string;
  const STYLE_STARTARROW: string;
  const STYLE_STROKEWIDTH: string;
  const STYLE_LABEL_BACKGROUNDCOLOR: string;
  const STYLE_LABEL_BORDERCOLOR: string;
  const STYLE_OPACITY: string;
  const STYLE_WHITE_SPACE: string;
  const STYLE_OVERFLOW: string;
  const STYLE_DIRECTION: string;

  // 字体
  const FONT_BOLD: number;
  const FONT_ITALIC: number;
  const FONT_UNDERLINE: number;

  // 边样式
  const EDGESTYLE_ELBOW: string;
  const EDGESTYLE_ENTITY_RELATION: string;
  const EDGESTYLE_LOOP: string;
  const EDGESTYLE_SIDETOSIDE: string;
  const EDGESTYLE_TOPTOBOTTOM: string;
  const EDGESTYLE_ORTHOGONAL: string;
  const EDGESTYLE_SEGMENT: string;

  // 箭头
  const ARROW_CLASSIC: string;
  const ARROW_BLOCK: string;
  const ARROW_OPEN: string;
  const ARROW_OVAL: string;
  const ARROW_DIAMOND: string;

  // 周长
  const PERIMETER_RECTANGLE: string;
  const PERIMETER_ELLIPSE: string;
  const PERIMETER_RHOMBUS: string;
  const PERIMETER_TRIANGLE: string;
  const PERIMETER_HEXAGON: string;

  // 节点类型
  const NODETYPE_ELEMENT: number;
  const NODETYPE_ATTRIBUTE: number;
  const NODETYPE_TEXT: number;
  const NODETYPE_CDATA: number;

  // 页面格式
  const PAGE_FORMAT_A4_PORTRAIT: mxRectangle;
  const PAGE_FORMAT_A4_LANDSCAPE: mxRectangle;
  const PAGE_FORMAT_LETTER_PORTRAIT: mxRectangle;
  const PAGE_FORMAT_LETTER_LANDSCAPE: mxRectangle;

  // 方向
  const DIRECTION_NORTH: string;
  const DIRECTION_SOUTH: string;
  const DIRECTION_EAST: string;
  const DIRECTION_WEST: string;

  // SVG
  const NS_SVG: string;
  const NS_XLINK: string;

  // 其他
  const WORD_WRAP: string;
  const NONE: string;
  const DIALECT_STRICTHTML: number;
  const DIALECT_SVG: number;
  const DEFAULT_HOTSPOT: number;
  const MIN_HOTSPOT_SIZE: number;
  const MAX_HOTSPOT_SIZE: number;
}

// ─── mxUndoManager ───────────────────────────────────────────────────────────

declare class mxUndoManager {
  history: any[];
  indexOfNextAdd: number;
  sizeOfUndoHistory: number;

  constructor(size?: number);

  canUndo(): boolean;
  canRedo(): boolean;
  undo(): void;
  redo(): void;
  clear(): void;
  undoableEditHappened(edit: any): void;
  addListener(name: string, funct: (...args: any[]) => void): void;
}

// ─── mxHierarchicalLayout ────────────────────────────────────────────────────

declare class mxHierarchicalLayout {
  graph: mxGraph;
  orientation: string;
  intraCellSpacing: number;
  interRankCellSpacing: number;
  interHierarchySpacing: number;
  parallelEdgeSpacing: number;
  resizeParent: boolean;
  moveTree: boolean;
  fineTuning: boolean;
  disableEdgeStyle: boolean;

  constructor(graph: mxGraph, orientation?: string);

  execute(parent: mxCell, roots?: mxCell[] | null): void;
}

// ─── mxOutline ───────────────────────────────────────────────────────────────

declare class mxOutline {
  source: mxGraph;
  outline: mxGraph;
  graphRenderHint: string;
  enabled: boolean;

  constructor(source: mxGraph, container: HTMLElement);

  destroy(): void;
  setEnabled(enabled: boolean): void;
  update(revalidate?: boolean): void;
}

// ─── mxPerimeter ─────────────────────────────────────────────────────────────

declare namespace mxPerimeter {
  function RectanglePerimeter(
    bounds: mxRectangle,
    vertex: any,
    next: mxPoint,
    orthogonal?: boolean,
  ): mxPoint;
  function EllipsePerimeter(
    bounds: mxRectangle,
    vertex: any,
    next: mxPoint,
    orthogonal?: boolean,
  ): mxPoint;
  function RhombusPerimeter(
    bounds: mxRectangle,
    vertex: any,
    next: mxPoint,
    orthogonal?: boolean,
  ): mxPoint;
  function TrianglePerimeter(
    bounds: mxRectangle,
    vertex: any,
    next: mxPoint,
    orthogonal?: boolean,
  ): mxPoint;
  function HexagonPerimeter(
    bounds: mxRectangle,
    vertex: any,
    next: mxPoint,
    orthogonal?: boolean,
  ): mxPoint;
}

// ─── mxKeyHandler ────────────────────────────────────────────────────────────

declare class mxKeyHandler {
  graph: mxGraph;
  target: HTMLElement;

  constructor(graph: mxGraph, target?: HTMLElement);

  bindKey(code: number, funct: () => void): void;
  bindShiftKey(code: number, funct: () => void): void;
  bindControlKey(code: number, funct: () => void): void;
  bindControlShiftKey(code: number, funct: () => void): void;
  destroy(): void;
}

// ─── mxRubberband ────────────────────────────────────────────────────────────

declare class mxRubberband {
  graph: mxGraph;
  enabled: boolean;

  constructor(graph: mxGraph);

  isEnabled(): boolean;
  setEnabled(enabled: boolean): void;
  destroy(): void;
}

// ─── mxCellEditor ────────────────────────────────────────────────────────────

declare class mxCellEditor {
  graph: mxGraph;

  constructor(graph: mxGraph);

  escapeCancelsEditing: boolean;
  blurEnabled: boolean;
}

// ─── mxConnectionHandler ─────────────────────────────────────────────────────

declare class mxConnectionHandler {
  graph: mxGraph;

  createEdgeState(me: any): any;
  isConnectableCell(cell: mxCell | null): boolean;
}

// ─── mxGraphHandler ──────────────────────────────────────────────────────────

declare namespace mxGraphHandler {
  const prototype: any;
}

// ─── mxVertexHandler ─────────────────────────────────────────────────────────

declare namespace mxVertexHandler {
  const prototype: any;
}

// ─── mxEdgeHandler ───────────────────────────────────────────────────────────

declare namespace mxEdgeHandler {
  const prototype: any;
}

// ─── mxCellEditor (prototype) ────────────────────────────────────────────────

declare namespace mxCellEditorNs {
  const prototype: any;
}

// ─── mxShape ─────────────────────────────────────────────────────────────────

declare class mxShape {
  constraints: any[];
}

declare namespace mxShapeNs {
  const prototype: any;
}

// ─── mxClient ────────────────────────────────────────────────────────────────

declare namespace mxClient {
  const IS_QUIRKS: boolean;
  const VERSION: string;
  const IS_IE: boolean;
  const IS_IE6: boolean;
  const IS_IE11: boolean;
  const IS_EDGE: boolean;
  const BASEPATH: string;
}

// ─── mxGraphSelectionModel ───────────────────────────────────────────────────

declare class mxGraphSelectionModel {
  graph: mxGraph;
  cells: mxCell[];

  addListener(name: string, funct: (...args: any[]) => void): void;
  removeListener(funct: (...args: any[]) => void, name?: string): void;
}

// ─── mxConnectionConstraint ──────────────────────────────────────────────────

declare class mxConnectionConstraint {
  point: mxPoint;
  perimeter: boolean;

  constructor(point: mxPoint, perimeter?: boolean);
}

// ─── mxImageExport ───────────────────────────────────────────────────────────

declare class mxImageExport {
  drawState(state: any, canvas: any): void;
}

// ─── mxXmlCanvas2D ───────────────────────────────────────────────────────────

declare class mxXmlCanvas2D {
  constructor(root: Element);

  translate(dx: number, dy: number): void;
  scale(s: number): void;
}

// ─── mxSvgCanvas2D ───────────────────────────────────────────────────────────

declare class mxSvgCanvas2D {
  constructor(root: Element);

  translate(dx: number, dy: number): void;
  scale(s: number): void;
}

// ─── mxPanningHandler ────────────────────────────────────────────────────────

declare class mxPanningHandler {
  graph: mxGraph;
}

// ─── mxLog ───────────────────────────────────────────────────────────────────

declare namespace mxLog {
  function debug(...args: any[]): void;
  function warn(...args: any[]): void;
  function error(...args: any[]): void;
}

// ─── Window 全局扩展 ────────────────────────────────────────────────────────

interface Window {
  mxBasePath: string;
  mxImageBasePath: string;
  mxLanguage: string;
  mxGraph: typeof mxGraph;
  mxGraphModel: typeof mxGraphModel;
  mxCell: typeof mxCell;
  mxGeometry: typeof mxGeometry;
  mxPoint: typeof mxPoint;
  mxRectangle: typeof mxRectangle;
  mxConstants: typeof mxConstants;
  mxEvent: typeof mxEvent;
  mxUtils: typeof mxUtils;
  mxCodec: typeof mxCodec;
  mxKeyHandler: typeof mxKeyHandler;
  mxUndoManager: typeof mxUndoManager;
  mxOutline: typeof mxOutline;
  mxRubberband: typeof mxRubberband;
  mxHierarchicalLayout: typeof mxHierarchicalLayout;
  mxPerimeter: typeof mxPerimeter;
  mxCellEditor: typeof mxCellEditor;
  mxShape: typeof mxShape;
  mxClient: typeof mxClient;
  mxConnectionConstraint: typeof mxConnectionConstraint;
}
