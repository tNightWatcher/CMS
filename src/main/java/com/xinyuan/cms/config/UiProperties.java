package com.xinyuan.cms.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * 工作台 UI 配置项（绑定 app.ui.*）。
 */
@ConfigurationProperties(prefix = "app.ui")
public class UiProperties {

    /** 右侧可同时打开的页签数量上限 */
    private int maxTabs = 10;

    /** 列表页默认每页条数 */
    private int pageSizeDefault = 20;

    /** 列表页每页条数上限（手动输入时的最大值，超过按上限处理） */
    private int pageSizeMax = 500;

    /** 列表页可选每页条数（保留配置项，供后续扩展，如快捷下拉） */
    private List<Integer> pageSizeOptions = new ArrayList<>(List.of(10, 20, 50, 100));

    public int getMaxTabs() {
        return maxTabs;
    }

    public void setMaxTabs(int maxTabs) {
        this.maxTabs = maxTabs;
    }

    public int getPageSizeDefault() {
        return pageSizeDefault;
    }

    public void setPageSizeDefault(int pageSizeDefault) {
        this.pageSizeDefault = pageSizeDefault;
    }

    public int getPageSizeMax() {
        return pageSizeMax;
    }

    public void setPageSizeMax(int pageSizeMax) {
        this.pageSizeMax = pageSizeMax;
    }

    public List<Integer> getPageSizeOptions() {
        return pageSizeOptions;
    }

    public void setPageSizeOptions(List<Integer> pageSizeOptions) {
        this.pageSizeOptions = pageSizeOptions;
    }

    /**
     * 实际生效的页签上限：非法值（≤0）回退到 1，保证至少能打开一个页面。
     */
    public int effectiveMaxTabs() {
        return maxTabs < 1 ? 1 : maxTabs;
    }

    /**
     * 实际生效的默认每页条数：非法值（≤0）回退到 20。
     */
    public int effectivePageSizeDefault() {
        return pageSizeDefault < 1 ? 20 : pageSizeDefault;
    }

    /**
     * 实际生效的每页条数上限：非法值（≤0）回退到 500。
     */
    public int effectivePageSizeMax() {
        return pageSizeMax < 1 ? 500 : pageSizeMax;
    }
}
