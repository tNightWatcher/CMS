package com.xinyuan.cms;

import com.xinyuan.cms.common.PageResult;
import com.xinyuan.cms.common.Result;
import com.xinyuan.cms.controller.api.MessageApiController;
import com.xinyuan.cms.service.MessageService;
import com.xinyuan.cms.vo.MessageVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 消息中心接口控制器测试。
 */
@ExtendWith(MockitoExtension.class)
class MessageApiControllerTest {

    @Mock
    private MessageService messageService;
    @InjectMocks
    private MessageApiController controller;

    @Test
    void list_shouldUseFilterAndPagination() {
        PageResult<MessageVO> page = PageResult.of(List.of(new MessageVO()), 1, 1, 10);
        when(messageService.page("unread", 1, 10)).thenReturn(page);

        Result<PageResult<MessageVO>> result = controller.list("unread", 1, 10);

        assertEquals(1, result.getData().getTotal());
        verify(messageService).page("unread", 1, 10);
    }

    @Test
    void unreadCount_shouldDelegate() {
        when(messageService.countUnread()).thenReturn(3L);

        Result<Long> result = controller.unreadCount();

        assertEquals(3L, result.getData());
    }

    @Test
    void markAllRead_shouldDelegate() {
        when(messageService.markAllRead()).thenReturn(2);

        assertEquals(2, controller.markAllRead().getData());
        verify(messageService).markAllRead();
    }
}
