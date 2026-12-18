package com.xinyuan.cms.common;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.ModelAndView;

/**
 * 页面层异常处理：统一渲染错误页。
 * 仅对页面请求生效（/api/** 由 {@link GlobalExceptionHandler} 处理）。
 */
@ControllerAdvice(basePackages = "com.xinyuan.cms.controller.page")
public class PageExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(PageExceptionHandler.class);

    @ExceptionHandler(BusinessException.class)
    public ModelAndView handleBusiness(BusinessException e, HttpServletRequest request) {
        ModelAndView mv = new ModelAndView("error");
        mv.addObject("message", e.getMessage());
        mv.addObject("path", request.getRequestURI());
        return mv;
    }

    @ExceptionHandler(Exception.class)
    public ModelAndView handleException(Exception e, HttpServletRequest request) {
        log.error("页面请求异常", e);
        ModelAndView mv = new ModelAndView("error");
        mv.addObject("message", "系统异常，请稍后重试");
        mv.addObject("path", request.getRequestURI());
        return mv;
    }
}
