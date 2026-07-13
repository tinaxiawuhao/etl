package com.nxin.framework.mapper.kettle;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.nxin.framework.entity.kettle.ShellPublish;
import org.apache.ibatis.annotations.Param;

public interface ShellPublishMapper extends BaseMapper<ShellPublish> {

    ShellPublish selectLatestByProdAndShellId(@Param("shellId") Long shellId);
}
