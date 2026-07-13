import { requestClient } from '#/api/request';

export interface PageResult<T> {
  items: T[];
  total: number;
}

export interface QueryParams {
  pageNo?: number;
  pageSize?: number;
  payload?: string;
  projectId?: number | string;
}

export interface Project {
  description?: string;
  id?: number;
  manager?: string;
  name?: string;
  userId?: number;
}

export interface User {
  email?: string;
  gender?: string;
  id: number;
  mobile?: string;
  name?: string;
  rw?: string;
  wechat?: string;
}

export interface Resource {
  category?: string;
  code?: string;
  id?: number;
  level?: number | string;
  name?: string;
}

export interface Privilege {
  category?: string;
  description?: string;
  id: number;
  name?: string;
}

export interface UserPrivilegeGrant {
  privilegeId: number;
  userId: number;
}

export interface Application {
  creator?: string;
  createTime?: string;
  expireDate?: string;
  id: number;
  privilegeCategory?: string;
  privilegeId?: number;
  privilegeName?: string;
  reason?: string;
}

export interface ApplicationQueryParams {
  creator?: string;
  pageNo?: number;
  pageSize?: number;
  searchAudit?: boolean;
}

export interface AuditParams {
  applyIdList: number[];
  auditStatus: string;
}

export interface ResourceGrant {
  resourceCategory: string;
  resourceCode: string;
  resourceLevel: string;
  userPrivileges: Array<{ rw: string; userId: number }>;
}

export interface DictionaryItem {
  description?: string;
  id?: number;
  name?: string;
  value?: string;
}

export interface Dictionary {
  code?: string;
  description?: string;
  dictionaryItemList: DictionaryItem[];
  id?: number;
  name?: string;
}

export interface Datasource {
  category?: string;
  dataSpace?: string;
  driver?: string;
  generic?: boolean;
  host?: string;
  id?: number;
  indexSpace?: string;
  name?: string;
  parameter?: string;
  password?: string;
  poolInitial?: number | string;
  poolInitialSize?: number | string;
  poolMaxActive?: number | string;
  poolMaxIdle?: number | string;
  poolMaxSize?: number | string;
  poolMaxWait?: number | string;
  poolMinIdle?: number | string;
  port?: number | string;
  projectId?: number | string;
  schemaName?: string;
  url?: string;
  useCursor?: boolean;
  usePool?: boolean;
  username?: string;
}

export interface Ftp {
  category?: string;
  host?: string;
  id?: number;
  name?: string;
  password?: string;
  port?: number;
  privateKey?: string;
  privateKeyPassword?: string;
  projectId?: number | string;
  proxyCategory?: string;
  proxyHost?: string;
  proxyPassword?: string;
  proxyPort?: number;
  proxyUsername?: string;
  usePrivateKey?: boolean;
  username?: string;
}

export function deleteDatasourceApi(id: number) {
  return requestClient.delete(`/datasource/${id}`);
}

export function deleteApplyApi(id: number) {
  return requestClient.delete(`/apply/${id}`);
}

export function deleteDictionaryApi(id: number) {
  return requestClient.delete(`/dictionary/${id}`);
}

export function deleteFtpApi(id: number) {
  return requestClient.delete(`/ftp/${id}`);
}

export function deleteProjectApi(id: number) {
  return requestClient.delete(`/project/${id}`);
}

export function deleteProjectMemberApi(
  resourceCode: number | string,
  userId: number,
  privilegeCategory: string,
) {
  return requestClient.delete(
    `/grant/PROJECT/2/${resourceCode}/${userId}/${privilegeCategory}`,
  );
}

export function deletePrivilegeGrantApi(
  privilegeId: number,
  userId: number,
) {
  return requestClient.delete(`/grant/${privilegeId}/${userId}`);
}

export function deleteUserApi(id: number) {
  return requestClient.delete(`/user/${id}`);
}

export function deleteUserGrantApi(
  category: string,
  level: number | string,
  code: string,
  userId: number,
) {
  return requestClient.delete(`/grant/${category}/${level}/${code}/${userId}`);
}

export function fetchDatasourceApi(id: number) {
  return requestClient.get<Datasource>(`/datasource/${id}`);
}

export function fetchDictionaryApi(id: number) {
  return requestClient.get<Dictionary>(`/dictionary/${id}`);
}

export function fetchDictionaryItemsApi(code: string) {
  return requestClient.get<DictionaryItem[]>(`/dictionaryItems/${code}`);
}

export function fetchFtpApi(id: number) {
  return requestClient.get<Ftp>(`/ftp/${id}`);
}

export function fetchGrantUsersApi(privilegeId: number) {
  return requestClient.get<User[]>(`/grant/${privilegeId}`);
}

export function fetchProjectApi(id: number) {
  return requestClient.get<Project>(`/project/${id}`);
}

export function fetchProjectMembersApi(id: number | string) {
  return requestClient.get<User[]>(`/grant/PROJECT/2/${id}`);
}

export function fetchPrivilegesByResourceApi(resourceId: number) {
  return requestClient.get<Privilege[]>(`/privileges/resource/${resourceId}`);
}

export function fetchUserApi(id: number) {
  return requestClient.get<User>(`/user/${id}`);
}

export function fetchUserResourcesApi(userId: number) {
  return requestClient.get<Resource[]>(`/resources/${userId}`);
}

export function grantProjectMembersApi(data: ResourceGrant[]) {
  return requestClient.post('/grantByResource', data);
}

export function grantPrivilegesApi(data: UserPrivilegeGrant[]) {
  return requestClient.post('/grant', data);
}

export function auditApplicationsApi(data: AuditParams) {
  return requestClient.post('/audit', data);
}

export function pageDatasourcesApi(data: QueryParams) {
  return requestClient.post<PageResult<Datasource>>('/datasourcePage', data);
}

export function pageDictionariesApi(data: QueryParams) {
  return requestClient.post<PageResult<Dictionary>>('/dictionaries', data);
}

export function pageFtpsApi(data: QueryParams) {
  return requestClient.post<PageResult<Ftp>>('/ftpPage', data);
}

export function pagePrivilegesApi(data: QueryParams) {
  return requestClient.post<PageResult<Privilege>>('/privileges', data);
}

export function pageUsersApi(data: QueryParams) {
  return requestClient.post<PageResult<User>>('/users', data);
}

export function pageApplicationsApi(data: ApplicationQueryParams) {
  return requestClient.post<PageResult<Application>>('/applyPage', data);
}

export function quitProjectApi(id: number) {
  return requestClient.post(`/project/quit/${id}`);
}

export function saveDatasourceApi(data: Datasource) {
  return requestClient.post('/datasource', data);
}

export function saveDictionaryApi(data: Dictionary) {
  return requestClient.post<Dictionary>('/dictionary', data);
}

export function saveFtpApi(data: Ftp) {
  return requestClient.post('/ftp', data);
}

export function saveProjectApi(data: Project) {
  return requestClient.post<Project>('/project', data);
}

export function saveUserApi(data: User) {
  return requestClient.post('/user', data);
}

export function submitApplicationApi(data: {
  expireDate: string;
  privilegeId: number;
  reason: string;
}) {
  return requestClient.post('/apply', data);
}

export function searchProjectsApi(payload = '') {
  return requestClient.post<Project[]>('/projects', { payload });
}

export function searchResourcesApi(payload = '') {
  return requestClient.post<Resource[]>('/resources', { payload });
}

export function testDatasourceApi(data: Datasource) {
  return requestClient.post<boolean>('/datasource/test', data);
}

export function extractDatasourceMetadataApi(id: number) {
  return requestClient.post<{
    accepted: boolean;
    datasourceId: number;
    datasourceName?: string;
    requestId?: string;
    running: boolean;
  }>(`/datasource/${id}/metadata/extract`);
}

// ── Metadata Management ──────────────────────────────────────

export interface TableMetadata {
  catalogName?: string;
  createTime?: string;
  creator?: string;
  datasourceId?: number;
  datasourceName?: string;
  id?: number;
  modifyTime?: string;
  modifier?: string;
  schemaName?: string;
  status?: string;
  tableComment?: string;
  tableName?: string;
  tableType?: string;
  version?: number;
}

export interface FieldMetadata {
  columnSize?: number;
  createTime?: string;
  creator?: string;
  dataType?: number;
  decimalDigits?: number;
  fieldComment?: string;
  fieldName?: string;
  fieldType?: string;
  foreignFieldName?: string;
  foreignTableName?: string;
  id?: number;
  indexName?: string;
  indexType?: string;
  nullable?: boolean;
  ordinalPosition?: number;
  primaryKey?: boolean;
  foreignKey?: boolean;
  status?: string;
  tableMetadataId?: number;
  uniqueIndex?: boolean;
  version?: number;
}

export interface MetadataPageParams {
  datasourceId?: number;
  pageNo?: number;
  pageSize?: number;
  payload?: string;
}

export function pageTableMetadataApi(data: MetadataPageParams) {
  return requestClient.post<PageResult<TableMetadata>>('/tableMetadataPage', data);
}

export function fetchTableMetadataApi(id: number) {
  return requestClient.get<TableMetadata>(`/tableMetadata/${id}`);
}

export function updateTableMetadataApi(data: TableMetadata) {
  return requestClient.post('/tableMetadata', data);
}

export function listFieldMetadataApi(tableMetadataId: number) {
  return requestClient.get<FieldMetadata[]>('/fieldMetadata/list', {
    params: { tableMetadataId },
  });
}

export function updateFieldMetadataApi(data: FieldMetadata) {
  return requestClient.post('/fieldMetadata', data);
}

export function testFtpApi(data: Ftp) {
  return requestClient.post<boolean>('/ftp/test', data);
}

export function transferProjectApi(projectId: number | string, userId: number) {
  return requestClient.post(`/project/${projectId}/owner/${userId}`);
}
