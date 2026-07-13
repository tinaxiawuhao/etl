package com.nxin.framework.service.kettle;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.nxin.framework.entity.kettle.Shell;
import com.nxin.framework.entity.kettle.ShellPublish;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.mapper.kettle.ShellMapper;
import com.nxin.framework.mapper.kettle.ShellPublishMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.File;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ShellPublishService extends ServiceImpl<ShellPublishMapper, ShellPublish> {

    @Autowired
    private ShellPublishMapper shellPublishMapper;
    @Autowired
    private ShellMapper shellMapper;

    public ShellPublish latestDeployedByShellId(Long shellId) {
        if (shellId == null) {
            return null;
        }
        return shellPublishMapper.selectLatestByProdAndShellId(shellId);
    }

    public ShellPublish requireLatestDeployedByShellId(Long shellId) {
        ShellPublish shellPublish = latestDeployedByShellId(shellId);
        if (shellPublish == null) {
            throw new IllegalStateException("No deployed publish found for shell " + shellId);
        }
        return shellPublish;
    }

    public List<Map<String, String>> runtimeScriptXmlList(Long shellPublishId) {
        ShellPublish shellPublish = shellPublishMapper.selectById(shellPublishId);
        if (shellPublish == null) {
            throw new IllegalStateException("Shell publish not found: " + shellPublishId);
        }
        return runtimeScriptXmlList(shellPublish);
    }

    public List<Map<String, String>> latestDeployedScriptXmlList(Long shellId) {
        return runtimeScriptXmlList(requireLatestDeployedByShellId(shellId));
    }

    private List<Map<String, String>> runtimeScriptXmlList(ShellPublish shellPublish) {
        List<ShellPublish> publishes = new ArrayList<>();
        publishes.add(shellPublish);
        Set<Long> referenceIds = referenceIdSet(shellPublish.getReference());
        if (!referenceIds.isEmpty()) {
            publishes.addAll(shellPublishMapper.selectBatchIds(referenceIds));
        }
        List<Long> shellIds = publishes.stream()
                .map(ShellPublish::getShellId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        List<Shell> shells = shellIds.isEmpty() ? Collections.emptyList() : shellMapper.selectBatchIds(shellIds);
        List<Map<String, String>> payloads = scriptXmlPayloads(publishes, shells);
        if (payloads.isEmpty()) {
            throw new IllegalStateException("No executable XML found for publish " + shellPublish.getId());
        }
        return payloads;
    }

    public static List<Map<String, String>> scriptXmlPayloads(List<ShellPublish> publishes, List<Shell> shells) {
        Map<Long, ShellPublish> publishByShellId = publishes.stream()
                .filter(item -> item.getShellId() != null)
                .collect(Collectors.toMap(ShellPublish::getShellId, Function.identity(), (left, right) -> left));
        List<Map<String, String>> scriptXmlList = new ArrayList<>();
        for (Shell shell : shells) {
            ShellPublish publish = publishByShellId.get(shell.getId());
            if (publish == null || !StringUtils.hasLength(publish.getKettleXml())) {
                continue;
            }
            String suffix = Constant.JOB.equals(shell.getCategory()) ? Constant.JOB_SUFFIX : Constant.TRANS_SUFFIX;
            Map<String, String> scriptXml = new HashMap<>();
            scriptXml.put("name", shell.getId() + Constant.DOT + suffix);
            scriptXml.put("nativePath", shell.getProjectId() + File.separator + shell.getParentId() + File.separator);
            scriptXml.put("kettleXml", publish.getKettleXml());
            scriptXmlList.add(scriptXml);
        }
        return scriptXmlList;
    }

    private static Set<Long> referenceIdSet(String reference) {
        if (!StringUtils.hasLength(reference)) {
            return Collections.emptySet();
        }
        return Arrays.stream(reference.split(","))
                .filter(StringUtils::hasLength)
                .map(Long::parseLong)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }
}
