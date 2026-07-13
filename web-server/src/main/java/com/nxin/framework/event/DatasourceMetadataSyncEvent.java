package com.nxin.framework.event;

import com.nxin.framework.entity.basic.FieldMetadata;
import com.nxin.framework.entity.basic.TableMetadata;
import org.springframework.context.ApplicationEvent;

import java.util.List;

public class DatasourceMetadataSyncEvent extends ApplicationEvent {
    private final List<TableMetadata> changedTables;
    private final List<FieldMetadata> activeFields;
    private final List<Long> inactiveTableIds;
    private final List<Long> inactiveFieldIds;
    private final String auditUser;

    public DatasourceMetadataSyncEvent(Object source,
                                       List<TableMetadata> changedTables,
                                       List<FieldMetadata> activeFields,
                                       List<Long> inactiveTableIds,
                                       List<Long> inactiveFieldIds,
                                       String auditUser) {
        super(source);
        this.changedTables = changedTables;
        this.activeFields = activeFields;
        this.inactiveTableIds = inactiveTableIds;
        this.inactiveFieldIds = inactiveFieldIds;
        this.auditUser = auditUser;
    }

    public List<TableMetadata> getChangedTables() {
        return changedTables;
    }

    public List<FieldMetadata> getActiveFields() {
        return activeFields;
    }

    public List<Long> getInactiveTableIds() {
        return inactiveTableIds;
    }

    public List<Long> getInactiveFieldIds() {
        return inactiveFieldIds;
    }

    public String getAuditUser() {
        return auditUser;
    }
}
