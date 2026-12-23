package com.xinyuan.cms;

import com.xinyuan.cms.service.MenuService;
import com.xinyuan.cms.vo.MenuGroupVO;
import com.xinyuan.cms.vo.MenuItemVO;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 左侧菜单结构测试。
 */
class MenuServiceTest {

    @Test
    void shouldContainCompanyManagementGroupWithTwoSubmenuEntries() {
        MenuService menuService = new MenuService();

        List<MenuGroupVO> groups = menuService.buildMenuGroups(null);
        MenuGroupVO companyGroup = groups.stream()
                .filter(group -> "公司管理".equals(group.getTitle()))
                .findFirst()
                .orElse(null);

        assertNotNull(companyGroup);
        assertEquals(2, companyGroup.getItems().size());
        MenuItemVO center = companyGroup.getItems().get(0);
        MenuItemVO current = companyGroup.getItems().get(1);
        assertEquals("companyCenter", center.getKey());
        assertEquals("公司中心", center.getTitle());
        assertEquals("/companies", center.getUrl());
        assertEquals("companyCurrent", current.getKey());
        assertEquals("当前公司管理", current.getTitle());
        assertEquals("/companies/current", current.getUrl());
        assertTrue(center.getIcon().contains("svg"));
    }

    @Test
    void urlOf_shouldResolveCompanyMenuUrls() {
        MenuService menuService = new MenuService();

        assertEquals("/companies", menuService.urlOf("companyCenter"));
        assertEquals("/companies/current", menuService.urlOf("companyCurrent"));
    }

    @Test
    void shouldContainMessageCenterAsDirectTopLevelMenu() {
        MenuService menuService = new MenuService();

        List<MenuGroupVO> groups = menuService.buildMenuGroups(null);
        MenuGroupVO messageGroup = groups.stream()
                .filter(group -> "消息中心".equals(group.getTitle()))
                .findFirst()
                .orElse(null);

        assertNotNull(messageGroup);
        assertTrue(messageGroup.isDirect());
        assertEquals(1, messageGroup.getItems().size());
        assertEquals("messageCenter", messageGroup.getItems().get(0).getKey());
        assertEquals("/messages", messageGroup.getItems().get(0).getUrl());
        assertEquals("/messages", menuService.urlOf("messageCenter"));
        assertEquals(messageGroup, groups.get(groups.size() - 1));
    }
}
