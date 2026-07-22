package com.nxin.framework.service.task;

import com.alibaba.fastjson2.JSON;
import com.nxin.framework.request.TaskReq;
import com.nxin.framework.response.CronTriggerRes;
import lombok.extern.slf4j.Slf4j;
import org.quartz.CronScheduleBuilder;
import org.quartz.CronTrigger;
import org.quartz.JobBuilder;
import org.quartz.JobDataMap;
import org.quartz.JobDetail;
import org.quartz.JobKey;
import org.quartz.Scheduler;
import org.quartz.SchedulerException;
import org.quartz.TriggerBuilder;
import org.quartz.TriggerKey;
import org.quartz.impl.matchers.GroupMatcher;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Set;

@Slf4j
@Service
public class ScheduleService {
    private final Scheduler scheduler;

    public ScheduleService(Scheduler scheduler) {
        this.scheduler = scheduler;
    }

    public Date createJob(TaskReq taskReq) throws SchedulerException {
        CronScheduleBuilder cronScheduleBuilder = cronSchedule(taskReq);
        CronTrigger trigger = TriggerBuilder.newTrigger()
                .withIdentity(taskReq.getId(), taskReq.getGroup())
                .withDescription(taskReq.getDescription())
                .withSchedule(cronScheduleBuilder)
                .build();
        JobDetail jobDetail = JobBuilder.newJob(EtlRunDispatchJob.class)
                .withIdentity(taskReq.getId(), taskReq.getGroup())
                .withDescription(taskReq.getDescription())
                .setJobData(new JobDataMap(JSON.parseObject(taskReq.getData())))
                .build();
        try {
            return scheduler.scheduleJob(jobDetail, trigger);
        } catch (SchedulerException e) {
            log.error(e.getMessage(), e);
            throw e;
        }
    }

    public List<CronTriggerRes> findAllCronTrigger(List<String> groupList) {
        List<CronTriggerRes> cronTriggerResList = new ArrayList<>();
        for (String group : groupList) {
            GroupMatcher<JobKey> matcher = GroupMatcher.jobGroupEquals(group);
            try {
                Set<JobKey> jobKeys = scheduler.getJobKeys(matcher);
                for (JobKey jobKey : jobKeys) {
                    JobDataMap jobDataMap = scheduler.getJobDetail(jobKey).getJobDataMap();
                    String shellPublishId = firstNonBlank(jobDataMap.getString("shellPublishId"), jobDataMap.getString("id"));
                    String shellId = jobDataMap.getString("shellId");
                    List<CronTrigger> triggers = (List<CronTrigger>) scheduler.getTriggersOfJob(jobKey);
                    if (triggers.isEmpty()) {
                        continue;
                    }
                    CronTrigger trigger = triggers.get(0);
                    CronTriggerRes cronTriggerRes = new CronTriggerRes();
                    cronTriggerRes.setTriggerKey(trigger.getKey().toString());
                    cronTriggerRes.setCron(trigger.getCronExpression());
                    cronTriggerRes.setDescription(trigger.getDescription());
                    cronTriggerRes.setMisfire(trigger.getMisfireInstruction());
                    cronTriggerRes.setName(trigger.getDescription());
                    cronTriggerRes.setState(scheduler.getTriggerState(trigger.getKey()).name());
                    cronTriggerRes.setNextFireTime(trigger.getNextFireTime());
                    cronTriggerRes.setPreviousFireTime(trigger.getPreviousFireTime());
                    cronTriggerRes.setStartTime(trigger.getStartTime());
                    cronTriggerRes.setShellPublishId(toLong(shellPublishId));
                    cronTriggerRes.setShellId(toLong(shellId));
                    cronTriggerResList.add(cronTriggerRes);
                }
            } catch (SchedulerException e) {
                log.error(e.getMessage(), e);
                return Collections.emptyList();
            }
        }
        return cronTriggerResList;
    }

    public boolean pause(TaskReq taskReq) {
        return pause(taskReq.getId(), taskReq.getGroup());
    }

    public boolean resume(TaskReq taskReq) {
        return resume(taskReq.getId(), taskReq.getGroup());
    }

    public boolean stop(TaskReq taskReq) {
        return unschedule(taskReq.getId(), taskReq.getGroup());
    }

    public Date modify(TaskReq taskReq) throws SchedulerException {
        try {
            TriggerKey triggerKey = TriggerKey.triggerKey(taskReq.getId(), taskReq.getGroup());
            CronTrigger cronTrigger = (CronTrigger) scheduler.getTrigger(triggerKey);
            CronTrigger nextTrigger = cronTrigger.getTriggerBuilder()
                    .withIdentity(triggerKey)
                    .withDescription(cronTrigger.getDescription())
                    .withSchedule(cronSchedule(taskReq))
                    .build();
            return scheduler.rescheduleJob(triggerKey, nextTrigger);
        } catch (SchedulerException e) {
            log.error(e.getMessage(), e);
            throw e;
        }
    }

    private boolean pause(String id, String group) {
        try {
            JobKey jobKey = JobKey.jobKey(id, group);
            TriggerKey triggerKey = TriggerKey.triggerKey(id, group);
            if (scheduler.checkExists(jobKey)) {
                scheduler.pauseJob(jobKey);
            }
            if (scheduler.checkExists(triggerKey)) {
                scheduler.pauseTrigger(triggerKey);
            }
            return true;
        } catch (SchedulerException e) {
            log.error(e.getMessage(), e);
            return false;
        }
    }

    private boolean resume(String id, String group) {
        try {
            JobKey jobKey = JobKey.jobKey(id, group);
            TriggerKey triggerKey = TriggerKey.triggerKey(id, group);
            if (scheduler.checkExists(jobKey)) {
                scheduler.resumeJob(jobKey);
            }
            if (scheduler.checkExists(triggerKey)) {
                scheduler.resumeTrigger(triggerKey);
            }
            return true;
        } catch (SchedulerException e) {
            log.error(e.getMessage(), e);
            return false;
        }
    }

    private boolean unschedule(String id, String group) {
        try {
            TriggerKey triggerKey = TriggerKey.triggerKey(id, group);
            JobKey jobKey = JobKey.jobKey(id, group);
            if (scheduler.checkExists(triggerKey)) {
                scheduler.pauseTrigger(triggerKey);
                scheduler.unscheduleJob(triggerKey);
            }
            if (scheduler.checkExists(jobKey)) {
                scheduler.deleteJob(jobKey);
            }
            return true;
        } catch (SchedulerException e) {
            log.error(e.getMessage(), e);
            return false;
        }
    }

    private CronScheduleBuilder cronSchedule(TaskReq taskReq) {
        String cron = convertFullWidthCron(taskReq.getCron());
        CronScheduleBuilder cronScheduleBuilder;
        try {
            cronScheduleBuilder = CronScheduleBuilder.cronSchedule(cron);
        } catch (Exception e) {
            log.error("无效的Cron表达式: {}", cron);
            throw new IllegalArgumentException("无效的Cron表达式: " + cron + "，请使用标准Cron格式（如 0 */5 * * * ?）", e);
        }
        if (taskReq.getMisfire() == null) {
            return cronScheduleBuilder.withMisfireHandlingInstructionDoNothing();
        }
        if (taskReq.getMisfire() == -1) {
            return cronScheduleBuilder.withMisfireHandlingInstructionIgnoreMisfires();
        }
        if (taskReq.getMisfire() == 1) {
            return cronScheduleBuilder.withMisfireHandlingInstructionFireAndProceed();
        }
        return cronScheduleBuilder.withMisfireHandlingInstructionDoNothing();
    }

    private Long toLong(String value) {
        return value == null || value.isBlank() ? null : Long.valueOf(value);
    }

    private String firstNonBlank(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private String convertFullWidthCron(String cron) {
        if (cron == null) return null;
        return cron.replace('？', '?')
                   .replace('，', ',')
                   .replace('＊', '*')
                   .replace('－', '-')
                   .replace('／', '/')
                   .replace('　', ' ');
    }
}
