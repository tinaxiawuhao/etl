package com.nxin.framework.mapper.kettle;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.nxin.framework.entity.kettle.ShellPublishStepFieldMetadata;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface ShellPublishStepFieldMetadataMapper extends BaseMapper<ShellPublishStepFieldMetadata> {

    void deleteByShellPublishId(@Param("shellPublishId") Long shellPublishId);

    List<ShellPublishStepFieldMetadata> selectByShellPublishId(@Param("shellPublishId") Long shellPublishId);

    List<ShellPublishStepFieldMetadata> selectByShellPublishIds(@Param("shellPublishIds") List<Long> shellPublishIds);
}
