package com.nxin.framework.controller.analytics;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import com.nxin.framework.response.CronTriggerRes;
import com.nxin.framework.security.permission.PermissionQueryService;
import com.nxin.framework.service.analytics.AnalyticsOverviewService;
import com.nxin.framework.service.task.ScheduleService;
import com.nxin.framework.vo.analytics.AnalyticsOverviewVo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@SaCheckPermission(value = {"ROOT", "BATCH", "STREAMING", "PROCESS", "LOG"}, mode = SaMode.OR)
@RestController
public class AnalyticsController {
    @Autowired
    private AnalyticsOverviewService analyticsOverviewService;
    @Autowired
    private PermissionQueryService permissionQueryService;
    @Autowired
    private ScheduleService scheduleService;

    @GetMapping("/analytics/overview")
    public ResponseEntity<AnalyticsOverviewVo> overview() {
        List<Long> projectIds = permissionQueryService.readableProjectIds();
        AnalyticsOverviewVo overview = analyticsOverviewService.overview(projectIds, upcomingTriggers(projectIds));
        return ResponseEntity.ok(overview);
    }

    private List<CronTriggerRes> upcomingTriggers(List<Long> projectIds) {
        if (projectIds == null || projectIds.isEmpty()) {
            return Collections.emptyList();
        }
        return scheduleService.findAllCronTrigger(projectIds.stream().map(String::valueOf).collect(Collectors.toList()));
    }
}
