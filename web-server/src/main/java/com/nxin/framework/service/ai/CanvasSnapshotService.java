package com.nxin.framework.service.ai;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nxin.framework.utils.ZipUtils;
import org.springframework.stereotype.Service;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class CanvasSnapshotService {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    public String toPlainXml(String snapshot) {
        if (snapshot == null || snapshot.isBlank()) {
            return snapshot;
        }
        String trimmed = snapshot.trim();
        if (trimmed.contains("<mxGraphModel")) {
            return trimmed;
        }
        try {
            String xml = ZipUtils.unCompress(trimmed);
            return xml == null ? snapshot : xml;
        } catch (Exception ignored) {
            return snapshot;
        }
    }

    public Map<String, Object> toGraph(String snapshot) {
        String xml = toPlainXml(snapshot);
        if (xml == null || xml.isBlank() || !xml.contains("<mxGraphModel")) {
            return Map.of("nodes", List.of(), "edges", List.of());
        }
        try {
            Document document = parseXml(xml);
            Map<String, Map<String, Object>> nodes = new LinkedHashMap<>();
            List<Map<String, Object>> edges = new ArrayList<>();
            collectDataNodes(document, nodes);
            collectStandaloneCells(document, nodes, edges);
            attachAdjacency(nodes, edges);
            return Map.of(
                    "nodes", new ArrayList<>(nodes.values()),
                    "edges", edges
            );
        } catch (Exception ignored) {
            return Map.of("nodes", List.of(), "edges", List.of());
        }
    }

    private Document parseXml(String xml) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setExpandEntityReferences(false);
        Document document = factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
        document.getDocumentElement().normalize();
        return document;
    }

    private void collectDataNodes(Document document, Map<String, Map<String, Object>> nodes) {
        NodeList dataList = document.getElementsByTagName("data");
        for (int i = 0; i < dataList.getLength(); i++) {
            Node node = dataList.item(i);
            if (!(node instanceof Element data)) {
                continue;
            }
            Element cell = firstChildElement(data, "mxCell");
            if (cell == null || !"1".equals(cell.getAttribute("vertex"))) {
                continue;
            }
            String id = attr(data, "id");
            if (id.isBlank()) {
                id = attr(cell, "id");
            }
            if (id.isBlank()) {
                continue;
            }
            Map<String, Object> graphNode = baseNode(id, attr(data, "title"), componentType(cell), parseForm(attr(data, "form")));
            nodes.put(id, graphNode);
        }
    }

    private void collectStandaloneCells(Document document,
                                        Map<String, Map<String, Object>> nodes,
                                        List<Map<String, Object>> edges) {
        NodeList cellList = document.getElementsByTagName("mxCell");
        for (int i = 0; i < cellList.getLength(); i++) {
            Node node = cellList.item(i);
            if (!(node instanceof Element cell)) {
                continue;
            }
            String id = attr(cell, "id");
            if ("1".equals(cell.getAttribute("edge"))) {
                String source = attr(cell, "source");
                String target = attr(cell, "target");
                if (!source.isBlank() && !target.isBlank()) {
                    edges.add(Map.of("from", source, "to", target));
                }
                continue;
            }
            if (!"1".equals(cell.getAttribute("vertex")) || id.isBlank() || nodes.containsKey(id)) {
                continue;
            }
            Map<String, Object> graphNode = baseNode(id, attr(cell, "value"), componentType(cell), Map.of());
            nodes.put(id, graphNode);
        }
    }

    private Map<String, Object> baseNode(String id,
                                         String title,
                                         String componentType,
                                         Map<String, Object> form) {
        Map<String, Object> node = new LinkedHashMap<>();
        node.put("id", id);
        node.put("title", title);
        node.put("componentType", componentType);
        node.put("form", form);
        node.put("incoming", new ArrayList<String>());
        node.put("outgoing", new ArrayList<String>());
        return node;
    }

    @SuppressWarnings("unchecked")
    private void attachAdjacency(Map<String, Map<String, Object>> nodes, List<Map<String, Object>> edges) {
        for (Map<String, Object> edge : edges) {
            String source = stringValue(edge.get("from"));
            String target = stringValue(edge.get("to"));
            Map<String, Object> sourceNode = nodes.get(source);
            if (sourceNode != null) {
                ((List<String>) sourceNode.get("outgoing")).add(target);
            }
            Map<String, Object> targetNode = nodes.get(target);
            if (targetNode != null) {
                ((List<String>) targetNode.get("incoming")).add(source);
            }
        }
    }

    private Map<String, Object> parseForm(String formJson) {
        if (formJson == null || formJson.isBlank()) {
            return Map.of();
        }
        try {
            return MAPPER.readValue(formJson, new TypeReference<LinkedHashMap<String, Object>>() {
            });
        } catch (Exception ignored) {
            return Map.of();
        }
    }

    private Element firstChildElement(Element parent, String tagName) {
        if (parent == null) {
            return null;
        }
        NodeList children = parent.getElementsByTagName(tagName);
        for (int i = 0; i < children.getLength(); i++) {
            Node node = children.item(i);
            if (node instanceof Element element && node.getParentNode() == parent) {
                return element;
            }
        }
        return null;
    }

    private String componentType(Element cell) {
        String style = attr(cell, "style");
        int delimiter = style.indexOf(';');
        return delimiter >= 0 ? style.substring(0, delimiter) : style;
    }

    private String attr(Element element, String name) {
        return element == null ? "" : element.getAttribute(name).trim();
    }

    private String stringValue(Object value) {
        return value == null ? "" : String.valueOf(value);
    }
}
