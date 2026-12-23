/**
 * 消息中心：展示站内消息，处理收到的公司邀请。
 */
(function () {
    "use strict";

    const INVITATION_TYPE = "COMPANY_INVITATION";
    const PAGE_SIZE = 10;
    let currentFilter = "all";
    let currentPage = 1;

    function typeLabel(type) {
        return type === INVITATION_TYPE ? "公司邀请" : "系统消息";
    }

    function invitationStatusLabel(status) {
        switch (status) {
            case "PENDING": return "待处理";
            case "ACCEPTED": return "已接受";
            case "REJECTED": return "已拒绝";
            case "CANCELED": return "已取消";
            case "EXPIRED": return "已过期";
            default: return status || "";
        }
    }

    function invitationStatusClass(status) {
        switch (status) {
            case "PENDING": return "text-bg-warning";
            case "ACCEPTED": return "text-bg-success";
            case "REJECTED": return "text-bg-secondary";
            default: return "text-bg-light border";
        }
    }

    function refreshParentIndicators() {
        try {
            if (window.parent && window.parent !== window && typeof window.parent.cmsRefreshCompanyHeader === "function") {
                window.parent.cmsRefreshCompanyHeader();
            } else if (typeof window.cmsRefreshCompanyHeader === "function") {
                window.cmsRefreshCompanyHeader();
            }
        } catch (e) {
            // 顶部角标刷新失败不影响消息列表本身
        }
    }

    function renderMessage(message) {
        const isInvitation = message.type === INVITATION_TYPE;
        const unread = !message.readAt;
        const time = cmsFormatDateTime(message.createTime);
        let actionHtml = "";

        if (isInvitation) {
            const status = message.invitationStatus || "";
            const inviter = cmsEscape(message.inviterDisplayName || "")
                + (message.inviterUsername ? ' <span class="text-muted">@' + cmsEscape(message.inviterUsername) + "</span>" : "");
            actionHtml += '<div class="cms-message-invitation">'
                + '<div class="small"><span class="text-muted">邀请人：</span>' + inviter + "</div>"
                + '<div class="small"><span class="text-muted">有效期至：</span>' + cmsEscape(cmsFormatDateTime(message.invitationExpiresAt)) + "</div>"
                + '<div class="mt-2"><span class="badge ' + invitationStatusClass(status) + '">'
                + cmsEscape(invitationStatusLabel(status)) + "</span></div>"
                + "</div>";
            if (status === "PENDING" && message.businessId != null) {
                actionHtml += '<div class="d-flex flex-wrap gap-2 mt-3">'
                    + '<button type="button" class="btn btn-sm btn-primary" onclick="acceptMessageInvitation(' + message.businessId + ')">接受邀请</button>'
                    + '<button type="button" class="btn btn-sm btn-outline-secondary" onclick="rejectMessageInvitation(' + message.businessId + ')">拒绝</button>'
                    + "</div>";
            }
        } else if (message.actionUrl && message.actionUrl.indexOf("/") === 0 && message.actionUrl.indexOf("//") !== 0) {
            actionHtml += '<div class="mt-3"><a class="btn btn-sm btn-outline-primary" href="'
                + cmsEscape(message.actionUrl) + '" data-nav="open">查看详情</a></div>';
        }

        return '<div class="card cms-message-card mb-2' + (unread ? " is-unread" : "") + '">'
            + '<div class="card-body">'
            + '<div class="d-flex flex-wrap align-items-center gap-2 mb-2">'
            + '<span class="badge rounded-pill ' + (isInvitation ? "text-bg-primary" : "text-bg-info") + '">'
            + cmsEscape(typeLabel(message.type)) + "</span>"
            + (unread ? '<span class="cms-message-unread-dot">未读</span>' : "")
            + '<span class="small text-muted ms-auto">' + cmsEscape(time) + "</span>"
            + "</div>"
            + '<div class="fw-semibold mb-1">' + cmsEscape(message.title || "") + "</div>"
            + (message.content ? '<div class="text-muted small">' + cmsEscape(message.content) + "</div>" : "")
            + actionHtml
            + (unread ? '<div class="mt-2"><button type="button" class="btn btn-sm btn-link p-0 text-decoration-none" onclick="markMessageRead('
                + message.id + ')">标为已读</button></div>' : "")
            + "</div></div>";
    }

    function renderPager(data) {
        const pager = document.getElementById("messagePager");
        const totalPages = Math.max(1, Math.ceil((data.total || 0) / (data.size || PAGE_SIZE)));
        let html = "";
        for (let i = 1; i <= totalPages; i++) {
            html += '<li class="page-item' + (i === data.page ? " active" : "") + '">'
                + '<button type="button" class="page-link" onclick="changeMessagePage(' + i + ')">' + i + "</button></li>";
        }
        pager.innerHTML = html;
    }

    async function loadUnreadCount() {
        try {
            const count = await cmsRequest("/api/messages/unread-count");
            document.getElementById("messageCenterUnreadCount").textContent = String(count || 0);
            document.getElementById("markAllReadBtn").disabled = !count;
        } catch (e) {
            // 由消息列表统一显示错误
        }
    }

    async function loadMessages() {
        const list = document.getElementById("messageList");
        list.innerHTML = '<div class="card"><div class="card-body text-center text-muted py-4">加载中…</div></div>';
        try {
            const data = await cmsRequest("/api/messages?filter=" + encodeURIComponent(currentFilter)
                + "&page=" + currentPage + "&size=" + PAGE_SIZE);
            const messages = data.list || [];
            if (!messages.length) {
                list.innerHTML = '<div class="card"><div class="card-body text-center text-muted py-4">暂无消息</div></div>';
            } else {
                list.innerHTML = messages.map(renderMessage).join("");
            }
            renderPager(data);
            await loadUnreadCount();
        } catch (e) {
            list.innerHTML = '<div class="alert alert-danger">' + cmsEscape(e.message) + "</div>";
        }
    }

    window.changeMessageFilter = function (filter) {
        currentFilter = filter;
        currentPage = 1;
        document.querySelectorAll("[data-message-filter]").forEach(function (button) {
            const active = button.dataset.messageFilter === filter;
            button.classList.toggle("active", active);
            button.classList.toggle("btn-primary", active);
            button.classList.toggle("btn-outline-primary", !active);
        });
        loadMessages();
    };

    window.changeMessagePage = function (page) {
        currentPage = page;
        loadMessages();
        window.scrollTo({top: 0, behavior: "smooth"});
    };

    window.markMessageRead = async function (messageId) {
        try {
            await cmsRequest("/api/messages/" + messageId + "/read", {method: "PUT"});
            refreshParentIndicators();
            await loadMessages();
        } catch (e) {
            cmsToast(e.message, "danger");
        }
    };

    window.markAllMessagesRead = async function () {
        try {
            await cmsRequest("/api/messages/read-all", {method: "PUT"});
            refreshParentIndicators();
            await loadMessages();
            cmsToast("已全部标为已读", "success");
        } catch (e) {
            cmsToast(e.message, "danger");
        }
    };

    window.acceptMessageInvitation = async function (invitationId) {
        try {
            await cmsRequest("/api/companies/invitations/" + invitationId + "/accept", {method: "POST"});
            refreshParentIndicators();
            await loadMessages();
            cmsToast("已接受邀请并加入公司，可从右上角切换公司", "success");
        } catch (e) {
            cmsToast(e.message, "danger");
        }
    };

    window.rejectMessageInvitation = async function (invitationId) {
        if (!confirm("确认拒绝该邀请？")) {
            return;
        }
        try {
            await cmsRequest("/api/companies/invitations/" + invitationId + "/reject", {method: "POST"});
            refreshParentIndicators();
            await loadMessages();
            cmsToast("已拒绝邀请", "success");
        } catch (e) {
            cmsToast(e.message, "danger");
        }
    };

    document.addEventListener("DOMContentLoaded", function () {
        loadMessages();
    });
})();
