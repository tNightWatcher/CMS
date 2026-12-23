/**
 * 公司切换、公司中心与管理页交互。
 */
(function () {
    "use strict";

    function inWorkspace() {
        try {
            return window.parent && window.parent !== window && typeof window.parent.cmsOpenTabByUrl === "function";
        } catch (e) {
            return false;
        }
    }

    function redirectToWorkspaceHome() {
        if (window.parent && window.parent !== window) {
            window.parent.location.href = "/";
        } else {
            window.location.href = "/";
        }
    }

    async function refreshParentHeaderCompanies() {
        try {
            if (window.parent && window.parent !== window && typeof window.parent.cmsRefreshCompanyHeader === "function") {
                await window.parent.cmsRefreshCompanyHeader();
            } else if (typeof window.cmsRefreshCompanyHeader === "function") {
                await window.cmsRefreshCompanyHeader();
            }
        } catch (e) {
            // 顶部刷新失败不影响当前操作
        }
    }

    async function switchToCompany(companyId) {
        const id = Number(companyId);
        try {
            await cmsRequest("/api/companies/current", {
                method: "PUT",
                headers: {"Content-Type": "application/json"},
                body: JSON.stringify({companyId: id})
            });
            redirectToWorkspaceHome();
        } catch (e) {
            cmsToast(e.message, "danger");
        }
    }

    window.switchCompanyFromDropdown = async function (button) {
        if (button.dataset.companyCurrent === "true") {
            return;
        }
        const name = button.dataset.companyName || "该公司";
        if (!confirm("切换到“" + name + "”后，将关闭已打开的业务页签并回到工作台，未保存内容会丢失。是否继续？")) {
            return;
        }
        await switchToCompany(button.dataset.companyId);
    };

    window.enterCompanyFromButton = async function (button) {
        await switchToCompany(button.dataset.companyId);
    };

    window.openCompanyManageFromButton = function (button) {
        const id = button.dataset.companyManageId;
        const name = button.dataset.companyManageName || "公司管理";
        const url = "/companies/" + id;
        if (inWorkspace()) {
            window.parent.cmsOpenTabByUrl(url, name + " - 公司管理");
        } else {
            window.location.href = url;
        }
    };

    window.openCompanyCreateModal = function () {
        const modalEl = document.getElementById("companyCenterCreateModal")
            || document.getElementById("headerCreateCompanyModal");
        if (!modalEl) {
            return;
        }
        const form = modalEl.querySelector("[data-company-create-form]");
        hideFormError(form);
        bootstrap.Modal.getOrCreateInstance(modalEl).show();
    };

    function showFormError(form, message) {
        const box = form.querySelector("[data-company-form-error]");
        if (!box) {
            cmsToast(message, "danger");
            return;
        }
        box.textContent = message;
        box.classList.remove("d-none");
    }

    function hideFormError(form) {
        if (!form) {
            return;
        }
        const box = form.querySelector("[data-company-form-error]");
        if (box) {
            box.classList.add("d-none");
            box.textContent = "";
        }
    }

    function hideModal(form) {
        const modalEl = form.closest(".modal");
        if (modalEl) {
            const modal = bootstrap.Modal.getInstance(modalEl);
            if (modal) {
                modal.hide();
            }
        }
    }

    async function submitCreateCompany(event) {
        event.preventDefault();
        const form = event.currentTarget;
        hideFormError(form);
        const name = form.elements.namedItem("name").value.trim();
        if (!name) {
            showFormError(form, "公司名称不能为空");
            return;
        }
        try {
            await cmsRequest("/api/companies", {
                method: "POST",
                headers: {"Content-Type": "application/json"},
                body: JSON.stringify({name: name})
            });
            hideModal(form);
            redirectToWorkspaceHome();
        } catch (e) {
            showFormError(form, e.message);
        }
    }

    async function submitRenameCompany(event) {
        event.preventDefault();
        const form = event.currentTarget;
        hideFormError(form);
        const companyId = form.dataset.companyId;
        const name = form.elements.namedItem("name").value.trim();
        if (!name) {
            showFormError(form, "公司名称不能为空");
            return;
        }
        try {
            await cmsRequest("/api/companies/" + companyId, {
                method: "PUT",
                headers: {"Content-Type": "application/json"},
                body: JSON.stringify({name: name})
            });
            hideModal(form);
            await refreshParentHeaderCompanies();
            cmsToast("公司名称已保存", "success");
            window.location.reload();
        } catch (e) {
            showFormError(form, e.message);
        }
    }

    async function submitInviteMember(event) {
        event.preventDefault();
        const form = event.currentTarget;
        hideFormError(form);
        const companyId = form.dataset.companyId;
        const account = form.elements.namedItem("account").value.trim();
        if (!account) {
            showFormError(form, "请输入用户名或手机号");
            return;
        }
        try {
            await cmsRequest("/api/companies/" + companyId + "/invitations", {
                method: "POST",
                headers: {"Content-Type": "application/json"},
                body: JSON.stringify({account: account})
            });
            hideModal(form);
            cmsToast("邀请已发送，等待对方确认", "success");
            window.location.reload();
        } catch (e) {
            showFormError(form, e.message);
        }
    }

    window.openTransferAdminModal = function (button) {
        const modalEl = document.getElementById("transferAdminModal");
        const form = modalEl.querySelector("[data-company-transfer-form]");
        hideFormError(form);
        form.elements.namedItem("userId").value = button.dataset.transferUserId;
        document.getElementById("transferAdminTargetName").textContent = button.dataset.transferUserName || "该成员";
        bootstrap.Modal.getOrCreateInstance(modalEl).show();
    };

    async function submitTransferAdmin(event) {
        event.preventDefault();
        const form = event.currentTarget;
        hideFormError(form);
        const companyId = form.dataset.companyId;
        try {
            await cmsRequest("/api/companies/" + companyId + "/admin", {
                method: "PUT",
                headers: {"Content-Type": "application/json"},
                body: JSON.stringify({userId: Number(form.elements.namedItem("userId").value)})
            });
            hideModal(form);
            await refreshParentHeaderCompanies();
            cmsToast("管理员身份已转让", "success");
            window.location.reload();
        } catch (e) {
            showFormError(form, e.message);
        }
    }

    window.openDeleteCompanyModal = function (button) {
        const modalEl = document.getElementById("deleteCompanyModal");
        const form = modalEl.querySelector("[data-company-delete-form]");
        hideFormError(form);
        form.dataset.deleteName = button.dataset.companyName || "";
        document.getElementById("deleteCompanyName").textContent = form.dataset.deleteName;
        document.getElementById("deleteCompanyConfirmInput").value = "";
        bootstrap.Modal.getOrCreateInstance(modalEl).show();
    };

    async function submitDeleteCompany(event) {
        event.preventDefault();
        const form = event.currentTarget;
        hideFormError(form);
        const typed = document.getElementById("deleteCompanyConfirmInput").value.trim();
        if (typed !== form.dataset.deleteName) {
            showFormError(form, "输入的公司名称不一致");
            return;
        }
        try {
            await cmsRequest("/api/companies/" + form.dataset.companyId, {method: "DELETE"});
            hideModal(form);
            await refreshParentHeaderCompanies();
            cmsToast("公司已删除", "success");
            window.location.href = "/companies";
        } catch (e) {
            showFormError(form, e.message);
        }
    }

    window.removeCompanyMember = async function (button) {
        const name = button.dataset.removeUserName || "该成员";
        if (!confirm("移除成员“" + name + "”？移除后其将立即无法访问本公司全部业务数据，历史数据仍归公司所有。")) {
            return;
        }
        try {
            await cmsRequest("/api/companies/" + button.dataset.companyId + "/members/" + button.dataset.removeUserId,
                {method: "DELETE"});
            cmsToast("成员已移除", "success");
            window.location.reload();
        } catch (e) {
            cmsToast(e.message, "danger");
        }
    };

    window.leaveCompany = async function (companyId) {
        if (!confirm("确认退出该公司？退出后将无法访问本公司业务数据，重新加入需管理员再次邀请。")) {
            return;
        }
        try {
            await cmsRequest("/api/companies/" + companyId + "/membership", {method: "DELETE"});
            await refreshParentHeaderCompanies();
            cmsToast("已退出公司", "success");
            window.location.href = "/companies";
        } catch (e) {
            cmsToast(e.message, "danger");
        }
    };

    window.cancelCompanyInvitation = async function (button) {
        if (!confirm("确认取消该邀请？")) {
            return;
        }
        try {
            await cmsRequest("/api/companies/" + button.dataset.companyId + "/invitations/"
                + button.dataset.invitationId, {method: "DELETE"});
            cmsToast("邀请已取消", "success");
            window.location.reload();
        } catch (e) {
            cmsToast(e.message, "danger");
        }
    };

    window.respondCompanyInvitation = async function (invitationId, accept) {
        if (!accept && !confirm("确认拒绝该邀请？")) {
            return;
        }
        try {
            await cmsRequest("/api/companies/invitations/" + invitationId + (accept ? "/accept" : "/reject"),
                {method: "POST"});
            await refreshParentHeaderCompanies();
            cmsToast(accept ? "已接受邀请并加入公司" : "已拒绝邀请", "success");
            window.location.reload();
        } catch (e) {
            cmsToast(e.message, "danger");
        }
    };

    /**
     * 刷新工作台顶部公司切换列表和邀请数量（父窗口或当前窗口均可调用）。
     */
    window.cmsRefreshCompanyHeader = async function () {
        const companies = await cmsRequest("/api/companies");
        const invitations = await cmsRequest("/api/companies/invitations/mine");
        document.querySelectorAll("[data-company-option]").forEach(function (el) {
            el.remove();
        });
        const anchor = document.querySelector("[data-company-option-anchor]");
        if (anchor) {
            let html = "";
            if (!companies.length) {
                html += '<li data-company-option><span class="dropdown-item-text small text-muted">暂无可切换的公司</span></li>';
            }
            companies.forEach(function (c) {
                const roleLabel = c.role === "ADMIN" ? "管理员" : "成员";
                const joined = c.joinedAt ? String(c.joinedAt).replace("T", " ").substring(0, 10) : "";
                const meta = roleLabel
                    + (c.defaultCompany ? " · 默认公司" : "")
                    + " · " + (c.memberCount == null ? 0 : c.memberCount) + " 人"
                    + (joined ? " · 加入于 " + joined : "");
                html += '<li data-company-option><button type="button" class="dropdown-item cms-company-option'
                    + (c.current ? " active" : "") + '" data-company-id="' + c.id
                    + '" data-company-name="' + cmsEscape(c.name) + '" data-company-current="' + (c.current ? "true" : "false")
                    + '" onclick="switchCompanyFromDropdown(this)"><span class="cms-company-option-main"><span class="cms-company-option-name">'
                    + cmsEscape(c.name) + '</span>' + (c.current ? '<span class="cms-company-check">✓</span>' : "")
                    + '</span><span class="cms-company-option-meta">' + cmsEscape(meta) + "</span></button></li>";
            });
            anchor.insertAdjacentHTML("afterend", html);
        }
        const current = companies.find(function (c) {
            return c.current;
        });
        document.querySelectorAll("[data-current-company-name]").forEach(function (el) {
            el.textContent = current ? current.name : "未加入公司";
        });
        const count = invitations.length;
        document.querySelectorAll("[data-header-invite-count], [data-header-invite-badge]").forEach(function (el) {
            el.textContent = String(count);
            el.classList.toggle("d-none", count === 0);
        });
    };

    document.addEventListener("DOMContentLoaded", function () {
        document.querySelectorAll("[data-company-create-form]").forEach(function (form) {
            form.addEventListener("submit", submitCreateCompany);
        });
        const renameForm = document.querySelector("[data-company-rename-form]");
        if (renameForm) {
            renameForm.addEventListener("submit", submitRenameCompany);
        }
        const inviteForm = document.querySelector("[data-company-invite-form]");
        if (inviteForm) {
            inviteForm.addEventListener("submit", submitInviteMember);
        }
        const transferForm = document.querySelector("[data-company-transfer-form]");
        if (transferForm) {
            transferForm.addEventListener("submit", submitTransferAdmin);
        }
        const deleteForm = document.querySelector("[data-company-delete-form]");
        if (deleteForm) {
            deleteForm.addEventListener("submit", submitDeleteCompany);
        }
    });
})();
