package com.nxin.framework.service.kettle;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.nxin.framework.entity.kettle.RunningProcess;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.mapper.kettle.RunningProcessMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class RunningProcessService extends ServiceImpl<RunningProcessMapper, RunningProcess> {
//
//    public RunningProcess one(Long id) {
//        return getBaseMapper().selectById(id);
//    }

    public RunningProcess shellId(Long shellId) {
        QueryWrapper<RunningProcess> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq(RunningProcess.SHELL_ID_COLUMN, shellId);
        queryWrapper.eq(RunningProcess.PROD_COLUMN, "1");
        return getBaseMapper().selectOne(queryWrapper);
    }

    public RunningProcess shellPublishId(Long shellPublishId) {
        QueryWrapper<RunningProcess> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq(RunningProcess.SHELL_PUBLISH_ID_COLUMN, shellPublishId);
        queryWrapper.eq(RunningProcess.PROD_COLUMN, "1");
        return getBaseMapper().selectOne(queryWrapper);
    }

    public RunningProcess instanceId(String instanceId) {
        QueryWrapper<RunningProcess> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq(RunningProcess.INSTANCE_ID_COLUMN, instanceId);
        return getBaseMapper().selectOne(queryWrapper);
    }

    public IPage<RunningProcess> page(List<Long> projectIds, String streamingOrBatch, int pageNo, int pageSize) {
        return page(projectIds, streamingOrBatch, null, pageNo, pageSize);
    }

    public IPage<RunningProcess> page(List<Long> projectIds, String streamingOrBatch, String name, int pageNo, int pageSize) {
        Page<RunningProcess> page = new Page<>(pageNo, pageSize);
        return getBaseMapper().selectStreamingRunningProcess(page, Constant.JOB, streamingOrBatch, projectIds, name);
    }
//
//    public RunningProcess save(RunningProcess runningProcess, Tenant tenant) {
//        runningProcess.setTenant(tenant);
//        return runningProcessRepository.save(runningProcess);
//    }

    public void delete(RunningProcess runningProcess) {
        getBaseMapper().deleteById(runningProcess);
    }

    public void delete(List<Long> idList) {
        getBaseMapper().deleteBatchIds(idList);
    }
}
