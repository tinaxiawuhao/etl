package com.nxin.framework.service.io;

import com.nxin.framework.enums.Constant;
import lombok.extern.slf4j.Slf4j;
import org.dom4j.Document;
import org.dom4j.Element;
import org.dom4j.io.SAXReader;
import org.dom4j.io.XMLWriter;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class LocalScriptService {

    public String createScriptFile(String localRootPath, Map<String, String> scriptXml) {
        try {
            String name = scriptXml.get("name");
            String nativePath = scriptXml.get("nativePath");
            String kettleXml = scriptXml.get("kettleXml");
            if (!StringUtils.hasLength(name) || !StringUtils.hasLength(nativePath) || !StringUtils.hasLength(kettleXml)) {
                throw new IllegalArgumentException("scriptXml payload is incomplete");
            }
            String directory = stripTrailingSeparator(localRootPath) + ensureLeadingSeparator(nativePath);
            File folder = new File(directory);
            if (!folder.exists()) {
                folder.mkdirs();
            }
            String path = directory + name;
            Files.writeString(new File(path).toPath(), kettleXml, StandardCharsets.UTF_8);
            modifyFileContent(path, localRootPath);
            return path;
        } catch (IOException e) {
            log.error(e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    private void modifyFileContent(String file, String target) {
        String runtimeRoot = stripTrailingSeparator(target);
        try {
            SAXReader reader = new SAXReader();
            Document document = reader.read(new File(file));
            Element rootElement = document.getRootElement();
            if (file.endsWith(Constant.DOT + Constant.JOB_SUFFIX)) {
                List<Element> entries = rootElement.element("entries").elements();
                for (Element entry : entries) {
                    Element filenameElement = entry.element("filename");
                    if (filenameElement != null) {
                        Element nameElement = entry.element("name");
                        if (nameElement != null && StringUtils.hasLength(nameElement.getText())) {
                            String value = filenameElement.getTextTrim();
                            if (StringUtils.hasLength(value)) {
                                filenameElement.setText(resolveRuntimeReference(runtimeRoot, value));
                            }
                        }
                    }
                    Element keyfilenameElement = entry.element("keyfilename");
                    if (keyfilenameElement != null) {
                        Element nameElement = entry.element("name");
                        if (nameElement != null && StringUtils.hasLength(nameElement.getText())) {
                            String value = keyfilenameElement.getTextTrim();
                            if (StringUtils.hasLength(value)) {
                                keyfilenameElement.setText(resolveRuntimeReference(runtimeRoot, value));
                            }
                        }
                    }
                }
            } else {
                List<Element> steps = rootElement.element("step").elements();
                for (Element step : steps) {
                    if ("transformationPath".equals(step.getName()) && StringUtils.hasLength(step.getText())) {
                        String value = step.getTextTrim();
                        if (StringUtils.hasLength(value)) {
                            step.setText(resolveRuntimeReference(runtimeRoot, value));
                        }
                    }
                }
            }
            XMLWriter writer = new XMLWriter(new FileWriter(file));
            writer.write(document);
            writer.close();
        } catch (Exception e) {
            log.error(e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    private String resolveRuntimeReference(String runtimeRoot, String value) {
        if (!StringUtils.hasLength(value) || containsRuntimeVariable(value)) {
            return value;
        }
        String normalizedRoot = stripTrailingSeparator(runtimeRoot);
        if (value.startsWith(normalizedRoot + File.separator)) {
            return value;
        }
        return normalizedRoot + ensureLeadingSeparator(value);
    }

    private boolean containsRuntimeVariable(String value) {
        return value.contains("${");
    }

    private static String ensureLeadingSeparator(String value) {
        if (!StringUtils.hasLength(value)) {
            return File.separator;
        }
        return (value.startsWith("/") || value.startsWith("\\")) ? value : File.separator + value;
    }

    private static String stripTrailingSeparator(String path) {
        if (path == null) {
            return "";
        }
        while (path.endsWith("/") || path.endsWith("\\")) {
            path = path.substring(0, path.length() - 1);
        }
        return path;
    }
}
