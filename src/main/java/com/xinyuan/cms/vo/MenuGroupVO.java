package com.xinyuan.cms.vo;

import java.util.ArrayList;
import java.util.List;

/**
 * 左侧菜单分组视图对象。
 */
public class MenuGroupVO {

    private String title;
    private List<MenuItemVO> items = new ArrayList<>();
    /** true 表示该分组直接渲染为一级菜单链接，不显示二级弹出菜单 */
    private boolean direct;

    public MenuGroupVO() {
    }

    public MenuGroupVO(String title, List<MenuItemVO> items) {
        this.title = title;
        if (items != null) {
            this.items = items;
        }
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public List<MenuItemVO> getItems() {
        return items;
    }

    public void setItems(List<MenuItemVO> items) {
        this.items = items == null ? new ArrayList<>() : items;
    }

    public boolean isDirect() {
        return direct;
    }

    public void setDirect(boolean direct) {
        this.direct = direct;
    }
}
