package com.xinyuan.cms.vo;

import java.util.ArrayList;
import java.util.List;

/**
 * 左侧菜单分组视图对象。
 */
public class MenuGroupVO {

    private String title;
    private List<MenuItemVO> items = new ArrayList<>();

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
}
