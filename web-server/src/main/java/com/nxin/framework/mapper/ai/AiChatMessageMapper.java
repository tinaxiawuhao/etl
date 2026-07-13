package com.nxin.framework.mapper.ai;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.nxin.framework.entity.ai.AiChatMessage;
import org.apache.ibatis.annotations.Param;

public interface AiChatMessageMapper extends BaseMapper<AiChatMessage> {
    int interruptStreaming(@Param("sessionId") Long sessionId,
                           @Param("requestId") String requestId,
                           @Param("content") String content);

    int interruptRoundStreaming(@Param("sessionId") Long sessionId,
                                @Param("roundNo") Integer roundNo);

    int markApplied(@Param("sessionId") Long sessionId,
                    @Param("messageId") Long messageId);
}
