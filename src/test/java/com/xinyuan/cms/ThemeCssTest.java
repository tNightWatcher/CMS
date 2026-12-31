package com.xinyuan.cms;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 左侧菜单栏应通过同一组主题变量同时支持白天、夜晚两套配色。
 */
class ThemeCssTest {

    @Test
    void sidebarColorsShouldBeDrivenByLightAndDarkThemeVariables() throws Exception {
        String css;
        try (InputStream in = getClass().getResourceAsStream("/static/css/app.css")) {
            assertNotNull(in);
            css = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }

        int rootEnd = css.indexOf('}');
        String root = css.substring(0, rootEnd);
        assertTrue(root.contains("--cms-sidebar-bg: #ffffff;"));
        assertTrue(root.contains("--cms-sidebar-text: #3d4857;"));
        assertTrue(root.contains("--cms-sidebar-text-hover: #1f2a3d;"));

        int darkStart = css.indexOf("html.theme-dark {");
        assertTrue(darkStart > 0);
        int darkEnd = css.indexOf('}', darkStart);
        String dark = css.substring(darkStart, darkEnd);
        assertTrue(dark.contains("--cms-sidebar-bg: #1f2a3d;"));
        assertTrue(dark.contains("--cms-sidebar-bg-hover: #2a3a54;"));
        assertTrue(dark.contains("--cms-sidebar-text: #c3cddb;"));

        assertTrue(css.contains("background-color: var(--cms-sidebar-bg);"));
        assertTrue(css.contains("color: var(--cms-sidebar-text);"));
        assertTrue(css.contains("color: var(--cms-sidebar-brand-text);"));
        assertTrue(css.contains("color: var(--cms-sidebar-text-hover);"));
        assertTrue(css.contains("background: var(--cms-sidebar-scrollbar);"));
        assertTrue(css.contains("border: 1px solid var(--cms-sidebar-flyout-border);"));

        int sidebarStart = css.indexOf(".cms-sidebar {");
        int sidebarEnd = css.indexOf(".cms-sidebar.is-collapsed", sidebarStart);
        String sidebarRule = css.substring(sidebarStart, sidebarEnd);
        assertTrue(sidebarRule.contains("background-color: var(--cms-sidebar-bg);"));
        assertFalse(sidebarRule.contains("#1f2a3d"));
    }
}
