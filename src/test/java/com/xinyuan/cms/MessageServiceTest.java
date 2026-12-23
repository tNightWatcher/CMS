package com.xinyuan.cms;

import com.xinyuan.cms.common.BusinessException;
import com.xinyuan.cms.common.ErrorCode;
import com.xinyuan.cms.common.PageResult;
import com.xinyuan.cms.entity.UserMessage;
import com.xinyuan.cms.mapper.CompanyInvitationMapper;
import com.xinyuan.cms.mapper.UserMessageMapper;
import com.xinyuan.cms.security.AuthContext;
import com.xinyuan.cms.service.MessageService;
import com.xinyuan.cms.vo.MessageVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 消息中心服务测试。
 */
@ExtendWith(MockitoExtension.class)
class MessageServiceTest {

    @Mock
    private UserMessageMapper messageMapper;
    @Mock
    private CompanyInvitationMapper invitationMapper;
    @InjectMocks
    private MessageService messageService;

    @BeforeEach
    void setUp() {
        AuthContext.set(new AuthContext.CurrentUser(100L, "alice", "Alice", "tok"));
    }

    @AfterEach
    void tearDown() {
        AuthContext.clear();
    }

    @Test
    void countUnread_shouldOnlyUseCurrentUser() {
        when(messageMapper.countUnread(100L)).thenReturn(3L);

        assertEquals(3L, messageService.countUnread());
        verify(messageMapper).countUnread(100L);
    }

    @Test
    void page_shouldMarkExpiredAndReturnCurrentUsersMessages() {
        MessageVO message = new MessageVO();
        message.setId(500L);
        message.setTitle("公司邀请");
        when(messageMapper.countByRecipient(100L, "all")).thenReturn(1L);
        when(messageMapper.selectByRecipient(100L, "all", 0, 10)).thenReturn(List.of(message));

        PageResult<MessageVO> result = messageService.page(null, 0, 0);

        assertEquals(1, result.getList().size());
        assertEquals(500L, result.getList().get(0).getId());
        verify(invitationMapper).markExpired();
        verify(messageMapper).selectByRecipient(100L, "all", 0, 10);
    }

    @Test
    void page_shouldSupportUnreadFilter() {
        when(messageMapper.countByRecipient(100L, "unread")).thenReturn(2L);
        when(messageMapper.selectByRecipient(100L, "unread", 10, 10)).thenReturn(List.of());

        messageService.page("unread", 2, 10);

        verify(messageMapper).selectByRecipient(100L, "unread", 10, 10);
    }

    @Test
    void markRead_shouldRejectOtherUsersMessage() {
        UserMessage message = new UserMessage();
        message.setId(500L);
        message.setRecipientUserId(200L);
        when(messageMapper.selectById(500L)).thenReturn(message);

        BusinessException ex = assertThrows(BusinessException.class, () -> messageService.markRead(500L));
        assertEquals(ErrorCode.NOT_FOUND.getCode(), ex.getCode());
        verify(messageMapper, never()).markRead(any(), any(), any());
    }

    @Test
    void markRead_shouldOnlyUpdateUnreadOwnMessage() {
        UserMessage message = new UserMessage();
        message.setId(500L);
        message.setRecipientUserId(100L);
        when(messageMapper.selectById(500L)).thenReturn(message);

        messageService.markRead(500L);

        verify(messageMapper).markRead(eq(500L), eq(100L), any(LocalDateTime.class));
    }

    @Test
    void markAllRead_shouldUpdateCurrentUsersUnreadMessages() {
        when(messageMapper.markAllRead(eq(100L), any(LocalDateTime.class))).thenReturn(4);

        int count = messageService.markAllRead();

        assertEquals(4, count);
        verify(messageMapper).markAllRead(eq(100L), any(LocalDateTime.class));
    }
}
