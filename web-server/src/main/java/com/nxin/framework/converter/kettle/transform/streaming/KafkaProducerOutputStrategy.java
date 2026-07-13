package com.nxin.framework.converter.kettle.transform.streaming;

import org.springframework.stereotype.Component;
import com.nxin.framework.converter.kettle.transform.UnsupportedKettleComponentException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.mxgraph.model.mxCell;
import com.mxgraph.model.mxGeometry;
import com.nxin.framework.converter.kettle.transform.ResponseMeta;
import com.nxin.framework.converter.kettle.transform.AbstractTransformConvertStrategy;
import org.w3c.dom.Element;
import lombok.extern.slf4j.Slf4j;
import org.pentaho.big.data.kettle.plugins.kafka.KafkaProducerOutputMeta;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepMeta;
import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class KafkaProducerOutputStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "KafkaProducerOutputMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "KafkaProducerOutputMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            KafkaProducerOutputMeta kafkaProducerOutputMeta = new KafkaProducerOutputMeta();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            String stepName = (String) formAttributes.get("name");
            String servers = (String) formAttributes.get("servers");
            String clientId = (String) formAttributes.get("clientId");
            String topic = (String) formAttributes.get("topic");
            String keyField = (String) formAttributes.get("keyField");
            String messageField = (String) formAttributes.get("messageField");
            List<Map<String, String>> options = getListValue(formAttributes, "options");
            Map<String, String> config = new HashMap<>(0);
            for (Map<String, String> option : options) {
                String v = "";
                if (StringUtils.hasLength(option.get("value"))) {
                    v = option.get("value");
                }
                config.put(option.get("name"), v);
            }
            kafkaProducerOutputMeta.setDirectBootstrapServers(servers);
            kafkaProducerOutputMeta.setClientId(clientId);
            kafkaProducerOutputMeta.setConnectionType(KafkaProducerOutputMeta.ConnectionType.DIRECT);
            kafkaProducerOutputMeta.setKeyField(keyField);
            kafkaProducerOutputMeta.setMessageField(messageField);
            kafkaProducerOutputMeta.setTopic(topic);
            kafkaProducerOutputMeta.setConfig(config);

            StepMeta stepMeta = new StepMeta(stepName, kafkaProducerOutputMeta);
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
