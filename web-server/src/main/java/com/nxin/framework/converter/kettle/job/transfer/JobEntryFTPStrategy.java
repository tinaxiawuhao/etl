package com.nxin.framework.converter.kettle.job.transfer;

import org.springframework.stereotype.Component;
import com.nxin.framework.converter.kettle.job.UnsupportedJobComponentException;
import com.alibaba.fastjson.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.mxgraph.model.mxCell;
import com.mxgraph.model.mxGeometry;
import com.nxin.framework.converter.kettle.ConvertFactory;
import com.nxin.framework.converter.kettle.job.AbstractJobConvertStrategy;
import com.nxin.framework.converter.kettle.transform.ResponseMeta;
import com.nxin.framework.entity.basic.Ftp;
import com.nxin.framework.entity.kettle.Shell;
import com.nxin.framework.entity.kettle.AttachmentStorage;
import com.nxin.framework.enums.Constant;
import org.w3c.dom.Element;
import lombok.extern.slf4j.Slf4j;
import org.pentaho.di.job.JobMeta;
import org.pentaho.di.job.entries.ftp.JobEntryFTP;
import org.pentaho.di.job.entries.sftp.SFTPClient;
import org.pentaho.di.job.entry.JobEntryCopy;
import org.springframework.util.StringUtils;

import java.io.File;
import java.io.IOException;
import java.util.Map;

@Slf4j
@Component
public class JobEntryFTPStrategy extends AbstractJobConvertStrategy {

    @Override
    public String getCode() {
        return "JobEntryFTP";
    }

    @Override
    public ResponseMeta parse(mxCell cell, JobMeta jobMeta) throws IOException {
        if (cell.isVertex() && "JobEntryFTP".equalsIgnoreCase(cell.getStyle())) {
            Element value = (Element) cell.getValue();
            Map<String, Object> formAttributes = objectMapper.readValue(value.getAttribute("form"), new TypeReference<Map<String, Object>>() {
            });
            // basic
            String name = (String) formAttributes.get("name");
            // 本地目录，路径：~/attachment/{projectId}/{脚本所在目录ID}/{脚本ID}
            Shell shell = JSON.parseObject(jobMeta.getVariable(Constant.SHELL_INFO), Shell.class);
            String localDirectory = ConvertFactory.getVariable().get(Constant.VAR_DOWNLOAD_DIR).toString() + shell.getProjectId() + File.separator + shell.getParentId() + File.separator + shell.getId() + File.separator + cell.getId();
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
            attachmentStorage.setCategory(Constant.ATTACHMENT_CATEGORY_DOWNLOAD);
            attachmentStorage.setStorageDir(localDirectory);
            attachmentStorage.setStorageDirRelative(Constant.FILE_SEPARATOR + shell.getProjectId() + Constant.FILE_SEPARATOR + shell.getParentId() + Constant.FILE_SEPARATOR + shell.getId() + Constant.FILE_SEPARATOR + cell.getId());

            getAttachmentStorageService().saveOrUpdate(attachmentStorage);
            boolean binaryMode = getBoolValue(formAttributes, "binaryMode");
            // remote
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
            String wildcard = (String) formAttributes.get("wildcard");
            String remoteDirectory = (String) formAttributes.get("remoteDirectory");
            String remoteTargetDirectory = (String) formAttributes.get("remoteTargetDirectory");
            boolean remove = getBoolValue(formAttributes, "remove");
            String controlEncoding = (String) formAttributes.get("controlEncoding");
            int timeout = getIntValue(formAttributes, "timeout");

            // local
            String existFile = (String) formAttributes.get("existFile");
            boolean includeDate = getBoolValue(formAttributes, "includeDate");
            boolean includeTime = getBoolValue(formAttributes, "includeTime");
            String dateFormat = (String) formAttributes.get("dateFormat");
            boolean includeDateInExtension = getBoolValue(formAttributes, "includeDateInExtension");
            boolean appendFilename = getBoolValue(formAttributes, "appendFilename");

            JobEntryFTP jobEntryFTP = new JobEntryFTP();
            jobEntryFTP.setName(name);
            jobEntryFTP.setBinaryMode(binaryMode);
            // 默认false
            jobEntryFTP.setActiveConnection(false);

            jobEntryFTP.setServerName(serverName);
            jobEntryFTP.setPort(serverPort);
            jobEntryFTP.setUserName(userName);
            jobEntryFTP.setPassword(password);
            if (StringUtils.hasLength(proxyHost)) {
                if (SFTPClient.PROXY_TYPE_SOCKS5.equals(proxyCategory)) {
                    jobEntryFTP.setSocksProxyHost(proxyHost);
                    jobEntryFTP.setSocksProxyPort(proxyPort);
                    jobEntryFTP.setSocksProxyUsername(proxyUsername);
                    jobEntryFTP.setSocksProxyPassword(proxyPassword);
                } else {
                    jobEntryFTP.setProxyHost(proxyHost);
                    jobEntryFTP.setProxyPort(proxyPort);
                    jobEntryFTP.setProxyUsername(proxyUsername);
                    jobEntryFTP.setProxyPassword(proxyPassword);
                }
            }
            jobEntryFTP.setFtpDirectory(remoteDirectory);
            jobEntryFTP.setWildcard(wildcard);
            jobEntryFTP.setTargetDirectory(localDirectory);
            if (StringUtils.hasLength(remoteTargetDirectory)) {
                jobEntryFTP.setMoveFiles(true);
                jobEntryFTP.setCreateMoveFolder(true);
            }
            jobEntryFTP.setMoveToDirectory(remoteTargetDirectory);
            jobEntryFTP.setRemove(remove);
            jobEntryFTP.setControlEncoding(controlEncoding);
            jobEntryFTP.setTimeout(timeout);
            if (StringUtils.hasLength(existFile)) {
                jobEntryFTP.setOnlyGettingNewFiles(true);
                int strategy = Integer.parseInt(existFile);
                if ( strategy == 0 ) {
                    jobEntryFTP.ifFileExists = jobEntryFTP.ifFileExistsSkip;
                    jobEntryFTP.SifFileExists = jobEntryFTP.SifFileExistsSkip;
                } else if ( strategy == 1 ) {
                    jobEntryFTP.ifFileExists = jobEntryFTP.ifFileExistsCreateUniq;
                    jobEntryFTP.SifFileExists = jobEntryFTP.SifFileExistsCreateUniq;
                } else {
                    jobEntryFTP.ifFileExists = jobEntryFTP.ifFileExistsFail;
                    jobEntryFTP.SifFileExists = jobEntryFTP.SifFileExistsFail;
                }
            }
            jobEntryFTP.setDateInFilename(includeDate);
            jobEntryFTP.setTimeInFilename(includeTime);
            if (!includeDate && !includeTime) {
                jobEntryFTP.setSpecifyFormat(true);
                jobEntryFTP.setDateTimeFormat(dateFormat);
            }
            jobEntryFTP.setAddDateBeforeExtension(includeDateInExtension);
            jobEntryFTP.setAddToResult(appendFilename);
            JobEntryCopy jobEntryCopy = new JobEntryCopy(jobEntryFTP);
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
