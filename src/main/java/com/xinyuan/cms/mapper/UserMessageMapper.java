package com.xinyuan.cms.mapper;

import com.xinyuan.cms.entity.UserMessage;
import com.xinyuan.cms.vo.MessageVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 用户站内消息 Mapper。
 */
@Mapper
public interface UserMessageMapper {

    int insert(UserMessage message);

    UserMessage selectById(@Param("id") Long id);

    List<MessageVO> selectByRecipient(@Param("userId") Long userId,
                                      @Param("filter") String filter,
                                      @Param("offset") int offset,
                                      @Param("size") int size);

    long countByRecipient(@Param("userId") Long userId, @Param("filter") String filter);

    long countUnread(@Param("userId") Long userId);

    int markRead(@Param("id") Long id, @Param("userId") Long userId, @Param("readAt") LocalDateTime readAt);

    int markAllRead(@Param("userId") Long userId, @Param("readAt") LocalDateTime readAt);

    int markReadByBusiness(@Param("userId") Long userId,
                           @Param("businessType") String businessType,
                           @Param("businessId") Long businessId,
                           @Param("readAt") LocalDateTime readAt);
}
