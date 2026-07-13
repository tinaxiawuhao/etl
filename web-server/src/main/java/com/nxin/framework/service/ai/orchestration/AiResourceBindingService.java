package com.nxin.framework.service.ai.orchestration;

import com.nxin.framework.service.ai.capability.AiToolContext;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class AiResourceBindingService {

    public AiResourceBinding bind(AiTaskIntent intent, AiToolContext context) {
        Map<String, Object> resources = new LinkedHashMap<>();
        List<String> missing = new ArrayList<>();
        List<String> ambiguities = new ArrayList<>();
        if (context != null) {
            resources.put("semanticState", context.semanticState());
            resources.put("nodeContext", context.nodeContext());
            if (context.session() != null) {
                resources.put("session", Map.of(
                        "componentType", text(context.session().getComponentType()),
                        "componentName", text(context.session().getComponentName()),
                        "scope", text(context.session().getConversationScope())
                ));
            }
            bindGenericResources(resources, context.semanticState());
            bindSemanticRuntimeFacts(resources, context.semanticState());
            bindGenericResources(resources, context.nodeContext());
            if (context.request() != null && context.request().getClarificationAnswer() != null) {
                Map<String, Object> answerMetadata = context.request().getClarificationAnswer().getMetadata() == null
                        ? Map.of()
                        : context.request().getClarificationAnswer().getMetadata();
                resources.put("clarificationAnswer", Map.of(
                        "selectedValue", text(context.request().getClarificationAnswer().getSelectedValue()),
                        "selectedLabel", text(context.request().getClarificationAnswer().getSelectedLabel()),
                        "memoryType", text(context.request().getClarificationAnswer().getMemoryType()),
                        "metadata", answerMetadata
                ));
                bindGenericResources(resources, answerMetadata);
                bindSemanticRuntimeFacts(resources, Map.of("confirmed", Map.of("runtimeFacts", answerMetadata)));
            }
        }
        if (intent != null) {
            resources.put("target", intent.target());
            resources.put("constraints", intent.constraints());
            bindGenericResources(resources, intent.target());
            bindGenericResources(resources, intent.constraints());
            collectMissingRequiredResources(intent, resources, missing);
        }
        return new AiResourceBinding(intent, resources, missing, ambiguities, reason(missing, ambiguities));
    }

    private void collectMissingRequiredResources(AiTaskIntent intent,
                                                 Map<String, Object> resources,
                                                 List<String> missing) {
        if (allowsDeferredNodeResources(intent)) {
            return;
        }
        for (String required : requiredResources(intent)) {
            String name = required.trim();
            if (!name.isBlank() && !hasBoundResource(resources, name)) {
                missing.add(name);
            }
        }
    }

    private boolean allowsDeferredNodeResources(AiTaskIntent intent) {
        String artifact = text(intent.expectedArtifact()).trim().toLowerCase();
        String taskKind = text(intent.taskKind()).trim().toLowerCase();
        String domain = text(intent.capabilityDomain()).trim().toLowerCase();
        return "canvas_xml".equals(artifact)
                || "flow_plan".equals(artifact)
                || "canvas_patch".equals(artifact)
                || "flow_edit_intent".equals(artifact)
                || "plan_flow".equals(taskKind)
                || "modify_canvas".equals(taskKind)
                || "flow".equals(domain);
    }

    private List<String> requiredResources(AiTaskIntent intent) {
        Object raw = firstNonNull(
                intent.constraints().get("requiredResources"),
                intent.constraints().get("required_resources"),
                intent.target().get("requiredResources"),
                intent.target().get("required_resources")
        );
        if (!(raw instanceof Iterable<?> values)) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        for (Object value : values) {
            String text = text(value).trim();
            if (!text.isBlank()) {
                result.add(text);
            }
        }
        return result;
    }

    private void bindGenericResources(Map<String, Object> resources, Map<String, Object> source) {
        if (source == null || source.isEmpty()) {
            return;
        }
        for (Map.Entry<String, Object> entry : source.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();
            if (key == null || key.isBlank() || isRequirementDeclaration(key) || value == null) {
                continue;
            }
            if (value instanceof Map<?, ?>) {
                continue;
            }
            if (value instanceof Iterable<?> values && !values.iterator().hasNext()) {
                continue;
            }
            if (!(value instanceof Iterable<?>) && text(value).isBlank()) {
                continue;
            }
            resources.putIfAbsent(key, value);
        }
    }

    @SuppressWarnings("unchecked")
    private void bindSemanticRuntimeFacts(Map<String, Object> resources, Map<String, Object> semanticState) {
        if (semanticState == null || semanticState.isEmpty()) {
            return;
        }
        for (String sectionName : List.of("confirmed", "candidates")) {
            Object rawSection = semanticState.get(sectionName);
            if (!(rawSection instanceof Map<?, ?> section)) {
                continue;
            }
            Object rawFacts = section.get("runtimeFacts");
            if (rawFacts instanceof Map<?, ?> facts) {
                bindGenericResources(resources, (Map<String, Object>) facts);
            }
            Object rawFormValues = section.get("formValues");
            if (rawFormValues instanceof Map<?, ?> formValues) {
                for (Object value : formValues.values()) {
                    if (value instanceof Map<?, ?> form) {
                        bindGenericResources(resources, (Map<String, Object>) form);
                    }
                }
            }
        }
    }

    private boolean hasBoundResource(Map<String, Object> resources, String required) {
        String requiredKey = required == null ? "" : required.trim();
        if (requiredKey.isBlank()) {
            return true;
        }
        for (Map.Entry<String, Object> entry : resources.entrySet()) {
            if (isBoundValue(entry.getValue()) && requiredKey.equals(entry.getKey())) {
                return true;
            }
        }
        return false;
    }

    private boolean isBoundValue(Object value) {
        if (value == null) {
            return false;
        }
        if (value instanceof Iterable<?> values) {
            return values.iterator().hasNext();
        }
        if (value instanceof Map<?, ?> values) {
            return !values.isEmpty();
        }
        return !text(value).isBlank();
    }

    private boolean isRequirementDeclaration(String key) {
        return "requiredResources".equals(key)
                || "required_resources".equals(key)
                || "resourceRequirements".equals(key)
                || "resource_requirements".equals(key)
                || "requiredResourceKeys".equals(key)
                || "required_resource_keys".equals(key);
    }

    private Object firstNonNull(Object... values) {
        for (Object value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private String reason(List<String> missing, List<String> ambiguities) {
        if (!missing.isEmpty()) {
            return "资源绑定缺少必要配置事实：" + String.join("、", missing) + "；请先确认对应的节点运行期配置。";
        }
        if (!ambiguities.isEmpty()) {
            return "资源绑定存在歧义：" + String.join("、", ambiguities);
        }
        return "已绑定当前上下文资源。";
    }

    private String text(Object value) {
        return value == null ? "" : String.valueOf(value);
    }
}
