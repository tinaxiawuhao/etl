package com.nxin.framework.service.kettle;

import com.alibaba.fastjson.JSON;
import com.google.common.collect.ImmutableMap;
import com.mxgraph.io.mxCodec;
import com.mxgraph.model.mxCell;
import com.mxgraph.view.mxGraph;
import com.nxin.framework.converter.kettle.job.AbstractJobConvertStrategy;
import com.nxin.framework.converter.kettle.job.JobConvertStrategy;
import com.nxin.framework.converter.kettle.job.JobConvertStrategyFactory;
import com.nxin.framework.converter.kettle.transform.ResponseMeta;
import com.nxin.framework.converter.kettle.transform.TransformConvertStrategy;
import com.nxin.framework.converter.kettle.transform.TransformConvertStrategyFactory;
import com.nxin.framework.entity.kettle.Shell;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.exception.ConvertException;
import com.nxin.framework.exception.FileNotExistedException;
import com.nxin.framework.exception.XmlParseException;
import com.nxin.framework.mapper.kettle.ShellMapper;
import com.nxin.framework.utils.ZipUtils;
import org.w3c.dom.Element;
import lombok.extern.slf4j.Slf4j;
import org.pentaho.di.core.exception.KettleException;
import org.pentaho.di.core.xml.XMLHandler;
import org.pentaho.di.job.JobMeta;
import org.pentaho.di.trans.TransMeta;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;
import org.w3c.dom.Attr;
import org.w3c.dom.Document;

import java.io.File;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
public class KettleGeneratorService {
    @Value("${setting.trans.records-size}")
    private int recordsSize;
    @Value("${setting.trans.row-size}")
    private int rowSize;
    @Value("${setting.trans.feedback}")
    private boolean feedback;
    @Value("${setting.trans.thread-manage-priority}")
    private boolean threadManagePriority;
    @Autowired
    private ShellMapper shellMapper;
    @Autowired
    private RuntimeScriptFileService runtimeScriptFileService;
    @Autowired
    private TransformConvertStrategyFactory transformConvertStrategyFactory;
    @Autowired
    private JobConvertStrategyFactory jobConvertStrategyFactory;

    public Map<String, Object> getTransMeta(Shell shell, boolean prod) {
        String content = ZipUtils.unCompress(shell.getContent()), name = shell.getName();
        mxGraph graph = new mxGraph();
        try {
            Document document = XMLHandler.loadXMLString(content);
            mxCodec codec = new mxCodec();
            codec.decode(document.getDocumentElement(), graph.getModel());
        } catch (KettleException e) {
            log.error(e.getMessage(), e);
            throw new XmlParseException();
        }
        Object[] elements = graph.getChildCells(graph.getDefaultParent());
        TransMeta transMeta = new TransMeta();
        transMeta.setFeedbackSize(rowSize);
        transMeta.setFeedbackShown(feedback);
        transMeta.setSizeRowset(recordsSize);
        transMeta.setTransformationType(TransMeta.TransformationType.Normal);
        transMeta.setUsingThreadPriorityManagment(threadManagePriority);
        transMeta.setClearingLog(true);
//        transMeta.setLogLevel(LogLevel.BASIC);
        transMeta.setVariable(Constant.SHELL_STORAGE_DIR, runtimeShellStorageDir());
        transMeta.setVariable(Constant.SHELL_INFO, JSON.toJSONString(shell));
        Set<Long> referenceIds = new HashSet<>(0);
        Map<String, String> idNameMapping = new HashMap<>(0);
        try {
            for (Object element : elements) {
                mxCell cell = (mxCell) element;
                try {
                    String code = cell.isEdge() ? TransformConvertStrategyFactory.EDGE_CODE : cell.getStyle();
                    TransformConvertStrategy strategy = transformConvertStrategyFactory.getStrategy(code);
                    ResponseMeta responseMeta = strategy.parse(cell, transMeta);
                    if (!CollectionUtils.isEmpty(responseMeta.getReferences())) {
                        referenceIds.addAll(responseMeta.getReferences());
                    }
                    if (responseMeta.getStepMeta() != null) {
                        idNameMapping.put(responseMeta.getId(), responseMeta.getStepMeta().getName());
                    }
                    if (cell.isVertex()) {
                        transMeta.addStep(responseMeta.getStepMeta());
                        if (responseMeta.getDatabaseMeta() != null && responseMeta.getDatabaseMeta().getName() != null && Arrays.stream(transMeta.getDatabaseNames()).noneMatch(databaseName -> databaseName != null && databaseName.equals(responseMeta.getDatabaseMeta().getName()))) {
                            transMeta.addDatabase(responseMeta.getDatabaseMeta());
                        }
                    } else {
                        transMeta.addTransHop(responseMeta.getTransHopMeta());
                    }
                } catch (Throwable e) {
                    log.error(e.getMessage(), e);
                    Element value = (Element) cell.getValue();
                    Attr attr = value.getAttributeNode("title");
                    throw new ConvertException(attr.getValue().concat("\r\n").concat(e.getMessage()));
                }
            }
            for (TransformConvertStrategy strategy : transformConvertStrategyFactory.getCallbackStrategies()) {
                strategy.callback(transMeta, idNameMapping);
            }
            validateReferencedShells(referenceIds);
            runtimeScriptFileService.prepareReferencedScripts(referenceIds);
            transMeta.setName(name);
            return ImmutableMap.of(
                    "transMeta", transMeta,
                    "referenceIds", String.join(",", referenceIds.stream().map(x -> x + "").collect(Collectors.toList())),
                    "idNameMapping", Map.copyOf(idNameMapping)
            );
        } finally {
            transformConvertStrategyFactory.destroyCallbackStrategies();
        }
    }

    public Map<String, Object> getJobMeta(Shell shell, boolean prod) {
        String content = ZipUtils.unCompress(shell.getContent()), name = shell.getName();
        mxGraph graph = new mxGraph();
        try {
            Document document = XMLHandler.loadXMLString(content);
            mxCodec codec = new mxCodec();
            codec.decode(document.getDocumentElement(), graph.getModel());
        } catch (KettleException e) {
            log.error(e.getMessage(), e);
            throw new XmlParseException();
        }
        Object[] elements = graph.getChildCells(graph.getDefaultParent());
        JobMeta jobMeta = new JobMeta();
        jobMeta.setClearingLog(true);
//        jobMeta.setLogLevel(LogLevel.BASIC);
        jobMeta.setVariable(Constant.SHELL_STORAGE_DIR, runtimeShellStorageDir());
        jobMeta.setVariable(Constant.SHELL_INFO, JSON.toJSONString(shell));

        Set<Long> referenceIds = new HashSet<>(0);
        try {
            for (Object element : elements) {
                mxCell cell = (mxCell) element;
                try {
                    String code = cell.isEdge() ? JobConvertStrategyFactory.EDGE_CODE : cell.getStyle();
                    JobConvertStrategy strategy = jobConvertStrategyFactory.getStrategy(code);
                    ResponseMeta responseMeta = strategy.parse(cell, jobMeta);
                    if (!CollectionUtils.isEmpty(responseMeta.getReferences())) {
                        referenceIds.addAll(responseMeta.getReferences());
                    }
                    if (cell.isVertex()) {
                        jobMeta.addJobEntry(responseMeta.getJobEntryCopy());
                        if (responseMeta.getDatabaseMeta() != null && Arrays.stream(jobMeta.getDatabaseNames()).noneMatch(databaseName -> databaseName.equals(responseMeta.getDatabaseMeta().getName()))) {
                            jobMeta.addDatabase(responseMeta.getDatabaseMeta());
                        }
                    } else {
                        jobMeta.addJobHop(responseMeta.getJobHopMeta());
                    }
                } catch (Throwable e) {
                    log.error(e.getMessage(), e);
                    Element value = (Element) cell.getValue();
                    Attr attr = value.getAttributeNode("title");
                    throw new ConvertException(attr.getValue().concat("\r\n").concat(e.getMessage()));
                }
            }
            validateReferencedShells(referenceIds);
            runtimeScriptFileService.prepareReferencedScripts(referenceIds);
            jobMeta.setName(name);
            return ImmutableMap.of("jobMeta", jobMeta, "referenceIds", String.join(",", referenceIds.stream().map(x -> x + "").collect(Collectors.toList())));
        } finally {
            for (JobConvertStrategy strategy : jobConvertStrategyFactory.getStrategies().values()) {
                if (strategy instanceof AbstractJobConvertStrategy) {
                    ((AbstractJobConvertStrategy) strategy).clearJobVariable();
                }
            }
        }
    }

    private void validateReferencedShells(Set<Long> referenceIds) {
        if (referenceIds.isEmpty()) {
            return;
        }
        List<Shell> shells = shellMapper.selectBatchIds(referenceIds);
        Map<Long, Shell> shellMap = shells.stream().collect(Collectors.toMap(Shell::getId, shell -> shell));
        for (Long referenceId : referenceIds) {
            Shell referencedShell = shellMap.get(referenceId);
            if (referencedShell == null || !StringUtils.hasLength(referencedShell.getKettleXml())) {
                throw new FileNotExistedException(String.valueOf(referenceId));
            }
        }
    }

    private String runtimeShellStorageDir() {
        return "${" + Constant.SHELL_STORAGE_DIR + "}";
    }
}
