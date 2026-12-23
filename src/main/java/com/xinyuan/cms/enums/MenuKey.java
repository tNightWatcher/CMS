package com.xinyuan.cms.enums;

/**
 * 工作台左侧菜单项枚举。
 * <p>新增业务菜单只需在此增加一项，并在 {@code MenuService} 中登记图标与分组，
 * 页面侧无需改动模板。</p>
 */
public enum MenuKey {

    /** 工作台首页 */
    DASHBOARD("dashboard", "工作台", "home"),

    /** 消息中心 */
    MESSAGE_CENTER("messageCenter", "消息中心", "message"),

    /** 发票管理 */
    INVOICE_LIST("invoiceList", "发票管理", "invoice"),

    /** 发票新增 */
    INVOICE_NEW("invoiceNew", "新增发票", "invoice"),

    /** 发票批量导入 */
    INVOICE_IMPORT("invoiceImport", "批量导入", "upload"),

    /** 合同管理 */
    CONTRACT_LIST("contractList", "合同管理", "contract"),

    /** 合同新增 */
    CONTRACT_NEW("contractNew", "新增合同", "contract"),

    /** 公司中心 */
    COMPANY_CENTER("companyCenter", "公司中心", "company"),

    /** 当前公司管理 */
    COMPANY_CURRENT("companyCurrent", "当前公司管理", "company");

    private final String key;
    private final String title;
    private final String icon;

    MenuKey(String key, String title, String icon) {
        this.key = key;
        this.title = title;
        this.icon = icon;
    }

    public String getKey() {
        return key;
    }

    public String getTitle() {
        return title;
    }

    public String getIcon() {
        return icon;
    }
}
