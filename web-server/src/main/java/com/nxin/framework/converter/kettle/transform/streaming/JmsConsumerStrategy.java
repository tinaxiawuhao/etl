package com.nxin.framework.converter.kettle.transform.streaming;

import org.springframework.stereotype.Component;
import com.nxin.framework.converter.kettle.transform.UnsupportedKettleComponentException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.mxgraph.model.mxCell;
import com.mxgraph.model.mxGeometry;
import com.nxin.framework.converter.kettle.transform.ResponseMeta;
import com.nxin.framework.converter.kettle.transform.AbstractTransformConvertStrategy;
import com.nxin.framework.entity.kettle.Shell;
import com.nxin.framework.enums.Constant;
import org.w3c.dom.Element;
import lombok.extern.slf4j.Slf4j;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.step.jms.JmsConsumerMeta;
import org.springframework.util.ObjectUtils;

import java.io.File;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class JmsConsumerStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "JmsConsumerMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "JmsConsumerMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            JmsConsumerMeta jmsConsumerMeta = new JmsConsumerMeta();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            String stepName = (String) formAttributes.get("name");
            String connection = (String) formAttributes.get("connection");
            String url = (String) formAttributes.get("url");
            String destinationType = (String) formAttributes.get("destinationType");
            String destinationName = (String) formAttributes.get("destinationName");
            Integer shellId = getIntValue(formAttributes, "shellId");
            int duration = 0;
            if (!ObjectUtils.isEmpty(formAttributes.get("duration"))) {
                duration = getIntValue(formAttributes, "duration");
            }
            int records = 0;
            if (!ObjectUtils.isEmpty(formAttributes.get("records"))) {
                records = getIntValue(formAttributes, "records");
            }
            int batches = 1;
            if (!ObjectUtils.isEmpty(formAttributes.get("batches"))) {
                batches = getIntValue(formAttributes, "batches");
            }
            int timout = getIntValue(formAttributes, "timout");
            String username = (String) formAttributes.get("username");
            String password = (String) formAttributes.get("password");
            String returnFieldByStep = (String) formAttributes.get("returnFieldByStep");
            List<Map<String, String>> fields = getListValue(formAttributes, "fields");
            jmsConsumerMeta.receiveTimeout = "" + timout;
            for (Map<String, String> field : fields) {
                if ("key".equals(field.get("inputName"))) {
                    jmsConsumerMeta.messageField = field.get("outputName");
                } else if ("message".equals(field.get("inputName"))) {
                    jmsConsumerMeta.destinationField = field.get("outputName");
                } else if ("topic".equals(field.get("inputName"))) {
                    jmsConsumerMeta.messageId = field.get("outputName");
                } else if ("partition".equals(field.get("inputName"))) {
                    jmsConsumerMeta.jmsTimestamp = field.get("outputName");
                } else if ("offset".equals(field.get("inputName"))) {
                    jmsConsumerMeta.jmsRedelivered = field.get("outputName");
                }
            }
            Shell transformShell = getShellMapper().selectById(shellId.longValue());
            if (transformShell.getExecutable()) {
                jmsConsumerMeta.setTransformationPath(transformShell.getProjectId() + File.separator + transformShell.getParentId() + File.separator + transformShell.getId() + Constant.DOT + Constant.TRANS_SUFFIX);
            }
            jmsConsumerMeta.jmsDelegate.connectionType = connection;
            jmsConsumerMeta.jmsDelegate.destinationType = destinationType;
            jmsConsumerMeta.jmsDelegate.destinationName = destinationName;
            if ("amq".equals(connection)) {
                jmsConsumerMeta.jmsDelegate.amqUsername = username;
                jmsConsumerMeta.jmsDelegate.amqPassword = password;
                jmsConsumerMeta.jmsDelegate.amqUrl = url;
            } else {
                jmsConsumerMeta.jmsDelegate.ibmUsername = username;
                jmsConsumerMeta.jmsDelegate.ibmPassword = password;
                jmsConsumerMeta.jmsDelegate.ibmUrl = url;
            }
            jmsConsumerMeta.setBatchDuration("" + duration);
            jmsConsumerMeta.setBatchSize("" + records);
            jmsConsumerMeta.setParallelism("" + batches);
            jmsConsumerMeta.setSubStep(returnFieldByStep);
            StepMeta stepMeta = new StepMeta(stepName, jmsConsumerMeta);
            if (formAttributes.containsKey("distribute")) {
                boolean distribute = getBoolValue(formAttributes, "distribute");
                stepMeta.setDistributes(distribute);
            }
            mxGeometry geometry = cell.getGeometry();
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
