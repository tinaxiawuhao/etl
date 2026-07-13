package com.nxin.framework.controller.basic;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.nxin.framework.converter.bean.BeanConverter;
import com.nxin.framework.converter.bean.base.DatasourceConverter;
import com.nxin.framework.dto.basic.DatasourceDto;
import com.nxin.framework.entity.basic.Datasource;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.util.ApiResponses;
import com.nxin.framework.security.permission.PermissionQueryService;
import com.nxin.framework.security.permission.PermissionService;
import com.nxin.framework.security.permission.RequireResourcePermission;
import com.nxin.framework.security.permission.ResourcePrivilege;
import com.nxin.framework.security.auth.LoginContext;
import com.nxin.framework.service.basic.DatasourceMetadataExtractJobService;
import com.nxin.framework.service.basic.DatasourceService;
import com.nxin.framework.utils.DatabaseMetaUtils;
import com.nxin.framework.vo.PageVo;
import com.nxin.framework.vo.basic.DatasourceVo;
import lombok.extern.slf4j.Slf4j;
import org.pentaho.di.core.database.DatabaseMeta;
import org.pentaho.di.core.database.DatabaseTestResults;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@SaCheckPermission(value = {"ROOT", "DATASOURCE"}, mode = SaMode.OR)
@RestController
@RequestMapping
public class DatasourceController {
    @Autowired
    private DatasourceService datasourceService;
    @Autowired
    private DatasourceMetadataExtractJobService datasourceMetadataExtractJobService;
    @Autowired
    private PermissionQueryService permissionQueryService;
    @Autowired
    private PermissionService permissionService;
    @Autowired
    private LoginContext loginContext;
    private static final BeanConverter<DatasourceVo, Datasource> datasourceConverter = new DatasourceConverter();

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_DATASOURCE, code = "#id")
    @GetMapping("/datasource/{id}")
    public ResponseEntity<?> one(@PathVariable Long id) {
        Datasource datasource = datasourceService.one(id);
        if (datasource != null) {
            return ResponseEntity.ok(datasourceConverter.convert(datasource));
        }
        return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
    }

    @PostMapping("/datasourcePage")
    public ResponseEntity<PageVo<DatasourceVo>> page(@RequestBody DatasourceDto datasourceDto) {
        List<Long> datasourceIdList = permissionQueryService.readableDatasourceIds();
        IPage<Datasource> datasourceIPage = datasourceService.search(datasourceDto.getProjectId(), datasourceIdList, datasourceDto.getPayload(), datasourceDto.getPageNo(), datasourceDto.getPageSize());
        return ResponseEntity.ok(new PageVo<>(datasourceIPage.getTotal(), datasourceConverter.convert(datasourceIPage.getRecords())));
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#datasourceDto.projectId")
    @PostMapping("/datasourceList")
    public ResponseEntity<List<DatasourceVo>> list(@RequestBody DatasourceDto datasourceDto) {
        return ResponseEntity.ok(datasourceConverter.convert(datasourceService.all(datasourceDto.getProjectId()), "username", "password", "useCursor", "usePool", "parameter", "poolInitial", "poolInitialSize", "poolMaxActive", "poolMaxIdle", "poolMaxSize", "poolMaxWait", "poolMinIdle", "charset"));
    }

    @PostMapping("/datasource")
    public ResponseEntity<?> save(@RequestBody DatasourceDto datasourceDto) {
        if (datasourceDto.getId() != null) {
            permissionService.checkPermission(datasourceDto.getId().toString(), Constant.RESOURCE_CATEGORY_DATASOURCE, Constant.RESOURCE_LEVEL_BUSINESS, ResourcePrivilege.WRITE);
        } else {
            permissionService.checkPermission(datasourceDto.getProjectId().toString(), Constant.RESOURCE_CATEGORY_PROJECT, Constant.RESOURCE_LEVEL_BUSINESS, ResourcePrivilege.WRITE);
        }
        Datasource datasource = new Datasource();
        BeanUtils.copyProperties(datasourceDto, datasource);
        try {
            datasourceService.save(datasource);
        } catch (IllegalStateException e) {
            return ApiResponses.conflict(Constant.EXCEPTION_DUPLICATED, e.getMessage());
        }
        return ResponseEntity.ok().build();
    }

    @PostMapping("/datasource/test")
    public ResponseEntity<?> test(@RequestBody DatasourceDto datasourceDto) {
        if (!checkTestPermission(datasourceDto.getId())) {
            return ApiResponses.badRequest(Constant.EXCEPTION_DATA);
        }
        try {
            Datasource datasource = new Datasource();
            BeanUtils.copyProperties(datasourceDto, datasource);
            DatabaseMeta databaseMeta = DatabaseMetaUtils.init(datasource);
            DatabaseTestResults databaseTestResults = databaseMeta.testConnectionSuccess();
            if (databaseTestResults.isSuccess()) {
                return ResponseEntity.ok(databaseTestResults.isSuccess());
            }
            return ApiResponses.unprocessable(Constant.EXCEPTION_DATASOURCE_CONNECT);
        } catch (Exception e) {
            log.error(e.getMessage(), e);
            return ApiResponses.unprocessable(Constant.EXCEPTION_DATASOURCE_CONNECT);
        }
    }

    private boolean checkTestPermission(Long id) {
        if (id != null) {
            permissionService.checkPermission(id.toString(), Constant.RESOURCE_CATEGORY_DATASOURCE, Constant.RESOURCE_LEVEL_BUSINESS, ResourcePrivilege.WRITE);
            return true;
        }
        return true;
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_DATASOURCE, code = "#id", privilege = ResourcePrivilege.WRITE)
    @DeleteMapping("/datasource/{id}")
    public ResponseEntity<?> delete(@PathVariable Long id) {
        Datasource persisted = datasourceService.one(id);
        if (persisted != null) {
            persisted.setStatus(Constant.INACTIVE);
            datasourceService.updateById(persisted);
            return ResponseEntity.ok().build();
        }
        return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_DATASOURCE, code = "#id", privilege = ResourcePrivilege.WRITE)
    @PostMapping("/datasource/{id}/metadata/extract")
    public ResponseEntity<?> extractMetadata(@PathVariable Long id) {
        try {
            Map<String, Object> result = datasourceMetadataExtractJobService.submit(id, loginContext.requiredUsername());
            return ResponseEntity.ok(result);
        } catch (IllegalArgumentException e) {
            return ApiResponses.notFound(Constant.EXCEPTION_NOT_FOUNT);
        } catch (Exception e) {
            log.error("元数据提取任务提交失败, datasourceId={}", id, e);
            return ApiResponses.unprocessable(Constant.EXCEPTION_DATASOURCE_CONNECT, e.getMessage());
        }
    }
}
