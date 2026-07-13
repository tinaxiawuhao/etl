package com.nxin.framework.converter.kettle.transform.output;

import org.springframework.stereotype.Component;
import com.nxin.framework.converter.kettle.transform.UnsupportedKettleComponentException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.mxgraph.model.mxCell;
import com.mxgraph.model.mxGeometry;
import com.nxin.framework.converter.kettle.transform.ResponseMeta;
import com.nxin.framework.converter.kettle.transform.AbstractTransformConvertStrategy;
import com.nxin.framework.enums.Constant;
import org.w3c.dom.Element;
import lombok.extern.slf4j.Slf4j;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.steps.elasticsearchbulk.ElasticSearchBulkMeta;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
public class ElasticSearchBulkStrategy extends AbstractTransformConvertStrategy {

    @Override
    public String getCode() {
        return "ElasticSearchBulkMeta";
    }
    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "ElasticSearchBulkMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            ElasticSearchBulkMeta elasticSearchBulkMeta = new ElasticSearchBulkMeta();
            String stepName = (String) formAttributes.get("name");
            String index = (String) formAttributes.get("index");
            String type = (String) formAttributes.get("type");
            String idField = (String) formAttributes.get("idField");
            Integer batchSize = getIntValue(formAttributes, "batchSize");
            String time = (String) formAttributes.get("time");
            String timeUnit = (String) formAttributes.get("timeUnit");
            boolean stopOnError = getBoolValue(formAttributes, "stopOnError");
            boolean overwriteIfExist = getBoolValue(formAttributes, "overwriteIfExist");
            boolean outputRows = getBoolValue(formAttributes, "outputRows");
            boolean fromJson = getBoolValue(formAttributes, "fromJson");
            String outputId = (String) formAttributes.get("outputId");
            String jsonField = (String) formAttributes.get("jsonField");
            elasticSearchBulkMeta.setIndex(index);
            elasticSearchBulkMeta.setType(type);
            elasticSearchBulkMeta.setIdInField(idField);
            elasticSearchBulkMeta.setBatchSize(batchSize.toString());
            elasticSearchBulkMeta.setTimeOut(time);
            if (StringUtils.hasLength(timeUnit)) {
                elasticSearchBulkMeta.setTimeoutUnit(TimeUnit.valueOf(timeUnit));
            }
            elasticSearchBulkMeta.setStopOnError(stopOnError);
            elasticSearchBulkMeta.setOverWriteIfSameId(overwriteIfExist);
            elasticSearchBulkMeta.setUseOutput(outputRows);
            elasticSearchBulkMeta.setJsonInsert(fromJson);
            elasticSearchBulkMeta.setIdOutField(outputId);
            elasticSearchBulkMeta.setJsonField(jsonField);
            List<Map<String, String>> servers = getListValue(formAttributes, "servers");
            for (Map<String, String> server : servers) {
                elasticSearchBulkMeta.addServer(server.get("address"), Integer.parseInt(server.get("port")));
            }
            List<Map<String, String>> mappings = getListValue(formAttributes, "mappings");
            for (Map<String, String> mapping : mappings) {
                elasticSearchBulkMeta.addField(mapping.get("field"), mapping.get("target"));
            }
            List<Map<String, String>> settings = getListValue(formAttributes, "settings");
            for (Map<String, String> setting : settings) {
                elasticSearchBulkMeta.addSetting(setting.get("setting"), setting.get("value"));
            }
            elasticSearchBulkMeta.getXML();
            StepMeta stepMeta = new StepMeta(stepName, elasticSearchBulkMeta);
            int parallel = getIntValue(formAttributes, Constant.ETL_PARALLEL);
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
