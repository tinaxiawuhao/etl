package com.nxin.framework.service.ai.intent.contract;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 组件 property 状态驱动的事实集合。
 *
 * <p>设计要点（方案B）：resourceSatisfied 不再检查"组件 schema 声明了 SQL 表单路径"（能力存在），
 * 而是检查"当前表单中该 refType 对应的值已填写"（内容就绪）。property state 来自
 * {@code kettle_component_property} 表的 {@code required} + {@code refType} + 当前表单值。
 *
 * <p>{@code componentPropertyStates} 的 key 是归一化后的 refType（小写、去下划线），
 * 例如 {@code sql}、{@code datasource}、{@code table}。
 */
public record AiUtteranceFacts(
        List<String> explicitTableNames,
        Map<String, PropertyState> componentPropertyStates
) {
    public AiUtteranceFacts {
        explicitTableNames = explicitTableNames == null ? List.of() : List.copyOf(explicitTableNames);
        componentPropertyStates = componentPropertyStates == null ? Map.of() : Map.copyOf(componentPropertyStates);
    }

    public static AiUtteranceFacts empty() {
        return new AiUtteranceFacts(List.of(), Map.of());
    }

    /**
     * 返回指定 refType 的 property state。refType 归一化后查找，不存在返回 absent。
     */
    public PropertyState propertyState(String refType) {
        if (refType == null || componentPropertyStates == null) {
            return PropertyState.absent();
        }
        String key = normalize(refType);
        PropertyState state = componentPropertyStates.get(key);
        return state == null ? PropertyState.absent() : state;
    }

    /**
     * 检查指定 refType 对应的表单字段是否有非空值（内容就绪）。
     * 这是 resourceSatisfied 的核心检查：不再检查能力存在，而是检查内容就绪。
     */
    public boolean hasResourceValue(String refType) {
        return propertyState(refType).hasValue();
    }

    /**
     * 向后兼容：当前节点是否已配置 SQL（有值）。供 preferredFacts 评分和日志使用。
     */
    public boolean currentNodeHasSqlResource() {
        return hasResourceValue("sql");
    }

    /**
     * 向后兼容：当前节点是否已配置数据源（有值）。供 preferredFacts 评分和日志使用。
     */
    public boolean currentNodeHasDatasource() {
        return hasResourceValue("datasource");
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT).replace("_", "");
    }

    /**
     * 组件 property 的运行时状态。
     *
     * @param exists   组件 schema 中是否存在该 refType 的 property（能力存在）
     * @param hasValue 当前表单中该 property 的值是否非空（内容就绪）
     * @param required kettle_component_property.required，该字段是否为组件必填
     */
    public record PropertyState(boolean exists, boolean hasValue, boolean required) {
        public static PropertyState absent() {
            return new PropertyState(false, false, false);
        }
    }
}
