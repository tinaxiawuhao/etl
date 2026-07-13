package com.nxin.framework.service.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nxin.framework.dto.ai.AiChatDtos;
import com.nxin.framework.entity.ai.AiChatSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class CanvasPatchGenerationService {
    @Autowired
    private AiComponentCatalogService componentCatalogService;
    @Autowired
    private ComponentFormSchemaService componentFormSchemaService;
    @Autowired
    private PromptTemplateService promptTemplateService;
    @Autowired
    private AiModelClient modelClient;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private CanvasSnapshotService canvasSnapshotService;

    public AiAssistantService.AiResponse generatePatch(AiChatSession session, AiChatDtos.Chat request) {
        return generatePatch(session, request, Map.of());
    }

    public AiAssistantService.AiResponse generatePatch(AiChatSession session,
                                                       AiChatDtos.Chat request,
                                                       Map<String, Object> resolvedIntentArguments) {
        Map<String, Object> canvasGraph = canvasSnapshotService.toGraph(request.getCanvasSnapshot());
        String prompt = buildPrompt(session, request, resolvedIntentArguments, canvasGraph);
        String promptVersions = promptTemplateService.getVersionSnapshot();
        String modelResponse = modelClient.complete(prompt, request.getMessage());
        return parsePatchResponse(modelResponse, promptVersions, resolvedIntentArguments, canvasGraph);
    }

    private String buildPrompt(AiChatSession session,
                               AiChatDtos.Chat request,
                               Map<String, Object> resolvedIntentArguments,
                               Map<String, Object> canvasGraph) {
        Map<String, Object> context = new LinkedHashMap<>();
        context.put("shellCategory", session.getShellCategory());
        context.put("canvasGraph", canvasGraph);
        context.put("orchestrationContext", request.getOrchestrationContext());
        context.put("componentCatalog", componentCatalogService.listLightweightComponents());
        Set<String> componentTypes = extractComponentTypes(canvasGraph);
        context.put("formSchemas", componentFormSchemaService.listSchemasByComponentTypes(componentTypes));
        context.put("resolvedIntentArguments", resolvedIntentArguments == null ? Map.of() : resolvedIntentArguments);
        try {
            return """
                    你是 AI ETL 节点级补丁生成器。请基于当前 canvasGraph 和用户需求。
                    """ + PromptFragments.JSON_ONLY + """
                    如果不能唯一确定要修改哪个节点、在哪个节点后追加、或无法确定结构性 patch 操作，必须返回 ask_clarification。
                    如果 resolvedIntentArguments 非空，说明 intent.resolve 已经完成语义解析；必须优先遵守 resolvedIntentArguments 中的 operation、targetNodeId、afterNodeId、inheritFrom 等结构化约束，不要重新选择其它目标节点。
                    你拥有 canvasGraph 结构化画布索引：nodes[].id/title/componentType/form/incoming/outgoing 与 edges[]。
                    canvasGraph 已由后端清洗，绝不包含 mxGraph XML、style、颜色、图标、根节点、parent、vertex、edge 或绝对坐标。
                    定位节点时必须优先使用 canvasGraph.nodes，而不是凭流程顺序猜测。用户用【节点名】、引号或自然语言点名节点时，必须先匹配 nodes[].title，将自然语言里的节点名翻译成匹配节点的 nodes[].id。
                    mxGraph 的连线和补丁应用只能识别节点 id；补丁中的 nodeId/afterNodeId，以及表单里指向其它画布节点的路由或引用字段，必须使用匹配到的 nodes[].id，不要使用 title 或 form.name 作为画布连接标识。

                    返回 canvas_patch 的格式：
                    {
                      "type": "canvas_patch",
                      "reason": "为什么这样改",
                      "patches": [
                        {
                          "op": "update_form",
                          "nodeId": "mxCell id",
                          "componentType": "来自 componentCatalog 的组件类型",
                          "path": "来自 formSchemas.propertyPaths.formJsonPath 的字段路径",
                          "value": "基于用户意图和已确认事实得到的字段值"
                        },
                        {
                          "op": "append_node_after",
                          "afterNodeId": "mxCell id",
                          "nodeId": "ai_new_1",
                          "componentType": "来自 componentCatalog 的组件类型",
                          "title": "新增节点名称",
                          "form": {"name":"新增节点名称"}
                        },
                        {
                          "op": "append_array_item",
                          "nodeId": "mxCell id",
                          "componentType": "来自 componentCatalog 的组件类型",
                          "path": "来自 formSchemas.propertyPaths.formJsonPath 的数组字段路径",
                          "value": {"示例键":"基于该数组字段 schema 的条目值"}
                        }
                      ]
                    }

                    """ + PromptFragments.ASK_CLARIFICATION + """

                    标准 canvas_patch op：update_form（更新表单）、append_node_after（后追加节点）、add_node（独立新节点）、append_array_item/replace_array（数组字段）、replace_node（替换节点）、delete_node（删除节点）、insert_node_between（中间插入）、add_edge/remove_edge/rewire_edge（连线操作）。
                    复杂编辑优先输出 Flow Edit IR 已解析出的低级 canvas_patch；不要把整张流程推翻重画。

                    规则：
                    1. update_form/append_array_item 的 path 必须来自 formSchemas.propertyPaths.formJsonPath，或指向 formSchema 中存在的位置。
                    2. append_node_after 的 form 只填写本轮明确知道的业务字段；缺省字段由后端按 formSchemas.propertyPaths.defaultValue 和 formSchema 自动补齐，不要为了完整性编造值。
                    3. 如果用户明确指出"在/这里/这个/该【某节点】加、改、调整"，所有相关补丁必须锚定到同一个匹配节点；不要把 afterNodeId 或 update_form.nodeId 改到下游、上游或流程末尾节点。
                    4. 如果要把新增节点作为已有节点的分支去向，必须同时返回两个补丁：append_node_after 新增节点，以及 update_form 修改原节点对应的路由字段指向新节点 id。
                    5. patches 不能为空；如果无法生成至少一个有效补丁，返回 ask_clarification，不要返回空 canvas_patch。

                    """ + PromptFragments.NO_FABRICATION + """

                    上下文：
                    """ + objectMapper.writeValueAsString(context);
        } catch (JsonProcessingException error) {
            throw new IllegalStateException("AI 节点补丁上下文序列化失败", error);
        }
    }

    private AiAssistantService.AiResponse parsePatchResponse(String response,
                                                             String promptVersions,
                                                             Map<String, Object> resolvedIntentArguments,
                                                             Map<String, Object> canvasGraph) {
        Map<String, Object> payload = parseJsonPayload(response);
        if (payload == null) {
            return new AiAssistantService.AiResponse(
                    response,
                    "ask_clarification",
                    Map.of("question", "我还不能确定要修改画布中的哪个节点，请说明节点名称或先选中目标节点。",
                            "reason", "模型没有返回合法的节点级 patch JSON",
                            "options", List.of()),
                    null,
                    promptVersions
            );
        }
        Object type = payload.remove("type");
        if ("ask_clarification".equals(type)) {
            return new AiAssistantService.AiResponse(
                    String.valueOf(payload.getOrDefault("question", "")),
                    "ask_clarification",
                    payload,
                    null,
                    promptVersions
            );
        }
        if (!"canvas_patch".equals(type) || !(payload.get("patches") instanceof List<?>)) {
            return new AiAssistantService.AiResponse(
                    response,
                    "ask_clarification",
                    Map.of("question", "我还不能确定具体补丁，请补充要修改或追加的节点。",
                            "reason", "模型返回的 patch 类型不正确",
                            "options", List.of()),
                    null,
                    promptVersions
            );
        }
        if (((List<?>) payload.get("patches")).isEmpty()) {
            return new AiAssistantService.AiResponse(
                    String.valueOf(payload.getOrDefault("reason", "")),
                    "ask_clarification",
                    Map.of("question", "我还不能确定具体补丁，请补充要修改或追加的节点。",
                            "reason", "模型返回的节点补丁为空",
                            "options", List.of()),
                    null,
                    promptVersions
            );
        }
        normalizePatchNodeReferences(payload, resolvedIntentArguments, canvasGraph);
        return new AiAssistantService.AiResponse(
                String.valueOf(payload.getOrDefault("reason", "")),
                "canvas_patch",
                payload,
                null,
                promptVersions
        );
    }

    private Map<String, Object> parseJsonPayload(String response) {
        if (response == null || response.isBlank()) {
            return null;
        }
        String candidate = response.trim();
        int codeStart = candidate.indexOf("```");
        if (codeStart >= 0) {
            int contentStart = candidate.indexOf('\n', codeStart);
            int codeEnd = candidate.lastIndexOf("```");
            if (contentStart >= 0 && codeEnd > contentStart) {
                candidate = candidate.substring(contentStart + 1, codeEnd).trim();
            }
        }
        int start = candidate.indexOf('{');
        int end = candidate.lastIndexOf('}');
        if (start >= 0 && end > start) {
            candidate = candidate.substring(start, end + 1);
        }
        try {
            return objectMapper.readValue(candidate, new TypeReference<LinkedHashMap<String, Object>>() {
            });
        } catch (Exception ignored) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private void normalizePatchNodeReferences(Map<String, Object> payload,
                                              Map<String, Object> resolvedIntentArguments,
                                              Map<String, Object> canvasGraph) {
        Object rawPatches = payload.get("patches");
        if (!(rawPatches instanceof List<?> patches)) {
            return;
        }
        Map<String, String> aliases = nodeReferenceAliases(resolvedIntentArguments, canvasGraph);
        if (aliases.isEmpty()) {
            return;
        }
        for (Object patch : patches) {
            if (!(patch instanceof Map<?, ?> rawMap)) {
                continue;
            }
            Map<String, Object> map = (Map<String, Object>) rawMap;
            rewriteReference(map, "nodeId", aliases);
            rewriteReference(map, "afterNodeId", aliases);
            rewriteReference(map, "sourceNodeId", aliases);
            rewriteReference(map, "targetNodeId", aliases);
        }
    }

    private void rewriteReference(Map<String, Object> patch, String key, Map<String, String> aliases) {
        Object rawValue = patch.get(key);
        if (rawValue == null) {
            return;
        }
        String mapped = aliases.get(String.valueOf(rawValue));
        if (mapped != null && !mapped.isBlank()) {
            patch.put(key, mapped);
        }
    }

    private Map<String, String> nodeReferenceAliases(Map<String, Object> resolvedIntentArguments,
                                                     Map<String, Object> canvasGraph) {
        String requestedTargetNodeId = stringValue(resolvedIntentArguments == null ? null : resolvedIntentArguments.get("targetNodeId"));
        if (requestedTargetNodeId.isBlank()) {
            return Map.of();
        }
        List<String> canvasNodeIds = canvasNodeIds(canvasGraph);
        if (canvasNodeIds.contains(requestedTargetNodeId) || canvasNodeIds.size() != 1) {
            return Map.of();
        }
        return Map.of(requestedTargetNodeId, canvasNodeIds.get(0));
    }

    private List<String> canvasNodeIds(Map<String, Object> canvasGraph) {
        Object rawNodes = canvasGraph == null ? null : canvasGraph.get("nodes");
        if (!(rawNodes instanceof Iterable<?> nodes)) {
            return List.of();
        }
        java.util.ArrayList<String> ids = new java.util.ArrayList<>();
        for (Object node : nodes) {
            if (node instanceof Map<?, ?> map) {
                String id = stringValue(map.get("id"));
                if (!id.isBlank()) {
                    ids.add(id);
                }
            }
        }
        return ids;
    }

    private String stringValue(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private Set<String> extractComponentTypes(Map<String, Object> canvasGraph) {
        Set<String> result = new LinkedHashSet<>();
        Object rawNodes = canvasGraph == null ? null : canvasGraph.get("nodes");
        if (rawNodes instanceof Iterable<?> nodes) {
            for (Object node : nodes) {
                if (node instanceof Map<?, ?> map) {
                    Object rawType = map.get("componentType");
                    String type = rawType == null ? "" : String.valueOf(rawType).trim();
                    if (!type.isBlank()) {
                        result.add(type);
                    }
                }
            }
        }
        return result;
    }

}
