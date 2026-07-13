import { requestClient } from '#/api/request';

export interface PageResult<T> {
  items: T[];
  total: number;
}

export interface LineageAsset {
  assetKey?: string;
  assetName?: string;
  assetType?: string;
  datasourceName?: string;
  id: number;
  location?: string;
}

export interface LineageRelation {
  confidence?: string;
  id?: number;
  relationType?: string;
  rootShellId?: number;
  shellId?: number;
  sourceAssetId?: number;
  sourceAssetName?: string;
  stepName?: string;
  stepType?: string;
  targetAssetId?: number;
  targetAssetName?: string;
}

export interface LineageGraphNode {
  id: string;
  name: string;
  type?: string;
}

export interface LineageGraphEdge {
  label?: string;
  source: string;
  target: string;
}

export interface LineageGraph {
  edges: LineageGraphEdge[];
  nodes: LineageGraphNode[];
  relations: LineageRelation[];
}

export interface LineageAnalysisLog {
  columnMappingCount?: number;
  finishedAt?: string;
  id: number;
  message?: string;
  projectId?: number;
  relationCount?: number;
  shellId?: number;
  startedAt?: string;
  status?: string;
}

export function pageLineageAssetsApi(params: {
  assetType?: string;
  keyword?: string;
  pageNo: number;
  pageSize: number;
  projectId: number;
}) {
  return requestClient.get<PageResult<LineageAsset>>('/lineage/assets', {
    params,
  });
}

export function fetchShellLineageGraphApi(shellId: number) {
  return requestClient.get<LineageGraph>(`/lineage/shell/${shellId}`);
}

export function fetchAssetUpstreamGraphApi(assetId: number, depth = 3) {
  return requestClient.get<LineageGraph>(`/lineage/asset/${assetId}/upstream`, {
    params: { depth },
  });
}

export function fetchAssetDownstreamGraphApi(assetId: number, depth = 3) {
  return requestClient.get<LineageGraph>(
    `/lineage/asset/${assetId}/downstream`,
    { params: { depth } },
  );
}

export function rebuildShellLineageApi(shellId: number) {
  return requestClient.post(`/lineage/rebuild/shell/${shellId}`);
}

export function rebuildProjectLineageApi(projectId: number) {
  return requestClient.post<number>(`/lineage/rebuild/project/${projectId}`);
}

export function pageLineageLogsApi(params: {
  pageNo: number;
  pageSize: number;
  projectId: number;
  shellId?: number;
}) {
  return requestClient.get<PageResult<LineageAnalysisLog>>('/lineage/logs', {
    params,
  });
}
