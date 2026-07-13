package com.nxin.framework.converter.kettle.job.transfer;

import org.springframework.stereotype.Component;
import com.nxin.framework.converter.kettle.job.UnsupportedJobComponentException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.mxgraph.model.mxCell;
import com.mxgraph.model.mxGeometry;
import com.nxin.framework.converter.kettle.job.AbstractJobConvertStrategy;
import com.nxin.framework.converter.kettle.transform.ResponseMeta;
import com.nxin.framework.enums.Constant;
import org.w3c.dom.Element;
import lombok.extern.slf4j.Slf4j;
import org.pentaho.di.core.ResultFile;
import org.pentaho.di.job.JobMeta;
import org.pentaho.di.job.entries.mail.JobEntryMail;
import org.pentaho.di.job.entry.JobEntryCopy;

import java.io.IOException;
import java.util.Map;

@Slf4j
@Component
public class JobEntryMailStrategy extends AbstractJobConvertStrategy {

    @Override
    public String getCode() {
        return "JobEntryMail";
    }

    @Override
    public ResponseMeta parse(mxCell cell, JobMeta jobMeta) throws IOException {
        if (cell.isVertex() && "JobEntryMail".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            String name = (String) formAttributes.get("name");
            String destination = (String) formAttributes.get("destination");
            String destinationCc = (String) formAttributes.get("destinationCc");
            String destinationBCc = (String) formAttributes.get("destinationBCc");
            String replyAddress = (String) formAttributes.get("replyAddress");
            String replyName = (String) formAttributes.get("replyName");
            String replyToAddresses = (String) formAttributes.get("replyToAddresses");
            String contactPerson = (String) formAttributes.get("contactPerson");
            String contactPhone = (String) formAttributes.get("contactPhone");
            String server = (String) formAttributes.get("server");
            String port = (String) formAttributes.get("port");
            boolean usingAuthentication = getBoolValue(formAttributes, "usingAuthentication");
            boolean usingSecureAuthentication = getBoolValue(formAttributes, "usingSecureAuthentication");
            boolean includeDate = getBoolValue(formAttributes, "includeDate");
            boolean useHTML = getBoolValue(formAttributes, "useHTML");
            boolean includingFiles = getBoolValue(formAttributes, "includingFiles");
            boolean onlySendComment = getBoolValue(formAttributes, "onlySendComment");
            String authenticationUser = (String) formAttributes.get("authenticationUser");
            String authenticationPassword = (String) formAttributes.get("authenticationPassword");
            String secureConnectionType = (String) formAttributes.get("secureConnectionType");
            String subject = (String) formAttributes.get("subject");
            String comment = (String) formAttributes.get("comment");
            JobEntryMail jobEntryMail = new JobEntryMail();
            jobEntryMail.setName(name);
            jobEntryMail.setDestination(destination);
            jobEntryMail.setDestinationCc(destinationCc);
            jobEntryMail.setDestinationBCc(destinationBCc);
            jobEntryMail.setReplyAddress(replyAddress);
            jobEntryMail.setReplyName(replyName);
            jobEntryMail.setReplyToAddresses(replyToAddresses);
            jobEntryMail.setContactPerson(contactPerson);
            jobEntryMail.setContactPhone(contactPhone);
            jobEntryMail.setServer(server);
            jobEntryMail.setPort(port);
            jobEntryMail.setUsingAuthentication(usingAuthentication);
            jobEntryMail.setUsingSecureAuthentication(usingSecureAuthentication);
            jobEntryMail.setIncludeDate(includeDate);
            jobEntryMail.setUseHTML(useHTML);
            jobEntryMail.setIncludingFiles(includingFiles);
            jobEntryMail.setOnlySendComment(onlySendComment);
            jobEntryMail.setAuthenticationUser(authenticationUser);
            jobEntryMail.setAuthenticationPassword(authenticationPassword);
            jobEntryMail.setSecureConnectionType(secureConnectionType);
            jobEntryMail.setSubject(subject);
            jobEntryMail.setComment(comment);
            jobEntryMail.setFileType(new int[]{ResultFile.FILE_TYPE_GENERAL});
            JobEntryCopy jobEntryCopy = new JobEntryCopy(jobEntryMail);
            mxGeometry geometry = cell.getGeometry();
            jobEntryCopy.setLocation((int) geometry.getX(), (int) geometry.getY());
            jobEntryCopy.setDrawn();
            if (formAttributes.containsKey(Constant.ETL_PARALLEL)) {
                boolean parallel = getBoolValue(formAttributes, Constant.ETL_PARALLEL);
                jobEntryCopy.setLaunchingInParallel(parallel);
            }
            return new ResponseMeta(cell.getId(), jobEntryCopy, null, null);
        } else {
            throw new UnsupportedJobComponentException(cell.getStyle());
        }
    }

    @Override
    public void callback(JobMeta jobMeta) {

    }
}
