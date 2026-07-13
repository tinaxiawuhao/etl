package com.nxin.framework.converter.kettle.transform.convert;

import org.springframework.stereotype.Component;
import com.nxin.framework.converter.kettle.transform.UnsupportedKettleComponentException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.mxgraph.model.mxCell;
import com.mxgraph.model.mxGeometry;
import com.nxin.framework.converter.kettle.transform.ResponseMeta;
import com.nxin.framework.converter.kettle.transform.AbstractTransformConvertStrategy;
import com.nxin.framework.enums.Constant;
import lombok.extern.slf4j.Slf4j;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepMeta;
import org.pentaho.di.trans.steps.groupby.GroupByMeta;
import org.w3c.dom.Element;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * GroupByMeta — 分组聚合步骤转换策略
 *
 * 将前端 mxCell 中的表单数据转换为 Pentaho {@link GroupByMeta} 步骤元数据。
 * 支持按字段分组、多种聚合类型（SUM/COUNT/AVG/MIN/MAX 等）。
 */
@Slf4j
@Component
public class GroupByStrategy extends AbstractTransformConvertStrategy {

    private static final Map<String, String> LEGACY_AGGREGATE_TYPE_ALIASES = Map.of(
            "COUNT", "COUNT_ALL",
            "FIRST_NULL", "FIRST_INCL_NULL",
            "LAST_NULL", "LAST_INCL_NULL",
            "CONCAT_ALL", "CONCAT_STRING"
    );

    private String tempDirectory = "%%java.io.tmpdir%%";

    public void setTempDirectory(String tempDirectory) {
        this.tempDirectory = tempDirectory;
    }

    @Override
    public String getCode() {
        return "GroupByMeta";
    }

    @Override
    public ResponseMeta parse(mxCell cell, TransMeta transMeta) throws JsonProcessingException {
        if (cell.isVertex() && "GroupByMeta".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            GroupByMeta groupByMeta = new GroupByMeta();

            Map<String, Object> formAttributes = objectMapper.readValue(
                    value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
                    });

            String stepName = (String) formAttributes.get("name");

            // ─── 基础配置 ─────────────────────────────────────────────────

            groupByMeta.setDirectory(resolveTempDirectory());

            String prefix = (String) formAttributes.get("prefix");
            groupByMeta.setPrefix(prefix != null && !prefix.isEmpty() ? prefix : "grp");

            boolean giveBackRow = getBoolValue(formAttributes, "giveBackRow");
            groupByMeta.setAlwaysGivingBackOneRow(giveBackRow);

            boolean passAllRows = getBoolValue(formAttributes, "passAllRows");
            groupByMeta.setPassAllRows(passAllRows);

            boolean addLineNr = getBoolValue(formAttributes, "addLineNr");
            groupByMeta.setAddingLineNrInGroup(addLineNr);

            String lineNrFieldname = (String) formAttributes.get("lineNrFieldname");
            groupByMeta.setLineNrInGroupField(lineNrFieldname != null ? lineNrFieldname : "");

            // ─── 分组字段 ─────────────────────────────────────────────────
            List<Map<String, Object>> groupFieldsData = getListValue(formAttributes, "groupFields");
            List<String> groupFieldList = new ArrayList<>(groupFieldsData.size());
            for (Map<String, Object> gf : groupFieldsData) {
                groupFieldList.add((String) gf.get("field"));
            }
            groupByMeta.setGroupField(groupFieldList.toArray(new String[0]));

            // ─── 聚合字段 ─────────────────────────────────────────────────
            List<Map<String, Object>> aggFieldsData = getListValue(formAttributes, "aggregateFields");
            int aggSize = aggFieldsData.size();
            List<String> aggregateFieldList = new ArrayList<>(aggSize);
            List<String> subjectFieldList = new ArrayList<>(aggSize);
            List<Integer> aggregateTypeList = new ArrayList<>(aggSize);
            List<String> valueFieldList = new ArrayList<>(aggSize);

            for (Map<String, Object> af : aggFieldsData) {
                aggregateFieldList.add((String) af.get("name"));
                subjectFieldList.add((String) af.get("subject"));
                valueFieldList.add((String) af.get("valueField"));

                String frontendType = (String) af.get("aggregateType");
                String kettleType = LEGACY_AGGREGATE_TYPE_ALIASES.getOrDefault(
                        frontendType,
                        frontendType
                );
                int aggregateType = GroupByMeta.getType(kettleType);
                if (aggregateType == GroupByMeta.TYPE_GROUP_NONE) {
                    throw new IllegalArgumentException(
                            "Unsupported GroupBy aggregate type: " + frontendType
                    );
                }
                aggregateTypeList.add(aggregateType);
            }

            groupByMeta.setAggregateField(aggregateFieldList.toArray(new String[0]));
            groupByMeta.setSubjectField(subjectFieldList.toArray(new String[0]));
            groupByMeta.setAggregateType(aggregateTypeList.stream().mapToInt(Integer::intValue).toArray());
            groupByMeta.setValueField(valueFieldList.toArray(new String[0]));

            // ─── 步骤元数据 ───────────────────────────────────────────────
            int parallel = getIntValue(formAttributes, Constant.ETL_PARALLEL);
            StepMeta stepMeta = new StepMeta(stepName, groupByMeta);
            if (formAttributes.containsKey("distribute")) {
                boolean distribute = getBoolValue(formAttributes, "distribute");
                stepMeta.setDistributes(distribute);
            }
            stepMeta.setCopies(parallel);

            mxGeometry geometry = cell.getGeometry();
            stepMeta.setLocation((int) geometry.getX(), (int) geometry.getY());
            stepMeta.setDraw(true);

            return new ResponseMeta(cell.getId(), stepMeta, null, null);
        } else {
            throw new UnsupportedKettleComponentException(cell.getStyle());
        }
    }

    private String resolveTempDirectory() {
        if (tempDirectory == null || tempDirectory.isBlank() || tempDirectory.contains("%%")) {
            return "%%java.io.tmpdir%%";
        }
        try {
            Files.createDirectories(Path.of(tempDirectory));
        } catch (IOException error) {
            throw new IllegalStateException("无法创建分组临时目录: " + tempDirectory, error);
        }
        return tempDirectory;
    }

    @Override
    public void callback(TransMeta transMeta, Map<String, String> idNameMapping) {
        // 分组步骤无需跨步骤连线回调
    }
}
