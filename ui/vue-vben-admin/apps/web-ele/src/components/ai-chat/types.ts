export type AiMessageStatus =
  | 'applied'
  | 'completed'
  | 'failed'
  | 'interrupted'
  | 'streaming';

export interface AiSession {
  currentRound: number;
  componentKey?: string;
  componentName?: string;
  componentType?: string;
  conversationScope?: 'node' | 'shell' | string;
  id: number;
  lastActiveTime?: string;
  orchestrationContext?: string;
  orchestrationStage?: AiEtlStage;
  projectId: number;
  shellCategory: 'job' | 'transform';
  shellId: number;
  title: string;
}

export interface AiMessage {
  canvasPatch?: CanvasPatchCommand;
  commandPayload?: string;
  commandType?: string;
  clarification?: ClarificationPayload;
  componentConfigRequirements?: ComponentConfigRequirementsPayload;
  content: string;
  createShellRequest?: CreateShellRequestPayload;
  createTime?: string;
  errorMessage?: string;
  extractedXml?: string;
  id: number;
  interaction?: AiMessageInteraction;
  requestId: string;
  role: 'assistant' | 'system' | 'user';
  roundNo: number;
  sessionId: number;
  status: AiMessageStatus;
  flowPlan?: FlowPlanPayload;
  flowConfiguration?: FlowConfigurationPayload;
  flowRepairResult?: FlowRepairResultPayload;
  formSuggestion?: FormSuggestionPayload;
  metadataFieldSelection?: MetadataFieldSelectionPayload;
  metadataTableSelection?: MetadataTableSelectionPayload;
  validationSummary?: ValidationSummaryPayload;
}

export interface AiMessageInteraction {
  applicable: boolean;
  applyMode?: string;
  readOnly: boolean;
}

export interface AiInteractionPayload {
  applicable?: boolean;
  applyMode?: string;
  readOnly?: boolean;
}

export interface AiHistoryItem {
  accessStatus: 'available' | 'deleted' | 'no_permission';
  lastActiveTime?: string;
  projectId: number;
  projectName?: string;
  sessionId: number;
  shellCategory: 'job' | 'transform';
  shellId: number;
  shellName: string;
}

export interface CanvasXmlCommand {
  [key: string]: unknown;
  applicable?: boolean;
  applyMode?: string;
  baseShellVersion?: number;
  configTasks?: FlowPlanConfigTaskPayload[];
  flowRepairPlan?: FlowRepairPlanPayload;
  flowValidationReport?: FlowValidationReportPayload;
  messageId: number;
  nodeFormPatches?: NodeFormPatchBundlePayload[];
  readOnly?: boolean;
  sessionId: number;
  shellId: number;
  xml: string;
}

export interface CanvasPatchOperation {
  afterNodeId?: string;
  componentType: string;
  form?: Record<string, unknown>;
  nodeId?: string;
  op: 'append_array_item' | 'append_node_after' | 'replace_array' | 'update_form' | string;
  path?: string;
  title?: string;
  value?: unknown;
}

export interface CanvasPatchCommand {
  [key: string]: unknown;
  applicable?: boolean;
  applyMode?: string;
  messageId: number;
  patches: CanvasPatchOperation[];
  readOnly?: boolean;
  reason?: string;
  sessionId: number;
  shellId: number;
}

export type TransparencyLevel = 'detailed' | 'standard' | 'summary';

export type AiEtlStage =
  | 'ASK_FLOW_CLARIFICATION'
  | 'CONFIRM_FIELDS'
  | 'CONFIRM_TABLES'
  | 'DONE'
  | 'FAILED'
  | 'GENERATE_CANVAS'
  | 'MATCH_FIELDS'
  | 'MATCH_TABLES'
  | 'PLAN_FLOW'
  | 'REFINE_CANVAS'
  | 'RETRIEVE_EXAMPLES'
  | 'VALIDATE_OUTPUT';

export interface AiOrchestrationProgress {
  context?: Record<string, unknown>;
  sessionId: number;
  shellId: number;
  stage: AiEtlStage;
}

export interface FlowPlanComponent {
  componentName?: string;
  componentType: string;
  id?: string;
  name?: string;
  purpose?: string;
  suggested_form?: Record<string, unknown>;
}

export interface FlowPlanStep {
  components?: FlowPlanComponent[];
  id?: string;
  parallelGroup?: string;
  reason?: string;
  status?: 'confirmed' | 'inferred' | 'needs_clarification' | string;
  title: string;
}

export interface FlowPlanEdge {
  from: string;
  label?: string;
  to: string;
}

export interface FlowPlanWarning {
  nodeId?: string;
  nodeType?: string;
  nodeName?: string;
  code?: string;
  message?: string;
}

export interface FlowPlanPayload {
  components?: FlowPlanComponent[];
  confidence?: number;
  edges?: FlowPlanEdge[];
  reason?: string;
  shellCategory?: 'job' | 'transform' | string;
  steps?: FlowPlanStep[];
  uncertainties?: unknown[];
  warnings?: FlowPlanWarning[];
  [key: string]: unknown;
}

export interface CreateShellRequestPayload {
  category: '1' | '2' | string;
  datasourceId?: number;
  name: string;
  projectId?: number;
  reason?: string;
  shellCategory?: 'job' | 'transform' | string;
  userMessage?: string;
}

export interface ValidationSummaryPayload {
  componentCount?: number;
  componentTypes?: string[];
  sessionId?: number;
  shellCategory?: string;
  shellId?: number;
  status?: 'passed' | 'warning' | string;
  warnings?: string[];
}

export interface FlowValidationIssuePayload {
  code?: string;
  componentType?: string;
  details?: Record<string, unknown>;
  message?: string;
  nodeId?: string;
  severity?: string;
}

export interface FlowValidationReportPayload {
  configuredCount?: number;
  issues?: FlowValidationIssuePayload[];
  success?: boolean;
  taskCount?: number;
}

export interface FlowRepairActionPayload {
  actionType: string;
  componentType?: string;
  nodeId?: string;
  payload?: Record<string, unknown>;
  reason?: string;
}

export interface FlowRepairPlanPayload {
  actions?: FlowRepairActionPayload[];
  blocked?: boolean;
  summary?: string;
}

export interface RequiredMissingPropertyPayload {
  displayName?: string;
  fieldName?: string;
  formJsonPath?: string;
}

export interface FlowRepairExecutionResultPayload {
  actionType?: string;
  nodeId?: string;
  nodeResult?: Record<string, unknown>;
  reason?: string;
  statePatch?: Record<string, unknown>;
  status?: string;
}

export interface FlowPlanConfigTaskPayload {
  bindingState?: Record<string, unknown>;
  componentType?: string;
  confirmedNodeFormPatch?: ConfirmedNodeFormPatchPayload;
  downstreamNodeIds?: string[];
  lineageState?: Record<string, unknown>;
  metadataState?: Record<string, unknown>;
  nodeId: string;
  nodeName?: string;
  purpose?: string;
  stepId?: string;
  stepTitle?: string;
  upstreamNodeIds?: string[];
}

export interface ConfirmedNodeFormPatchPayload {
  suggestions?: NodeFormPatchSuggestionItem[];
  [key: string]: unknown;
}

export interface NodeFormPatchSuggestionItem {
  confidence?: number;
  explanation?: string;
  targetPath: string;
  title: string;
  value: unknown;
  [key: string]: unknown;
}

export interface NodeFormPatchBundlePayload {
  actionType?: string;
  componentType?: string;
  explanation?: string;
  metadata?: Record<string, unknown>;
  nodeId: string;
  requiresConfirmation?: boolean;
  suggestions?: NodeFormPatchSuggestionItem[];
  toolName?: string;
}

export interface FlowRepairResultPayload {
  executionResults?: FlowRepairExecutionResultPayload[];
  finalReport?: FlowValidationReportPayload;
  nodeFormPatches?: NodeFormPatchBundlePayload[];
  plan?: FlowRepairPlanPayload;
  postExecutionResults?: FlowRepairExecutionResultPayload[];
  postRepairPlan?: FlowRepairPlanPayload;
  postRepairReport?: FlowValidationReportPayload;
  semanticState?: Record<string, unknown>;
  updatedTasks?: FlowPlanConfigTaskPayload[];
}

export interface FlowConfigurationPayload {
  configTasks?: FlowPlanConfigTaskPayload[];
  flowRepairPlan?: FlowRepairPlanPayload;
  flowValidationReport?: FlowValidationReportPayload;
  nodeFormPatches?: NodeFormPatchBundlePayload[];
}

export interface ComponentConfigRequirement {
  componentInstanceId?: string;
  componentKey?: string;
  componentName?: string;
  componentType?: string;
  description?: string;
  displayName?: string;
  fieldName: string;
  fieldType?: string;
  formJsonPath?: string;
  formValueExample?: string;
  mode: 'model_relation' | 'popup' | string;
  options?: unknown;
  optionsSource?: string;
  refType?: string;
}

export interface ComponentConfigRequirementsPayload {
  componentTypes?: string[];
  components?: FlowPlanComponent[];
  flowRelationRequirements?: ComponentConfigRequirement[];
  popupRequirements?: ComponentConfigRequirement[];
  reason?: string;
  [key: string]: unknown;
}

export interface MetadataFieldOption {
  fieldComment?: string;
  fieldMetadataId?: number;
  fieldName: string;
  fieldType?: string;
  foreignKey?: boolean;
  primaryKey?: boolean;
}

export interface MetadataTableOption {
  datasourceId?: number;
  datasourceName?: string;
  fields?: MetadataFieldOption[];
  schemaName?: string;
  tableComment?: string;
  tableMetadataId?: number;
  tableName: string;
  tableType?: string;
}

export interface MetadataTableSelectionPayload {
  datasourceId?: number;
  reason?: string;
  tabs?: Array<{
    label: string;
    tables: MetadataTableOption[];
  }>;
  [key: string]: unknown;
}

export interface MetadataFieldSelectionPayload {
  fieldGroups?: Array<{
    fields: MetadataFieldOption[];
    usage: string;
  }>;
  reason?: string;
  tableMetadataIds?: number[];
  [key: string]: unknown;
}

export interface ClarificationOption {
  description?: string;
  id?: number | string;
  label: string;
  metadata?: Record<string, unknown>;
  value?: unknown;
  [key: string]: unknown;
}

export interface ClarificationPayload {
  memoryType?: 'enum_mapping' | 'synonym' | 'table_association' | string;
  options: ClarificationOption[];
  question: string;
  questionId?: string;
  reason?: string;
  [key: string]: unknown;
}

export interface ClarificationAnswer {
  metadata?: Record<string, unknown>;
  memoryType?: string;
  question?: string;
  questionId?: string;
  selectedLabel?: string;
  selectedValue?: unknown;
}

export interface FormSuggestionItem {
  confidence?: number;
  explanation: string;
  targetPath: string;
  title: string;
  value: unknown;
}

export interface FormSuggestionPayload {
  applicable?: boolean;
  applyMode?: string;
  confidence: number;
  explanation: string;
  hasMetadata: boolean;
  readOnly?: boolean;
  requestId?: string;
  suggestions: FormSuggestionItem[];
}

export interface TextPayload extends AiInteractionPayload {
  content: string;
}

export interface FormSuggestionRequest {
  componentType: string;
  currentForm: Record<string, unknown>;
  datasourceId: number;
  flowPlanContext?: Record<string, unknown>;
  flowPlanReason?: string;
  flowStepPurpose?: string;
  nodeContext?: Record<string, unknown>;
  originalUserMessage?: string;
  requestId?: string;
  suggestedForm?: null | Record<string, unknown>;
}

export interface FormSuggestionResult {
  confidence?: number;
  explanation?: string;
  hasMetadata?: boolean;
  suggestions?: FormSuggestionItem[];
}

export interface AiChatRequest {
  canvasSnapshot?: string;
  clarificationAnswer?: ClarificationAnswer;
  datasourceId?: number;
  message: string;
  orchestrationContext?: Record<string, unknown>;
  orchestrationStage?: AiEtlStage;
  projectId?: number;
  repairActions?: FlowRepairActionPayload[];
  repairPlan?: FlowRepairPlanPayload;
  requestId: string;
  sessionId?: number;
  shellId?: number;
  shellVersion?: number;
  systemAction?: boolean;
  transparencyLevel?: TransparencyLevel;
}

export interface AiNodeChatContext {
  componentType?: string;
  flowPlanContext?: Record<string, unknown>;
  flowPlanReason?: string;
  flowStepPurpose?: string;
  form?: Record<string, unknown>;
  lineageState?: Record<string, unknown>;
  /** 节点实例 ID，仅用于 API 调用（创建会话），不进入 AI prompt */
  nodeId?: string;
  originalUserMessage?: string;
  requiredMissingProperties?: RequiredMissingPropertyPayload[];
  suggestedForm?: null | Record<string, unknown>;
  title?: string;
}

export interface AiGlobalPlanningContext {
  flowPlan?: FlowPlanPayload;
  originalUserMessage?: string;
}

export type AiSseEvent =
  | { payload: ClarificationPayload; type: 'ask_clarification' }
  | { payload: CanvasPatchCommand; type: 'canvas_patch' }
  | { payload: CanvasXmlCommand; type: 'canvas_xml' }
  | {
      payload: ComponentConfigRequirementsPayload;
      type: 'component_config_requirements';
    }
  | { payload: CreateShellRequestPayload; type: 'create_shell_request' }
  | { payload: Record<string, never>; type: 'done' }
  | { payload: { message: string }; type: 'error' }
  | { payload: FlowRepairResultPayload; type: 'flow_repair_result' }
  | { payload: FlowPlanPayload; type: 'flow_plan' }
  | { payload: MetadataFieldSelectionPayload; type: 'select_metadata_fields' }
  | { payload: MetadataTableSelectionPayload; type: 'select_metadata_tables' }
  | { payload: AiOrchestrationProgress; type: 'stage_progress' }
  | { payload: ValidationSummaryPayload; type: 'validation_summary' }
  | { payload: FormSuggestionPayload; type: 'node_form_suggestion' }
  | { payload: TextPayload; type: 'text' };
