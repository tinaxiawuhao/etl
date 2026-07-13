package com.nxin.framework.service.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

@Service
public class AiPreflightClassifier {
    private static final Logger log = LoggerFactory.getLogger(AiPreflightClassifier.class);
    private static final int MAX_MESSAGE_CHARS = 180;
    private static final int MAX_SUMMARY_CHARS = 60;
    private static final int MAX_QUESTION_CHARS = 50;
    private static final String PURPOSE = "ai_preflight_classifier";
    private static final String SYSTEM_PROMPT = """
            你是AI请求闸门。输出JSON，不解释：
            {"decision":"act|confirm|clarify","question":"<=50字"}
            只判断是否有任务目标，不推断方案，不索要数据库/表/字段等业务参数。
            询问组件功能、配置项含义、字段用途、怎么使用，都是可回答问题，必须act。
            明确执行目标=act；高影响或范围未确认才confirm；完全没有目标才clarify。业务缺参交给工具处理。
            """;

    @Autowired(required = false)
    private AiModelClient modelClient;
    @Autowired
    private ObjectMapper objectMapper;

    public Decision classify(String message, boolean nodeScoped, Map<String, Object> context) {
        if (isBlank(message)) {
            return Decision.act("", "", "");
        }
        if (modelClient == null) {
            return heuristic(message, nodeScoped);
        }
        try {
            String response = modelClient.complete(SYSTEM_PROMPT, payload(message, nodeScoped, context), PURPOSE);
            JsonNode root = objectMapper.readTree(extractJson(response));
            return normalize(root, message, nodeScoped, context);
        } catch (RuntimeException | java.io.IOException error) {
            log.warn("AI Preflight classifier 失败，使用规则兜底 message={}", bound(message, 48), error);
            return heuristic(message, nodeScoped);
        }
    }

    private String payload(String message, boolean nodeScoped, Map<String, Object> context) throws java.io.IOException {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("scope", nodeScoped ? "node" : "global");
        payload.put("componentType", componentType(context));
        payload.put("hasConfirmedIntent", hasConfirmedIntent(context));
        payload.put("message", bound(message, MAX_MESSAGE_CHARS));
        return objectMapper.writeValueAsString(payload);
    }

    private boolean hasConfirmedIntent(Map<String, Object> context) {
        if (context == null) {
            return false;
        }
        Object rawState = context.get("semanticState");
        if (!(rawState instanceof Map<?, ?> state)) {
            return false;
        }
        Object confirmed = state.get("confirmed");
        if (!(confirmed instanceof Map<?, ?> map)) {
            return false;
        }
        return !map.isEmpty();
    }

    private String componentType(Map<String, Object> context) {
        if (context == null) {
            return "";
        }
        return firstText(context.get("componentType"), context.get("componentName"), context.get("title"));
    }

    private Decision normalize(JsonNode root, String message, boolean nodeScoped, Map<String, Object> context) {
        String rawDecision = text(root, "decision").toLowerCase(Locale.ROOT);
        String summary = heuristicSummary(message, nodeScoped);
        String question = bound(text(root, "question"), MAX_QUESTION_CHARS);
        if (hasConfirmedIntent(context) && "confirm".equals(rawDecision)) {
            return Decision.act(summary, question, "已有确认上下文");
        }
        if (nodeScoped && "clarify".equals(rawDecision)) {
            return Decision.act(summary, question, "节点级问题交给节点Agent处理");
        }
        return switch (rawDecision) {
            case "confirm" -> Decision.confirm(summary, "执行前确认范围");
            case "clarify" -> Decision.clarify(summary, firstText(question, "请补充你想完成的目标。"), "缺少任务目标");
            case "act", "answer" -> Decision.act(summary, question, "");
            default -> heuristic(message, nodeScoped);
        };
    }

    private Decision heuristic(String message, boolean nodeScoped) {
        return Decision.confirm(heuristicSummary(message, nodeScoped), "模型闸门不可用，执行前确认范围");
    }

    private String heuristicSummary(String message, boolean nodeScoped) {
        String target = bound(message, MAX_SUMMARY_CHARS);
        return nodeScoped ? "当前节点请求：" + target : "全局请求：" + target;
    }

    private String extractJson(String response) {
        String text = Objects.toString(response, "").trim();
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return text.substring(start, end + 1);
        }
        return text;
    }

    private String text(JsonNode root, String field) {
        return root == null ? "" : root.path(field).asText("");
    }

    private String firstText(Object... values) {
        for (Object value : values) {
            String text = value == null ? "" : String.valueOf(value).trim();
            if (!text.isBlank()) {
                return text;
            }
        }
        return "";
    }

    private boolean isBlank(String text) {
        return text == null || text.isBlank();
    }

    private String bound(Object value, int maxChars) {
        String text = Objects.toString(value, "").replaceAll("\\s+", " ").trim();
        if (text.length() <= maxChars) {
            return text;
        }
        return text.substring(0, maxChars) + "...";
    }

    public record Decision(Action action, String summary, String question, String reason) {
        public static Decision act(String summary, String question, String reason) {
            return new Decision(Action.ACT, summary, question, reason);
        }

        public static Decision confirm(String summary, String reason) {
            return new Decision(Action.CONFIRM, summary, "", reason);
        }

        public static Decision clarify(String summary, String question, String reason) {
            return new Decision(Action.CLARIFY, summary, question, reason);
        }
    }

    public enum Action {
        ACT,
        CONFIRM,
        CLARIFY
    }
}
