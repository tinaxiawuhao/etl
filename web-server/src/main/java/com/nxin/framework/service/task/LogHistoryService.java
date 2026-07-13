package com.nxin.framework.service.task;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.nxin.framework.entity.task.LogHistory;
import com.nxin.framework.mapper.task.LogHistoryMapper;
import org.springframework.stereotype.Service;

@Service
public class LogHistoryService extends ServiceImpl<LogHistoryMapper, LogHistory> {
}
