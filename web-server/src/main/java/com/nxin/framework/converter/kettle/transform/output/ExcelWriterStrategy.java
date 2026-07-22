package com.nxin.framework.converter.kettle.transform.output;

import org.springframework.stereotype.Component;
import com.nxin.framework.converter.kettle.transform.UnsupportedKettleComponentException;
import com.alibaba.fastjson.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.mxgraph.model.mxCell;
import com.mxgraph.model.mxGeometry;
import com.nxin.framework.converter.kettle.ConvertFactory;
import com.nxin.framework.converter.kettle.transform.ResponseMeta;
import com.nxin.framework.converter.kettle.transform.AbstractTransformConvertStrategy;
import com.nxin.framework.entity.kettle.Shell;
import com.nxin.framework.entity.kettle.AttachmentStorage;
import com.nxin.framework.enums.Constant;
import org.w3c.dom.Element;
import lombok.extern.slf4j.Slf4j;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.steps.excelwriter.ExcelWriterStepField;
import org.pentaho.di.trans.steps.excelwriter.ExcelWriterStepMeta;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Slf4j
@Component
public class ExcelWriterStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "ExcelWriterStepMeta";
    }
    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "ExcelWriterStepMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            ExcelWriterStepMeta excelWriterStepMeta = new ExcelWriterStepMeta();
            List<ExcelWriterStepField> excelWriterStepFields = new ArrayList<>(0);
            String stepName = (String) formAttributes.get("name");
            String filename = (String) formAttributes.get("filename");
            int rowNumber = getIntValue(formAttributes, "rowNumber");
            String suffix = (String) formAttributes.get("suffix");
            String dateFormat = (String) formAttributes.get("dateFormat");
            String fileOutputMode = (String) formAttributes.get("fileOutputMode");
            String sheetName = (String) formAttributes.get("sheetName");
            String sheetOutputMode = (String) formAttributes.get("sheetOutputMode");
            String startPoint = (String) formAttributes.get("startPoint");
            String cellOutputMode = (String) formAttributes.get("cellOutputMode");
            int deleteLines = getIntValue(formAttributes, "deleteLines");
            int emptyLines = getIntValue(formAttributes, "emptyLines");
            boolean useDateFormat = getBoolValue(formAttributes, "useDateFormat");
            boolean useStream = getBoolValue(formAttributes, "useStream");
            boolean useStepInfoSuffix = getBoolValue(formAttributes, "useStepInfoSuffix");
            boolean useDateSuffix = getBoolValue(formAttributes, "useDateSuffix");
            boolean useTimeSuffix = getBoolValue(formAttributes, "useTimeSuffix");
            boolean generateMode = getBoolValue(formAttributes, "generateMode");
            boolean nameInResult = getBoolValue(formAttributes, "nameInResult");
            boolean useHeader = getBoolValue(formAttributes, "useHeader");
            boolean useFooter = getBoolValue(formAttributes, "useFooter");
            boolean autoSize = getBoolValue(formAttributes, "autoSize");
            boolean recalculate = getBoolValue(formAttributes, "recalculate");
            boolean keepStyle = getBoolValue(formAttributes, "keepStyle");
            boolean append = getBoolValue(formAttributes, "append");
            boolean deleteHeader = getBoolValue(formAttributes, "deleteHeader");
            boolean asActiveSheet = getBoolValue(formAttributes, "asActiveSheet");
            int parallel = getIntValue(formAttributes, Constant.ETL_PARALLEL);

            excelWriterStepMeta.setExtension(suffix);
            excelWriterStepMeta.setSplitEvery(rowNumber);
            excelWriterStepMeta.setDateTimeFormat(dateFormat);
            excelWriterStepMeta.setIfFileExists(fileOutputMode);
            excelWriterStepMeta.setSheetname(sheetName);
            excelWriterStepMeta.setIfSheetExists(sheetOutputMode);
            excelWriterStepMeta.setStartingCell(startPoint);
            excelWriterStepMeta.setRowWritingMethod(cellOutputMode);
            excelWriterStepMeta.setAppendOffset(deleteLines);
            excelWriterStepMeta.setAppendEmpty(emptyLines);
            excelWriterStepMeta.setSpecifyFormat(useDateFormat);
            excelWriterStepMeta.setStreamingData(useStream);
            excelWriterStepMeta.setStepNrInFilename(useStepInfoSuffix);
            excelWriterStepMeta.setDateInFilename(useDateSuffix);
            excelWriterStepMeta.setTimeInFilename(useTimeSuffix);
            excelWriterStepMeta.setDoNotOpenNewFileInit(generateMode);
            excelWriterStepMeta.setAddToResultFiles(nameInResult);
            excelWriterStepMeta.setHeaderEnabled(useHeader);
            excelWriterStepMeta.setFooterEnabled(useFooter);
            excelWriterStepMeta.setAutoSizeColums(autoSize);
            excelWriterStepMeta.setForceFormulaRecalculation(recalculate);
            excelWriterStepMeta.setLeaveExistingStylesUnchanged(keepStyle);
            excelWriterStepMeta.setAppendLines(append);
            excelWriterStepMeta.setAppendOmitHeader(deleteHeader);
            excelWriterStepMeta.setMakeSheetActive(asActiveSheet);

            // 本地目录，路径：~/attachment/{projectId}/{脚本所在目录ID}/{脚本ID}
            Shell shell = JSON.parseObject(transMeta.getVariable(Constant.SHELL_INFO), Shell.class);
            String exportDir = ConvertFactory.getVariable().get(Constant.VAR_ATTACHMENT_DIR).toString() + Objects.toString(shell.getProjectId(), "0") + File.separator + Objects.toString(shell.getParentId(), "0") + File.separator + shell.getId() + File.separator + stepName;
            LambdaQueryWrapper<AttachmentStorage> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.eq(AttachmentStorage::getShellId, shell.getId());
            queryWrapper.eq(AttachmentStorage::getComponent, cell.getStyle());
            queryWrapper.eq(AttachmentStorage::getComponentId, cell.getId());
            AttachmentStorage attachmentStorage = getAttachmentStorageService().getOne(queryWrapper);
            if (attachmentStorage == null) {
                attachmentStorage = new AttachmentStorage();
                attachmentStorage.setStatus(Constant.ACTIVE);
                attachmentStorage.setVersion(1);
            }
            attachmentStorage.setProjectId(shell.getProjectId());
            attachmentStorage.setShellId(shell.getId());
            attachmentStorage.setShellName(shell.getName());
            attachmentStorage.setShellParentId(shell.getParentId());
            attachmentStorage.setComponent(cell.getStyle());
            attachmentStorage.setComponentId(cell.getId());
            attachmentStorage.setCategory(Constant.ATTACHMENT_CATEGORY_EXPORT);
            attachmentStorage.setStorageDir(exportDir);
            attachmentStorage.setStorageDirRelative(Constant.FILE_SEPARATOR + shell.getProjectId() + Constant.FILE_SEPARATOR + shell.getParentId() + Constant.FILE_SEPARATOR + shell.getId() + Constant.FILE_SEPARATOR + cell.getId());

            getAttachmentStorageService().saveOrUpdate(attachmentStorage);

            if (filename != null && !filename.startsWith(Constant.FILE_SEPARATOR)) {
                filename = Constant.FILE_SEPARATOR + filename;
            }
            excelWriterStepMeta.setFileName(exportDir + filename);
            List<Map<String, String>> parameters = getListValue(formAttributes, "parameters");
            for (Map<String, String> parameter : parameters) {
                ExcelWriterStepField excelWriterStepField = new ExcelWriterStepField();
                excelWriterStepField.setName(parameter.get("field"));
                excelWriterStepField.setType(parameter.get("category"));
                excelWriterStepField.setFormat(parameter.get("format"));
                excelWriterStepField.setStyleCell(parameter.get("style"));
                excelWriterStepField.setTitle(parameter.get("title"));
                excelWriterStepField.setTitleStyleCell(parameter.get("headerStyle"));
                if ("Y".equals(parameter.get("category"))) {
                    excelWriterStepField.setFormula(true);
                } else {
                    excelWriterStepField.setFormula(false);
                }
                excelWriterStepField.setHyperlinkField(parameter.get("link"));
                excelWriterStepFields.add(excelWriterStepField);
            }
            excelWriterStepMeta.setOutputFields(excelWriterStepFields.toArray(new ExcelWriterStepField[0]));
            StepMeta stepMeta = new StepMeta(stepName, excelWriterStepMeta);
            stepMeta.setCopies(parallel);
            mxGeometry geometry = cell.getGeometry();
            if (formAttributes.containsKey("distribute")) {
                boolean distribute = getBoolValue(formAttributes, "distribute");
                stepMeta.setDistributes(distribute);
            }
            stepMeta.setLocation((int) geometry.getX(), (int) geometry.getY());
            stepMeta.setDraw(true);
            return new ResponseMeta(cell.getId(), stepMeta, null, null);
        } else {
            throw new UnsupportedKettleComponentException(cell.getStyle());
        }
    }

    @Override
    public void callback(TransMeta transMeta, Map<String, String> idNameMapping) {

    }
}
