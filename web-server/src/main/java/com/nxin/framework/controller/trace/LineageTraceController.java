package com.nxin.framework.controller.trace;

import com.nxin.framework.dto.trace.TraceRunQueryDto;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.security.permission.LineageAssetProjectPermissionResolver;
import com.nxin.framework.security.permission.LineageRunProjectPermissionResolver;
import com.nxin.framework.security.permission.RequireResourcePermission;
import com.nxin.framework.service.trace.LineageTraceService;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@SaCheckPermission(value = {"ROOT", "TRACE"}, mode = SaMode.OR)
public class LineageTraceController {
    @Autowired
    private LineageTraceService lineageTraceService;

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#dto.projectId")
    @PostMapping("/trace/runs")
    public ResponseEntity<?> runs(@RequestBody TraceRunQueryDto dto) {
        return ResponseEntity.ok(lineageTraceService.pageRuns(dto));
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#runId", resolver = LineageRunProjectPermissionResolver.class)
    @GetMapping("/trace/run/{runId}")
    public ResponseEntity<?> detail(@PathVariable Long runId) {
        return ResponseEntity.ok(lineageTraceService.detail(runId));
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#runId", resolver = LineageRunProjectPermissionResolver.class)
    @GetMapping("/trace/run/{runId}/fields")
    public ResponseEntity<?> fields(@PathVariable Long runId) {
        return ResponseEntity.ok(lineageTraceService.runFields(runId));
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#assetId", resolver = LineageAssetProjectPermissionResolver.class)
    @GetMapping("/trace/asset/{assetId}")
    public ResponseEntity<?> assetTrace(@PathVariable Long assetId,
                                        @RequestParam(defaultValue = "1") int depth,
                                        @RequestParam(defaultValue = "1") int pageNo,
                                        @RequestParam(defaultValue = "10") int pageSize) {
        return ResponseEntity.ok(lineageTraceService.assetTrace(assetId, depth, pageNo, pageSize));
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#assetId", resolver = LineageAssetProjectPermissionResolver.class)
    @PostMapping("/trace/asset/{assetId}/runs")
    public ResponseEntity<?> assetRuns(@PathVariable Long assetId, @RequestBody(required = false) TraceRunQueryDto dto) {
        return ResponseEntity.ok(lineageTraceService.assetRuns(assetId, dto));
    }
}
