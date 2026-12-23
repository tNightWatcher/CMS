package com.xinyuan.cms.service;

import com.xinyuan.cms.enums.MenuKey;
import com.xinyuan.cms.vo.MenuGroupVO;
import com.xinyuan.cms.vo.MenuItemVO;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 工作台菜单服务：组装左侧菜单树。
 * <p>菜单是纯展示结构，不含业务逻辑；新增业务菜单时在此登记即可，
 * 页面与前端脚本无需改动。</p>
 */
@Service
public class MenuService {

    /** 内联 SVG 图标库：key 为图标标识，value 为 SVG 片段 */
    private static final Map<String, String> ICONS = Map.of(
            "home", icon("<path d=\"M3 10.5L12 3l9 7.5\"/><path d=\"M5 9.8V20h5v-6h4v6h5V9.8\"/>"),
            "message", icon("<path d=\"M18 8a6 6 0 0 0-12 0c0 7-3 7-3 9h18c0-2-3-2-3-9M10 21h4\"/>"),
            "invoice", icon("<path d=\"M6 3h9l4 4v14H6z\"/><path d=\"M15 3v4h4\"/><path d=\"M9.5 12h6\"/><path d=\"M9.5 16h6\"/>"),
            "contract", icon("<path d=\"M5 3h9l5 5v13H5z\"/><path d=\"M14 3v5h5\"/><path d=\"M8.5 12.5h7\"/><path d=\"M8.5 16.5h7\"/>"),
            "company", icon("<path d=\"M4 21V8l8-4 8 4v13\"/><path d=\"M9 21v-5h6v5\"/><path d=\"M8 10h.01M12 10h.01M16 10h.01M8 13h.01M12 13h.01M16 13h.01\"/>"),
            "upload", icon("<path d=\"M12 16V4\"/><path d=\"M7.5 8.5L12 4l4.5 4.5\"/><path d=\"M4 15v4h16v-4\"/>"),
            "money", icon("<circle cx=\"12\" cy=\"12\" r=\"8\"/><path d=\"M12 8v8\"/><path d=\"M9.5 10.5h5\"/><path d=\"M9.5 13.5h5\"/>")
    );

    /**
     * 构建左侧菜单分组。
     *
     * @param activeKey 当前激活的菜单标识，可为空
     * @return 菜单分组列表
     */
    public List<MenuGroupVO> buildMenuGroups(String activeKey) {
        List<MenuGroupVO> groups = new ArrayList<>();

        List<MenuItemVO> business = new ArrayList<>();
        business.add(item(MenuKey.DASHBOARD, "/"));
        groups.add(new MenuGroupVO("", business));

        List<MenuItemVO> invoice = new ArrayList<>();
        invoice.add(item(MenuKey.INVOICE_LIST, "/invoices"));
        invoice.add(item(MenuKey.INVOICE_NEW, "/invoices/new"));
        invoice.add(item(MenuKey.INVOICE_IMPORT, "/invoices/import"));
        groups.add(new MenuGroupVO("发票管理", invoice));

        List<MenuItemVO> contract = new ArrayList<>();
        contract.add(item(MenuKey.CONTRACT_LIST, "/contracts"));
        contract.add(item(MenuKey.CONTRACT_NEW, "/contracts/new"));
        groups.add(new MenuGroupVO("合同管理", contract));

        List<MenuItemVO> company = new ArrayList<>();
        company.add(item(MenuKey.COMPANY_CENTER, "/companies"));
        company.add(item(MenuKey.COMPANY_CURRENT, "/companies/current"));
        groups.add(new MenuGroupVO("公司管理", company));

        List<MenuItemVO> message = new ArrayList<>();
        message.add(item(MenuKey.MESSAGE_CENTER, "/messages"));
        MenuGroupVO messageGroup = new MenuGroupVO("消息中心", message);
        messageGroup.setDirect(true);
        groups.add(messageGroup);

        return groups;
    }

    /**
     * 根据菜单标识解析其地址，供页面控制器标记当前菜单使用。
     *
     * @param key 菜单标识
     * @return 菜单地址，找不到返回空串
     */
    public String urlOf(String key) {
        for (MenuGroupVO group : buildMenuGroups(null)) {
            for (MenuItemVO item : group.getItems()) {
                if (item.getKey().equals(key)) {
                    return item.getUrl();
                }
            }
        }
        return "";
    }

    private MenuItemVO item(MenuKey menuKey, String url) {
        return new MenuItemVO(menuKey.getKey(), menuKey.getTitle(),
                ICONS.getOrDefault(menuKey.getIcon(), ICONS.get("home")), url,
                Collections.emptyMap());
    }

    /**
     * 生成内联 SVG 图标。
     * <p>必须带 {@code width}/{@code height} 属性：内联 SVG 没有尺寸属性时浏览器默认按
     * 300x150 渲染，会在 flex 布局中撑破菜单栏（表现为图标异常巨大）。</p>
     */
    private static String icon(String body) {
        return "<svg viewBox=\"0 0 24 24\" width=\"16\" height=\"16\" aria-hidden=\"true\">" + body + "</svg>";
    }
}
