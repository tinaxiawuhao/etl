package com.nxin.framework.service.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nxin.framework.dto.ai.AiChatDtos;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

@Service
public class AiConversationIntentClassifier {
    private static final Pattern JSON_CODE_BLOCK = Pattern.compile("(?is)```\\s*json\\s*(.*?)```");

    @Autowired
    private AiModelClient modelClient;
    @Autowired
    private ObjectMapper objectMapper;

    public Map<String, Object> classify(AiChatDtos.Chat request, String shellCategory, boolean hasCanvas) {
        String response = modelClient.complete(buildPrompt(request, shellCategory, hasCanvas), request.getMessage());
        Map<String, Object> parsed = parse(response);
        if (parsed.isEmpty()) {
            return Map.of("action", "unknown", "confidence", 0.0);
        }
        return parsed;
    }

    public Map<String, Object> classifyText(String message, String shellCategory, AiChatDtos.Chat request) {
        AiChatDtos.Chat target = request == null ? new AiChatDtos.Chat() : request;
        if (target.getMessage() == null) {
            target.setMessage(message == null ? "" : message);
        }
        return classify(target, shellCategory, target.getCanvasSnapshot() != null && !target.getCanvasSnapshot().isBlank());
    }

    private String buildPrompt(AiChatDtos.Chat request, String shellCategory, boolean hasCanvas) {
        try {
            Map<String, Object> context = new LinkedHashMap<>();
            context.put("userMessage", request.getMessage());
            context.put("shellCategory", shellCategory);
            context.put("hasCanvas", hasCanvas);
            context.put("hasSession", request.getSessionId() != null && request.getShellId() != null);
            context.put("orchestrationStage", request.getOrchestrationStage());
            context.put("orchestrationContext", request.getOrchestrationContext());
            context.put("systemAction", request.getSystemAction());
            return """
                    你是 AI ETL 对话入口的意图分类器。只做分类，不要生成流程、SQL、画布或建议。
                    """ + PromptFragments.JSON_ONLY + """

                    action 只能取：
                    - plan_flow：用户要创建、规划、生成或继续一个 ETL 流程/画布
                    - canvas_patch：用户要修改当前已有画布或对已有节点做局部调整
                    - design_advice：用户在咨询设计、解释、对比、排查或优化，不要求系统直接生成/修改画布
                    - general_chat：普通对话，不需要进入 ETL 规划或画布修改
                    - unknown：无法判断

                    返回格式：
                    {
                      "action": "plan_flow",
                      "confidence": 0.0,
                      "reason": "一句话说明依据"
                    }

                    当前上下文：
                    """ + objectMapper.writeValueAsString(context);
        } catch (JsonProcessingException error) {
            throw new IllegalStateException("AI 对话意图上下文序列化失败", error);
        }
    }

    private Map<String, Object> parse(String text) {
        if (text == null || text.isBlank()) {
            return Map.of();
        }
        String json = text.trim();
        var matcher = JSON_CODE_BLOCK.matcher(json);
        if (matcher.find()) {
            json = matcher.group(1).trim();
        }
        int start = json.indexOf('{');
        int end = json.lastIndexOf('}');
        if (start >= 0 && end > start) {
            json = json.substring(start, end + 1);
        }
        try {
            return objectMapper.readValue(json, new TypeReference<LinkedHashMap<String, Object>>() {
            });
        } catch (JsonProcessingException ignored) {
            return Map.of();
        }
    }
}
