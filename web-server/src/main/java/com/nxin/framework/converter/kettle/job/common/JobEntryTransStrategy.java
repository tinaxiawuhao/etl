package com.nxin.framework.converter.kettle.job.common;

import org.springframework.stereotype.Component;
import com.nxin.framework.converter.kettle.job.UnsupportedJobComponentException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.mxgraph.model.mxCell;
import com.mxgraph.model.mxGeometry;
import com.nxin.framework.converter.kettle.job.AbstractJobConvertStrategy;
import com.nxin.framework.converter.kettle.transform.ResponseMeta;
import com.nxin.framework.entity.kettle.Shell;
import com.nxin.framework.enums.Constant;
import org.w3c.dom.Element;
import lombok.extern.slf4j.Slf4j;
import org.pentaho.di.core.ObjectLocationSpecificationMethod;
import org.pentaho.di.job.JobMeta;
import org.pentaho.di.job.entries.trans.JobEntryTrans;
import org.pentaho.di.job.entry.JobEntryCopy;
import org.springframework.util.StringUtils;

import java.io.File;
import java.io.IOException;
import java.util.*;

@Slf4j
@Component
public class JobEntryTransStrategy extends AbstractJobConvertStrategy {

    @Override
    public String getCode() {
        return "JobEntryTrans";
    }

    @Override
    public ResponseMeta parse(mxCell cell, JobMeta jobMeta) throws IOException {
        if (cell.isVertex() && "JobEntryTrans".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            String name = (String) formAttributes.get("name");
            Number shellId = (Number) formAttributes.get("shellId");
            List<String> arguments = new ArrayList<>(0);
            List<String> parameters = new ArrayList<>(0);
            List<String> parameterFieldNames = new ArrayList<>(0);
            List<String> parameterValues = new ArrayList<>(0);
            JobEntryTrans jobEntryTrans = new JobEntryTrans(name);
            jobEntryTrans.setSpecificationMethod(ObjectLocationSpecificationMethod.FILENAME);
            if (formAttributes.containsKey("executeEachRow")) {
                jobEntryTrans.execPerRow = getBoolValue(formAttributes, "executeEachRow");
            }
            if (formAttributes.containsKey("clearRecords")) {
                jobEntryTrans.clearResultRows = getBoolValue(formAttributes, "clearRecords");
            }
            if (formAttributes.containsKey("clearFileRecords")) {
                jobEntryTrans.clearResultFiles = getBoolValue(formAttributes, "clearFileRecords");
            }
            if (formAttributes.containsKey("waitRemoteFinished")) {
                jobEntryTrans.waitingToFinish = getBoolValue(formAttributes, "waitRemoteFinished");
            }
            if (formAttributes.containsKey("notice")) {
                jobEntryTrans.followingAbortRemotely = getBoolValue(formAttributes, "notice");
            }

            List<Map<String, String>> resultArguments = getListValue(formAttributes, "resultArguments");
            for (Map<String, String> resultArgument : resultArguments) {
                arguments.add(resultArgument.get("argument"));
            }
            if (formAttributes.containsKey("argFromPrevious")) {
                jobEntryTrans.argFromPrevious = getBoolValue(formAttributes, "argFromPrevious");
            }
            if (!arguments.isEmpty()) {
                jobEntryTrans.arguments = arguments.toArray(new String[0]);
            } else {
                jobEntryTrans.arguments = new String[0];
            }
            List<Map<String, String>> nameArguments = getListValue(formAttributes, "nameArguments");
            for (Map<String, String> nameArgument : nameArguments) {
                parameters.add(nameArgument.get("name"));
                parameterFieldNames.add(nameArgument.get("field"));
                parameterValues.add(nameArgument.get("value"));
            }
            if (formAttributes.containsKey("paramsFromPrevious")) {
                jobEntryTrans.paramsFromPrevious = getBoolValue(formAttributes, "paramsFromPrevious");
            }
            if (formAttributes.containsKey("passingAllParameters")) {
                jobEntryTrans.setPassingAllParameters(getBoolValue(formAttributes, "passingAllParameters"));
            }
            if (!parameters.isEmpty()) {
                jobEntryTrans.parameters = parameters.toArray(new String[0]);
                jobEntryTrans.parameterFieldNames = parameterFieldNames.toArray(new String[0]);
                jobEntryTrans.parameterValues = parameterValues.toArray(new String[0]);
            } else {
                jobEntryTrans.parameters = new String[0];
                jobEntryTrans.parameterFieldNames = new String[0];
                jobEntryTrans.parameterValues = new String[0];
            }
            Shell transformShell = getShellMapper().selectById(shellId.longValue());
            if (transformShell.getExecutable()) {
                String dir = jobMeta.getVariable(Constant.SHELL_STORAGE_DIR);
                jobEntryTrans.setFileName(dir + File.separator + transformShell.getProjectId() + File.separator + transformShell.getParentId() + File.separator + transformShell.getId() + Constant.DOT + Constant.TRANS_SUFFIX);
            }
            JobEntryCopy jobEntryCopy = new JobEntryCopy(jobEntryTrans);
            mxGeometry geometry = cell.getGeometry();
            jobEntryCopy.setLocation((int) geometry.getX(), (int) geometry.getY());
            jobEntryCopy.setDrawn();
            if (formAttributes.containsKey(Constant.ETL_PARALLEL)) {
                boolean parallel = getBoolValue(formAttributes, Constant.ETL_PARALLEL);
                jobEntryCopy.setLaunchingInParallel(parallel);
            }
            Set<Long> references = new HashSet<>(0);
            if (StringUtils.hasLength(transformShell.getReference())) {
                Arrays.stream(transformShell.getReference().split(",")).forEach(id -> {
                    references.add(Long.parseLong(id));
                });
            }
            references.add(transformShell.getId());
            return new ResponseMeta(cell.getId(), jobEntryCopy, null, references);
        } else {
            throw new UnsupportedJobComponentException(cell.getStyle());
        }
    }

    @Override
    public void callback(JobMeta jobMeta) {

    }
}
