package com.nxin.framework.service.ai;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nxin.framework.entity.ai.AiIrAuditRecord;
import com.nxin.framework.mapper.ai.AiIrAuditRecordMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AiIrAuditRecordQueryService {
    @Autowired(required = false)
    private AiIrAuditRecordMapper auditRecordMapper;

    public List<AiIrAuditRecord> recent(String requestId,
                                        Long sessionId,
                                        String artifactType,
                                        int limit) {
        if (auditRecordMapper == null) {
            return List.of();
        }
        int boundedLimit = Math.max(1, Math.min(limit <= 0 ? 50 : limit, 200));
        LambdaQueryWrapper<AiIrAuditRecord> wrapper = new LambdaQueryWrapper<AiIrAuditRecord>()
                .eq(requestId != null && !requestId.isBlank(), AiIrAuditRecord::getRequestId, requestId)
                .eq(sessionId != null, AiIrAuditRecord::getSessionId, sessionId)
                .eq(artifactType != null && !artifactType.isBlank(), AiIrAuditRecord::getArtifactType, artifactType)
                .orderByDesc(AiIrAuditRecord::getId)
                .last("limit " + boundedLimit);
        return auditRecordMapper.selectList(wrapper);
    }
}
