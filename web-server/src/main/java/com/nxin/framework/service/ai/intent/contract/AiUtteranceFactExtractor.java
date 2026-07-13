package com.nxin.framework.service.ai.intent.contract;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nxin.framework.entity.basic.TableMetadata;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.mapper.basic.TableMetadataMapper;
import com.nxin.framework.service.ai.NodeRuntimeFactResolver;
import com.nxin.framework.service.ai.capability.AiToolContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class AiUtteranceFactExtractor {
    private static final Pattern IDENTIFIER = Pattern.compile("`([A-Za-z_][A-Za-z0-9_]*)`|(?<![A-Za-z0-9_])([A-Za-z_][A-Za-z0-9_]*)(?![A-Za-z0-9_])");

    @Autowired(required = false)
    private TableMetadataMapper tableMetadataMapper;
    @Autowired(required = false)
    private NodeRuntimeFactResolver runtimeFactResolver;

    public AiUtteranceFacts extract(AiToolContext context, AiIntentContract contract) {
        if (context == null || context.request() == null) {
            return AiUtteranceFacts.empty();
        }

        // 方案B：从 kettle_component_property 表的 refType + 当前表单值构建 property state。
        // NodeRuntimeFactResolver.resolve() 已按 refType 归一化读取 form/suggestedForm 实际值，
        // 这里只需遍历 resolved facts 构建 PropertyState(exists/hasValue/required)。
        NodeRuntimeFactResolver.NodeRuntimeFacts resolved = runtimeFactResolver == null
                ? NodeRuntimeFactResolver.NodeRuntimeFacts.empty()
                : runtimeFactResolver.resolve(context);
        Map<String, AiUtteranceFacts.PropertyState> propertyStates = resolvePropertyStates(resolved);

        List<String> contractTables = contractTableNames(contract);
        if (!contractTables.isEmpty()) {
            return new AiUtteranceFacts(contractTables, propertyStates);
        }

        List<String> identifiers = identifiers(context.request().getMessage());
        if (identifiers.isEmpty()) {
            return new AiUtteranceFacts(List.of(), propertyStates);
        }

        // 从 datasource refType 的当前值提取 datasourceId，用于查表名
        Long datasourceId = resolved.longValue("datasource");
        if (datasourceId == null || tableMetadataMapper == null) {
            return new AiUtteranceFacts(List.of(), propertyStates);
        }
        List<TableMetadata> tables = tableMetadataMapper.selectList(new LambdaQueryWrapper<TableMetadata>()
                .eq(TableMetadata::getDatasourceId, datasourceId)
                .eq(TableMetadata::getStatus, Constant.ACTIVE)
                .in(TableMetadata::getTableName, identifiers));
        Set<String> known = new LinkedHashSet<>();
        if (tables != null) {
            for (TableMetadata table : tables) {
                if (table.getTableName() != null && !table.getTableName().isBlank()) {
                    known.add(table.getTableName());
                }
            }
        }
        List<String> orderedKnown = identifiers.stream()
                .filter(known::contains)
                .distinct()
                .toList();
        return new AiUtteranceFacts(orderedKnown, propertyStates);
    }

    /**
     * 从 NodeRuntimeFactResolver.resolve() 构建每个 refType 的 PropertyState。
     * resolved facts 的 key 是归一化后的 refType（小写、去下划线），value 是 fact payload map。
     * payload 包含 value（当前表单值）、required（来自 kettle_component_property.required）等。
     */
    private Map<String, AiUtteranceFacts.PropertyState> resolvePropertyStates(
            NodeRuntimeFactResolver.NodeRuntimeFacts resolved) {
        if (resolved == null) {
            return Map.of();
        }
        Map<String, Object> facts = resolved.facts();
        if (facts == null || facts.isEmpty()) {
            return Map.of();
        }
        Map<String, AiUtteranceFacts.PropertyState> states = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : facts.entrySet()) {
            String refType = entry.getKey();
            if (!(entry.getValue() instanceof Map<?, ?> payload)) {
                continue;
            }
            Object value = payload.get("value");
            boolean hasValue = !isBlank(value);
            boolean required = Boolean.TRUE.equals(payload.get("required"));
            states.put(refType, new AiUtteranceFacts.PropertyState(true, hasValue, required));
        }
        return states;
    }

    private boolean isBlank(Object value) {
        return value == null || (value instanceof String text && text.isBlank());
    }

    @SuppressWarnings("unchecked")
    private List<String> contractTableNames(AiIntentContract contract) {
        if (contract == null || contract.inputs() == null) {
            return List.of();
        }
        Object value = contract.inputs().get("tableNames");
        if (value instanceof List<?> list) {
            return list.stream()
                    .filter(item -> item instanceof String s && !s.isBlank())
                    .map(item -> (String) item)
                    .distinct()
                    .toList();
        }
        return List.of();
    }

    private List<String> identifiers(String message) {
        if (message == null || message.isBlank()) {
            return List.of();
        }
        Set<String> values = new LinkedHashSet<>();
        Matcher matcher = IDENTIFIER.matcher(message);
        while (matcher.find()) {
            String value = firstText(matcher.group(1), matcher.group(2));
            if (!value.isBlank()) {
                values.add(value);
            }
        }
        return values.stream().toList();
    }

    private String firstText(Object... values) {
        for (Object value : values) {
            if (value == null) {
                continue;
            }
            String text = String.valueOf(value).trim();
            if (!text.isBlank()) {
                return text;
            }
        }
        return "";
    }
}
