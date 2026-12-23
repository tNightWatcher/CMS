/**
 * 合同管理平台 - 工作台页签（tab）管理器
 *
 * 职责：
 *  - 左侧菜单点击后在右侧内容区打开/激活一个页签（iframe 承载业务页面）
 *  - 页签支持切换、单独关闭、关闭其他、关闭全部、刷新
 *  - 页签右键弹出悬浮菜单：刷新 / 关闭当前 / 关闭左侧 / 关闭右侧 / 关闭所有
 *  - 页签数量上限由后端下发的 app.ui.max-tabs 配置，超限时给出提示
 *  - 支持从 iframe 内页面发起导航（新建页签 / 刷新当前页签 / 改写当前页签）
 *
 * 约定：
 *  - 菜单打开的页签唯一键为「menu:菜单key:地址」，同一菜单重复点击只激活不新建
 *  - 页签内跳转的页签唯一键为「url:地址」，同一地址只保留一个页签
 */
(function () {
    "use strict";

    const TabManager = {
        /** 页签上限（由服务端注入；未注入时用默认值 10） */
        maxTabs: 10,
        /** 页签容器 */
        tabbar: null,
        /** 内容容器 */
        content: null,
        /** 空状态提示 */
        emptyState: null,
        /** 首页内容元素（工作台首页，不占用页签） */
        homeContent: null,
        /** 首页内容层容器（覆盖在内容区上，有页签时隐藏） */
        homeLayer: null,
        /** 页签集合：key -> {key, title, url, iframe, el} */
        tabs: new Map(),
        /** 当前激活的页签 key */
        activeKey: null,
        /** 页签序号（用于 DOM id） */
        seq: 0,
        /** 页签右键菜单元素（懒创建） */
        contextMenu: null
    };

    /* ---------------- 固定的「工作台」首页页签（不可关闭） ---------------- */

    const HOME_KEY = "pinned:home";
    const HOME_URL = "/home";
    const HOME_TITLE = "工作台";

    /**
     * 确保固定的首页页签存在并返回它（已存在则复用，否则在最左侧新建）。
     * 首页页签带 pinned 标记：无关闭按钮，且所有关闭操作都会跳过它。
     */
    function ensurePinnedHomeTab() {
        const existing = findTab(HOME_KEY);
        if (existing) {
            return existing;
        }
        const seq = ++TabManager.seq;
        const iframe = document.createElement("iframe");
        iframe.className = "cms-panel";
        iframe.id = "cmsPanel" + seq;
        iframe.name = "cmsPanel" + seq;
        iframe.src = HOME_URL;
        iframe.setAttribute("title", HOME_TITLE);
        iframe.setAttribute("data-tab-key", HOME_KEY);
        TabManager.content.insertBefore(iframe, TabManager.content.firstChild);

        const tab = {key: HOME_KEY, title: HOME_TITLE, url: HOME_URL, iframe: iframe, el: null, pinned: true};
        tab.el = buildTabElement(tab);
        const first = TabManager.tabbar.querySelector(".cms-tab");
        if (first) {
            TabManager.tabbar.insertBefore(tab.el, first);
        } else {
            insertTabElement(tab.el);
        }
        TabManager.tabs.set(HOME_KEY, tab);
        return tab;
    }

    /** 激活固定的首页页签。 */
    function openPinnedHome() {
        const tab = ensurePinnedHomeTab();
        activateTab(tab.key);
        scrollTabIntoView(tab.el);
    }

    /* ---------------- 初始化 ---------------- */

    function init() {
        TabManager.tabbar = document.getElementById("cmsTabbar");
        TabManager.content = document.getElementById("cmsContent");
        if (!TabManager.tabbar || !TabManager.content) {
            return;
        }
        TabManager.emptyState = document.getElementById("cmsEmptyState");
        TabManager.homeContent = document.getElementById("cmsHomeContent");
        // 首页内容层（#cmsHomeLayer）是覆盖在内容区上的一层遮罩，
        // 有页签时必须整体隐藏，否则会盖住 iframe 面板并吞掉点击。
        TabManager.homeLayer = document.getElementById("cmsHomeLayer");
        TabManager.maxTabs = readMaxTabs();
        syncHomeLayerOffset();

        // 页签工具按钮需要单独占据工具区，先移到容器末尾
        const tools = TabManager.tabbar.querySelector(".cms-tabbar-tools");
        if (tools) {
            TabManager.tabbar.appendChild(tools);
        }

        // 固定的「工作台」首页页签：常驻最左侧，不可关闭
        ensurePinnedHomeTab();

        // 直接访问 /workspace?url=... 时，在首页页签之外再打开入口指定的业务页签
        const initial = readInitialUrl();
        if (initial) {
            openTab({key: tabKeyFor(initial), title: titleFor(initial), url: initial});
            // 清掉地址栏中的初始参数，避免刷新后重复打开
            if (window.history && window.history.replaceState) {
                window.history.replaceState(null, "", "/workspace");
            }
        } else {
            activateTab(HOME_KEY);
        }

        // 菜单点击：事件委托，菜单项由后端模板渲染 data-onclick="cmsOpenMenu(this, event)"
        document.addEventListener("click", function (e) {
            const target = e.target.closest ? e.target.closest("[data-onclick]") : null;
            if (!target) {
                return;
            }
            const expr = target.getAttribute("data-onclick");
            if (expr !== "cmsOpenMenu(this, event)") {
                return;
            }
            e.preventDefault();
            // 「工作台」菜单项：激活固定的首页页签（不关闭其它页签）
            if (target.getAttribute("data-menu-key") === "dashboard") {
                openPinnedHome();
                return;
            }
            openMenu(target, e);
        });

        updateEmptyState();
    }

    function readMaxTabs() {
        const el = document.getElementById("cmsMaxTabs");
        const raw = el ? el.getAttribute("data-max-tabs") : null;
        const n = parseInt(raw, 10);
        return Number.isFinite(n) && n > 0 ? n : 10;
    }

    function readInitialUrl() {
        const el = document.getElementById("cmsInitialUrl");
        const url = el ? el.getAttribute("data-initial-url") : null;
        return url && url.length > 1 ? url : null;
    }

    /**
     * 根据业务地址推断页签标题（与左侧菜单保持一致）。
     */
    function titleFor(url) {
        if (!url) {
            return "页面";
        }
        const path = url.split("?")[0].split("#")[0];
        if (path === "/" || path === "/home" || path.indexOf("/index") === 0) {
            return "工作台";
        }
        if (path === "/profile") {
            return "个人信息";
        }
        if (path === "/messages") {
            return "消息中心";
        }
        if (path === "/companies") {
            return "公司中心";
        }
        if (path === "/companies/current") {
            return "当前公司管理";
        }
        if (/^\/companies\/\d+$/.test(path)) {
            return "公司管理";
        }
        if (path.indexOf("/invoices/import") === 0) {
            return "批量导入";
        }
        if (path === "/invoices/new") {
            return "新增发票";
        }
        if (/^\/invoices\/\d+\/edit$/.test(path)) {
            return "编辑发票";
        }
        if (/^\/invoices\/\d+$/.test(path)) {
            return "发票详情";
        }
        if (path.indexOf("/invoices") === 0) {
            return "发票管理";
        }
        if (path === "/contracts/new") {
            return "新增合同";
        }
        if (/^\/contracts\/\d+\/edit$/.test(path)) {
            return "编辑合同";
        }
        if (/^\/contracts\/\d+$/.test(path)) {
            return "合同详情";
        }
        if (path.indexOf("/contracts") === 0) {
            return "合同管理";
        }
        return "页面";
    }

    /**
     * 页签的唯一键：决定「哪些页面共用一个页签」。
     *  - 列表页等：按原地址区分（menu:菜单key:地址，或 url:地址）
     *  - 新增 / 详情 / 编辑 等单条数据页：同一类页面共用一个页签，切换到另一条数据时替换旧页签
     *    （如 /invoices/1/edit 与 /invoices/2/edit 共用「编辑发票」页签，后者顶替前者）
     *  - 其余普通页签：url:地址
     */
    function tabKeyFor(url, baseKey) {
        const family = entityFamily(url);
        if (family) {
            return "family:" + family;
        }
        return baseKey || ("url:" + url);
    }

    /**
     * 解析单条数据页的「页面类别」；返回 null 表示按普通地址处理。
     * 规则：路径以 new 结尾、或 /{id}/edit 结尾 -> 该类页面的新增/编辑；
     *      /{id}（数字 ID）-> 该类页面的详情。
     */
    function entityFamily(url) {
        if (!url) {
            return null;
        }
        const path = url.split("?")[0].split("#")[0];
        if (path === "/invoices/new") {
            return "invoice:new";
        }
        if (/^\/invoices\/\d+\/edit$/.test(path)) {
            return "invoice:edit";
        }
        if (/^\/invoices\/\d+$/.test(path)) {
            return "invoice:detail";
        }
        if (path === "/contracts/new") {
            return "contract:new";
        }
        if (path === "/messages") {
            return "messages";
        }
        if (/^\/contracts\/\d+\/edit$/.test(path)) {
            return "contract:edit";
        }
        if (/^\/contracts\/\d+$/.test(path)) {
            return "contract:detail";
        }
        return null;
    }

    /* ---------------- 页签查找 ---------------- */

    /**
     * 按页签 key 查找；未命中时按 iframe 的 data-tab-key 查找
     * （iframe 内跳转后地址可能已变化，但 key 仍保留原始值）。
     */
    function findTab(key) {
        if (!key) {
            return null;
        }
        if (TabManager.tabs.has(key)) {
            return TabManager.tabs.get(key);
        }
        const iframe = TabManager.content.querySelector('iframe.cms-panel[data-tab-key="' + key + '"]');
        if (!iframe) {
            return null;
        }
        return TabManager.tabs.get(iframe.getAttribute("data-tab-key")) || null;
    }

    /**
     * 查找当前页签：优先按激活 key，其次按 iframe 自身的 data-tab-key。
     */
    function findActiveTab() {
        if (TabManager.activeKey && TabManager.tabs.has(TabManager.activeKey)) {
            return TabManager.tabs.get(TabManager.activeKey);
        }
        const iframe = TabManager.content.querySelector("iframe.cms-panel.is-active");
        if (iframe) {
            return TabManager.tabs.get(iframe.getAttribute("data-tab-key")) || null;
        }
        // 兜底：只有一个页签且处于可见状态时，视为当前页签
        if (TabManager.tabs.size === 1) {
            const only = TabManager.tabs.values().next().value;
            if (only && only.iframe && only.iframe.classList.contains("is-active")) {
                return only;
            }
        }
        return null;
    }

    /* ---------------- 打开 / 激活页签 ---------------- */

    /**
     * 打开或激活一个页签。
     *  - 同一类单条数据页（新增/详情/编辑）共用一个页签：
     *    已存在且是同一地址 -> 激活；是另一条数据 -> 原地替换内容并激活（顶替旧数据）
     * @param {{key: string, title: string, url: string}} options
     */
    function openTab(options) {
        if (!options || !options.url) {
            return null;
        }
        const key = tabKeyFor(options.url, options.key);

        // 已存在则激活；同类别但地址不同（另一条数据）则原地替换
        const existing = findTab(key);
        if (existing) {
            if (existing.url !== options.url) {
                replaceTabContent(existing, options.url, options.title);
            }
            activateTab(existing.key);
            scrollTabIntoView(existing.el);
            return existing;
        }

        // 超出上限：提示并拒绝打开
        if (TabManager.tabs.size >= TabManager.maxTabs) {
            notifyLimit();
            return null;
        }

        const seq = ++TabManager.seq;
        const iframe = document.createElement("iframe");
        iframe.className = "cms-panel";
        iframe.id = "cmsPanel" + seq;
        iframe.name = "cmsPanel" + seq;
        iframe.src = options.url;
        iframe.setAttribute("title", options.title || "页面");
        iframe.setAttribute("data-tab-key", key);
        iframe.addEventListener("load", function () {
            syncTabTitle(tab);
        });

        TabManager.content.appendChild(iframe);

        const tab = {
            key: key,
            title: options.title || titleFor(options.url),
            url: options.url,
            iframe: iframe,
            el: null
        };
        tab.el = buildTabElement(tab);
        insertTabElement(tab.el);

        TabManager.tabs.set(key, tab);
        activateTab(key);
        scrollTabIntoView(tab.el);
        updateEmptyState();
        // 页面未设置 <title> 时（如详情页），加载完成后按地址回退推断标题
        syncTabTitle(tab);
        return tab;
    }

    /**
     * 用新地址/标题替换已有页签的内容（顶替旧数据），保留页签位置与 DOM。
     */
    function replaceTabContent(tab, url, title) {
        if (!tab) {
            return;
        }
        tab.url = url;
        tab.title = title || titleFor(url);
        tab.el.setAttribute("title", tab.title);
        const titleEl = tab.el.querySelector(".cms-tab-title");
        if (titleEl) {
            titleEl.textContent = tab.title;
        }
        // 重新赋值 src 触发 iframe 重新加载新数据
        tab.iframe.src = url;
        tab.iframe.setAttribute("title", tab.title);
    }

    /**
     * 新开页签后把它滚动到可见区域（页签较多出现横向滚动时）。
     */
    function scrollTabIntoView(el) {
        if (el && el.scrollIntoView) {
            try {
                el.scrollIntoView({block: "nearest", inline: "nearest"});
            } catch (e) {
                el.scrollIntoView();
            }
        }
    }

    function buildTabElement(tab) {
        const el = document.createElement("div");
        el.className = "cms-tab";
        el.setAttribute("data-tab-key", tab.key);
        el.setAttribute("title", tab.title);

        const title = document.createElement("span");
        title.className = "cms-tab-title";
        title.textContent = tab.title;
        el.appendChild(title);

        if (tab.pinned) {
            el.classList.add("is-pinned");
            el.setAttribute("title", tab.title + "（固定页签，不可关闭）");
        } else {
            const close = document.createElement("button");
            close.type = "button";
            close.className = "cms-tab-close";
            close.setAttribute("title", "关闭");
            close.setAttribute("aria-label", "关闭页签");
            close.textContent = "×";
            close.addEventListener("click", function (e) {
                e.stopPropagation();
                closeTab(tab.key);
            });
            el.appendChild(close);
        }

        el.addEventListener("click", function () {
            activateTab(tab.key);
        });
        // 右键：弹出页签操作菜单（阻止浏览器默认右键菜单）
        el.addEventListener("contextmenu", function (e) {
            e.preventDefault();
            e.stopPropagation();
            openContextMenu(tab, e.clientX, e.clientY);
        });
        return el;
    }

    function insertTabElement(el) {
        const tools = TabManager.tabbar.querySelector(".cms-tabbar-tools");
        if (tools) {
            TabManager.tabbar.insertBefore(el, tools);
        } else {
            TabManager.tabbar.appendChild(el);
        }
    }

    function activateTab(key) {
        const target = findTab(key);
        if (!target) {
            return;
        }
        TabManager.activeKey = target.key;
        TabManager.tabs.forEach(function (tab) {
            const active = tab.key === target.key;
            tab.iframe.classList.toggle("is-active", active);
            tab.el.classList.toggle("is-active", active);
        });
        setHeaderTitle(target.title);
        syncMenuHighlight(target);
        updateEmptyState();
    }

    /**
     * 页签激活时同步左侧菜单高亮（菜单页签 key 形如 menu:invoiceList:/invoices）。
     */
    function syncMenuHighlight(tab) {
        let menuKey = null;
            if (tab.key === HOME_KEY) {
                menuKey = "dashboard";
            } else if (tab.key && tab.key.indexOf("menu:") === 0) {
                const parts = tab.key.split(":");
                menuKey = parts[1] || null;
            } else if (tab.key === "family:messages") {
                menuKey = "messageCenter";
            }
        if (menuKey) {
            highlightMenu(menuKey);
        }
    }

    function highlightMenu(menuKey) {
        document.querySelectorAll(".cms-menu-item[data-menu-key]").forEach(function (item) {
            item.classList.toggle("is-active", item.getAttribute("data-menu-key") === menuKey);
        });
    }

    /**
     * 页面加载完成后，用页面自身标题同步页签标题（让详情/编辑等页面显示准确名称）。
     */
    function syncTabTitle(tab) {
        if (!tab || !tab.iframe) {
            return;
        }
        try {
            const doc = tab.iframe.contentDocument;
            if (!doc) {
                return;
            }
            // iframe 内部跳转（如「返回列表」）：同步页签记录的当前地址
            try {
                const loc = tab.iframe.contentWindow.location;
                if (loc && loc.href && loc.pathname) {
                    tab.url = loc.pathname + loc.search;
                }
            } catch (ignore) {
                // 忽略
            }
            const t = doc.title;
            if (t && t !== "合同管理平台") {
                tab.title = t;
                tab.el.setAttribute("title", t);
                const titleEl = tab.el.querySelector(".cms-tab-title");
                if (titleEl) {
                    titleEl.textContent = t;
                }
                if (TabManager.activeKey === tab.key) {
                    setHeaderTitle(t);
                }
            } else {
                // 页面未提供具体标题时，回退到按地址推断的标题
                const fallback = titleFor(tab.url);
                if (fallback && fallback !== tab.title) {
                    tab.title = fallback;
                    tab.el.setAttribute("title", fallback);
                    const titleEl = tab.el.querySelector(".cms-tab-title");
                    if (titleEl) {
                        titleEl.textContent = fallback;
                    }
                    if (TabManager.activeKey === tab.key) {
                        setHeaderTitle(fallback);
                    }
                }
            }
        } catch (e) {
            // 跨域或页面未就绪时忽略
        }
    }

    /* ---------------- 关闭页签 ---------------- */

    function closeTab(key) {
        const tab = findTab(key);
        if (!tab) {
            return;
        }
        key = tab.key;
        // 固定的首页页签不可关闭
        if (tab.pinned) {
            return;
        }
        // 记录当前激活的相邻页签，关闭后自动切换
        const wasActive = TabManager.activeKey === key;

        tab.iframe.remove();
        tab.el.remove();
        TabManager.tabs.delete(key);

        if (wasActive) {
            const next = pickNearestTab(key);
            if (next) {
                activateTab(next);
            } else {
                TabManager.activeKey = null;
                setHeaderTitle("工作台");
            }
        }
        updateEmptyState();
    }

    function pickNearestTab(closedKey) {
        const keys = Array.from(TabManager.tabs.keys());
        if (!keys.length) {
            return null;
        }
        const index = keys.indexOf(closedKey);
        if (index < 0) {
            return keys[0];
        }
        return keys[index + 1] || keys[index - 1] || keys[0];
    }

    function closeOtherTabs() {
        const keepTab = findActiveTab();
        if (!keepTab) {
            return;
        }
        Array.from(TabManager.tabs.keys()).forEach(function (key) {
            if (key !== keepTab.key) {
                const tab = TabManager.tabs.get(key);
                if (!tab || tab.pinned) {
                    return;
                }
                tab.iframe.remove();
                tab.el.remove();
                TabManager.tabs.delete(key);
            }
        });
        activateTab(keepTab.key);
        updateEmptyState();
    }

    function closeAllTabs() {
        // 关闭全部：仅关闭可关闭页签，固定的首页页签保留并激活
        Array.from(TabManager.tabs.keys()).forEach(function (key) {
            const tab = TabManager.tabs.get(key);
            if (!tab || tab.pinned) {
                return;
            }
            tab.iframe.remove();
            tab.el.remove();
            TabManager.tabs.delete(key);
        });
        const home = ensurePinnedHomeTab();
        activateTab(home.key);
        updateEmptyState();
    }

    /**
     * 关闭指定页签左侧的所有页签（保持 target 页签打开）。
     */
    function closeLeftTabs(key) {
        const keys = Array.from(TabManager.tabs.keys());
        const index = keys.indexOf(key);
        if (index <= 0) {
            return;
        }
        keys.slice(0, index).forEach(function (k) {
            removeTabSilently(k);
        });
        afterBulkClose();
    }

    /**
     * 关闭指定页签右侧的所有页签（保持 target 页签打开）。
     */
    function closeRightTabs(key) {
        const keys = Array.from(TabManager.tabs.keys());
        const index = keys.indexOf(key);
        if (index < 0 || index >= keys.length - 1) {
            return;
        }
        keys.slice(index + 1).forEach(function (k) {
            removeTabSilently(k);
        });
        afterBulkClose();
    }

    /**
     * 批量关闭时直接移除页签 DOM 与记录（不做逐个激活切换）。
     */
    function removeTabSilently(key) {
        const tab = TabManager.tabs.get(key);
        if (!tab) {
            return;
        }
        if (tab.pinned) {
            return;
        }
        tab.iframe.remove();
        tab.el.remove();
        TabManager.tabs.delete(key);
    }

    /**
     * 批量关闭后修正激活态：原激活页签仍在则保持；否则激活剩余页签中离被关闭位置最近的一个，
     * 没有剩余页签时回到工作台首页。
     */
    function afterBulkClose() {
        if (TabManager.activeKey && TabManager.tabs.has(TabManager.activeKey)) {
            activateTab(TabManager.activeKey);
        } else {
            const remaining = Array.from(TabManager.tabs.keys());
            if (remaining.length) {
                activateTab(remaining[remaining.length - 1]);
            } else {
                TabManager.activeKey = null;
                setHeaderTitle("工作台");
            }
        }
        updateEmptyState();
    }

    /* ---------------- 页签右键菜单 ---------------- */

    /**
     * 弹出页签悬浮菜单，菜单项：
     *  - 刷新：刷新右键的页签（重新加载数据）
     *  - 关闭当前：关闭右键的页签
     *  - 关闭左侧 / 关闭右侧：关闭该页签左/右侧所有页签（无对应页签时禁用）
     *  - 关闭所有：关闭当前打开的所有页签
     */
    function openContextMenu(tab, x, y) {
        if (!tab || !TabManager.tabs.has(tab.key)) {
            return;
        }
        const keys = Array.from(TabManager.tabs.keys());
        const index = keys.indexOf(tab.key);
        // 可关闭页签（排除固定的首页页签）
        const hasLeft = keys.slice(0, index).some(function (k) {
            const t = TabManager.tabs.get(k);
            return t && !t.pinned;
        });
        const hasRight = keys.slice(index + 1).some(function (k) {
            const t = TabManager.tabs.get(k);
            return t && !t.pinned;
        });
        const closableCount = keys.filter(function (k) {
            const t = TabManager.tabs.get(k);
            return t && !t.pinned;
        }).length;

        const menu = ensureContextMenu();
        // 记录右键目标页签与禁用状态
        menu.setAttribute("data-tab-key", tab.key);
        const items = menu.querySelectorAll(".cms-tab-context-item");
        items.forEach(function (item) {
            const action = item.getAttribute("data-action");
            let disabled = false;
            if (action === "closeCurrent") {
                disabled = !!tab.pinned;
            } else if (action === "closeLeft") {
                disabled = !hasLeft;
            } else if (action === "closeRight") {
                disabled = !hasRight;
            } else if (action === "closeAll") {
                disabled = closableCount === 0;
            }
            item.classList.toggle("is-disabled", disabled);
            item.setAttribute("aria-disabled", disabled ? "true" : "false");
        });

        // 先显示再按实际尺寸修正位置，避免贴边溢出
        menu.style.display = "block";
        menu.style.visibility = "hidden";
        const rect = menu.getBoundingClientRect();
        const vw = window.innerWidth || document.documentElement.clientWidth;
        const vh = window.innerHeight || document.documentElement.clientHeight;
        let left = x;
        let top = y;
        if (left + rect.width > vw - 4) {
            left = Math.max(4, vw - rect.width - 4);
        }
        if (top + rect.height > vh - 4) {
            top = Math.max(4, vh - rect.height - 4);
        }
        menu.style.left = left + "px";
        menu.style.top = top + "px";
        menu.style.visibility = "visible";
    }

    function ensureContextMenu() {
        if (TabManager.contextMenu && document.body.contains(TabManager.contextMenu)) {
            return TabManager.contextMenu;
        }
        const menu = document.createElement("div");
        menu.className = "cms-tab-context-menu";
        menu.setAttribute("role", "menu");
        menu.setAttribute("aria-label", "页签操作");
        menu.style.display = "none";

        const defs = [
            {action: "refresh", label: "刷新", icon: "M21 12a9 9 0 1 1-2.64-6.36 M21 3v6h-6"},
            {action: "closeCurrent", label: "关闭当前页签", icon: "M6 6l12 12M18 6L6 18"},
            {action: "closeLeft", label: "关闭左侧页签", icon: "M15 6l-6 6 6 6"},
            {action: "closeRight", label: "关闭右侧页签", icon: "M9 6l6 6-6 6"},
            {action: "closeAll", label: "关闭所有页签", icon: "M4 7h16M9 7V5h6v2M6 7l1 13h10l1-13"}
        ];
        defs.forEach(function (def) {
            const item = document.createElement("div");
            item.className = "cms-tab-context-item";
            item.setAttribute("role", "menuitem");
            item.setAttribute("tabindex", "0");
            item.setAttribute("data-action", def.action);

            const svgNs = "http://www.w3.org/2000/svg";
            const svg = document.createElementNS(svgNs, "svg");
            svg.setAttribute("viewBox", "0 0 24 24");
            svg.setAttribute("width", "15");
            svg.setAttribute("height", "15");
            svg.setAttribute("aria-hidden", "true");
            const path = document.createElementNS(svgNs, "path");
            path.setAttribute("d", def.icon);
            svg.appendChild(path);
            item.appendChild(svg);

            const label = document.createElement("span");
            label.textContent = def.label;
            item.appendChild(label);

            item.addEventListener("click", function (e) {
                e.stopPropagation();
                handleContextAction(def.action);
            });
            item.addEventListener("keydown", function (e) {
                if (e.key === "Enter" || e.key === " ") {
                    e.preventDefault();
                    handleContextAction(def.action);
                }
            });
            menu.appendChild(item);
        });

        document.body.appendChild(menu);
        TabManager.contextMenu = menu;

        // 点击菜单外、按 Esc、窗口失焦/滚动时关闭菜单
        document.addEventListener("mousedown", function (e) {
            if (menu.style.display === "none") {
                return;
            }
            if (menu.contains(e.target)) {
                return;
            }
            hideContextMenu();
        });
        document.addEventListener("keydown", function (e) {
            if (e.key === "Escape") {
                hideContextMenu();
            }
        });
        window.addEventListener("blur", hideContextMenu);
        window.addEventListener("resize", hideContextMenu);
        // 页签行横向滚动时菜单位置会失准，直接关闭
        if (TabManager.tabbar) {
            TabManager.tabbar.addEventListener("scroll", hideContextMenu, {passive: true});
        }
        return menu;
    }

    function hideContextMenu() {
        if (TabManager.contextMenu) {
            TabManager.contextMenu.style.display = "none";
        }
    }

    /**
     * 执行右键菜单动作；动作针对「右键的那个页签」，而不是当前激活页签。
     */
    function handleContextAction(action) {
        const menu = TabManager.contextMenu;
        const key = menu ? menu.getAttribute("data-tab-key") : null;
        const tab = key ? TabManager.tabs.get(key) : null;
        hideContextMenu();
        if (!tab) {
            return;
        }
        switch (action) {
            case "refresh":
                reloadTab(tab);
                break;
            case "closeCurrent":
                closeTab(tab.key);
                break;
            case "closeLeft":
                closeLeftTabs(tab.key);
                break;
            case "closeRight":
                closeRightTabs(tab.key);
                break;
            case "closeAll":
                closeAllTabs();
                break;
            default:
                break;
        }
    }

    /**
     * 刷新指定页签（重新加载数据）。
     */
    function reloadTab(tab) {
        if (!tab || !tab.iframe) {
            return;
        }
        // 重新赋值 src 触发重载（使用页签记录的当前地址，包含 iframe 内跳转后的地址）
        tab.iframe.src = tab.url;
        // 同步激活态与左侧菜单高亮，避免非激活页签刷新后菜单仍指向旧页签
        activateTab(tab.key);
    }

    /* ---------------- 其它辅助 ---------------- */

    function reloadCurrentTab() {
        const tab = findActiveTab();
        if (!tab) {
            return;
        }
        reloadTab(tab);
    }

    function updateEmptyState() {
        const hasTabs = TabManager.tabs.size > 0;
        if (TabManager.emptyState) {
            TabManager.emptyState.style.display = hasTabs ? "none" : "";
        }
        // 有页签时隐藏首页内容，全部关闭后恢复显示。
        // 必须隐藏整个首页层（#cmsHomeLayer），它带有不透明背景与 z-index，
        // 只隐藏内层内容的话，遮罩仍会盖住 iframe 面板并拦截点击。
        if (TabManager.homeLayer) {
            TabManager.homeLayer.style.display = hasTabs ? "none" : "";
        }
        if (TabManager.homeContent) {
            TabManager.homeContent.style.display = hasTabs ? "none" : "";
        }
    }

    function setHeaderTitle(title) {
        const el = document.getElementById("cmsHeaderTitle");
        if (el) {
            el.textContent = title || "工作台";
        }
    }

    function notifyLimit() {
        const message = "页签数量已达上限（" + TabManager.maxTabs + " 个），请先关闭部分页签";
        if (window.cmsToast) {
            window.cmsToast(message, "warning");
        } else {
            alert(message);
        }
    }

    /* ---------------- 侧边栏交互 ---------------- */

    function toggleSidebar(forceOpen) {
        const sidebar = document.getElementById("cmsSidebar");
        if (!sidebar) {
            return;
        }
        if (window.matchMedia("(max-width: 767.98px)").matches) {
            const open = forceOpen === true || !sidebar.classList.contains("is-open");
            sidebar.classList.toggle("is-open", open);
            toggleBackdrop(open);
        } else {
            sidebar.classList.toggle("is-collapsed");
            scheduleHomeLayerSync();
        }
    }

    /**
     * 同步首页内容层的左边距，使其与侧边栏实际宽度一致。
     * <p>侧边栏折叠时宽度从 208px 变为 56px，首页层若不同步会出现左侧留白。</p>
     */
    function syncHomeLayerOffset() {
        const layer = TabManager.homeLayer;
        const sidebar = document.getElementById("cmsSidebar");
        if (!layer || !sidebar) {
            return;
        }
        if (window.matchMedia("(max-width: 767.98px)").matches) {
            layer.style.left = "";
            return;
        }
        layer.style.left = Math.round(sidebar.getBoundingClientRect().width) + "px";
    }

    /**
     * 侧边栏宽度带 0.18s 过渡动画，切换后立即读取宽度拿到的仍是旧值，
     * 因此在下一帧及过渡结束后再同步一次首页层偏移。
     */
    function scheduleHomeLayerSync() {
        const sidebar = document.getElementById("cmsSidebar");
        if (!sidebar) {
            syncHomeLayerOffset();
            return;
        }
        window.requestAnimationFrame(function () {
            syncHomeLayerOffset();
        });
        let done = false;
        const finish = function () {
            if (done) {
                return;
            }
            done = true;
            syncHomeLayerOffset();
            sidebar.removeEventListener("transitionend", finish);
        };
        sidebar.addEventListener("transitionend", finish);
        window.setTimeout(finish, 260);
    }

    function toggleBackdrop(show) {
        let backdrop = document.getElementById("cmsSidebarBackdrop");
        if (show) {
            if (!backdrop) {
                backdrop = document.createElement("div");
                backdrop.id = "cmsSidebarBackdrop";
                backdrop.className = "cms-sidebar-backdrop";
                backdrop.addEventListener("click", function () {
                    toggleSidebar(false);
                });
                document.body.appendChild(backdrop);
            }
        } else if (backdrop) {
            backdrop.remove();
        }
    }

    /**
     * 左侧菜单点击：拦截默认跳转，改由页签承载。
     */
    function openMenu(el, event) {
        if (!el) {
            return;
        }
        const url = el.getAttribute("data-menu-url");
        const title = el.getAttribute("data-menu-title");
        const key = el.getAttribute("data-menu-key") || url;
        if (!url) {
            return;
        }
        if (event) {
            event.preventDefault();
        }

        // 同步菜单高亮
        highlightMenu(key);

        openTab({key: tabKeyFor(url, "menu:" + key + ":" + url), title: title, url: url});

        // 移动端点击后自动收起侧边栏
        if (window.matchMedia("(max-width: 767.98px)").matches) {
            toggleSidebar(false);
        }
    }

    /* ---------------- 供 iframe 内页面调用的导航接口 ---------------- */

    /**
     * 打开（或激活）一个页签。可由 iframe 内页面通过 window.parent.cmsOpenTabByUrl 调用。
     * 同一类单条数据页（新增/详情/编辑）共用一个页签，打开另一条数据时顶替旧页签。
     */
    function openByUrl(url, title, key) {
        if (!url) {
            return null;
        }
        return openTab({key: tabKeyFor(url, key || ("url:" + url)), title: title || titleFor(url), url: url});
    }

    /**
     * 打开一个以当前时间为后缀的临时页签（用于「新增」等一次性页面，避免与已有页签冲突）。
     */
    function openTemp(url, title, keyPrefix) {
        if (!url) {
            return null;
        }
        const sep = url.indexOf("?") >= 0 ? "&" : "?";
        const uniqueUrl = url + sep + "_t=" + Date.now();
        return openTab({
            key: tabKeyFor(url, (keyPrefix || "url:") + ":" + uniqueUrl),
            title: title || titleFor(url),
            url: uniqueUrl
        });
    }

    /**
     * 把当前激活页签的地址替换为新地址（例如：新增页签保存后切换到详情）。
     */
    function replaceCurrent(url, title) {
        const tab = findActiveTab();
        if (!tab || !url) {
            return null;
        }
        // 目标地址属于另一类单条数据页（如新增保存后跳详情）：
        // 释放当前页签，改由目标类别页签承载，避免出现「新增发票 + 发票详情」两个同类页签
        const targetKey = tabKeyFor(url);
        if (targetKey !== tab.key) {
            closeTab(tab.key);
            return openTab({key: targetKey, title: title || titleFor(url), url: url});
        }
        tab.url = url;
        tab.title = title || titleFor(url);
        tab.el.setAttribute("title", tab.title);
        const titleEl = tab.el.querySelector(".cms-tab-title");
        if (titleEl) {
            titleEl.textContent = tab.title;
        }
        setHeaderTitle(tab.title);
        tab.iframe.src = url;
        tab.iframe.classList.add("is-active");
        tab.el.classList.add("is-active");
        TabManager.activeKey = tab.key;
        return tab;
    }

    /**
     * 刷新当前激活页签（iframe 内页面保存/删除后调用）。
     */
    function reloadCurrent() {
        reloadCurrentTab();
    }

    /**
     * 返回工作台首页：激活固定的首页页签（不关闭其它页签）。
     */
    function goHome() {
        openPinnedHome();
    }

    /**
     * 关闭当前激活页签（iframe 内页面删除成功后调用）。
     */
    function closeCurrent() {
        const tab = findActiveTab();
        if (tab) {
            closeTab(tab.key);
        }
    }

    /* ---------------- 导出全局 API ---------------- */

    window.cmsOpenMenu = openMenu;
    window.cmsToggleSidebar = toggleSidebar;
    window.cmsReloadCurrentTab = reloadCurrentTab;
    window.cmsCloseOtherTabs = closeOtherTabs;
    window.cmsCloseLeftTabs = closeLeftTabs;
    window.cmsCloseRightTabs = closeRightTabs;
    window.cmsCloseAllTabs = closeAllTabs;
    window.cmsHideTabContextMenu = hideContextMenu;
    window.cmsOpenTab = openTab;
    window.cmsOpenTabByUrl = openByUrl;
    window.cmsOpenTempTab = openTemp;
    window.cmsReplaceCurrentTab = replaceCurrent;
    window.cmsReloadCurrent = reloadCurrent;
    window.cmsGoHome = goHome;
    window.cmsCloseCurrent = closeCurrent;

    document.addEventListener("DOMContentLoaded", init);
})();
