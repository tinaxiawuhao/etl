package com.nxin.framework.service.kettle;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.nxin.framework.entity.kettle.Shell;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.exception.ConvertException;
import com.nxin.framework.exception.XmlParseException;
import com.nxin.framework.mapper.kettle.ShellMapper;
import com.nxin.framework.security.auth.LoginContext;
import com.nxin.framework.security.permission.PermissionService;
import com.nxin.framework.security.permission.ResourcePrivilege;
import com.nxin.framework.service.lineage.LineageAnalysisService;
import org.pentaho.di.core.exception.KettleException;
import org.pentaho.di.job.JobMeta;
import org.pentaho.di.trans.TransMeta;
import org.pentaho.di.trans.step.StepMeta;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.dao.OptimisticLockingFailureException;

import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class ShellService extends ServiceImpl<ShellMapper, Shell> {

    @Autowired
    private KettleGeneratorService kettleGeneratorService;
    @Autowired
    private LoginContext loginContext;
    @Autowired
    private PermissionService permissionService;
    @Autowired
    private LineageAnalysisService lineageAnalysisService;
    @Autowired
    private ShellStepFieldMetadataService shellStepFieldMetadataService;

    public Shell one(Long id) {
        Shell shell = getBaseMapper().selectById(id);
        if (shell == null || !permissionService.hasPermission(shell.getProjectId().toString(), Constant.RESOURCE_CATEGORY_PROJECT, Constant.RESOURCE_LEVEL_BUSINESS, ResourcePrivilege.READ)) {
            return null;
        }
        return shell;
    }

    public Shell activeById(Long id) {
        LambdaQueryWrapper<Shell> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(Shell::getId, id);
        queryWrapper.eq(Shell::getStatus, Constant.ACTIVE);
        return getBaseMapper().selectOne(queryWrapper);
    }

    public List<Shell> all(Long projectId, Long parentId) {
        LambdaQueryWrapper<Shell> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(Shell::getStatus, Constant.ACTIVE);
        queryWrapper.eq(Shell::getProjectId, projectId);
        if (parentId != null && parentId > 0) {
            queryWrapper.eq(Shell::getParentId, parentId);
        } else {
            queryWrapper.and(w -> w.isNull(Shell::getParentId).or().eq(Shell::getParentId, 0));
        }
        queryWrapper.orderByDesc(Shell::getCreateTime);
        return getBaseMapper().selectList(queryWrapper);
    }

    @Transactional
    public boolean save(Shell shell) {
        TransMeta transMeta = null;
        Map<String, String> idNameMapping = null;
        if (StringUtils.hasLength(shell.getContent())) {
            shell.setStreaming(Constant.BATCH);
            if (Constant.TRANSFORM.equals(shell.getCategory())) {
                Map<String, Object> transResult = kettleGeneratorService.getTransMeta(shell, false);
                transMeta = (TransMeta) transResult.get("transMeta");
                @SuppressWarnings("unchecked")
                Map<String, String> generatedIdNameMapping = (Map<String, String>) transResult.get("idNameMapping");
                idNameMapping = generatedIdNameMapping;
                StepMeta[] stepMetas = transMeta.getStepsArray();
                for (StepMeta stepMeta : stepMetas) {
                    if (Constant.STREAMING_STEP.contains(stepMeta.getTypeId())) {
                        shell.setStreaming(Constant.STREAMING);
                        break;
                    }
                }
                shell.setGraphXml(shell.getContent());
                try {
                    shell.setKettleXml(xml(transMeta));
                } catch (KettleException e) {
                    throw new XmlParseException();
                }
                shell.setReference((String) transResult.get("referenceIds"));
                shell.setExecutable(true);
            } else if (Constant.JOB.equals(shell.getCategory())) {
                Map<String, Object> jobResult;
                try {
                    jobResult = kettleGeneratorService.getJobMeta(shell, false);
                } catch (Exception e) {
                    throw new ConvertException(e.getMessage());
                }
                JobMeta jobMeta = (JobMeta) jobResult.get("jobMeta");
                String reference = (String) jobResult.get("referenceIds");
                if (StringUtils.hasLength(reference)) {
                    String[] references = reference.split(",");
                    for (String referenceId : references) {
                        if (!StringUtils.hasLength(referenceId)) {
                            continue;
                        }
                        Shell referenceShell;
                        try {
                            referenceShell = one(Long.parseLong(referenceId.trim()));
                        } catch (NumberFormatException e) {
                            throw new ConvertException("无效的脚本引用: " + referenceId);
                        }
                        if (referenceShell == null) {
                            throw new ConvertException("脚本引用不存在或无权限: " + referenceId);
                        }
                        if (Constant.STREAMING.equals(referenceShell.getStreaming())) {
                            shell.setStreaming(Constant.STREAMING);
                        }
                    }
                }
                shell.setGraphXml(shell.getContent());
                try {
                    shell.setKettleXml(xml(jobMeta));
                } catch (KettleException e) {
                    throw new XmlParseException();
                }
                shell.setReference((String) jobResult.get("referenceIds"));
                shell.setExecutable(true);
            }
        }
        int upsert;
        if (shell.getId() != null) {
            shell.setModifier(loginContext.currentUsername());
            upsert = getBaseMapper().updateById(shell);
        } else {
            shell.setStatus(Constant.ACTIVE);
            shell.setCreator(loginContext.currentUsername());
            shell.setVersion(1);
            upsert = getBaseMapper().insert(shell);
        }
        if (upsert > 0 && shell.getExecutable() != null && shell.getExecutable()
                && Constant.TRANSFORM.equals(shell.getCategory())) {
            shellStepFieldMetadataService.refreshShellMetadata(shell, transMeta, idNameMapping);
        }
        if (upsert > 0 && shell.getExecutable() != null && shell.getExecutable()
                && (Constant.TRANSFORM.equals(shell.getCategory()) || Constant.JOB.equals(shell.getCategory()))) {
            lineageAnalysisService.refreshShell(shell.getId());
        }
        return upsert > 0;
    }

    @Transactional
    public Shell saveContent(Long id, String content, Integer expectedVersion) {
        Shell persisted = activeById(id);
        if (persisted == null) {
            return null;
        }
        permissionService.checkPermission(
                persisted.getProjectId().toString(),
                Constant.RESOURCE_CATEGORY_PROJECT,
                Constant.RESOURCE_LEVEL_BUSINESS,
                ResourcePrivilege.WRITE
        );
        if (!Objects.equals(persisted.getVersion(), expectedVersion)) {
            throw new OptimisticLockingFailureException("脚本已被其他页面修改");
        }
        persisted.setContent(content);
        if (!save(persisted)) {
            throw new OptimisticLockingFailureException("脚本版本冲突");
        }
        return persisted;
    }

    @Transactional
    public void move(long parentId, List<Long> idList) {
        LambdaUpdateWrapper<Shell> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(Shell::getStatus, Constant.ACTIVE);
        updateWrapper.in(Shell::getId, idList);
        updateWrapper.set(Shell::getParentId, parentId > 0 ? parentId : null);
        getBaseMapper().update(updateWrapper);
    }

    public void delete(Long projectId, List<Long> idList) {
        LambdaUpdateWrapper<Shell> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(Shell::getStatus, Constant.ACTIVE);
        updateWrapper.eq(Shell::getProjectId, projectId);
        if (!idList.isEmpty()) {
            updateWrapper.in(Shell::getId, idList);
        }
        updateWrapper.set(Shell::getStatus, Constant.INACTIVE);
        getBaseMapper().update(updateWrapper);
    }

    private String xml(org.pentaho.di.base.AbstractMeta meta) throws KettleException {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" + meta.getXML();
    }
}
