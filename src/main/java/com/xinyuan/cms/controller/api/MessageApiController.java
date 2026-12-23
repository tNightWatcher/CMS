package com.xinyuan.cms.controller.api;

import com.xinyuan.cms.common.PageResult;
import com.xinyuan.cms.common.Result;
import com.xinyuan.cms.service.MessageService;
import com.xinyuan.cms.vo.MessageVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 消息中心接口。
 */
@RestController
@RequestMapping("/api/messages")
public class MessageApiController {

    private final MessageService messageService;

    public MessageApiController(MessageService messageService) {
        this.messageService = messageService;
    }

    @GetMapping
    public Result<PageResult<MessageVO>> list(@RequestParam(required = false) String filter,
                                              @RequestParam(defaultValue = "1") int page,
                                              @RequestParam(defaultValue = "10") int size) {
        return Result.ok(messageService.page(filter, page, size));
    }

    @GetMapping("/unread-count")
    public Result<Long> unreadCount() {
        return Result.ok(messageService.countUnread());
    }

    @PutMapping("/{id}/read")
    public Result<Void> markRead(@PathVariable Long id) {
        messageService.markRead(id);
        return Result.ok();
    }

    @PutMapping("/read-all")
    public Result<Integer> markAllRead() {
        return Result.ok(messageService.markAllRead());
    }
}
