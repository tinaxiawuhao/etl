package com.nxin.framework.controller.basic;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nxin.framework.entity.basic.FieldMetadata;
import com.nxin.framework.entity.basic.TableMetadata;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.mapper.basic.FieldMetadataMapper;
import com.nxin.framework.mapper.basic.TableMetadataMapper;
import com.nxin.framework.security.permission.PermissionQueryService;
import com.nxin.framework.service.ai.MetadataVectorIndexService;
import lombok.extern.slf4j.Slf4j;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@SaCheckPermission(value = {"ROOT", "DATASOURCE"}, mode = SaMode.OR)
@RestController
@RequestMapping
public class MetadataController {

    @Autowired
    private TableMetadataMapper tableMetadataMapper;
    @Autowired
    private FieldMetadataMapper fieldMetadataMapper;
    @Autowired
    private PermissionQueryService permissionQueryService;
    @Autowired
    private MetadataVectorIndexService metadataVectorIndexService;

    @PostMapping("/tableMetadataPage")
    public ResponseEntity<?> tablePage(@RequestBody Map<String, Object> params) {
        int pageNo = params.get("pageNo") instanceof Number n ? n.intValue() : 1;
        int pageSize = params.get("pageSize") instanceof Number n ? n.intValue() : 18;
        Long datasourceId = params.get("datasourceId") instanceof Number n ? n.longValue() : null;
        String payload = params.get("payload") instanceof String s ? s : "";

        // 权限过滤：只返回当前用户有读权限的数据源对应的元数据
        List<Long> readableDsIds = permissionQueryService.readableDatasourceIds();
        if (readableDsIds.isEmpty()) {
            return ResponseEntity.ok(Map.of("total", 0, "items", List.of()));
        }

        Page<TableMetadata> page = new Page<>(pageNo, pageSize);
        LambdaQueryWrapper<TableMetadata> query = new LambdaQueryWrapper<>();
        query.eq(TableMetadata::getStatus, Constant.ACTIVE);
        query.in(TableMetadata::getDatasourceId, readableDsIds);
        if (datasourceId != null) {
            query.eq(TableMetadata::getDatasourceId, datasourceId);
        }
        if (!payload.isEmpty()) {
            query.and(w -> w.likeRight(TableMetadata::getTableName, payload)
                    .or().likeRight(TableMetadata::getTableComment, payload)
                    .or().likeRight(TableMetadata::getSchemaName, payload)
                    .or().likeRight(TableMetadata::getDatasourceName, payload));
        }
        query.orderByDesc(TableMetadata::getModifyTime);
        IPage<TableMetadata> result = tableMetadataMapper.selectPage(page, query);
        return ResponseEntity.ok(Map.of("total", result.getTotal(), "items", result.getRecords()));
    }

    @GetMapping("/tableMetadata/{id}")
    public ResponseEntity<?> tableOne(@PathVariable Long id) {
        TableMetadata table = tableMetadataMapper.selectById(id);
        if (table == null || !Constant.ACTIVE.equals(table.getStatus())) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(table);
    }

    @PostMapping("/tableMetadata")
    public ResponseEntity<?> tableUpdate(@RequestBody TableMetadata tableMetadata) {
        TableMetadata persisted = tableMetadataMapper.selectById(tableMetadata.getId());
        if (persisted == null || !Constant.ACTIVE.equals(persisted.getStatus())) {
            return ResponseEntity.notFound().build();
        }
        persisted.setTableComment(tableMetadata.getTableComment());
        tableMetadataMapper.updateById(persisted);
        metadataVectorIndexService.syncTableById(persisted.getId());
        return ResponseEntity.ok().build();
    }

    @GetMapping("/fieldMetadata/list")
    public ResponseEntity<?> fieldList(@RequestParam Long tableMetadataId) {
        LambdaQueryWrapper<FieldMetadata> query = new LambdaQueryWrapper<>();
        query.eq(FieldMetadata::getTableMetadataId, tableMetadataId);
        query.eq(FieldMetadata::getStatus, Constant.ACTIVE);
        query.orderByAsc(FieldMetadata::getOrdinalPosition);
        List<FieldMetadata> fields = fieldMetadataMapper.selectList(query);
        return ResponseEntity.ok(fields);
    }

    @PostMapping("/fieldMetadata")
    public ResponseEntity<?> fieldUpdate(@RequestBody FieldMetadata fieldMetadata) {
        FieldMetadata persisted = fieldMetadataMapper.selectById(fieldMetadata.getId());
        if (persisted == null || !Constant.ACTIVE.equals(persisted.getStatus())) {
            return ResponseEntity.notFound().build();
        }
        persisted.setFieldComment(fieldMetadata.getFieldComment());
        fieldMetadataMapper.updateById(persisted);
        metadataVectorIndexService.syncFieldById(persisted.getId());
        return ResponseEntity.ok().build();
    }
}
