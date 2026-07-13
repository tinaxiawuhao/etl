package com.nxin.framework.service.ai.capability;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.nxin.framework.entity.basic.FieldMetadata;
import com.nxin.framework.entity.basic.TableMetadata;
import com.nxin.framework.service.ai.AiModelClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class SqlRewriteLlmService {
    @Autowired
    private AiModelClient modelClient;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    public RewriteResponse rewrite(String currentSql,
                                   String userMessage,
                                   String componentType,
                                   List<TableMetadata> tables,
                                   List<FieldMetadata> fields,
                                   String rewriteInstruction) {
        String prompt = buildPrompt(currentSql, userMessage, componentType, tables, fields, rewriteInstruction);
        String response = modelClient.complete(prompt, userMessage == null ? "" : userMessage);
        return parse(response);
    }

    private String buildPrompt(String currentSql,
                               String userMessage,
                               String componentType,
                               List<TableMetadata> tables,
                               List<FieldMetadata> fields,
                               String rewriteInstruction) {
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("componentType", componentType);
            payload.put("userMessage", userMessage);
            payload.put("rewriteInstruction", rewriteInstruction);
            payload.put("currentSql", currentSql);
            payload.put("metadataTables", tables == null ? List.of() : tables);
            payload.put("metadataFields", fields == null ? List.of() : fields);
            return """
                    你是 SQL rewrite 工具的后端改写助手。
                    你只负责基于当前 SQL、用户原话和表字段元数据，返回用于替换当前节点 SQL 表单字段的只读 SQL 结果。
                    严格要求：
                    1. 只返回 JSON，不要 Markdown、解释文字或 XML。
                    2. 只允许生成 SELECT / WITH 查询，不允许 INSERT、UPDATE、DELETE、DROP、ALTER、TRUNCATE、CREATE。
                    3. 只允许改写当前节点的 $.sql，不要返回其他路径。
                    4. currentSql 非空时尽量保持最小变更，保留原有核心表和字段。
                    5. currentSql 为空且 metadataTables 包含多张表/视图时，这是初始查询生成任务；请根据用户目标、表名、字段名、字段注释、主外键标记和常见同名键推断 JOIN 条件。
                    6. 多表初始查询必须使用用户明确给出的表/视图；无法确定 JOIN 时返回空 rewrittenSql 并在 explanation 中说明缺少的关联事实。
                    7. changedParts 只列出真正发生的改动。

                    返回结构：
                    {
                      "rewrittenSql": "SELECT ...",
                      "explanation": "说明改了哪里",
                      "changedParts": ["增加 LIMIT 10", "保留原 SELECT 字段"]
                    }

                    改写上下文：
                    """ + objectMapper.writeValueAsString(payload);
        } catch (Exception error) {
            throw new IllegalStateException("构造 SQL rewrite LLM prompt 失败", error);
        }
    }

    private RewriteResponse parse(String response) {
        try {
            String json = response == null ? "" : response.trim();
            int start = json.indexOf('{');
            int end = json.lastIndexOf('}');
            if (start >= 0 && end > start) {
                json = json.substring(start, end + 1);
            }
            Map<String, Object> payload = objectMapper.readValue(json, new TypeReference<LinkedHashMap<String, Object>>() {
            });
            return new RewriteResponse(
                    stringValue(payload.get("rewrittenSql")),
                    stringValue(payload.get("explanation")),
                    listValue(payload.get("changedParts"))
            );
        } catch (Exception error) {
            throw new IllegalStateException("SQL rewrite LLM 返回结果解析失败", error);
        }
    }

    private String stringValue(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private List<String> listValue(Object value) {
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        return list.stream()
                .map(item -> item == null ? "" : String.valueOf(item).trim())
                .filter(item -> !item.isBlank())
                .toList();
    }

    public record RewriteResponse(
            String rewrittenSql,
            String explanation,
            List<String> changedParts
    ) {
    }
}
