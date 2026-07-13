package com.nxin.framework.mapper.kettle;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.nxin.framework.entity.kettle.Shell;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author jesse han
 * @since 2024-01-04
 */
public interface ShellMapper extends BaseMapper<Shell> {
    List<Long> selectRecentProjectIds(@Param("userId") Long userId);
}
