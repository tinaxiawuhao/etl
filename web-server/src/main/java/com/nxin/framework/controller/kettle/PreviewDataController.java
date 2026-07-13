package com.nxin.framework.controller.kettle;

import com.nxin.framework.entity.basic.Datasource;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.security.permission.DatasourceProjectPermissionResolver;
import com.nxin.framework.security.permission.RequireResourcePermission;
import com.nxin.framework.service.DynamicQueryDataService;
import com.nxin.framework.service.basic.DatasourceService;
import com.nxin.framework.util.ApiResponses;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping
public class PreviewDataController {
    @Autowired
    private DatasourceService datasourceService;
    @Autowired
    private DynamicQueryDataService dynamicQueryDataService;

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#payload.datasourceId", resolver = DatasourceProjectPermissionResolver.class)
    @PostMapping("/preview")
    public ResponseEntity<Map<String, Object>> preview(@RequestBody Payload payload) {
        Datasource datasource = datasourceService.one(payload.datasourceId);
        if (datasource != null && datasource.getProjectId() != null) {
            try {
                DynamicQueryDataService.DatabaseInfo databaseInfo = new DynamicQueryDataService.DatabaseInfo(datasource.getName(), datasource.getGeneric() ? Constant.GENERIC : datasource.getCategory(), datasource.getHost(), datasource.getSchemaName(), String.valueOf(datasource.getPort()), datasource.getUsername(), datasource.getPassword(), datasource.getUrl(), datasource.getDriver());
                Map<String, Object> result = dynamicQueryDataService.preview(databaseInfo, payload.sql);
                return ResponseEntity.ok(result);
            } catch (Exception e) {
                return ApiResponses.badRequest(Constant.EXCEPTION_SQL_GRAMMAR);
            }
        }
        return ApiResponses.unauthorized(Constant.EXCEPTION_UNAUTHORIZED);
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#payload.datasourceId", resolver = DatasourceProjectPermissionResolver.class)
    @PostMapping("/structure")
    public ResponseEntity<?> structure(@RequestBody Payload payload) {
        Datasource datasource = datasourceService.one(payload.datasourceId);
        if (datasource != null && datasource.getProjectId() != null) {
            try {
                DynamicQueryDataService.DatabaseInfo databaseInfo = new DynamicQueryDataService.DatabaseInfo(datasource.getName(), datasource.getGeneric() ? Constant.GENERIC : datasource.getCategory(), datasource.getHost(), datasource.getSchemaName(), String.valueOf(datasource.getPort()), datasource.getUsername(), datasource.getPassword(), datasource.getUrl(), datasource.getDriver());
                if ("db".equals(payload.category)) {
                    return ResponseEntity.ok(dynamicQueryDataService.structure(databaseInfo));
                } else {
                    return ResponseEntity.ok(dynamicQueryDataService.structure(databaseInfo, payload.name));
                }
            } catch (Exception e) {
                return ApiResponses.badRequest(Constant.EXCEPTION_SQL_GRAMMAR);
            }
        }
        return ApiResponses.unauthorized(Constant.EXCEPTION_UNAUTHORIZED);
    }

    @RequireResourcePermission(category = Constant.RESOURCE_CATEGORY_PROJECT, code = "#payload.datasourceId", resolver = DatasourceProjectPermissionResolver.class)
    @PostMapping("/fields")
    public ResponseEntity<?> fields(@RequestBody Payload payload) {
        Datasource datasource = datasourceService.one(payload.datasourceId);
        if (datasource != null && datasource.getProjectId() != null) {
            try {
                DynamicQueryDataService.DatabaseInfo databaseInfo = new DynamicQueryDataService.DatabaseInfo(datasource.getName(), datasource.getGeneric() ? Constant.GENERIC : datasource.getCategory(), datasource.getHost(), datasource.getSchemaName(), String.valueOf(datasource.getPort()), datasource.getUsername(), datasource.getPassword(), datasource.getUrl(), datasource.getDriver());
                return ResponseEntity.ok(dynamicQueryDataService.fields(databaseInfo, payload.sql, payload.databaseParameters));
            } catch (Exception e) {
                return ApiResponses.badRequest(Constant.EXCEPTION_SQL_GRAMMAR);
            }
        }
        return ApiResponses.unauthorized(Constant.EXCEPTION_UNAUTHORIZED);
    }

    @Data
    public static class Payload implements Serializable {
        private Long datasourceId;
        private String name;
        private String category;
        private String sql;
        private List<DynamicQueryDataService.DatabaseParameter> databaseParameters;
    }
}
