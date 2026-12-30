/**
 * 合同管理平台 前端公共脚本。
 * 只负责页面交互（调用 /api/** 接口、表单提交、弹窗），不承载业务逻辑。
 */
(function () {
    "use strict";


    /* ---------------- 页签环境辅助（iframe 内页面调用父窗口页签管理器） ---------------- */

    // 是否运行在工作台 iframe 内
    function inWorkspace() {
        try {
            return window.parent && window.parent !== window && typeof window.parent.cmsOpenTabByUrl === "function";
        } catch (e) {
            return false;
        }
    }

    function currentCsrfToken() {
        const meta = document.querySelector('meta[name="_csrf"]');
        return meta ? meta.getAttribute("content") || "" : "";
    }

    // 给原生 POST 表单补充同步令牌，页面刷新后从服务端渲染的 meta 读取
    function appendCsrfFields() {
        const token = currentCsrfToken();
        if (!token) {
            return;
        }
        document.querySelectorAll("form").forEach(function (form) {
            if ((form.getAttribute("method") || "get").toLowerCase() !== "post") {
                return;
            }
            if (form.querySelector('input[name="_csrf"]')) {
                return;
            }
            const input = document.createElement("input");
            input.type = "hidden";
            input.name = "_csrf";
            input.value = token;
            form.appendChild(input);
        });
    }

    /**
     * 站内跳转：在工作台内时由父窗口页签承载，独立打开时退化为普通跳转。
     * mode：open（新页签/激活已有页签，默认）| replace（替换当前页签地址）| temp（新建一次性页签）
     */
    window.cmsNavigate = function (url, mode, title) {
        if (!url) {
            return;
        }
        if (inWorkspace()) {
            if (mode === "replace") {
                window.parent.cmsReplaceCurrentTab(url, title);
                return;
            }
            if (mode === "temp") {
                window.parent.cmsOpenTempTab(url, title);
                return;
            }
            window.parent.cmsOpenTabByUrl(url, title);
            return;
        }
        window.location.href = url;
    };

    // 刷新当前工作台页签（iframe 内页面保存/删除后调用）
    window.cmsRefreshTab = function () {
        if (inWorkspace()) {
            window.parent.cmsReloadCurrent();
        } else {
            window.location.reload();
        }
    };

    // 个人信息修改后同步工作台右上角的头像和显示名称
    window.cmsRefreshHeaderUser = function (user) {
        if (!user) {
            return;
        }
        const displayName = user.displayName || user.nickname || user.username || "";
        document.querySelectorAll("[data-current-user-name]").forEach(function (el) {
            el.textContent = displayName;
        });
        if (user.avatarUrl) {
            document.querySelectorAll("[data-current-user-avatar]").forEach(function (img) {
                img.src = user.avatarUrl;
            });
        }
    };

    // 返回工作台首页（关闭全部页签）
    window.cmsBackHome = function () {
        if (inWorkspace()) {
            window.parent.cmsGoHome();
        } else {
            window.location.href = "/";
        }
    };

    // 关闭当前页签
    window.cmsCloseCurrentTab = function () {
        if (inWorkspace()) {
            window.parent.cmsCloseCurrent();
        } else {
            window.location.href = "/";
        }
    };

    /**
     * 绑定页签内链接：<a data-nav="open|replace|temp" href="/xxx">
     *  - open（默认）：新开或激活对应页签（列表 -> 详情/编辑 等）
     *  - replace：替换当前页签地址（返回列表等）
     *  - temp：新建一次性页签（新增）
     * 未设置 data-nav 的站内链接不做处理，保持 iframe 内普通跳转。
     */
    function bindTabLinks() {
        if (!inWorkspace()) {
            return;
        }
        document.addEventListener("click", function (e) {
            const a = e.target.closest ? e.target.closest("a[data-nav]") : null;
            if (!a) {
                return;
            }
            const href = a.getAttribute("href");
            if (!href || href.charAt(0) !== "/" || href.indexOf("//") === 0) {
                return;
            }
            e.preventDefault();
            window.cmsNavigate(href, a.getAttribute("data-nav"));
        });
    }

    document.addEventListener("DOMContentLoaded", bindTabLinks);

    /**
     * 标记「页签面板内页面」：业务页（iframe 文档）的 <html> 加 cms-panel-root，
     * 由 app.css 兜底启用纵向滚动，避免内容超出可视区时底部被裁切。
     * 独立打开（非 iframe）时不加，保持原行为。
     */
    function markPanelRoot() {
        if (inWorkspace()) {
            document.documentElement.classList.add("cms-panel-root");
        }
    }

    document.addEventListener("DOMContentLoaded", markPanelRoot);
    document.addEventListener("DOMContentLoaded", appendCsrfFields);

    /**
     * 列表页手动输入每页显示条数：
     *  - 只接受正整数（1 ~ input.max，超过按上限处理），非法输入回退为当前页面条数；
     *  - 与当前值相同则不重新加载；
     *  - 携带当前所有查询条件（URL 查询串原样保留），替换 size 并回到第 1 页。
     */
    window.cmsChangePageSize = function (input) {
        if (!input) {
            return;
        }
        const current = parseInt(input.dataset.current || "", 10);
        const max = parseInt(input.max || "", 10) || 500;
        let value = parseInt(input.value, 10);

        if (!Number.isFinite(value) || value < 1) {
            value = Number.isFinite(current) && current > 0 ? current : 20;
        }
        if (value > max) {
            value = max;
            cmsToast("每页最多显示 " + max + " 条，已按上限查询", "warning");
        }
        input.value = value;

        if (value === current) {
            return;
        }
        const params = new URLSearchParams(window.location.search);
        params.set("size", value);
        params.delete("page");
        const qs = params.toString();
        window.location.href = window.location.pathname + (qs ? "?" + qs : "");
    };

    // 每页条数输入框：回车立即生效
    window.cmsPageSizeKeydown = function (event, input) {
        if (event.key === "Enter") {
            event.preventDefault();
            window.cmsChangePageSize(input);
        }
    };

    /* ---------------- 通用工具 ---------------- */

    // 统一请求封装：解析 Result<T>，非 0 视为业务失败
    window.cmsRequest = async function (url, options) {
        const opts = Object.assign({credentials: "same-origin"}, options || {});
        const method = (opts.method || "GET").toUpperCase();
        if (method !== "GET" && method !== "HEAD" && method !== "OPTIONS" && method !== "TRACE") {
            const headers = new Headers(opts.headers || {});
            const token = currentCsrfToken();
            if (token) {
                headers.set("X-CSRF-Token", token);
            }
            opts.headers = headers;
        }
        const resp = await fetch(url, opts);
        let body;
        try {
            body = await resp.json();
        } catch (e) {
            throw new Error("响应解析失败（HTTP " + resp.status + "）");
        }
        if (body.code === 40100) {
            // 登录已失效：跳转登录页，登录后回到当前页面
            window.location.href = "/login?next=" + encodeURIComponent(window.location.pathname + window.location.search);
            throw new Error(body.message || "登录已过期");
        }
        if (body.code !== 0) {
            throw new Error(body.message || "操作失败");
        }
        return body.data;
    };

    window.cmsToast = function (message, type) {
        const container = document.getElementById("toastContainer");
        if (!container) {
            alert(message);
            return;
        }
        const el = document.createElement("div");
        el.className = "alert alert-" + (type || "info") + " alert-dismissible fade show shadow-sm";
        el.setAttribute("role", "alert");
        el.textContent = message;
        const close = document.createElement("button");
        close.type = "button";
        close.className = "btn-close";
        close.setAttribute("data-bs-dismiss", "alert");
        close.setAttribute("aria-label", "关闭");
        el.appendChild(close);
        container.appendChild(el);
        setTimeout(function () {
            el.remove();
        }, 5000);
    };

    window.cmsEscape = function (value) {
        if (value === null || value === undefined) {
            return "";
        }
        return String(value)
            .replace(/&/g, "&amp;")
            .replace(/</g, "&lt;")
            .replace(/>/g, "&gt;")
            .replace(/"/g, "&quot;")
            .replace(/'/g, "&#39;");
    };

    window.cmsFormatDate = function (value) {
        if (!value) {
            return "";
        }
        return String(value).replace("T", " ").substring(0, 10);
    };

    window.cmsFormatDateTime = function (value) {
        if (!value) {
            return "";
        }
        return String(value).replace("T", " ").substring(0, 19);
    };

    /* ---------------- 全屏显示（类似浏览器 F11） ---------------- */

    /**
     * 全屏 / 退出全屏：作用于工作台主文档（左侧菜单 + tab 行 + 内容区整体）。
     * 兼容标准 Fullscreen API 与旧版 webkit 前缀；仅由用户点击触发。
     */
    window.cmsToggleFullscreen = function () {
        var doc = document;
        var el = doc.documentElement;
        var active = doc.fullscreenElement || doc.webkitFullscreenElement;
        try {
            var p;
            if (active) {
                var exit = doc.exitFullscreen || doc.webkitExitFullscreen;
                if (exit) {
                    p = exit.call(doc);
                }
            } else {
                var enter = el.requestFullscreen || el.webkitRequestFullscreen;
                if (enter) {
                    p = enter.call(el);
                }
            }
            if (p && typeof p.catch === "function") {
                p.catch(function () {
                    /* 用户快速按 Esc 等导致的中断，忽略 */
                });
            }
        } catch (e) {
            /* 浏览器不支持或被安全策略拦截时忽略 */
        }
    };

    // 全屏状态变化时同步 html.is-fullscreen 类（控制工具按钮的进/出全屏图标切换）
    function syncFullscreenState() {
        var active = document.fullscreenElement || document.webkitFullscreenElement;
        document.documentElement.classList.toggle("is-fullscreen", !!active);
    }

    document.addEventListener("fullscreenchange", syncFullscreenState);
    document.addEventListener("webkitfullscreenchange", syncFullscreenState);

    /* ---------------- 主题（白天 / 夜晚） ---------------- */

    var THEME_KEY = "cms-theme";

    function currentTheme() {
        try {
            return localStorage.getItem(THEME_KEY) === "dark" ? "dark" : "light";
        } catch (e) {
            return "light";
        }
    }

    /**
     * 应用主题到当前文档：theme-dark 类驱动 app.css 的夜晚规则，
     * data-bs-theme 驱动 Bootstrap 组件（表单 / 表格 / 弹窗 / 提示）。
     */
    window.cmsApplyTheme = function (theme) {
        var dark = theme === "dark";
        document.documentElement.classList.toggle("theme-dark", dark);
        document.documentElement.setAttribute("data-bs-theme", dark ? "dark" : "light");
    };

    /**
     * 切换白天 / 夜晚主题：写入 localStorage（同源 iframe 共享），
     * 已打开的页签 iframe 通过 storage 事件自动跟随。
     */
    window.cmsToggleTheme = function () {
        var next = currentTheme() === "dark" ? "light" : "dark";
        try {
            localStorage.setItem(THEME_KEY, next);
        } catch (e) {
            /* 忽略：无法持久化时仅当前页生效 */
        }
        window.cmsApplyTheme(next);
    };

    // 兜底同步一次（正常情况下 head 内联脚本已先行设置，避免闪烁）
    window.cmsApplyTheme(currentTheme());

    // 工作台切换主题时，同源的已打开 iframe 页签跟随刷新样式
    window.addEventListener("storage", function (e) {
        if (e.key === THEME_KEY) {
            window.cmsApplyTheme(e.newValue === "dark" ? "dark" : "light");
        }
    });

    /* ---------------- 发票表单：商品明细行 ---------------- */

    window.addInvoiceItemRow = function () {
        const tbody = document.getElementById("itemRows");
        if (!tbody) {
            return;
        }
        const tr = document.createElement("tr");
        tr.innerHTML =
            '<td><input type="text" class="form-control form-control-sm" name="itemTaxCategoryCode"></td>' +
            '<td><input type="text" class="form-control form-control-sm" name="itemGoodsName"></td>' +
            '<td><input type="text" class="form-control form-control-sm" name="itemSpecModel"></td>' +
            '<td><input type="text" class="form-control form-control-sm" name="itemUnit" style="width:70px"></td>' +
            '<td><input type="number" step="0.01" class="form-control form-control-sm" name="itemQuantity"></td>' +
            '<td><input type="number" step="any" class="form-control form-control-sm" name="itemUnitPrice"></td>' +
            '<td><input type="number" step="0.01" class="form-control form-control-sm" name="itemAmount"></td>' +
            '<td><input type="text" class="form-control form-control-sm" name="itemTaxRate" style="width:70px"></td>' +
            '<td><input type="number" step="0.01" class="form-control form-control-sm" name="itemTaxAmount"></td>' +
            '<td class="text-center"><button type="button" class="btn btn-sm btn-outline-danger" onclick="removeInvoiceItemRow(this)">删除</button></td>';
        tbody.appendChild(tr);
    };

    window.removeInvoiceItemRow = function (btn) {
        const tr = btn.closest("tr");
        if (tr) {
            tr.remove();
        }
    };

    /**
     * 商品明细中的数量、金额、税额：失焦时统一只保留小数点后两位。
     * 单价不做位数限制（按实际数值录入与回显）。
     * blur 不冒泡，用捕获阶段委托，同时覆盖初始行与动态新增行。
     */
    const ITEM_TWO_DECIMAL_FIELDS = ["itemQuantity", "itemAmount", "itemTaxAmount"];
    document.addEventListener("blur", function (e) {
        const el = e.target;
        if (!el || el.tagName !== "INPUT" || ITEM_TWO_DECIMAL_FIELDS.indexOf(el.name) === -1) {
            return;
        }
        const raw = String(el.value).trim();
        if (raw === "") {
            return;
        }
        const n = Number(raw);
        if (!isFinite(n)) {
            return;
        }
        el.value = (Math.round(n * 100) / 100).toFixed(2);
    }, true);

    /* ---------------- 发票表单提交 ---------------- */

    window.submitInvoiceForm = async function (event) {
        event.preventDefault();
        const form = event.target;
        const formData = new FormData(form);

        const payload = {
            invoiceNo: formData.get("invoiceNo"),
            invoiceCode: formData.get("invoiceCode") || null,
            invoiceNumber: formData.get("invoiceNumber") || null,
            sellerTaxNo: formData.get("sellerTaxNo") || null,
            sellerName: formData.get("sellerName") || null,
            buyerTaxNo: formData.get("buyerTaxNo") || null,
            buyerName: formData.get("buyerName") || null,
            invoiceDate: formData.get("invoiceDate") ? formData.get("invoiceDate") + ":00" : null,
            amount: toNumberOrNull(formData.get("amount")),
            taxAmount: toNumberOrNull(formData.get("taxAmount")),
            totalAmount: toNumberOrNull(formData.get("totalAmount")),
            invoiceSource: formData.get("invoiceSource") || null,
            invoiceType: formData.get("invoiceType") || null,
            invoiceStatus: formData.get("invoiceStatus") || null,
            isPositive: formData.get("isPositive") === "true" ? true : (formData.get("isPositive") === "false" ? false : null),
            riskLevel: formData.get("riskLevel") || null,
            issuer: formData.get("issuer") || null,
            remark: formData.get("remark") || null,
            items: collectItems(form)
        };

        const id = form.dataset.invoiceId;
        const url = id ? "/api/invoices/" + id : "/api/invoices";
        const method = id ? "PUT" : "POST";
        const newFileInput = document.getElementById("newInvoiceAttachment");
        const hasNewAttachment = !id && newFileInput && newFileInput.files && newFileInput.files.length > 0;

        try {
            let options;
            if (hasNewAttachment) {
                const multipart = new FormData();
                multipart.append("invoice", new Blob([JSON.stringify(payload)], {type: "application/json"}));
                multipart.append("file", newFileInput.files[0]);
                options = {method: "POST", body: multipart};
            } else {
                options = {
                    method: method,
                    headers: {"Content-Type": "application/json"},
                    body: JSON.stringify(payload)
                };
            }
            const saved = await cmsRequest(url, options);
            cmsNavigate("/invoices/" + saved.id, "replace");
        } catch (e) {
            cmsToast(e.message, "danger");
        }
    };

    function collectItems(form) {
        const rows = form.querySelectorAll("#itemRows tr");
        const items = [];
        rows.forEach(function (tr) {
            const goodsName = tr.querySelector('[name="itemGoodsName"]').value.trim();
            if (!goodsName) {
                return;
            }
            items.push({
                taxCategoryCode: tr.querySelector('[name="itemTaxCategoryCode"]').value || null,
                goodsName: goodsName,
                specModel: tr.querySelector('[name="itemSpecModel"]').value || null,
                unit: tr.querySelector('[name="itemUnit"]').value || null,
                quantity: toTwoDecimalOrNull(tr.querySelector('[name="itemQuantity"]').value),
                unitPrice: toNumberOrNull(tr.querySelector('[name="itemUnitPrice"]').value),
                amount: toTwoDecimalOrNull(tr.querySelector('[name="itemAmount"]').value),
                taxRate: tr.querySelector('[name="itemTaxRate"]').value || null,
                taxAmount: toTwoDecimalOrNull(tr.querySelector('[name="itemTaxAmount"]').value)
            });
        });
        return items;
    }

    function toNumberOrNull(value) {
        if (value === null || value === undefined || String(value).trim() === "") {
            return null;
        }
        const n = Number(value);
        return isNaN(n) ? null : n;
    }

    /** 商品明细的数量/金额/税额：提交前只保留小数点后两位；单价不限位数。 */
    function toTwoDecimalOrNull(value) {
        const n = toNumberOrNull(value);
        return n === null ? null : Math.round(n * 100) / 100;
    }

    /* ---------------- 发票导入 ---------------- */

    window.submitInvoiceImport = async function (event) {
        event.preventDefault();
        const form = event.target;
        const fileInput = form.querySelector('input[type="file"]');
        if (!fileInput.files.length) {
            cmsToast("请选择 Excel 文件", "warning");
            return;
        }
        const formData = new FormData();
        formData.append("file", fileInput.files[0]);

        const resultBox = document.getElementById("importResult");
        resultBox.innerHTML = '<div class="text-muted">正在导入，请稍候…</div>';

        try {
            const result = await cmsRequest("/api/invoices/import", {method: "POST", body: formData});
            resultBox.innerHTML = renderImportResult(result);
        } catch (e) {
            resultBox.innerHTML = '<div class="alert alert-danger mb-0">' + cmsEscape(e.message) + "</div>";
        }
    };

    function renderImportResult(r) {
        let html = '<div class="alert alert-success"><strong>导入完成</strong>　' +
            "有效数据行 " + r.totalRows + "，成功 " + r.inserted + "，跳过 " + r.skipped +
            "，失败 " + r.failed + "；商品明细成功 " + r.itemInserted + "，跳过 " + r.itemSkipped + "</div>";
        if (r.errors && r.errors.length) {
            html += '<div class="table-responsive"><table class="table table-sm table-bordered"><thead><tr>' +
                "<th>Sheet</th><th>行号</th><th>数电发票号码</th><th>原因</th></tr></thead><tbody>";
            r.errors.forEach(function (err) {
                html += "<tr><td>" + cmsEscape(err.sheet) + "</td><td>" + err.row + "</td><td>" +
                    cmsEscape(err.invoiceNo) + "</td><td>" + cmsEscape(err.reason) + "</td></tr>";
            });
            html += "</tbody></table></div>";
        }
        return html;
    }

    /* ---------------- 合同编辑页表单暂存 ---------------- */

    const CONTRACT_EDIT_DRAFT_PREFIX = "cms:contract-edit-draft:";

    // 编辑页上传/删除附件会刷新当前页，刷新前暂存尚未保存的合同字段
    function saveContractEditDraft() {
        const form = document.getElementById("contractForm");
        if (!form || !form.dataset.contractId) {
            return;
        }
        const draft = {};
        ["partyA", "partyB", "totalAmount", "contractDate", "status"].forEach(function (name) {
            const field = form.elements.namedItem(name);
            draft[name] = field ? field.value : "";
        });
        try {
            window.sessionStorage.setItem(CONTRACT_EDIT_DRAFT_PREFIX + form.dataset.contractId, JSON.stringify(draft));
        } catch (e) {
            // 无法使用 sessionStorage 时不影响正常上传/删除
        }
    }

    function clearContractEditDraft(contractId) {
        try {
            window.sessionStorage.removeItem(CONTRACT_EDIT_DRAFT_PREFIX + contractId);
        } catch (e) {
            // ignore
        }
    }

    function restoreContractEditDraft() {
        const form = document.getElementById("contractForm");
        if (!form || !form.dataset.contractId) {
            return;
        }
        const key = CONTRACT_EDIT_DRAFT_PREFIX + form.dataset.contractId;
        let raw;
        try {
            raw = window.sessionStorage.getItem(key);
            window.sessionStorage.removeItem(key);
        } catch (e) {
            return;
        }
        if (!raw) {
            return;
        }
        try {
            const draft = JSON.parse(raw);
            Object.keys(draft).forEach(function (name) {
                const field = form.elements.namedItem(name);
                if (field && typeof draft[name] === "string") {
                    field.value = draft[name];
                }
            });
        } catch (e) {
            // 草稿内容损坏时直接忽略，保留服务端数据
        }
    }

    document.addEventListener("DOMContentLoaded", restoreContractEditDraft);

    /* ---------------- 合同表单提交 ---------------- */

    window.submitContractForm = async function (event) {
        event.preventDefault();
        const form = event.target;
        const formData = new FormData(form);

        const payload = {
            partyA: formData.get("partyA"),
            partyB: formData.get("partyB"),
            totalAmount: toNumberOrNull(formData.get("totalAmount")),
            contractDate: formData.get("contractDate") || null,
            status: formData.get("status") || null
        };

        const id = form.dataset.contractId;
        const url = id ? "/api/contracts/" + id : "/api/contracts";
        const method = id ? "PUT" : "POST";
        const newFileInput = document.getElementById("newContractAttachment");
        const hasNewAttachment = !id && newFileInput && newFileInput.files && newFileInput.files.length > 0;

        try {
            const options = hasNewAttachment
                ? {method: method, body: formData}
                : {
                    method: method,
                    headers: {"Content-Type": "application/json"},
                    body: JSON.stringify(payload)
                };
            const saved = await cmsRequest(url, options);
            if (id) {
                clearContractEditDraft(id);
            }
            cmsNavigate("/contracts/" + saved.id, "replace");
        } catch (e) {
            cmsToast(e.message, "danger");
        }
    };

    /* ---------------- 合同附件上传（每份合同至多一个，重复上传覆盖） ---------------- */

    window.uploadAttachment = async function (contractId, input) {
        if (!input || !input.files || !input.files.length) {
            return;
        }
        saveContractEditDraft();
        const formData = new FormData();
        formData.append("file", input.files[0]);
        try {
            await cmsRequest("/api/contracts/" + contractId + "/attachment", {
                method: "POST",
                body: formData
            });
            cmsToast("附件上传成功", "success");
            cmsRefreshTab();
        } catch (e) {
            cmsToast(e.message, "danger");
            clearContractEditDraft(contractId);
            input.value = "";
        }
    };

    window.deleteAttachment = async function (contractId) {
        if (!confirm("确认删除该合同附件？删除后不可恢复。")) {
            return;
        }
        saveContractEditDraft();
        try {
            await cmsRequest("/api/contracts/" + contractId + "/attachment", {method: "DELETE"});
            cmsToast("附件已删除", "success");
            cmsRefreshTab();
        } catch (e) {
            cmsToast(e.message, "danger");
            clearContractEditDraft(contractId);
        }
    };

    /* ---------------- 删除确认（发票 / 合同） ---------------- */

    /**
     * 页签内表单删除：确认后以 fetch 提交，成功后刷新/关闭对应页签。
     * 独立打开页面时退化为普通表单提交（由表单默认行为完成跳转）。
     */
    window.confirmDeleteInvoice = function (event, form) {
        const msg = "确认删除该发票？删除后其商品明细一并删除，已关联的合同将自动解除关联。";
        if (!confirm(msg)) {
            event.preventDefault();
            return false;
        }
        if (!inWorkspace()) {
            return true;
        }
        event.preventDefault();
        fetch(form.action, {
            method: "POST",
            credentials: "same-origin",
            headers: {"X-CSRF-Token": currentCsrfToken()}
        }).then(function (resp) {
            if (!resp.ok) {
                cmsToast("删除失败（HTTP " + resp.status + "）", "danger");
                return;
            }
            // 详情页删除后关闭当前页签，列表页删除后刷新当前页签
            if (/^\/invoices\/\d+/.test(window.location.pathname)) {
                window.cmsCloseCurrentTab();
            } else {
                window.cmsRefreshTab();
            }
        }).catch(function (e) {
            cmsToast("删除失败：" + e.message, "danger");
        });
        return false;
    };

    window.confirmDeleteContract = function (event, form) {
        const msg = "确认删除该合同？删除后其所有状态的附件一并删除，已关联的发票将自动解除关联。";
        if (!confirm(msg)) {
            event.preventDefault();
            return false;
        }
        if (!inWorkspace()) {
            return true;
        }
        event.preventDefault();
        fetch(form.action, {
            method: "POST",
            credentials: "same-origin",
            headers: {"X-CSRF-Token": currentCsrfToken()}
        }).then(function (resp) {
            if (!resp.ok) {
                cmsToast("删除失败（HTTP " + resp.status + "）", "danger");
                return;
            }
            if (/^\/contracts\/\d+/.test(window.location.pathname)) {
                window.cmsCloseCurrentTab();
            } else {
                window.cmsRefreshTab();
            }
        }).catch(function (e) {
            cmsToast("删除失败：" + e.message, "danger");
        });
        return false;
    };

    /* ---------------- 合同编辑页：选择关联发票弹窗 ---------------- */

    window.openInvoiceCandidates = function (contractId) {
        const modal = document.getElementById("invoiceCandidateModal");
        if (!modal) {
            return;
        }
        modal.dataset.contractId = String(contractId);
        ["candInvoiceTotalMin", "candInvoiceTotalMax", "candInvoiceBuyerName", "candInvoiceSellerName"]
            .forEach(function (id) {
                const el = document.getElementById(id);
                if (el) {
                    el.value = "";
                }
            });
        loadInvoiceCandidates(contractId, 1);
        bootstrap.Modal.getOrCreateInstance(modal).show();
    };

    window.searchInvoiceCandidates = function (event) {
        if (event) {
            event.preventDefault();
        }
        const modal = document.getElementById("invoiceCandidateModal");
        if (!modal || !modal.dataset.contractId) {
            return false;
        }
        loadInvoiceCandidates(Number(modal.dataset.contractId), 1);
        return false;
    };

    window.resetInvoiceCandidateFilters = function () {
        ["candInvoiceTotalMin", "candInvoiceTotalMax", "candInvoiceBuyerName", "candInvoiceSellerName"]
            .forEach(function (id) {
                const el = document.getElementById(id);
                if (el) {
                    el.value = "";
                }
            });
        searchInvoiceCandidates();
    };

    window.loadInvoiceCandidates = async function (contractId, page) {
        const tbody = document.getElementById("invoiceCandidateRows");
        const pager = document.getElementById("invoiceCandidatePager");
        if (!tbody) {
            return;
        }
        const params = new URLSearchParams();
        params.set("page", String(page));
        params.set("size", "10");
        params.set("currentContractId", String(contractId));
        const fields = [
            ["totalAmountMin", "candInvoiceTotalMin"],
            ["totalAmountMax", "candInvoiceTotalMax"],
            ["buyerName", "candInvoiceBuyerName"],
            ["sellerName", "candInvoiceSellerName"]
        ];
        fields.forEach(function (pair) {
            const el = document.getElementById(pair[1]);
            if (el && el.value.trim()) {
                params.set(pair[0], el.value.trim());
            }
        });

        tbody.innerHTML = '<tr><td colspan="7" class="text-center text-muted">加载中…</td></tr>';
        try {
            const data = await cmsRequest("/api/contracts/invoice-candidates?" + params.toString());
            renderInvoiceCandidates(data, contractId, page);
        } catch (e) {
            tbody.innerHTML = '<tr><td colspan="7" class="text-danger">' + cmsEscape(e.message) + "</td></tr>";
            if (pager) {
                pager.innerHTML = "";
            }
        }
    };

    function renderInvoiceCandidates(data, contractId, page) {
        const tbody = document.getElementById("invoiceCandidateRows");
        const pager = document.getElementById("invoiceCandidatePager");
        const list = data.list || [];
        if (!list.length) {
            tbody.innerHTML = '<tr><td colspan="7" class="text-center text-muted">没有符合条件的发票</td></tr>';
        } else {
            let html = "";
            list.forEach(function (invoice) {
                let badge;
                let action;
                if (invoice.alreadyLinked) {
                    badge = '<span class="badge bg-success">已关联当前合同</span>';
                    action = '<button type="button" class="btn btn-sm btn-outline-secondary" disabled>已关联</button>';
                } else if (invoice.selectable) {
                    badge = '<span class="badge bg-success">可选</span>';
                    action = '<button type="button" class="btn btn-sm btn-primary" onclick="linkContractInvoice(' +
                        contractId + "," + invoice.id + ')">选择</button>';
                } else {
                    badge = '<span class="badge bg-secondary">不可选</span>' +
                        '<div class="small text-danger mt-1">' + cmsEscape(invoice.unavailableReason) + '</div>';
                    action = '<button type="button" class="btn btn-sm btn-outline-secondary" disabled title="' +
                        cmsEscape(invoice.unavailableReason) + '">不可选</button>';
                }
                html += "<tr>" +
                    "<td>" + cmsEscape(invoice.invoiceNo) + "</td>" +
                    "<td>" + cmsEscape(invoice.buyerName) + "</td>" +
                    "<td>" + cmsEscape(invoice.sellerName) + "</td>" +
                    '<td class="amount">' + (invoice.totalAmount === null ? "" : invoice.totalAmount) + "</td>" +
                    "<td>" + cmsEscape(invoice.invoiceDate) + "</td>" +
                    "<td>" + badge + "</td>" +
                    '<td class="text-center">' + action + "</td>" +
                    "</tr>";
            });
            tbody.innerHTML = html;
        }

        const totalPages = Math.max(1, Math.ceil((data.total || 0) / (data.size || 10)));
        let pagerHtml = "";
        for (let i = 1; i <= totalPages; i++) {
            pagerHtml += '<li class="page-item' + (i === page ? " active" : "") +
                '"><a class="page-link" href="#" onclick="loadInvoiceCandidates(' + contractId + "," + i +
                ');return false;">' + i + "</a></li>";
        }
        pager.innerHTML = pagerHtml;
    }

    window.linkContractInvoice = async function (contractId, invoiceId) {
        if (!confirm("确认将该发票关联到当前合同？")) {
            return;
        }
        saveContractEditDraft();
        try {
            await cmsRequest("/api/contracts/" + contractId + "/invoice", {
                method: "PUT",
                headers: {"Content-Type": "application/json"},
                body: JSON.stringify({invoiceId: invoiceId})
            });
            const modal = document.getElementById("invoiceCandidateModal");
            if (modal) {
                const instance = bootstrap.Modal.getInstance(modal);
                if (instance) {
                    instance.hide();
                }
            }
            await refreshContractInvoicePanel(contractId);
            cmsToast("发票关联成功", "success");
        } catch (e) {
            cmsToast(e.message, "danger");
        }
    };

    window.unlinkContractInvoice = async function (contractId, invoiceId) {
        if (!confirm("确认移除该发票与当前合同的关联？")) {
            return;
        }
        saveContractEditDraft();
        try {
            await cmsRequest("/api/contracts/" + contractId + "/invoice/" + invoiceId, {method: "DELETE"});
            await refreshContractInvoicePanel(contractId);
            cmsToast("已移除发票关联", "success");
        } catch (e) {
            cmsToast(e.message, "danger");
        }
    };

    const associationStatusMeta = {
        UNLINKED: {label: "未关联", badgeClass: "bg-secondary"},
        PARTIAL: {label: "部分关联", badgeClass: "bg-warning text-dark"},
        FULL: {label: "全部关联", badgeClass: "bg-success"}
    };

    async function refreshContractInvoicePanel(contractId) {
        const detail = await cmsRequest("/api/contracts/" + contractId);
        renderContractInvoicePanel(detail, contractId);
    }

    function renderContractInvoicePanel(detail, contractId) {
        const body = document.getElementById("contractInvoiceCardBody");
        const badge = document.getElementById("contractAssociationStatus");
        if (!body) {
            return;
        }
        const invoices = detail.invoices || [];
        let rows = "";
        if (!invoices.length) {
            rows = '<tr><td colspan="6" class="text-center text-muted">暂无关联发票</td></tr>';
        } else {
            invoices.forEach(function (inv) {
                rows += "<tr>" +
                    "<td>" + cmsEscape(inv.invoiceNo) + "</td>" +
                    "<td>" + cmsEscape(inv.buyerName || "-") + "</td>" +
                    "<td>" + cmsEscape(inv.sellerName || "-") + "</td>" +
                    '<td class="amount">' + cmsEscape(inv.totalAmount) + "</td>" +
                    "<td>" + cmsEscape(inv.invoiceDate) + "</td>" +
                    '<td class="text-center text-nowrap">' +
                    '<a data-nav="open" class="btn btn-sm btn-outline-primary" href="/invoices/' + inv.id + '">查看发票</a> ' +
                    '<button type="button" class="btn btn-sm btn-outline-danger" onclick="unlinkContractInvoice(' +
                    contractId + "," + inv.id + ')">移除关联</button>' +
                    "</td></tr>";
            });
        }
        body.innerHTML =
            '<div class="small text-muted mb-2">已关联 <span class="fw-semibold">' +
            cmsEscape(detail.linkedInvoiceCount) + '</span> 张发票，价税合计之和 <span class="fw-semibold">' +
            cmsEscape(detail.linkedInvoiceTotal) + '</span> 元；合同总金额 <span class="fw-semibold">' +
            cmsEscape(detail.totalAmount) + '</span> 元。</div>' +
            '<div class="table-responsive"><table class="table table-sm table-bordered align-middle mb-0">' +
            "<thead><tr><th>数电发票号码</th><th>购买方名称</th><th>销售方名称</th>" +
            '<th class="text-end">价税合计</th><th>开票日期</th><th class="text-center">操作</th></tr></thead>' +
            "<tbody>" + rows + "</tbody></table></div>";
        if (badge) {
            const meta = associationStatusMeta[detail.associationStatus] || associationStatusMeta.UNLINKED;
            badge.className = "badge " + meta.badgeClass;
            badge.textContent = meta.label;
        }
    }

    /* ---------------- 编辑发票页：发票附件（即时上传 / 删除，不刷新页面） ---------------- */

    function renderInvoiceAttachmentState(attachment, invoiceId) {
        const current = document.getElementById("invoiceAttachmentCurrent");
        const empty = document.getElementById("invoiceAttachmentEmpty");
        const label = document.getElementById("invoiceAttachmentUploadLabel");
        const input = document.getElementById("invoiceAttachmentInput");
        if (!current || !empty) {
            return;
        }
        if (attachment) {
            const name = document.getElementById("invoiceAttachmentName");
            const size = document.getElementById("invoiceAttachmentSize");
            const time = document.getElementById("invoiceAttachmentTime");
            const preview = document.getElementById("invoiceAttachmentPreview");
            const download = document.getElementById("invoiceAttachmentDownload");
            if (name) {
                name.textContent = attachment.originalName || "";
            }
            if (size) {
                size.textContent = attachment.fileSize === null || attachment.fileSize === undefined
                    ? "" : "　" + Math.floor(Number(attachment.fileSize) / 1024) + " KB";
            }
            if (time) {
                time.textContent = attachment.uploadTime ? "　上传于 " + attachment.uploadTime : "";
            }
            if (preview) {
                preview.setAttribute("href", "/api/invoices/" + invoiceId + "/attachment");
            }
            if (download) {
                download.setAttribute("href", "/api/invoices/" + invoiceId + "/attachment?download=true");
            }
            current.classList.remove("d-none");
            empty.classList.add("d-none");
            if (label) {
                label.textContent = "重新上传（覆盖当前附件）";
            }
        } else {
            current.classList.add("d-none");
            empty.classList.remove("d-none");
            if (label) {
                label.textContent = "上传附件";
            }
        }
        if (input) {
            input.value = "";
        }
    }

    window.uploadInvoiceAttachment = async function (invoiceId, input) {
        if (!input || !input.files || !input.files.length) {
            return;
        }
        const formData = new FormData();
        formData.append("file", input.files[0]);
        try {
            const attachment = await cmsRequest("/api/invoices/" + invoiceId + "/attachment", {
                method: "POST",
                body: formData
            });
            renderInvoiceAttachmentState(attachment, invoiceId);
            cmsToast("发票附件上传成功", "success");
        } catch (e) {
            cmsToast(e.message, "danger");
            input.value = "";
        }
    };

    window.deleteInvoiceAttachment = async function (invoiceId) {
        if (!confirm("确认删除该发票附件？删除后不可恢复。")) {
            return;
        }
        try {
            await cmsRequest("/api/invoices/" + invoiceId + "/attachment", {method: "DELETE"});
            renderInvoiceAttachmentState(null, invoiceId);
            cmsToast("发票附件已删除", "success");
        } catch (e) {
            cmsToast(e.message, "danger");
        }
    };

    /* ---------------- 编辑发票页：关联合同弹窗（即时更新，不刷新页面） ---------------- */

    window.openContractCandidates = function (invoiceId) {
        const modal = document.getElementById("contractCandidateModal");
        if (!modal) {
            return;
        }
        modal.dataset.invoiceId = String(invoiceId);
        loadContractCandidates(invoiceId, 1);
        bootstrap.Modal.getOrCreateInstance(modal).show();
    };

    window.loadContractCandidates = async function (invoiceId, page) {
        const tbody = document.getElementById("candidateRows");
        const pager = document.getElementById("candidatePager");
        if (!tbody) {
            return;
        }
        const params = new URLSearchParams();
        params.set("page", String(page));
        params.set("size", "10");
        params.set("currentInvoiceId", String(invoiceId));

        const fields = ["totalAmountMin", "totalAmountMax", "partyB", "partyA", "contractDateStart", "contractDateEnd"];
        fields.forEach(function (f) {
            const el = document.getElementById("cand_" + f);
            if (el && el.value) {
                params.set(f, el.value);
            }
        });

        tbody.innerHTML = '<tr><td colspan="6" class="text-center text-muted">加载中…</td></tr>';
        try {
            const data = await cmsRequest("/api/invoices/contract-candidates?" + params.toString());
            renderCandidates(data, invoiceId, page);
        } catch (e) {
            tbody.innerHTML = '<tr><td colspan="6" class="text-danger">' + cmsEscape(e.message) + "</td></tr>";
            if (pager) {
                pager.innerHTML = "";
            }
        }
    };

    function renderCandidates(data, invoiceId, page) {
        const tbody = document.getElementById("candidateRows");
        const pager = document.getElementById("candidatePager");
        const list = data.list || [];

        if (!list.length) {
            tbody.innerHTML = '<tr><td colspan="6" class="text-center text-muted">没有符合条件的合同</td></tr>';
        } else {
            let html = "";
            list.forEach(function (c) {
                let badge;
                let action;
                if (c.alreadyLinked) {
                    badge = '<span class="badge bg-success">已关联当前发票</span>';
                    action = '<button type="button" class="btn btn-sm btn-outline-secondary" disabled>已关联</button>';
                } else if (c.selectable) {
                    badge = '<span class="badge bg-success">可选</span>';
                    action = '<button type="button" class="btn btn-sm btn-primary" onclick="linkContract(' +
                        invoiceId + "," + c.id + ')">选择</button>';
                } else {
                    badge = '<span class="badge bg-secondary">不可选</span>' +
                        '<div class="small text-danger mt-1">' + cmsEscape(c.unavailableReason) + '</div>';
                    action = '<button type="button" class="btn btn-sm btn-outline-secondary" disabled title="' +
                        cmsEscape(c.unavailableReason) + '">不可选</button>';
                }
                html += "<tr>" +
                    "<td>" + cmsEscape(c.partyA) + "</td>" +
                    "<td>" + cmsEscape(c.partyB) + "</td>" +
                    '<td class="amount">' + (c.totalAmount === null ? "" : c.totalAmount) + "</td>" +
                    "<td>" + cmsEscape(c.contractDate) + "</td>" +
                    "<td>" + badge + "</td>" +
                    '<td class="text-center">' + action + '</td>' +
                    "</tr>";
            });
            tbody.innerHTML = html;
        }

        const totalPages = Math.max(1, Math.ceil((data.total || 0) / (data.size || 10)));
        let pagerHtml = "";
        for (let i = 1; i <= totalPages; i++) {
            pagerHtml += '<li class="page-item' + (i === page ? " active" : "") +
                '"><a class="page-link" href="#" onclick="loadContractCandidates(' + invoiceId + "," + i + ');return false;">' + i + "</a></li>";
        }
        pager.innerHTML = pagerHtml;
    }

    window.linkContract = async function (invoiceId, contractId) {
        try {
            await cmsRequest("/api/invoices/" + invoiceId + "/contract", {
                method: "PUT",
                headers: {"Content-Type": "application/json"},
                body: JSON.stringify({contractId: contractId})
            });
            const modal = document.getElementById("contractCandidateModal");
            if (modal) {
                const instance = bootstrap.Modal.getInstance(modal);
                if (instance) {
                    instance.hide();
                }
            }
            await refreshInvoiceContractPanel(invoiceId);
            cmsToast("合同关联成功", "success");
        } catch (e) {
            cmsToast(e.message, "danger");
        }
    };

    window.unlinkContract = async function (invoiceId, contractId) {
        if (!confirm("确认移除该合同与当前发票的关联？")) {
            return;
        }
        try {
            await cmsRequest("/api/invoices/" + invoiceId + "/contract/" + contractId, {method: "DELETE"});
            await refreshInvoiceContractPanel(invoiceId);
            cmsToast("已移除合同关联", "success");
        } catch (e) {
            cmsToast(e.message, "danger");
        }
    };

    async function refreshInvoiceContractPanel(invoiceId) {
        const detail = await cmsRequest("/api/invoices/" + invoiceId);
        renderInvoiceContractPanel(detail, invoiceId);
    }

    function renderInvoiceContractPanel(detail, invoiceId) {
        const body = document.getElementById("invoiceContractCardBody");
        const badge = document.getElementById("invoiceAssociationStatus");
        if (!body) {
            return;
        }
        const contracts = detail.contracts || [];
        let rows = "";
        if (!contracts.length) {
            rows = '<tr><td colspan="5" class="text-center text-muted">暂无关联合同</td></tr>';
        } else {
            contracts.forEach(function (con) {
                rows += "<tr>" +
                    "<td>" + cmsEscape(con.partyA) + "</td>" +
                    "<td>" + cmsEscape(con.partyB) + "</td>" +
                    '<td class="amount">' + cmsEscape(con.totalAmount) + "</td>" +
                    "<td>" + cmsEscape(con.contractDate) + "</td>" +
                    '<td class="text-center text-nowrap">' +
                    '<a data-nav="open" class="btn btn-sm btn-outline-primary" href="/contracts/' + con.id + '">查看合同</a> ' +
                    '<button type="button" class="btn btn-sm btn-outline-danger" onclick="unlinkContract(' +
                    invoiceId + "," + con.id + ')">移除关联</button>' +
                    "</td></tr>";
            });
        }
        body.innerHTML =
            '<div class="small text-muted mb-2">已关联 <span class="fw-semibold">' +
            cmsEscape(detail.linkedContractCount) + '</span> 份合同，合同总金额之和 <span class="fw-semibold">' +
            cmsEscape(detail.linkedContractTotal) + '</span> 元；发票价税合计 <span class="fw-semibold">' +
            cmsEscape(detail.totalAmount) + '</span> 元。</div>' +
            '<div class="table-responsive"><table class="table table-sm table-bordered align-middle mb-0">' +
            '<thead><tr><th>甲方</th><th>乙方</th><th class="text-end">合同总金额</th><th>合同日期</th>' +
            '<th class="text-center">操作</th></tr></thead>' +
            "<tbody>" + rows + "</tbody></table></div>";
        if (badge) {
            const meta = associationStatusMeta[detail.associationStatus] || associationStatusMeta.UNLINKED;
            badge.className = "badge " + meta.badgeClass;
            badge.textContent = meta.label;
        }
    }
})();
