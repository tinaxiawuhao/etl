package com.nxin.framework.log;

import java.util.Optional;

public interface TaskLogStorageService {

    void save(TaskLogRecord record);

    Optional<TaskLogRecord> findByEtlRunId(Long etlRunId);
}
