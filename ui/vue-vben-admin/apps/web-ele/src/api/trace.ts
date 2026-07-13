import { requestClient } from '#/api/request';

export interface PageResult<T> {
  items: T[];
  total: number;
}

export interface TraceRunQuery {
  assetId?: number;
  fieldName?: string;
  keyword?: string;
  pageNo: number;
  pageSize: number;
  projectId?: number;
  runType?: string;
  shellId?: number;
  startedFrom?: string;
  startedTo?: string;
  status?: string;
}

export interface TraceAsset {
  assetKey?: string;
  assetName?: string;
  assetType?: string;
  datasourceName?: string;
  id?: number;
  location?: string;
  schemaName?: string;
  tableName?: string;
}

export interface TraceRunRelation {
  confidence?: string;
  evidence?: string;
  id: number;
  lineageRelationId?: number;
  relationType?: string;
  sourceAsset?: TraceAsset;
  sourceAssetId?: number;
  stepName?: string;
  stepType?: string;
  targetAsset?: TraceAsset;
  targetAssetId?: number;
}

export interface TraceRunMetric {
  durationMs?: number;
  errors?: number;
  id: number;
  linesInput?: number;
  linesOutput?: number;
  linesRead?: number;
  linesRejected?: number;
  linesUpdated?: number;
  linesWritten?: number;
  speed?: string;
  stepCopy?: string;
  stepName?: string;
}

export interface TraceRunFieldMapping {
  confidence?: string;
  evidence?: string;
  expression?: string;
  id: number;
  lineageFieldMappingId?: number;
  lineageRunRelationId?: number;
  mappingType?: string;
  mappingTypeLabel?: string;
  projectId?: number;
  shellId?: number;
  sourceAsset?: TraceAsset;
  sourceAssetId?: number;
  sourceField?: string;
  stepName?: string;
  stepType?: string;
  targetAsset?: TraceAsset;
  targetAssetId?: number;
  targetField?: string;
}

export interface TraceRun {
  durationMs?: number;
  etlRunId?: number;
  finishedAt?: string;
  id: number;
  instanceId?: string;
  message?: string;
  metricCount?: number;
  projectId?: number;
  relationCount?: number;
  rootShellId?: number;
  runType?: string;
  shellId?: number;
  shellName?: string;
  shellPublishId?: number;
  sourceAssets?: TraceAsset[];
  startedAt?: string;
  status?: string;
  targetAssets?: TraceAsset[];
  totalErrors?: number;
  totalLinesInput?: number;
  totalLinesOutput?: number;
  totalLinesRead?: number;
  totalLinesRejected?: number;
  totalLinesUpdated?: number;
  totalLinesWritten?: number;
}

export interface TraceRunDetail {
  metrics: TraceRunMetric[];
  relations: TraceRunRelation[];
  run?: TraceRun;
}

export interface TraceAssetTrace {
  assetId?: number;
  downstreamAssets: TraceAsset[];
  runs: PageResult<TraceRun>;
  upstreamAssets: TraceAsset[];
}

export function pageTraceRunsApi(data: TraceRunQuery) {
  return requestClient.post<PageResult<TraceRun>>('/trace/runs', data);
}

export function fetchTraceRunDetailApi(runId: number) {
  return requestClient.get<TraceRunDetail>(`/trace/run/${runId}`);
}

export function fetchTraceRunFieldsApi(runId: number) {
  return requestClient.get<TraceRunFieldMapping[]>(
    `/trace/run/${runId}/fields`,
  );
}

export function fetchAssetTraceApi(
  assetId: number,
  params: { depth?: number; pageNo?: number; pageSize?: number } = {},
) {
  return requestClient.get<TraceAssetTrace>(`/trace/asset/${assetId}`, {
    params,
  });
}

export function pageAssetTraceRunsApi(assetId: number, data: TraceRunQuery) {
  return requestClient.post<PageResult<TraceRun>>(
    `/trace/asset/${assetId}/runs`,
    data,
  );
}
