package com.xinyuan.cms.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 工作台 UI 配置项（绑定 app.ui.*）。
 */
@ConfigurationProperties(prefix = "app.ui")
public class UiProperties {

    /** 右侧可同时打开的页签数量上限 */
    private int maxTabs = 10;

    public int getMaxTabs() {
        return maxTabs;
    }

    public void setMaxTabs(int maxTabs) {
        this.maxTabs = maxTabs;
    }

    /**
     * 实际生效的页签上限：非法值（≤0）回退到 1，保证至少能打开一个页面。
     */
    public int effectiveMaxTabs() {
        return maxTabs < 1 ? 1 : maxTabs;
    }
}
