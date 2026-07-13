package com.nxin.framework.converter.kettle.job;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mxgraph.model.mxCell;
import com.nxin.framework.mapper.kettle.ShellMapper;
import com.nxin.framework.entity.basic.Ftp;
import com.nxin.framework.converter.kettle.transform.ResponseMeta;
import com.nxin.framework.service.basic.FtpService;
import com.nxin.framework.service.kettle.AttachmentStorageService;
import org.pentaho.di.job.JobMeta;
import org.springframework.beans.factory.annotation.Autowired;

import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public abstract class AbstractJobConvertStrategy implements JobConvertStrategy {

    protected ObjectMapper objectMapper = new ObjectMapper();

    // ─── 安全取值工具方法 ─────────────────────────────────────────────────────

    /** 安全获取 int 值，null 时返回默认值 0 */
    protected static int getIntValue(Map<String, Object> map, String key) {
        return getIntValue(map, key, 0);
    }

    /** 安全获取 int 值，null 时返回指定默认值 */
    protected static int getIntValue(Map<String, Object> map, String key, int defaultValue) {
        Object val = map.get(key);
        if (val == null) return defaultValue;
        if (val instanceof Number) return ((Number) val).intValue();
        try { return Integer.parseInt(val.toString()); } catch (NumberFormatException e) { return defaultValue; }
    }

    /** 安全获取 boolean 值，null 时返回默认值 false */
    protected static boolean getBoolValue(Map<String, Object> map, String key) {
        return getBoolValue(map, key, false);
    }

    /** 安全获取 boolean 值，null 时返回指定默认值 */
    protected static boolean getBoolValue(Map<String, Object> map, String key, boolean defaultValue) {
        Object val = map.get(key);
        if (val == null) return defaultValue;
        if (val instanceof Boolean) return (Boolean) val;
        return Boolean.parseBoolean(val.toString());
    }

    /** 安全获取 String 值，null 时返回空字符串 */
    protected static String getStringValue(Map<String, Object> map, String key) {
        return getStringValue(map, key, "");
    }

    /** 安全获取 String 值，null 时返回指定默认值 */
    protected static String getStringValue(Map<String, Object> map, String key, String defaultValue) {
        Object val = map.get(key);
        return val != null ? val.toString() : defaultValue;
    }

    /** 安全获取 List，null 时返回空列表 */
    @SuppressWarnings("unchecked")
    protected static <T> List<T> getListValue(Map<String, Object> map, String key) {
        Object val = map.get(key);
        if (val instanceof List) return (List<T>) val;
        return Collections.emptyList();
    }

    private ShellMapper shellMapper;

    private FtpService ftpService;

    private AttachmentStorageService attachmentStorageService;

    private final ThreadLocal<Map<String, Object>> jobVariableHolder = ThreadLocal.withInitial(HashMap::new);

    public ShellMapper getShellMapper() {
        return shellMapper;
    }

    @Autowired
    public void setShellMapper(ShellMapper shellMapper) {
        this.shellMapper = shellMapper;
    }

    public FtpService getFtpService() {
        return ftpService;
    }

    @Autowired
    public void setFtpService(FtpService ftpService) {
        this.ftpService = ftpService;
    }

    public AttachmentStorageService getAttachmentStorageService() {
        return attachmentStorageService;
    }

    @Autowired
    public void setAttachmentStorageService(AttachmentStorageService attachmentStorageService) {
        this.attachmentStorageService = attachmentStorageService;
    }

    protected Map<String, Object> getJobVariable() {
        return jobVariableHolder.get();
    }

    protected Ftp resolveFtp(Number id) {
        if (id == null || id.longValue() <= 0 || ftpService == null) {
            return null;
        }
        return ftpService.one(id.longValue());
    }

    public void clearJobVariable() {
        jobVariableHolder.remove();
    }

    @Override
    public abstract String getCode();

    /**
     * mxgraph生成kettle组件
     *
     * @param cell
     * @param jobMeta
     * @return
     * @throws IOException
     */
    @Override
    public abstract ResponseMeta parse(mxCell cell, JobMeta jobMeta) throws IOException;

    @Override
    public abstract void callback(JobMeta jobMeta);
}
