package com.nxin.framework.service.ai;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Convert LLM-generated structured JSON into valid mxGraph XML.
 * <p>
 * The LLM outputs cells (vertices/edges) with form data as JSON objects.
 * This builder assembles the mxGraph XML with proper XML attribute escaping,
 * so special characters like {@code <} and {@code &} in form values (e.g. SQL)
 * never break the XML parser.
 */
@Component
public class CanvasXmlBuilder {

    private static final int DEFAULT_X = 120;
    private static final int DEFAULT_Y = 120;
    private static final int X_GAP = 180;
    private static final int Y_GAP = 140;
    private static final int COLUMNS = 5;
    private static final int STEP_ICON_SIZE = 45;
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<LinkedHashMap<String, Object>> MAP_TYPE =
            new TypeReference<>() {};
    private static final Map<String, String> COMPONENT_TYPE_ALIASES = Map.ofEntries(
            Map.entry("DummyMeta", "DummyTransMeta"),
            Map.entry("Dummy", "DummyTransMeta"),
            Map.entry("DummyStep", "DummyTransMeta"),
            Map.entry("NullStep", "DummyTransMeta"),
            Map.entry("空操作", "DummyTransMeta")
    );
    @Autowired
    private ComponentFormSchemaService componentFormSchemaService;
    @Autowired
    private ComponentFormDefaultService componentFormDefaultService;

    public String build(String json) throws Exception {
        Map<String, Object> root = MAPPER.readValue(json, MAP_TYPE);
        Object rawCanvas = root.get("canvas");
        if (!(rawCanvas instanceof Map<?, ?> canvas)) {
            throw new IllegalArgumentException("Missing 'canvas' object in JSON");
        }

        StringBuilder xml = new StringBuilder(4096);
        xml.append("<mxGraphModel>\n<root>\n");
        xml.append("  <mxCell id=\"0\" />\n");
        xml.append("  <mxCell id=\"1\" parent=\"0\" />\n");

        Object rawCells = canvas.get("cells");
        Map<String, Map<String, Object>> schemaMap = loadSchemaMap(rawCells);
        if (rawCells instanceof List<?> cells) {
            int cellIndex = 0;
            Set<String> usedPositions = new HashSet<>();
            for (Object item : cells) {
                if (item instanceof Map<?, ?> cell) {
                    appendCell(xml, cell, schemaMap, cellIndex, usedPositions);
                    cellIndex++;
                }
            }
        }

        Object rawEdges = canvas.get("edges");
        if (rawEdges instanceof List<?> edges) {
            for (Object item : edges) {
                if (item instanceof Map<?, ?> edge) {
                    appendEdge(xml, edge);
                }
            }
        }

        xml.append("</root>\n</mxGraphModel>");
        return xml.toString();
    }

    private void appendCell(StringBuilder xml,
                            Map<?, ?> cell,
                            Map<String, Map<String, Object>> schemaMap,
                            int cellIndex,
                            Set<String> usedPositions) throws Exception {
        String id = stringVal(cell, "id");
        String style = normalizeStyle(firstNonBlank(componentTypeVal(cell, "style"), componentTypeVal(cell, "componentType")));
        String title = stringVal(cell, "title");
        Map<String, Object> form = mapVal(cell, "form");

        applySchemaDefaults(extractComponentType(style), form, schemaMap);
        ensureFilterRowsDefaults(extractComponentType(style), form);
        String formJson = MAPPER.writeValueAsString(form);
        String errorJson = "{}";

        Map<?, ?> geometry = mapValue(cell.get("geometry"));
        int x = firstIntVal(layoutX(cellIndex), cell.get("x"), geometry.get("x"));
        int y = firstIntVal(layoutY(cellIndex), cell.get("y"), geometry.get("y"));
        int width = firstIntVal(STEP_ICON_SIZE, cell.get("width"), geometry.get("width"));
        int height = firstIntVal(STEP_ICON_SIZE, cell.get("height"), geometry.get("height"));
        int layoutIndex = cellIndex;
        while (usedPositions != null && !usedPositions.add(positionKey(x, y))) {
            x = layoutX(layoutIndex);
            y = layoutY(layoutIndex);
            layoutIndex++;
        }

        xml.append("  <data");
        if (title != null && !title.isBlank()) {
            xml.append(" title=\"").append(escapeXml(title)).append("\"");
        }
        xml.append(" form=\"").append(escapeXml(formJson)).append("\"");
        xml.append(" error=\"").append(escapeXml(errorJson)).append("\"");
        xml.append(" id=\"").append(escapeXml(id)).append("\">\n");
        xml.append("    <mxCell style=\"").append(escapeXml(style)).append("\"");
        xml.append(" parent=\"1\" vertex=\"1\">\n");
        xml.append("      <mxGeometry x=\"").append(x).append("\"");
        xml.append(" y=\"").append(y).append("\"");
        xml.append(" width=\"").append(width).append("\"");
        xml.append(" height=\"").append(height).append("\" as=\"geometry\" />\n");
        xml.append("    </mxCell>\n");
        xml.append("  </data>\n");
    }

    private int layoutX(int index) {
        return DEFAULT_X + (Math.max(index, 0) % COLUMNS) * X_GAP;
    }

    private int layoutY(int index) {
        return DEFAULT_Y + (Math.max(index, 0) / COLUMNS) * Y_GAP;
    }

    private String positionKey(int x, int y) {
        return x + ":" + y;
    }

    private void appendEdge(StringBuilder xml, Map<?, ?> edge) {
        String id = stringVal(edge, "id");
        String source = stringVal(edge, "source");
        String target = stringVal(edge, "target");

        xml.append("  <mxCell id=\"").append(escapeXml(id)).append("\"");
        xml.append(" parent=\"1\" source=\"").append(escapeXml(source)).append("\"");
        xml.append(" target=\"").append(escapeXml(target)).append("\" edge=\"1\">\n");
        xml.append("    <mxGeometry relative=\"1\" as=\"geometry\" />\n");
        xml.append("  </mxCell>\n");
    }

    private Map<String, Map<String, Object>> loadSchemaMap(Object rawCells) {
        if (!(rawCells instanceof List<?> cells) || cells.isEmpty() || componentFormSchemaService == null) {
            return Map.of();
        }
        List<String> componentTypes = new ArrayList<>();
        for (Object item : cells) {
            if (!(item instanceof Map<?, ?> cell)) {
                continue;
            }
            String componentType = extractComponentType(firstNonBlank(componentTypeVal(cell, "style"), componentTypeVal(cell, "componentType")));
            if (!componentType.isBlank() && !componentTypes.contains(componentType)) {
                componentTypes.add(componentType);
            }
        }
        if (componentTypes.isEmpty()) {
            return Map.of();
        }
        return componentFormSchemaService.schemaMapByComponentTypes(componentTypes);
    }

    @SuppressWarnings("unchecked")
    private void applySchemaDefaults(String componentType,
                                     Map<String, Object> form,
                                     Map<String, Map<String, Object>> schemaMap) {
        if (componentType == null || componentType.isBlank() || schemaMap == null || schemaMap.isEmpty()) {
            return;
        }
        Map<String, Object> envelope = schemaMap.get(componentType);
        if (envelope == null) {
            return;
        }
        if (componentFormDefaultService != null) {
            componentFormDefaultService.applyPropertyDefaults(form, envelope.get("propertyPaths"));
        }
        Object rawSchema = envelope.get("formSchema");
        if (!(rawSchema instanceof Map<?, ?> schema)) {
            return;
        }
        mergeSchemaDefaults(form, (Map<String, Object>) schema);
    }

    @SuppressWarnings("unchecked")
    private void mergeSchemaDefaults(Map<String, Object> target, Map<String, Object> schema) {
        if (target == null || schema == null) {
            return;
        }
        Object rawProperties = schema.get("properties");
        if (!(rawProperties instanceof Map<?, ?> properties)) {
            return;
        }
        for (Map.Entry<?, ?> entry : properties.entrySet()) {
            String key = String.valueOf(entry.getKey());
            if (!(entry.getValue() instanceof Map<?, ?> propertySchema)) {
                continue;
            }
            Map<String, Object> typedPropertySchema = castMap(propertySchema);
            Object currentValue = target.get(key);
            if (currentValue == null) {
                target.put(key, defaultValueForSchema(typedPropertySchema));
                continue;
            }
            String type = schemaType(typedPropertySchema);
            if ("object".equals(type) && currentValue instanceof Map<?, ?> currentMap) {
                mergeSchemaDefaults(castMap(currentMap), typedPropertySchema);
                continue;
            }
            if ("array".equals(type) && currentValue instanceof List<?> currentList) {
                mergeArrayItemDefaults((List<Object>) currentList, typedPropertySchema.get("items"));
            }
        }
    }

    @SuppressWarnings("unchecked")
    private void mergeArrayItemDefaults(List<Object> values, Object itemSchema) {
        if (values == null || values.isEmpty() || !(itemSchema instanceof Map<?, ?> schemaMap)) {
            return;
        }
        Map<String, Object> typedItemSchema = castMap(schemaMap);
        if (!"object".equals(schemaType(typedItemSchema))) {
            return;
        }
        for (Object item : values) {
            if (item instanceof Map<?, ?> mapItem) {
                mergeSchemaDefaults(castMap(mapItem), typedItemSchema);
            }
        }
    }

    private Object defaultValueForSchema(Map<String, Object> schema) {
        String type = schemaType(schema);
        return switch (type) {
            case "array" -> new ArrayList<>();
            case "object" -> {
                Map<String, Object> nested = new LinkedHashMap<>();
                mergeSchemaDefaults(nested, schema);
                yield nested;
            }
            default -> null;
        };
    }

    private String schemaType(Map<String, Object> schema) {
        if (schema == null) {
            return "string";
        }
        Object type = schema.get("type");
        if (type instanceof String text && !text.isBlank()) {
            return text.trim().toLowerCase(Locale.ROOT);
        }
        if (type instanceof Collection<?> collection) {
            for (Object item : collection) {
                if (item instanceof String text && !"null".equalsIgnoreCase(text)) {
                    return text.trim().toLowerCase(Locale.ROOT);
                }
            }
        }
        return "string";
    }

    private String extractComponentType(String style) {
        if (style == null || style.isBlank()) {
            return "";
        }
        return normalizeComponentType(style.split(";", 2)[0].trim());
    }

    private String normalizeStyle(String style) {
        if (style == null || style.isBlank()) {
            return "";
        }
        String[] parts = style.split(";", 2);
        String componentType = normalizeComponentType(parts[0].trim());
        if (parts.length == 1 || parts[1].isBlank()) {
            return componentType;
        }
        return componentType + ";" + parts[1];
    }

    private String normalizeComponentType(String componentType) {
        if (componentType == null || componentType.isBlank()) {
            return "";
        }
        String trimmed = componentType.trim();
        return COMPONENT_TYPE_ALIASES.getOrDefault(trimmed, trimmed);
    }

    /**
     * Ensure FilterRowsMeta conditions follow the designer form model:
     * conditions[0] is a root node, condition rows live in root.children,
     * every node has a unique numeric id, and condition fields are under config.
     */
    private void ensureFilterRowsDefaults(String style, Map<String, Object> form) {
        if (!"FilterRowsMeta".equalsIgnoreCase(style)) {
            return;
        }
        Object conditions = form.get("conditions");
        if (!(conditions instanceof List<?> list) || list.isEmpty()) {
            form.put("conditions", List.of(defaultFilterRowsRoot(List.of())));
            return;
        }

        Set<Integer> usedIds = new HashSet<>();
        IdAllocator allocator = new IdAllocator();
        List<Map<String, Object>> normalized = new ArrayList<>();
        for (Object item : list) {
            if (item instanceof Map<?, ?> node) {
                normalized.add(normalizeFilterRowsNode(node, false, usedIds, allocator));
            }
        }
        if (normalized.isEmpty()) {
            form.put("conditions", List.of(defaultFilterRowsRoot(List.of())));
            return;
        }

        Map<String, Object> first = normalized.get(0);
        if ("root".equals(first.get("header"))) {
            first.put("id", 0);
            first.put("label", first.getOrDefault("label", "\u6761\u4ef6\u5217"));
            first.put("expandable", true);
            first.remove("config");
            form.put("conditions", List.of(first));
            return;
        }
        form.put("conditions", List.of(defaultFilterRowsRoot(normalized)));
    }

    private Map<String, Object> defaultFilterRowsRoot(List<Map<String, Object>> children) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("id", 0);
        root.put("label", "\u6761\u4ef6\u5217");
        root.put("header", "root");
        root.put("expandable", true);
        root.put("children", children);
        return root;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> normalizeFilterRowsNode(Map<?, ?> rawNode,
                                                        boolean root,
                                                        Set<Integer> usedIds,
                                                        IdAllocator allocator) {
        Map<String, Object> node = new LinkedHashMap<>((Map<String, Object>) rawNode);
        Integer rawId = integerVal(node.get("id"));
        int id = root ? 0 : (rawId == null ? allocator.next(usedIds) : rawId);
        if (!root && usedIds.contains(id)) {
            id = allocator.next(usedIds);
        }
        usedIds.add(id);
        node.put("id", id);
        node.put("header", root ? "root" : stringOrDefault(node.get("header"), "node"));
        node.put("expandable", node.getOrDefault("expandable", true));

        Map<String, Object> config = normalizeFilterRowsConfig(node);
        if (!root) {
            node.put("config", config);
        }
        node.put("label", stringOrDefault(node.get("label"),
                root ? "\u6761\u4ef6\u5217" : stringOrDefault(config.get("leftValuename"), "\u6761\u4ef6")));

        Object children = node.get("children");
        List<Map<String, Object>> normalizedChildren = new ArrayList<>();
        if (children instanceof List<?> childList) {
            for (Object child : childList) {
                if (child instanceof Map<?, ?> childNode) {
                    normalizedChildren.add(normalizeFilterRowsNode(childNode, false, usedIds, allocator));
                }
            }
        }
        node.put("children", normalizedChildren);
        return node;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> normalizeFilterRowsConfig(Map<String, Object> node) {
        Object rawConfig = node.get("config");
        Map<String, Object> config = rawConfig instanceof Map<?, ?> map
                ? new LinkedHashMap<>((Map<String, Object>) map)
                : new LinkedHashMap<>();
        copyIfAbsent(config, node, "negate");
        copyIfAbsent(config, node, "leftValuename");
        copyIfAbsent(config, node, "function");
        copyIfAbsent(config, node, "rightValuename");
        copyIfAbsent(config, node, "value");
        copyIfAbsent(config, node, "category");
        copyIfAbsent(config, node, "lengthValue");
        copyIfAbsent(config, node, "accuracy");
        copyIfAbsent(config, node, "format");
        config.putIfAbsent("negate", "N");
        config.putIfAbsent("leftValuename", "");
        config.putIfAbsent("function", "");
        config.putIfAbsent("rightValuename", "");
        config.putIfAbsent("value", "");
        config.putIfAbsent("category", "String");
        config.putIfAbsent("lengthValue", -1);
        config.putIfAbsent("accuracy", -1);
        config.putIfAbsent("format", "");
        return config;
    }

    private void copyIfAbsent(Map<String, Object> target, Map<String, Object> source, String key) {
        if (!target.containsKey(key) && source.containsKey(key)) {
            target.put(key, source.get(key));
        }
    }

    private String stringOrDefault(Object value, String fallback) {
        return value == null || String.valueOf(value).isBlank() ? fallback : String.valueOf(value);
    }

    private Integer integerVal(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof String text && !text.isBlank()) {
            try {
                return Integer.parseInt(text);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private int firstIntVal(int fallback, Object... values) {
        if (values != null) {
            for (Object value : values) {
                Integer parsed = integerVal(value);
                if (parsed != null) {
                    return parsed;
                }
            }
        }
        return fallback;
    }

    private Map<?, ?> mapValue(Object value) {
        return value instanceof Map<?, ?> map ? map : Map.of();
    }

    private static final class IdAllocator {
        private int next = 1;

        int next(Set<Integer> usedIds) {
            while (usedIds.contains(next)) {
                next++;
            }
            return next++;
        }
    }

    private String stringVal(Map<?, ?> map, String key) {
        Object value = map.get(key);
        return value == null ? "" : String.valueOf(value);
    }

    private String componentTypeVal(Map<?, ?> map, String key) {
        return componentTypeVal(map.get(key));
    }

    private String componentTypeVal(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof Map<?, ?> nested) {
            return firstNonBlank(
                    componentTypeVal(nested.get("componentType")),
                    componentTypeVal(nested.get("style")),
                    componentTypeVal(nested.get("type"))
            );
        }
        return String.valueOf(value);
    }

    private String firstNonBlank(String... values) {
        if (values == null) {
            return "";
        }
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return "";
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> mapVal(Map<?, ?> map, String key) {
        Object value = map.get(key);
        if (value instanceof Map<?, ?> raw) {
            return new LinkedHashMap<>((Map<String, Object>) raw);
        }
        return new LinkedHashMap<>();
    }

    private int intVal(Map<?, ?> map, String key, int fallback) {
        Object value = map.get(key);
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof String text && !text.isBlank()) {
            try {
                return Integer.parseInt(text);
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> castMap(Map<?, ?> rawMap) {
        return (Map<String, Object>) rawMap;
    }

    /**
     * Escape special characters for safe use inside XML attribute values.
     */
    static String escapeXml(String input) {
        if (input == null) return "";
        StringBuilder out = new StringBuilder(input.length() + 16);
        for (int i = 0; i < input.length(); i++) {
            char ch = input.charAt(i);
            switch (ch) {
                case '&' -> out.append("&amp;");
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                case '"' -> out.append("&quot;");
                case '\'' -> out.append("&apos;");
                default -> out.append(ch);
            }
        }
        return out.toString();
    }
}
