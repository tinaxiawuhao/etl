package com.nxin.framework.controller.lineage;

import com.nxin.framework.enums.Constant;
import com.nxin.framework.security.permission.LineageAssetProjectPermissionResolver;
import com.nxin.framework.security.permission.RequireResourcePermission;
import com.nxin.framework.security.permission.ResourcePrivilege;
import com.nxin.framework.security.permission.ShellProjectPermissionResolver;
import com.nxin.framework.service.lineage.LineageAnalysisService;
import com.nxin.framework.util.ApiResponses;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@SaCheckPermission(value = {"ROOT", "LINEAGE"}, mode = SaMode.OR)
public class LineageController {
    @Autowired
    private LineageAnalysisService lineageAnalysisService;

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#projectId")
    @GetMapping("/lineage/assets")
    public ResponseEntity<?> assets(@RequestParam Long projectId,
                                    @RequestParam(required = false) String assetType,
                                    @RequestParam(required = false) String keyword,
                                    @RequestParam(defaultValue = "1") int pageNo,
                                    @RequestParam(defaultValue = "10") int pageSize) {
        return ResponseEntity.ok(lineageAnalysisService.pageAssets(projectId, assetType, keyword, pageNo, pageSize));
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#shellId", resolver = ShellProjectPermissionResolver.class)
    @GetMapping("/lineage/shell/{shellId}")
    public ResponseEntity<?> shell(@PathVariable Long shellId) {
        return ResponseEntity.ok(lineageAnalysisService.shellGraph(shellId));
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#assetId", resolver = LineageAssetProjectPermissionResolver.class)
    @GetMapping("/lineage/asset/{assetId}")
    public ResponseEntity<?> asset(@PathVariable Long assetId) {
        return ResponseEntity.ok(lineageAnalysisService.asset(assetId));
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#assetId", resolver = LineageAssetProjectPermissionResolver.class)
    @GetMapping("/lineage/asset/{assetId}/upstream")
    public ResponseEntity<?> upstream(@PathVariable Long assetId, @RequestParam(defaultValue = "3") int depth) {
        return ResponseEntity.ok(lineageAnalysisService.upstream(assetId, depth));
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#assetId", resolver = LineageAssetProjectPermissionResolver.class)
    @GetMapping("/lineage/asset/{assetId}/downstream")
    public ResponseEntity<?> downstream(@PathVariable Long assetId, @RequestParam(defaultValue = "3") int depth) {
        return ResponseEntity.ok(lineageAnalysisService.downstream(assetId, depth));
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#shellId", privilege = ResourcePrivilege.WRITE, resolver = ShellProjectPermissionResolver.class)
    @PostMapping("/lineage/rebuild/shell/{shellId}")
    public ResponseEntity<?> rebuildShell(@PathVariable Long shellId) {
        try {
            return ResponseEntity.ok(lineageAnalysisService.refreshShell(shellId));
        } catch (Exception e) {
            return ApiResponses.badRequest(Constant.EXCEPTION_ETL_GRAMMAR, e.getMessage());
        }
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#projectId", privilege = ResourcePrivilege.WRITE)
    @PostMapping("/lineage/rebuild/project/{projectId}")
    public ResponseEntity<?> rebuildProject(@PathVariable Long projectId) {
        return ResponseEntity.ok(lineageAnalysisService.rebuildProject(projectId));
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#projectId")
    @GetMapping("/lineage/logs")
    public ResponseEntity<?> logs(@RequestParam Long projectId,
                                  @RequestParam(required = false) Long shellId,
                                  @RequestParam(defaultValue = "1") int pageNo,
                                  @RequestParam(defaultValue = "10") int pageSize) {
        return ResponseEntity.ok(lineageAnalysisService.logs(projectId, shellId, pageNo, pageSize));
    }
}
