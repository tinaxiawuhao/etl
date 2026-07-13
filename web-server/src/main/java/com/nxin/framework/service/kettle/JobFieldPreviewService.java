package com.nxin.framework.service.kettle;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mxgraph.io.mxCodec;
import com.mxgraph.model.mxCell;
import com.mxgraph.view.mxGraph;
import com.nxin.framework.entity.kettle.Shell;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.kettle.StepFields;
import com.nxin.framework.mapper.kettle.ShellMapper;
import com.nxin.framework.utils.ZipUtils;
import org.pentaho.di.core.xml.XMLHandler;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

@Service
public class JobFieldPreviewService {

    public record JobFieldNode(
            String id,
            String type,
            Map<String, Object> form,
            List<String> predecessorIds
    ) {
    }

    private final ObjectMapper objectMapper;
    private final ShellMapper shellMapper;
    private final StepFieldPreviewService stepFieldPreviewService;

    public JobFieldPreviewService(
            ObjectMapper objectMapper,
            ShellMapper shellMapper,
            StepFieldPreviewService stepFieldPreviewService
    ) {
        this.objectMapper = objectMapper;
        this.shellMapper = shellMapper;
        this.stepFieldPreviewService = stepFieldPreviewService;
    }

    public Map<String, StepFields> preview(Shell shell) {
        return preview(shell, new HashSet<>()).fields();
    }

    public static Map<String, StepFields> propagate(
            List<JobFieldNode> nodes,
            Function<Number, List<String>> referencedFields
    ) {
        Map<String, JobFieldNode> nodesById = new LinkedHashMap<>();
        for (JobFieldNode node : nodes) {
            nodesById.put(node.id(), node);
        }
        Map<String, StepFields> result = new LinkedHashMap<>();
        for (JobFieldNode node : nodes) {
            resolveNode(node.id(), nodesById, result, new HashSet<>(), referencedFields);
        }
        return result;
    }

    private static StepFields resolveNode(
            String id,
            Map<String, JobFieldNode> nodesById,
            Map<String, StepFields> result,
            Set<String> visiting,
            Function<Number, List<String>> referencedFields
    ) {
        StepFields cached = result.get(id);
        if (cached != null) return cached;
        JobFieldNode node = nodesById.get(id);
        if (node == null) return new StepFields(List.of(), List.of(), "Job节点不存在: " + id);
        if (!visiting.add(id)) {
            StepFields cycle = new StepFields(List.of(), List.of(), "Job存在循环路径");
            result.put(id, cycle);
            return cycle;
        }

        // 用 List 累积上游字段,保留重名项用于冲突检测;不再用 LinkedHashSet 静默丢弃
        List<String> rawInput = new ArrayList<>();
        for (String predecessorId : node.predecessorIds()) {
            rawInput.addAll(resolveNode(
                    predecessorId, nodesById, result, visiting, referencedFields
            ).outputFields());
        }
        List<String> fieldConflicts = StepFields.detectFieldConflicts(rawInput);
        // 对外暴露的 inputFields 去重,避免下游处理重复项;
        // 冲突通过 fieldConflicts 单独传递,前端会弹框阻断
        LinkedHashSet<String> input = new LinkedHashSet<>(rawInput);

        LinkedHashSet<String> output = new LinkedHashSet<>(input);
        String error = null;
        if ("JobEntryTrans".equals(node.type()) || "JobEntryJob".equals(node.type())) {
            Object shellIdValue = node.form().get("shellId");
            if (shellIdValue instanceof Number shellId) {
                try {
                    List<String> referenced = referencedFields.apply(shellId);
                    if ("JobEntryTrans".equals(node.type())
                            && Boolean.TRUE.equals(node.form().get("clearRecords"))) {
                        output.clear();
                    }
                    output.addAll(referenced);
                } catch (Exception exception) {
                    error = exception.getMessage();
                }
            }
        }

        visiting.remove(id);
        StepFields fields = new StepFields(
                List.copyOf(input),
                List.copyOf(output),
                error,
                fieldConflicts
        );
        result.put(id, fields);
        return fields;
    }

    private JobPreview preview(Shell shell, Set<Long> visitingShells) {
        if (shell.getId() != null && !visitingShells.add(shell.getId())) {
            throw new IllegalStateException("Job脚本引用形成循环: " + shell.getId());
        }
        try {
            GraphData graph = decode(shellContent(shell));
            Map<String, StepFields> fields = propagate(
                    graph.nodes(),
                    shellId -> referencedFields(shellId.longValue(), visitingShells)
            );
            LinkedHashSet<String> terminalFields = new LinkedHashSet<>();
            for (String terminalId : graph.terminalIds()) {
                StepFields terminal = fields.get(terminalId);
                if (terminal != null) terminalFields.addAll(terminal.outputFields());
            }
            return new JobPreview(fields, List.copyOf(terminalFields));
        } finally {
            if (shell.getId() != null) visitingShells.remove(shell.getId());
        }
    }

    private List<String> referencedFields(Long shellId, Set<Long> visitingShells) {
        Shell referenced = shellMapper.selectById(shellId);
        if (referenced == null) {
            throw new IllegalStateException("引用脚本不存在: " + shellId);
        }
        referenced.setContent(shellContent(referenced));
        if (Constant.TRANSFORM.equals(referenced.getCategory())) {
            GraphData graph = decode(referenced.getContent());
            Map<String, StepFields> fields = stepFieldPreviewService.preview(referenced);
            LinkedHashSet<String> result = new LinkedHashSet<>();
            for (JobFieldNode node : graph.nodes()) {
                if (!"RowsToResultMeta".equals(node.type())) continue;
                StepFields stepFields = fields.get(node.id());
                if (stepFields != null && stepFields.error() == null) {
                    result.addAll(stepFields.outputFields());
                }
            }
            return List.copyOf(result);
        }
        if (Constant.JOB.equals(referenced.getCategory())) {
            return preview(referenced, visitingShells).terminalFields();
        }
        return List.of();
    }

    private String shellContent(Shell shell) {
        if (StringUtils.hasLength(shell.getContent())) return shell.getContent();
        return shell.getGraphXml();
    }

    private GraphData decode(String compressedContent) {
        if (!StringUtils.hasLength(compressedContent)) {
            return new GraphData(List.of(), List.of());
        }
        try {
            Document document = XMLHandler.loadXMLString(
                    ZipUtils.unCompress(compressedContent)
            );
            mxGraph graph = new mxGraph();
            new mxCodec().decode(document.getDocumentElement(), graph.getModel());
            Object[] cells = graph.getChildCells(graph.getDefaultParent());
            Map<String, MutableNode> nodes = new LinkedHashMap<>();
            Set<String> hasOutgoing = new HashSet<>();
            for (Object value : cells) {
                mxCell cell = (mxCell) value;
                if (!cell.isVertex()) continue;
                Element element = (Element) cell.getValue();
                Map<String, Object> form = objectMapper.readValue(
                        element.getAttribute("form"),
                        new TypeReference<>() {
                        }
                );
                nodes.put(cell.getId(), new MutableNode(
                        cell.getId(), cell.getStyle(), form, new ArrayList<>()
                ));
            }
            for (Object value : cells) {
                mxCell cell = (mxCell) value;
                if (!cell.isEdge() || cell.getSource() == null || cell.getTarget() == null) {
                    continue;
                }
                String sourceId = cell.getSource().getId();
                String targetId = cell.getTarget().getId();
                MutableNode target = nodes.get(targetId);
                if (target != null) target.predecessorIds().add(sourceId);
                hasOutgoing.add(sourceId);
            }
            List<JobFieldNode> immutableNodes = nodes.values().stream()
                    .map(node -> new JobFieldNode(
                            node.id(),
                            node.type(),
                            node.form(),
                            List.copyOf(node.predecessorIds())
                    ))
                    .toList();
            List<String> terminalIds = nodes.keySet().stream()
                    .filter(id -> !hasOutgoing.contains(id))
                    .toList();
            return new GraphData(immutableNodes, terminalIds);
        } catch (Exception exception) {
            throw new IllegalStateException("Job字段推导失败: " + exception.getMessage(), exception);
        }
    }

    private record MutableNode(
            String id,
            String type,
            Map<String, Object> form,
            List<String> predecessorIds
    ) {
    }

    private record GraphData(List<JobFieldNode> nodes, List<String> terminalIds) {
    }

    private record JobPreview(
            Map<String, StepFields> fields,
            List<String> terminalFields
    ) {
    }
}
