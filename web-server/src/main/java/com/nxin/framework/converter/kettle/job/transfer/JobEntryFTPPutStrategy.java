package com.nxin.framework.converter.kettle.job.transfer;

import org.springframework.stereotype.Component;
import com.nxin.framework.converter.kettle.job.UnsupportedJobComponentException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.mxgraph.model.mxCell;
import com.mxgraph.model.mxGeometry;
import com.nxin.framework.converter.kettle.ConvertFactory;
import com.nxin.framework.converter.kettle.job.AbstractJobConvertStrategy;
import com.nxin.framework.converter.kettle.transform.ResponseMeta;
import com.nxin.framework.entity.basic.Ftp;
import com.nxin.framework.entity.kettle.Shell;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.exception.UnExecutableException;
import org.w3c.dom.Element;
import lombok.extern.slf4j.Slf4j;
import org.pentaho.di.job.JobMeta;
import org.pentaho.di.job.entries.ftp.JobEntryFTP;
import org.pentaho.di.job.entries.ftpput.JobEntryFTPPUT;
import org.pentaho.di.job.entries.sftp.SFTPClient;
import org.pentaho.di.job.entry.JobEntryCopy;
import org.springframework.util.StringUtils;

import java.io.File;
import java.io.IOException;
import java.util.Map;

@Slf4j
@Component
public class JobEntryFTPPutStrategy extends AbstractJobConvertStrategy {

    @Override
    public String getCode() {
        return "JobEntryFTPPUT";
    }

    @Override
    public ResponseMeta parse(mxCell cell, JobMeta jobMeta) throws IOException {
        if (cell.isVertex() && "JobEntryFTPPUT".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            String name = (String) formAttributes.get("name");
            Number server = (Number) formAttributes.get("server");
            Ftp ftp = resolveFtp(server);
            String serverName = ftp == null ? "" : ftp.getHost();
            String serverPort = ftp == null ? "" : String.valueOf(ftp.getPort());
            String userName = ftp == null ? "" : ftp.getUsername();
            String password = ftp == null ? "" : ftp.getPassword();
            String proxyHost = ftp == null ? "" : ftp.getProxyHost();
            String proxyPort = ftp == null ? "" : String.valueOf(ftp.getProxyPort());
            String proxyUsername = ftp == null ? "" : ftp.getProxyUsername();
            String proxyPassword = ftp == null ? "" : ftp.getProxyPassword();
            String proxyCategory = ftp == null ? "" : ftp.getProxyCategory();
            String attachmentDir = (String) formAttributes.get("attachmentDir");
            String filename = (String) formAttributes.get("filename");
            String wildcard = (String) formAttributes.get("wildcard");
            String remoteDirectory = (String) formAttributes.get("remoteDirectory");
            boolean binaryMode = getBoolValue(formAttributes, "binaryMode");
            boolean remove = getBoolValue(formAttributes, "remove");
            boolean onlyPuttingNewFiles = getBoolValue(formAttributes, "onlyPuttingNewFiles");
            String controlEncoding = (String) formAttributes.get("controlEncoding");
            int timeout = getIntValue(formAttributes, "timeout");
            JobEntryFTPPUT jobEntryFTPPUT = new JobEntryFTPPUT();
            jobEntryFTPPUT.setName(name);
            jobEntryFTPPUT.setServerName(serverName);
            jobEntryFTPPUT.setServerPort(serverPort);
            jobEntryFTPPUT.setUserName(userName);
            jobEntryFTPPUT.setPassword(password);

            // proxy
            if (StringUtils.hasLength(proxyHost)) {
                if (SFTPClient.PROXY_TYPE_SOCKS5.equals(proxyCategory)) {
                    jobEntryFTPPUT.setSocksProxyHost(proxyHost);
                    jobEntryFTPPUT.setSocksProxyPort(proxyPort);
                    jobEntryFTPPUT.setSocksProxyUsername(proxyUsername);
                    jobEntryFTPPUT.setSocksProxyPassword(proxyPassword);
                } else {
                    jobEntryFTPPUT.setProxyHost(proxyHost);
                    jobEntryFTPPUT.setProxyPort(proxyPort);
                    jobEntryFTPPUT.setProxyUsername(proxyUsername);
                    jobEntryFTPPUT.setProxyPassword(proxyPassword);
                }
            }

            jobEntryFTPPUT.setLocalDirectory(attachmentDir);
            jobEntryFTPPUT.setWildcard(wildcard);
            jobEntryFTPPUT.setRemoteDirectory(remoteDirectory);
            jobEntryFTPPUT.setBinaryMode(binaryMode);
            jobEntryFTPPUT.setRemove(remove);
            jobEntryFTPPUT.setOnlyPuttingNewFiles(onlyPuttingNewFiles);
            // 默认false
            jobEntryFTPPUT.setActiveConnection(false);
            jobEntryFTPPUT.setControlEncoding(controlEncoding);
            jobEntryFTPPUT.setTimeout(timeout);
            JobEntryCopy jobEntryCopy = new JobEntryCopy(jobEntryFTPPUT);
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
