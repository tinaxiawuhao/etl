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
import com.nxin.framework.entity.kettle.AttachmentStorage;
import com.nxin.framework.entity.kettle.Shell;
import com.nxin.framework.enums.Constant;
import org.w3c.dom.Element;
import lombok.extern.slf4j.Slf4j;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.steps.jsonoutput.JsonOutputField;
import org.pentaho.di.trans.steps.jsonoutput.JsonOutputMeta;
import org.springframework.util.ObjectUtils;
import org.springframework.util.StringUtils;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Slf4j
@Component
public class JsonOutputStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "JsonOutputMeta";
    }
    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "JsonOutputMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            JsonOutputMeta jsonOutputMeta = new JsonOutputMeta();
            List<JsonOutputField> jsonOutputFields = new ArrayList<>(0);
            String stepName = (String) formAttributes.get("name");
            String jsonName = (String) formAttributes.get("jsonName");
            String targetMode = (String) formAttributes.get("targetMode");
            int rowNumber = getIntValue(formAttributes, "rowNumber");
            String outputValue = (String) formAttributes.get("outputValue");
            String filename = (String) formAttributes.get("filename");
            String suffix = (String) formAttributes.get("suffix");
            boolean compatibleMode = getBoolValue(formAttributes, "compatibleMode");
            boolean append = getBoolValue(formAttributes, "append");
            boolean makeDir = getBoolValue(formAttributes, "makeDir");
            boolean servlet = getBoolValue(formAttributes, "servlet");
            boolean appendDate = getBoolValue(formAttributes, "appendDate");
            boolean addendTime = getBoolValue(formAttributes, "addendTime");
            int parallel = getIntValue(formAttributes, Constant.ETL_PARALLEL);

            jsonOutputMeta.setOutputValue(outputValue);
            jsonOutputMeta.setJsonBloc(jsonName);
            jsonOutputMeta.setNrRowsInBloc(String.valueOf(rowNumber));
            if (StringUtils.hasLength(targetMode)) {
                jsonOutputMeta.setOperationType(Integer.valueOf(targetMode));
            } else {
                jsonOutputMeta.setOperationType(0);
            }
            jsonOutputMeta.setCompatibilityMode(compatibleMode);
            jsonOutputMeta.setEncoding(Constant.ENCODING_UTF_8);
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
            jsonOutputMeta.setFileName(exportDir + filename);
            jsonOutputMeta.setExtension(suffix);
            jsonOutputMeta.setFileAppended(append);
            jsonOutputMeta.setDateInFilename(appendDate);
            jsonOutputMeta.setTimeInFilename(addendTime);
            jsonOutputMeta.setServletOutput(servlet);
            jsonOutputMeta.setDoNotOpenNewFileInit(makeDir);
            List<Map<String, String>> parameters = getListValue(formAttributes, "parameters");
            for (Map<String, String> parameter : parameters) {
                JsonOutputField jsonOutputField = new JsonOutputField();
                jsonOutputField.setFieldName(parameter.get("field"));
                jsonOutputField.setElementName(parameter.get("element"));
                jsonOutputFields.add(jsonOutputField);
            }
            jsonOutputMeta.setOutputFields(jsonOutputFields.toArray(new JsonOutputField[0]));
            StepMeta stepMeta = new StepMeta(stepName, jsonOutputMeta);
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
