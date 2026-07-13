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
import com.nxin.framework.entity.kettle.AttachmentStorage;
import com.nxin.framework.entity.kettle.Shell;
import com.nxin.framework.enums.Constant;
import org.w3c.dom.Element;
import lombok.extern.slf4j.Slf4j;
import org.pentaho.di.job.JobMeta;
import org.pentaho.di.job.entries.sftp.JobEntrySFTP;
import org.pentaho.di.job.entries.sftp.SFTPClient;
import org.pentaho.di.job.entry.JobEntryCopy;
import org.springframework.util.StringUtils;

import java.io.File;
import java.io.IOException;
import java.util.Map;

@Slf4j
@Component
public class JobEntrySFTPStrategy extends AbstractJobConvertStrategy {

    @Override
    public String getCode() {
        return "JobEntrySFTP";
    }

    @Override
    public ResponseMeta parse(mxCell cell, JobMeta jobMeta) throws IOException {
        if (cell.isVertex() && "JobEntrySFTP".equalsIgnoreCase(cell.getStyle())) {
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
            boolean usePrivateKey = ftp != null && Boolean.TRUE.equals(ftp.getUsePrivateKey());
            String privateKeyPassword = ftp == null ? "" : ftp.getPrivateKeyPassword();
            String proxyHost = ftp == null ? "" : ftp.getProxyHost();
            String proxyPort = ftp == null ? "" : String.valueOf(ftp.getProxyPort());
            String proxyUsername = ftp == null ? "" : ftp.getProxyUsername();
            String proxyPassword = ftp == null ? "" : ftp.getProxyPassword();
            String proxyCategory = ftp == null ? "" : ftp.getProxyCategory();
            String remoteDirectory = (String) formAttributes.get("remoteDirectory");
            String compression = (String) formAttributes.get("compression");
            boolean remove = getBoolValue(formAttributes, "remove");
            boolean isAddResult = getBoolValue(formAttributes, "isAddResult");
            String wildcard = (String) formAttributes.get("wildcard");
            // 需要上传的文件目录，{环境目录}/工程ID/根目录ID/文件ID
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
            JobEntrySFTP jobEntrySFTP = new JobEntrySFTP();
            jobEntrySFTP.setName(name);
            jobEntrySFTP.setServerName(serverName);
            jobEntrySFTP.setServerPort(serverPort);
            jobEntrySFTP.setUserName(userName);
            jobEntrySFTP.setPassword(password);
            if (usePrivateKey) {
                String privateKeyFile = jobMeta.getVariable(Constant.SHELL_STORAGE_DIR).concat(File.separator).concat(Constant.SSH_PATH).concat(File.separator).concat(shell.getProjectId().toString()).concat(File.separator).concat(ftp.getId().toString());
                jobEntrySFTP.setKeyFilename(privateKeyFile);
                jobEntrySFTP.setKeyPassPhrase(privateKeyPassword);
                jobEntrySFTP.setUseKeyFile(usePrivateKey);
            }
            jobEntrySFTP.setCompression(compression);
            // proxy
            if (StringUtils.hasLength(proxyHost)) {
                if (SFTPClient.PROXY_TYPE_SOCKS5.equals(proxyCategory)) {
                    jobEntrySFTP.setProxyType(SFTPClient.PROXY_TYPE_SOCKS5);
                } else {
                    jobEntrySFTP.setProxyType(SFTPClient.PROXY_TYPE_HTTP);
                }
                jobEntrySFTP.setProxyHost(proxyHost);
                jobEntrySFTP.setProxyPort(proxyPort);
                jobEntrySFTP.setProxyUsername(proxyUsername);
                jobEntrySFTP.setProxyPassword(proxyPassword);
            }
            jobEntrySFTP.setScpDirectory(remoteDirectory);
            jobEntrySFTP.setWildcard(wildcard);
            jobEntrySFTP.setRemove(remove);
            jobEntrySFTP.setTargetDirectory(localDirectory);
            jobEntrySFTP.setCreateTargetFolder(false);
            jobEntrySFTP.setAddToResult(isAddResult);
            JobEntryCopy jobEntryCopy = new JobEntryCopy(jobEntrySFTP);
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
