package com.nxin.framework.service.ai.validation;

import com.nxin.framework.entity.basic.FieldMetadata;
import com.nxin.framework.entity.basic.TableMetadata;

import java.util.List;
import java.util.Map;

/**
 * Facts available to backend suggestion validators.
 *
 * <p>This context is intentionally explicit: LLMs may choose tools and extract
 * arguments, but validators must use backend-known facts. For field mappings,
 * {@code fields} represents target table metadata, while {@code sourceFields}
 * represents upstream stream fields from the current canvas/node context.</p>
 */
public record AiSuggestionValidationContext(
        String componentType,
        Long datasourceId,
        List<TableMetadata> tables,
        List<FieldMetadata> fields,
        List<Map<String, Object>> propertyPaths,
        List<String> sourceFields,
        List<String> stepReferences
) {
    public AiSuggestionValidationContext(String componentType,
                                         Long datasourceId,
                                         List<TableMetadata> tables,
                                         List<FieldMetadata> fields,
                                         List<Map<String, Object>> propertyPaths,
                                         List<String> sourceFields) {
        this(componentType, datasourceId, tables, fields, propertyPaths, sourceFields, List.of());
    }

    public List<TableMetadata> tables() {
        return tables == null ? List.of() : tables;
    }

    public List<FieldMetadata> fields() {
        return fields == null ? List.of() : fields;
    }

    public List<Map<String, Object>> propertyPaths() {
        return propertyPaths == null ? List.of() : propertyPaths;
    }

    public List<String> sourceFields() {
        return sourceFields == null ? List.of() : sourceFields;
    }

    public List<String> stepReferences() {
        return stepReferences == null ? List.of() : stepReferences;
    }
}
