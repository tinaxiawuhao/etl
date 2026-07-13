package com.nxin.framework.mapper.ai;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.nxin.framework.entity.ai.AiChatSession;
import com.nxin.framework.vo.ai.AiChatVos;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface AiChatSessionMapper extends BaseMapper<AiChatSession> {
    List<AiChatVos.History> selectHistory(@Param("userId") Long userId);
}
