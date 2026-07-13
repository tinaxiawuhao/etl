package com.nxin.framework.service.kettle;

import com.nxin.framework.entity.kettle.Shell;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.exception.FileNotExistedException;
import com.nxin.framework.mapper.kettle.ShellMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Set;

@Service
public class RuntimeScriptFileService {

    @Value("${dev.dir}")
    private String devDir;

    @Autowired
    private ShellMapper shellMapper;

    public void prepareReferencedScripts(String referenceIds) {
        if (!StringUtils.hasLength(referenceIds)) {
            return;
        }
        Arrays.stream(referenceIds.split(","))
                .filter(StringUtils::hasLength)
                .map(Long::parseLong)
                .forEach(this::writeScriptFile);
    }

    public void prepareReferencedScripts(Set<Long> referenceIds) {
        if (referenceIds == null || referenceIds.isEmpty()) {
            return;
        }
        referenceIds.forEach(this::writeScriptFile);
    }

    private void writeScriptFile(Long shellId) {
        Shell shell = shellMapper.selectById(shellId);
        if (shell == null || !Constant.ACTIVE.equals(shell.getStatus()) || !StringUtils.hasLength(shell.getKettleXml())) {
            throw new FileNotExistedException(String.valueOf(shellId));
        }
        Path scriptPath = scriptPath(shell);
        try {
            Files.createDirectories(scriptPath.getParent());
            Files.writeString(scriptPath, shell.getKettleXml(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new FileNotExistedException(String.valueOf(shellId));
        }
    }

    private Path scriptPath(Shell shell) {
        String suffix = Constant.JOB.equals(shell.getCategory()) ? Constant.JOB_SUFFIX : Constant.TRANS_SUFFIX;
        return Path.of(
                devDir,
                String.valueOf(shell.getProjectId()),
                String.valueOf(shell.getParentId()),
                shell.getId() + Constant.DOT + suffix);
    }
}
