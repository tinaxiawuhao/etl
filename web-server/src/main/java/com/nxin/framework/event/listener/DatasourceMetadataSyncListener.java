package com.nxin.framework.event.listener;

import com.nxin.framework.event.DatasourceMetadataSyncEvent;
import com.nxin.framework.service.ai.MetadataSemanticAliasService;
import com.nxin.framework.service.ai.MetadataVectorIndexService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
public class DatasourceMetadataSyncListener {
    @Autowired
    private MetadataSemanticAliasService metadataSemanticAliasService;
    @Autowired
    private MetadataVectorIndexService metadataVectorIndexService;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handle(DatasourceMetadataSyncEvent event) {
        try {
            metadataSemanticAliasService.generateForTables(event.getChangedTables(), event.getActiveFields(), event.getAuditUser());
            metadataVectorIndexService.syncTables(event.getChangedTables());
            metadataVectorIndexService.syncFields(event.getChangedTables(), event.getActiveFields());
            metadataVectorIndexService.deleteTables(event.getInactiveTableIds());
            metadataVectorIndexService.deleteFields(event.getInactiveFieldIds());
            log.info("AI元数据索引同步完成, changedTables={}, fields={}, inactiveTables={}, inactiveFields={}",
                    event.getChangedTables().size(), event.getActiveFields().size(),
                    event.getInactiveTableIds().size(), event.getInactiveFieldIds().size());
        } catch (Exception error) {
            log.error("AI元数据索引同步失败, 元数据表字段已提交，不回滚提取结果", error);
        }
    }
}
