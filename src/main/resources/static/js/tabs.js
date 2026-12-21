/**
 * 合同管理平台 - 工作台页签（tab）管理器
 *
 * 职责：
 *  - 左侧菜单点击后在右侧内容区打开/激活一个页签（iframe 承载业务页面）
 *  - 页签支持切换、单独关闭、关闭其他、关闭全部、刷新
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
        seq: 0
    };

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

        // 直接访问 /workspace/** 时，打开入口指定的业务页签
        const initial = readInitialUrl();
        if (initial) {
            openTab({key: "url:" + initial, title: titleFor(initial), url: initial});
            // 清掉地址栏中的初始参数，避免刷新后重复打开
            if (window.history && window.history.replaceState) {
                window.history.replaceState(null, "", "/workspace");
            }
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
            // 「工作台」菜单项：返回首页并清空页签
            if (target.getAttribute("data-menu-key") === "dashboard") {
                goHome();
                highlightMenu("dashboard");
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
        if (url === "/" || url.indexOf("/index") === 0) {
            return "工作台";
        }
        if (url.indexOf("/invoices/import") === 0) {
            return "批量导入";
        }
        if (url.indexOf("/invoices/new") === 0) {
            return "新增发票";
        }
        if (url.indexOf("/invoices") === 0) {
            return /^\/invoices\/\d+/.test(url) ? "发票详情" : "发票管理";
        }
        if (url.indexOf("/contracts/new") === 0) {
            return "新增合同";
        }
        if (url.indexOf("/contracts") === 0) {
            return /^\/contracts\/\d+/.test(url) ? "合同详情" : "合同管理";
        }
        return "页面";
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
     * @param {{key: string, title: string, url: string}} options
     */
    function openTab(options) {
        if (!options || !options.url) {
            return null;
        }
        const key = options.key || options.url;

        // 已存在则直接激活
        const existing = findTab(key);
        if (existing) {
            activateTab(existing.key);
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
        return tab;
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

        el.addEventListener("click", function () {
            activateTab(tab.key);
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
        if (tab.key && tab.key.indexOf("menu:") === 0) {
            const parts = tab.key.split(":");
            menuKey = parts[1] || null;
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
                tab.iframe.remove();
                tab.el.remove();
                TabManager.tabs.delete(key);
            }
        });
        activateTab(keepTab.key);
        updateEmptyState();
    }

    function closeAllTabs() {
        Array.from(TabManager.tabs.keys()).forEach(function (key) {
            const tab = TabManager.tabs.get(key);
            tab.iframe.remove();
            tab.el.remove();
            TabManager.tabs.delete(key);
        });
        TabManager.activeKey = null;
        setHeaderTitle("工作台");
        updateEmptyState();
    }

    /* ---------------- 其它辅助 ---------------- */

    function reloadCurrentTab() {
        const tab = findActiveTab();
        if (!tab) {
            return;
        }
        // 重新赋值 src 触发重载（使用页签记录的当前地址，包含 iframe 内跳转后的地址）
        tab.iframe.src = tab.url;
        // 刷新后重新标记激活，避免 iframe 内跳转后丢失激活态
        tab.iframe.classList.add("is-active");
        tab.el.classList.add("is-active");
        TabManager.activeKey = tab.key;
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

        openTab({key: "menu:" + key + ":" + url, title: title, url: url});

        // 移动端点击后自动收起侧边栏
        if (window.matchMedia("(max-width: 767.98px)").matches) {
            toggleSidebar(false);
        }
    }

    /* ---------------- 供 iframe 内页面调用的导航接口 ---------------- */

    /**
     * 打开（或激活）一个页签。可由 iframe 内页面通过 window.parent.cmsOpenTabByUrl 调用。
     */
    function openByUrl(url, title, key) {
        if (!url) {
            return null;
        }
        return openTab({key: key || ("url:" + url), title: title || titleFor(url), url: url});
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
        return openTab({key: (keyPrefix || "url:") + ":" + uniqueUrl, title: title || titleFor(url), url: uniqueUrl});
    }

    /**
     * 把当前激活页签的地址替换为新地址（例如：新增页签保存后切换到详情）。
     */
    function replaceCurrent(url, title) {
        const tab = findActiveTab();
        if (!tab || !url) {
            return null;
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
     * 返回工作台首页：关闭全部页签，恢复首页内容显示。
     */
    function goHome() {
        closeAllTabs();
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
    window.cmsCloseAllTabs = closeAllTabs;
    window.cmsOpenTab = openTab;
    window.cmsOpenTabByUrl = openByUrl;
    window.cmsOpenTempTab = openTemp;
    window.cmsReplaceCurrentTab = replaceCurrent;
    window.cmsReloadCurrent = reloadCurrent;
    window.cmsGoHome = goHome;
    window.cmsCloseCurrent = closeCurrent;

    document.addEventListener("DOMContentLoaded", init);
})();
