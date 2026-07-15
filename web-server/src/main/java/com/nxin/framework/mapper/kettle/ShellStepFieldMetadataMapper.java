package com.nxin.framework.mapper.kettle;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.nxin.framework.entity.kettle.ShellStepFieldMetadata;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface ShellStepFieldMetadataMapper extends BaseMapper<ShellStepFieldMetadata> {

    void deleteByShellId(@Param("shellId") Long shellId);

    List<ShellStepFieldMetadata> selectByShellId(@Param("shellId") Long shellId);
}
