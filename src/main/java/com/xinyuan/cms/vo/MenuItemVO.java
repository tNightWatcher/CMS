package com.xinyuan.cms.vo;

import java.util.Collections;
import java.util.Map;

/**
 * 左侧菜单项视图对象。
 * <p>{@code params} 用于拼接带查询参数的菜单地址（如分页、筛选条件）。</p>
 */
public class MenuItemVO {

    private String key;
    private String title;
    /** 内联 SVG 图标（HTML 片段） */
    private String icon;
    /** 菜单地址 */
    private String url;
    /** 附加查询参数 */
    private Map<String, Object> params = Collections.emptyMap();

    public MenuItemVO() {
    }

    public MenuItemVO(String key, String title, String icon, String url) {
        this.key = key;
        this.title = title;
        this.icon = icon;
        this.url = url;
    }

    public MenuItemVO(String key, String title, String icon, String url, Map<String, Object> params) {
        this(key, title, icon, url);
        if (params != null) {
            this.params = params;
        }
    }

    public String getKey() {
        return key;
    }

    public void setKey(String key) {
        this.key = key;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getIcon() {
        return icon;
    }

    public void setIcon(String icon) {
        this.icon = icon;
    }

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public Map<String, Object> getParams() {
        return params;
    }

    public void setParams(Map<String, Object> params) {
        this.params = params == null ? Collections.emptyMap() : params;
    }
}
