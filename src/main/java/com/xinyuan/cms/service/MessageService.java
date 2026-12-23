package com.xinyuan.cms.service;

import com.xinyuan.cms.common.BusinessException;
import com.xinyuan.cms.common.ErrorCode;
import com.xinyuan.cms.common.PageResult;
import com.xinyuan.cms.entity.UserMessage;
import com.xinyuan.cms.mapper.CompanyInvitationMapper;
import com.xinyuan.cms.mapper.UserMessageMapper;
import com.xinyuan.cms.security.CurrentUser;
import com.xinyuan.cms.vo.MessageVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 消息中心服务：当前承载收到的公司邀请，并面向未来扩展其他站内通知。
 */
@Service
public class MessageService {

    public static final String TYPE_COMPANY_INVITATION = "COMPANY_INVITATION";
    public static final String FILTER_ALL = "all";
    public static final String FILTER_UNREAD = "unread";
    public static final String FILTER_PENDING = "pending";

    private final UserMessageMapper messageMapper;
    private final CompanyInvitationMapper invitationMapper;

    public MessageService(UserMessageMapper messageMapper, CompanyInvitationMapper invitationMapper) {
        this.messageMapper = messageMapper;
        this.invitationMapper = invitationMapper;
    }

    public long countUnread() {
        return messageMapper.countUnread(CurrentUser.requireUserId());
    }

    @Transactional
    public PageResult<MessageVO> page(String filter, int page, int size) {
        Long userId = CurrentUser.requireUserId();
        invitationMapper.markExpired();
        String normalizedFilter = normalizeFilter(filter);
        if (page < 1) {
            page = 1;
        }
        if (size < 1) {
            size = 10;
        }
        if (size > 100) {
            size = 100;
        }
        long total = messageMapper.countByRecipient(userId, normalizedFilter);
        int offset = (page - 1) * size;
        List<MessageVO> list = messageMapper.selectByRecipient(userId, normalizedFilter, offset, size);
        return PageResult.of(list, total, page, size);
    }

    @Transactional
    public void markRead(Long messageId) {
        Long userId = CurrentUser.requireUserId();
        UserMessage message = messageMapper.selectById(messageId);
        if (message == null || !userId.equals(message.getRecipientUserId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "消息不存在");
        }
        if (message.getReadAt() == null) {
            messageMapper.markRead(messageId, userId, LocalDateTime.now());
        }
    }

    @Transactional
    public int markAllRead() {
        return messageMapper.markAllRead(CurrentUser.requireUserId(), LocalDateTime.now());
    }

    private String normalizeFilter(String filter) {
        if (FILTER_UNREAD.equals(filter)) {
            return FILTER_UNREAD;
        }
        if (FILTER_PENDING.equals(filter)) {
            return FILTER_PENDING;
        }
        return FILTER_ALL;
    }
}
