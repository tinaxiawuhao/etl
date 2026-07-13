package com.nxin.framework.service.ai;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nxin.framework.entity.kettle.ComponentMeta;
import com.nxin.framework.mapper.kettle.ComponentMetaMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.util.*;

@Service
public class AiCanvasXmlValidator {
    @Autowired
    private ComponentMetaMapper componentMetaMapper;
    @Autowired
    private ObjectMapper objectMapper;

    public void validate(String xml, String shellCategory) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            Document document = factory.newDocumentBuilder()
                    .parse(new InputSource(new StringReader(xml)));
            if (!"mxGraphModel".equals(document.getDocumentElement().getTagName())) {
                reject("AI 返回的画布 XML 根节点无效");
            }

            Map<String, String> componentTypes = new HashMap<>();
            for (ComponentMeta meta : componentMetaMapper.selectList(
                    new LambdaQueryWrapper<ComponentMeta>()
                            .eq(ComponentMeta::getStatus, "1"))) {
                componentTypes.put(meta.getComponentType(), meta.getShellType());
            }
            NodeList cells = document.getElementsByTagName("mxCell");
            for (int index = 0; index < cells.getLength(); index++) {
                Element cell = (Element) cells.item(index);
                if (!"1".equals(cell.getAttribute("vertex"))) {
                    continue;
                }
                String style = cell.getAttribute("style").split(";", 2)[0];
                String componentShellType = componentTypes.get(style);
                if (componentShellType == null) {
                    reject("AI 返回了系统不支持的组件: " + style);
                }
                boolean jobExpected = "job".equals(shellCategory);
                boolean jobComponent = "job".equalsIgnoreCase(componentShellType)
                        || "1".equals(componentShellType);
                if (jobExpected != jobComponent) {
                    reject("AI 返回的组件类型与当前画布不匹配: " + style);
                }
                validateFormShape(cell);
            }
        } catch (ResponseStatusException known) {
            throw known;
        } catch (Exception invalidXml) {
            reject("AI 返回的画布 XML 无法解析");
        }
    }

    private void validateFormShape(Element cell) throws Exception {
        String form = findFormAttribute(cell);
        if (form == null || form.isBlank()) {
            return;
        }
        objectMapper.readValue(
                form,
                new TypeReference<LinkedHashMap<String, Object>>() {
                }
        );
    }

    private String findFormAttribute(Element cell) {
        if (cell.hasAttribute("form")) {
            return cell.getAttribute("form");
        }
        if (cell.getParentNode() instanceof Element parent && parent.hasAttribute("form")) {
            return parent.getAttribute("form");
        }
        return null;
    }

    private void reject(String message) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
