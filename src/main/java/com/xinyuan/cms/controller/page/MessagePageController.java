package com.xinyuan.cms.controller.page;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 消息中心页面。顶部铃铛与左侧菜单共用该页面。
 */
@Controller
public class MessagePageController {

    @GetMapping("/messages")
    public String messageCenter(Model model) {
        model.addAttribute("pageTitle", "消息中心");
        return "message/index";
    }
}
