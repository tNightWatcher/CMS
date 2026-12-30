package com.xinyuan.cms.common;

/**
 * 业务错误码。
 */
public enum ErrorCode {

    SUCCESS(0, "ok"),
    BAD_REQUEST(40001, "参数校验失败"),
    NOT_FOUND(40401, "资源不存在"),
    INVOICE_NO_DUPLICATE(40901, "数电发票号码已存在"),
    INVOICE_NO_IMMUTABLE(40902, "数电发票号码不可修改"),
    CONTRACT_ALREADY_LINKED(40903, "合同已被其他发票关联"),
    INVOICE_ALREADY_LINKED(40906, "发票已被其他合同关联"),
    ASSOCIATION_AMOUNT_INVALID(40907, "合同总金额和发票价税合计必须为非空且非0的金额才能关联"),
    ASSOCIATION_MODEL_CONFLICT(40908, "不满足单中心星形关联规则"),
    ATTACHMENT_TOO_LARGE(41301, "附件超过 3M 限制"),
    ATTACHMENT_TYPE_NOT_ALLOWED(41501, "附件类型不允许"),
    FILE_PARSE_FAILED(50001, "文件解析失败"),
    STORAGE_ERROR(50002, "存储服务异常"),
    INTERNAL_ERROR(50000, "系统内部错误"),
    USERNAME_DUPLICATE(40904, "账号已存在"),
    PHONE_DUPLICATE(40905, "手机号已被其他账号使用"),
    INVALID_CREDENTIALS(40101, "账号或密码错误"),
    UNAUTHORIZED(40100, "未登录或登录已过期"),
    FORBIDDEN(40301, "无权限执行该操作"),
    CSRF_INVALID(40302, "页面已过期，请刷新后重试"),
    TOO_MANY_LOGIN_ATTEMPTS(42901, "登录失败次数过多，请稍后重试");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }
}
