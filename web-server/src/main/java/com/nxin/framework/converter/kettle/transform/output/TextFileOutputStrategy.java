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
import org.pentaho.di.core.row.value.ValueMetaString;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.steps.textfileoutput.TextFileField;
import org.pentaho.di.trans.steps.textfileoutput.TextFileOutputMeta;
import org.springframework.util.ObjectUtils;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Slf4j
@Component
public class TextFileOutputStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "TextFileOutputMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "TextFileOutputMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            TextFileOutputMeta textFileOutputMeta = new TextFileOutputMeta();
            String stepName = (String) formAttributes.get("name");
            String filename = (String) formAttributes.get("filename");
            String suffix = (String) formAttributes.get("suffix");
            boolean addStepNr = getBoolValue(formAttributes, "addStepNr");
            boolean addPartNr = getBoolValue(formAttributes, "addPartNr");
            boolean addDate = getBoolValue(formAttributes, "addDate");
            boolean addTime = getBoolValue(formAttributes, "addTime");
            boolean addFileToResult = getBoolValue(formAttributes, "addFileToResult");
            boolean append = getBoolValue(formAttributes, "append");
            String separator = (String) formAttributes.get("separator");
            String enclosure = (String) formAttributes.get("enclosure");
            boolean enclForced = getBoolValue(formAttributes, "enclForced");
            boolean disableEnclosureFix = getBoolValue(formAttributes, "disableEnclosureFix");
            boolean header = getBoolValue(formAttributes, "header");
            boolean footer = getBoolValue(formAttributes, "footer");
            String compression = (String) formAttributes.get("compression");
            String encoding = (String) formAttributes.get("encoding");
            boolean pad = getBoolValue(formAttributes, "pad");
            boolean fastDump = getBoolValue(formAttributes, "fastDump");
            String endedLine = (String) formAttributes.get("endedLine");
            int parallel = getIntValue(formAttributes, Constant.ETL_PARALLEL);

            if (filename != null && !filename.startsWith(Constant.FILE_SEPARATOR)) {
                filename = Constant.FILE_SEPARATOR + filename;
            }
            textFileOutputMeta.setDoNotOpenNewFileInit(true);
            textFileOutputMeta.setExtension(suffix);
            textFileOutputMeta.setStepNrInFilename(addStepNr);
            textFileOutputMeta.setPartNrInFilename(addPartNr);
            textFileOutputMeta.setDateInFilename(addDate);
            textFileOutputMeta.setTimeInFilename(addTime);
            textFileOutputMeta.setAddToResultFiles(addFileToResult);
            textFileOutputMeta.setFileAppended(append);
            textFileOutputMeta.setSeparator(separator);
            textFileOutputMeta.setEnclosure(enclosure);
            textFileOutputMeta.setEnclosureForced(enclForced);
            textFileOutputMeta.setEnclosureFixDisabled(disableEnclosureFix);
            textFileOutputMeta.setHeaderEnabled(header);
            textFileOutputMeta.setFooterEnabled(footer);
            textFileOutputMeta.setFileCompression(compression);
            textFileOutputMeta.setEncoding(encoding);
            textFileOutputMeta.setPadded(pad);
            textFileOutputMeta.setFastDump(fastDump);
            textFileOutputMeta.setEndedLine(endedLine);
            textFileOutputMeta.setFileFormat("UNIX");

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

            textFileOutputMeta.setFileName(exportDir + filename);
            List<Map<String, String>> parameters = getListValue(formAttributes, "parameters");
            List<TextFileField> textFileFields = new ArrayList<>();
            for (Map<String, String> parameter : parameters) {
                TextFileField textFileField = new TextFileField();
                textFileField.setName(parameter.get("field"));
                textFileField.setType(parameter.get("category"));
                textFileField.setFormat(parameter.get("format"));
                if (!ObjectUtils.isEmpty(parameter.get("lengthValue"))) {
                    textFileField.setLength(Integer.parseInt(parameter.get("lengthValue")));
                } else {
                    textFileField.setLength(-1);
                }
                if (!ObjectUtils.isEmpty(parameter.get("accuracy"))) {
                    textFileField.setPrecision(Integer.parseInt(parameter.get("accuracy")));
                } else {
                    textFileField.setPrecision(-1);
                }
                textFileField.setCurrencySymbol(parameter.get("currency"));
                textFileField.setDecimalSymbol(parameter.get("decimal"));
                textFileField.setGroupingSymbol(parameter.get("groupBy"));
                textFileField.setNullString(parameter.get("emptyValue"));
                textFileField.setTrimTypeByDesc(parameter.get("trimType"));
                textFileField.setTrimType(ValueMetaString.getTrimTypeByCode(parameter.get("trimType")));
                textFileFields.add(textFileField);
            }
            textFileOutputMeta.setOutputFields(textFileFields.toArray(new TextFileField[0]));
            StepMeta stepMeta = new StepMeta(stepName, textFileOutputMeta);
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
