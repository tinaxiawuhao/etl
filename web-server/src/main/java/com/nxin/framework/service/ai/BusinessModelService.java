package com.nxin.framework.service.ai;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nxin.framework.dto.ai.AiChatDtos;
import com.nxin.framework.dto.ai.BusinessModelDtos;
import com.nxin.framework.entity.ai.AiEnumMapping;
import com.nxin.framework.entity.ai.AiMetadataAlias;
import com.nxin.framework.entity.ai.AiTableAssociation;
import com.nxin.framework.enums.Constant;
import com.nxin.framework.mapper.ai.AiEnumMappingMapper;
import com.nxin.framework.mapper.ai.AiMetadataAliasMapper;
import com.nxin.framework.mapper.ai.AiTableAssociationMapper;
import com.nxin.framework.vo.ai.BusinessModelVos;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Service
public class BusinessModelService {
    @Autowired
    private AiMetadataAliasMapper synonymMapper;
    @Autowired
    private AiEnumMappingMapper enumMappingMapper;
    @Autowired
    private AiTableAssociationMapper associationMapper;

    public List<BusinessModelVos.Synonym> listSynonyms(Long datasourceId, String tableName) {
        return synonymMapper.selectList(new LambdaQueryWrapper<AiMetadataAlias>()
                        .eq(AiMetadataAlias::getDatasourceId, datasourceId)
                        .eq(AiMetadataAlias::getAliasScope, "field")
                        .eq(AiMetadataAlias::getStatus, Constant.ACTIVE)
                        .eq(StringUtils.hasText(tableName), AiMetadataAlias::getTableName, tableName)
                        .orderByAsc(AiMetadataAlias::getTableName)
                        .orderByAsc(AiMetadataAlias::getFieldName)
                        .orderByAsc(AiMetadataAlias::getAlias))
                .stream()
                .map(this::toSynonymVo)
                .toList();
    }

    @Transactional
    public BusinessModelVos.Synonym createSynonym(BusinessModelDtos.SynonymSaveRequest request) {
        AiMetadataAlias entity = new AiMetadataAlias();
        applySynonym(entity, request);
        entity.setStatus(Constant.ACTIVE);
        entity.setVersion(1);
        synonymMapper.insert(entity);
        return toSynonymVo(entity);
    }

    @Transactional
    public BusinessModelVos.Synonym updateSynonym(Long id, BusinessModelDtos.SynonymSaveRequest request) {
        AiMetadataAlias entity = requireActiveSynonym(id);
        applySynonym(entity, request);
        synonymMapper.updateById(entity);
        return toSynonymVo(entity);
    }

    @Transactional
    public void deleteSynonym(Long id) {
        AiMetadataAlias entity = requireActiveSynonym(id);
        entity.setStatus(Constant.INACTIVE);
        synonymMapper.updateById(entity);
    }

    public List<BusinessModelVos.EnumMapping> listEnumMappings(Long datasourceId, String tableName) {
        return enumMappingMapper.selectList(new LambdaQueryWrapper<AiEnumMapping>()
                        .eq(AiEnumMapping::getDatasourceId, datasourceId)
                        .eq(AiEnumMapping::getStatus, Constant.ACTIVE)
                        .eq(StringUtils.hasText(tableName), AiEnumMapping::getTableName, tableName)
                        .orderByAsc(AiEnumMapping::getTableName)
                        .orderByAsc(AiEnumMapping::getColumnName)
                        .orderByAsc(AiEnumMapping::getEnumValue))
                .stream()
                .map(this::toEnumMappingVo)
                .toList();
    }

    @Transactional
    public BusinessModelVos.EnumMapping createEnumMapping(BusinessModelDtos.EnumMappingSaveRequest request) {
        AiEnumMapping entity = new AiEnumMapping();
        applyEnumMapping(entity, request);
        entity.setStatus(Constant.ACTIVE);
        entity.setVersion(1);
        enumMappingMapper.insert(entity);
        return toEnumMappingVo(entity);
    }

    @Transactional
    public BusinessModelVos.EnumMapping updateEnumMapping(Long id, BusinessModelDtos.EnumMappingSaveRequest request) {
        AiEnumMapping entity = requireActiveEnumMapping(id);
        applyEnumMapping(entity, request);
        enumMappingMapper.updateById(entity);
        return toEnumMappingVo(entity);
    }

    @Transactional
    public void deleteEnumMapping(Long id) {
        AiEnumMapping entity = requireActiveEnumMapping(id);
        entity.setStatus(Constant.INACTIVE);
        enumMappingMapper.updateById(entity);
    }

    public List<BusinessModelVos.Association> listAssociations(Long datasourceId, String tableName) {
        LambdaQueryWrapper<AiTableAssociation> query = new LambdaQueryWrapper<AiTableAssociation>()
                .eq(AiTableAssociation::getDatasourceId, datasourceId)
                .eq(AiTableAssociation::getStatus, Constant.ACTIVE);
        if (StringUtils.hasText(tableName)) {
            query.and(wrapper -> wrapper
                    .eq(AiTableAssociation::getSourceTableName, tableName)
                    .or()
                    .eq(AiTableAssociation::getTargetTableName, tableName));
        }
        return associationMapper.selectList(query
                        .orderByAsc(AiTableAssociation::getSourceTableName)
                        .orderByAsc(AiTableAssociation::getSourceFieldName)
                        .orderByAsc(AiTableAssociation::getTargetTableName))
                .stream()
                .map(this::toAssociationVo)
                .toList();
    }

    @Transactional
    public BusinessModelVos.Association createAssociation(BusinessModelDtos.AssociationSaveRequest request) {
        AiTableAssociation entity = new AiTableAssociation();
        applyAssociation(entity, request);
        entity.setStatus(Constant.ACTIVE);
        entity.setVersion(1);
        associationMapper.insert(entity);
        return toAssociationVo(entity);
    }

    @Transactional
    public BusinessModelVos.Association updateAssociation(Long id, BusinessModelDtos.AssociationSaveRequest request) {
        AiTableAssociation entity = requireActiveAssociation(id);
        applyAssociation(entity, request);
        associationMapper.updateById(entity);
        return toAssociationVo(entity);
    }

    @Transactional
    public void deleteAssociation(Long id) {
        AiTableAssociation entity = requireActiveAssociation(id);
        entity.setStatus(Constant.INACTIVE);
        associationMapper.updateById(entity);
    }

    @Transactional
    public void applyClarificationAnswer(AiChatDtos.Chat request) {
        AiChatDtos.ClarificationAnswer answer = request.getClarificationAnswer();
        if (answer == null || answer.getMetadata() == null || !StringUtils.hasText(answer.getMemoryType())) {
            return;
        }
        Map<String, Object> metadata = answer.getMetadata();
        if ("synonym".equals(answer.getMemoryType())) {
            createSynonym(synonymRequest(request, answer, metadata));
        } else if ("enum_mapping".equals(answer.getMemoryType())) {
            createEnumMapping(enumRequest(request, answer, metadata));
        } else if ("table_association".equals(answer.getMemoryType())) {
            createAssociation(associationRequest(request, metadata));
        }
    }

    private void applySynonym(AiMetadataAlias entity, BusinessModelDtos.SynonymSaveRequest request) {
        entity.setDatasourceId(request.getDatasourceId());
        entity.setTableMetadataId(request.getTableMetadataId());
        entity.setFieldMetadataId(request.getFieldMetadataId());
        entity.setTableName(request.getTableName());
        entity.setFieldName(request.getColumnName());
        entity.setAlias(request.getSynonym());
        entity.setAliasScope("field");
        entity.setAliasType("confirmed");
        entity.setConfidence(BigDecimal.ONE);
        entity.setSourceType(defaultText(request.getSourceType(), "manual"));
    }

    private BusinessModelDtos.SynonymSaveRequest synonymRequest(AiChatDtos.Chat request,
                                                                AiChatDtos.ClarificationAnswer answer,
                                                                Map<String, Object> metadata) {
        BusinessModelDtos.SynonymSaveRequest target = new BusinessModelDtos.SynonymSaveRequest();
        target.setDatasourceId(longValue(metadata.get("datasourceId"), request.getDatasourceId()));
        target.setTableMetadataId(longValue(metadata.get("tableMetadataId"), null));
        target.setFieldMetadataId(longValue(metadata.get("fieldMetadataId"), null));
        target.setTableName(textValue(metadata.get("tableName")));
        target.setColumnName(textValue(metadata.get("columnName")));
        target.setSynonym(defaultText(textValue(metadata.get("synonym")), answer.getSelectedLabel()));
        target.setSourceType("conversation");
        return target;
    }

    private void applyEnumMapping(AiEnumMapping entity, BusinessModelDtos.EnumMappingSaveRequest request) {
        entity.setDatasourceId(request.getDatasourceId());
        entity.setTableMetadataId(request.getTableMetadataId());
        entity.setFieldMetadataId(request.getFieldMetadataId());
        entity.setTableName(request.getTableName());
        entity.setColumnName(request.getColumnName());
        entity.setEnumValue(request.getEnumValue());
        entity.setEnumLabel(request.getEnumLabel());
        entity.setBusinessMeaning(request.getBusinessMeaning());
        entity.setSourceType(defaultText(request.getSourceType(), "manual"));
    }

    private BusinessModelDtos.EnumMappingSaveRequest enumRequest(AiChatDtos.Chat request,
                                                                 AiChatDtos.ClarificationAnswer answer,
                                                                 Map<String, Object> metadata) {
        BusinessModelDtos.EnumMappingSaveRequest target = new BusinessModelDtos.EnumMappingSaveRequest();
        target.setDatasourceId(longValue(metadata.get("datasourceId"), request.getDatasourceId()));
        target.setTableMetadataId(longValue(metadata.get("tableMetadataId"), null));
        target.setFieldMetadataId(longValue(metadata.get("fieldMetadataId"), null));
        target.setTableName(textValue(metadata.get("tableName")));
        target.setColumnName(textValue(metadata.get("columnName")));
        target.setEnumValue(defaultText(textValue(metadata.get("enumValue")), textValue(metadata.get("codeValue"))));
        target.setEnumLabel(defaultText(textValue(metadata.get("enumLabel")),
                defaultText(textValue(metadata.get("displayValue")), answer.getSelectedLabel())));
        target.setBusinessMeaning(textValue(metadata.get("businessMeaning")));
        target.setSourceType("conversation");
        return target;
    }

    private void applyAssociation(AiTableAssociation entity, BusinessModelDtos.AssociationSaveRequest request) {
        entity.setDatasourceId(request.getDatasourceId());
        entity.setSourceTableMetadataId(request.getSourceTableMetadataId());
        entity.setSourceFieldMetadataId(request.getSourceFieldMetadataId());
        entity.setSourceTableName(request.getSourceTableName());
        entity.setSourceFieldName(request.getSourceFieldName());
        entity.setTargetTableMetadataId(request.getTargetTableMetadataId());
        entity.setTargetFieldMetadataId(request.getTargetFieldMetadataId());
        entity.setTargetTableName(request.getTargetTableName());
        entity.setTargetFieldName(request.getTargetFieldName());
        entity.setAssociationType(request.getAssociationType());
        entity.setJoinType(defaultText(request.getJoinType(), "LEFT"));
        entity.setConfidence(request.getConfidence() != null ? request.getConfidence() : BigDecimal.ZERO);
        entity.setConfidenceLevel(request.getConfidenceLevel());
        entity.setSourceType(defaultText(request.getSourceType(), "manual"));
        entity.setDescription(request.getDescription());
    }

    private BusinessModelDtos.AssociationSaveRequest associationRequest(AiChatDtos.Chat request,
                                                                        Map<String, Object> metadata) {
        BusinessModelDtos.AssociationSaveRequest target = new BusinessModelDtos.AssociationSaveRequest();
        target.setDatasourceId(longValue(metadata.get("datasourceId"), request.getDatasourceId()));
        target.setSourceTableMetadataId(longValue(metadata.get("sourceTableMetadataId"), null));
        target.setSourceFieldMetadataId(longValue(metadata.get("sourceFieldMetadataId"), null));
        target.setTargetTableMetadataId(longValue(metadata.get("targetTableMetadataId"), null));
        target.setTargetFieldMetadataId(longValue(metadata.get("targetFieldMetadataId"), null));
        target.setSourceTableName(textValue(metadata.get("sourceTableName")));
        target.setSourceFieldName(textValue(metadata.get("sourceFieldName")));
        target.setTargetTableName(textValue(metadata.get("targetTableName")));
        target.setTargetFieldName(textValue(metadata.get("targetFieldName")));
        target.setJoinType(defaultText(textValue(metadata.get("joinType")), "LEFT"));
        target.setAssociationType(defaultText(textValue(metadata.get("associationType")), "user_confirmed"));
        target.setConfidence(new BigDecimal(defaultText(textValue(metadata.get("confidence")), "1.0000")));
        target.setConfidenceLevel("user_confirmed");
        target.setSourceType("conversation");
        target.setDescription(textValue(metadata.get("description")));
        return target;
    }

    private AiMetadataAlias requireActiveSynonym(Long id) {
        AiMetadataAlias entity = synonymMapper.selectById(id);
        if (entity == null
                || !"field".equals(entity.getAliasScope())
                || !Constant.ACTIVE.equals(entity.getStatus())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Column synonym not found");
        }
        return entity;
    }

    private AiEnumMapping requireActiveEnumMapping(Long id) {
        AiEnumMapping entity = enumMappingMapper.selectById(id);
        if (entity == null || !Constant.ACTIVE.equals(entity.getStatus())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Enum mapping not found");
        }
        return entity;
    }

    private AiTableAssociation requireActiveAssociation(Long id) {
        AiTableAssociation entity = associationMapper.selectById(id);
        if (entity == null || !Constant.ACTIVE.equals(entity.getStatus())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Table association not found");
        }
        return entity;
    }

    private String defaultText(String value, String defaultValue) {
        return StringUtils.hasText(value) ? value : defaultValue;
    }

    private Long longValue(Object value, Long defaultValue) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String text && StringUtils.hasText(text)) {
            return Long.parseLong(text);
        }
        return defaultValue;
    }

    private String textValue(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private BusinessModelVos.Synonym toSynonymVo(AiMetadataAlias source) {
        BusinessModelVos.Synonym target = new BusinessModelVos.Synonym();
        target.setId(source.getId());
        target.setDatasourceId(source.getDatasourceId());
        target.setTableMetadataId(source.getTableMetadataId());
        target.setFieldMetadataId(source.getFieldMetadataId());
        target.setTableName(source.getTableName());
        target.setColumnName(source.getFieldName());
        target.setSynonym(source.getAlias());
        target.setSourceType(source.getSourceType());
        target.setCreateTime(source.getCreateTime());
        target.setModifyTime(source.getModifyTime());
        return target;
    }

    private BusinessModelVos.EnumMapping toEnumMappingVo(AiEnumMapping source) {
        BusinessModelVos.EnumMapping target = new BusinessModelVos.EnumMapping();
        target.setId(source.getId());
        target.setDatasourceId(source.getDatasourceId());
        target.setTableMetadataId(source.getTableMetadataId());
        target.setFieldMetadataId(source.getFieldMetadataId());
        target.setTableName(source.getTableName());
        target.setColumnName(source.getColumnName());
        target.setEnumValue(source.getEnumValue());
        target.setEnumLabel(source.getEnumLabel());
        target.setBusinessMeaning(source.getBusinessMeaning());
        target.setSourceType(source.getSourceType());
        target.setCreateTime(source.getCreateTime());
        target.setModifyTime(source.getModifyTime());
        return target;
    }

    private BusinessModelVos.Association toAssociationVo(AiTableAssociation source) {
        BusinessModelVos.Association target = new BusinessModelVos.Association();
        target.setId(source.getId());
        target.setDatasourceId(source.getDatasourceId());
        target.setSourceTableMetadataId(source.getSourceTableMetadataId());
        target.setSourceFieldMetadataId(source.getSourceFieldMetadataId());
        target.setSourceTableName(source.getSourceTableName());
        target.setSourceFieldName(source.getSourceFieldName());
        target.setTargetTableMetadataId(source.getTargetTableMetadataId());
        target.setTargetFieldMetadataId(source.getTargetFieldMetadataId());
        target.setTargetTableName(source.getTargetTableName());
        target.setTargetFieldName(source.getTargetFieldName());
        target.setAssociationType(source.getAssociationType());
        target.setJoinType(source.getJoinType());
        target.setConfidence(source.getConfidence());
        target.setConfidenceLevel(source.getConfidenceLevel());
        target.setSourceType(source.getSourceType());
        target.setDescription(source.getDescription());
        target.setCreateTime(source.getCreateTime());
        target.setModifyTime(source.getModifyTime());
        return target;
    }
}
