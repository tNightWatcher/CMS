/**
 * 个人信息页交互：头像上传、基本信息保存、修改密码。
 */
(function () {
    "use strict";

    const MAX_AVATAR_BYTES = 1024 * 1024;
    const PHONE_PATTERN = /^1[3-9]\d{9}$/;

    function refreshHeaderUser(user) {
        if (window.parent && window.parent !== window && typeof window.parent.cmsRefreshHeaderUser === "function") {
            window.parent.cmsRefreshHeaderUser(user);
        } else if (typeof window.cmsRefreshHeaderUser === "function") {
            window.cmsRefreshHeaderUser(user);
        }
    }

    async function uploadAvatar(input) {
        if (!input.files || !input.files.length) {
            return;
        }
        const file = input.files[0];
        if (file.size > MAX_AVATAR_BYTES) {
            cmsToast("头像大小不能超过 1MB", "danger");
            input.value = "";
            return;
        }
        const button = document.getElementById("avatarUploadBtn");
        button.classList.add("disabled");
        const formData = new FormData();
        formData.append("file", file);
        try {
            const user = await cmsRequest("/api/profile/avatar", {method: "POST", body: formData});
            document.getElementById("profileAvatarPreview").src = user.avatarUrl;
            refreshHeaderUser(user);
            cmsToast("头像上传成功", "success");
        } catch (e) {
            cmsToast(e.message, "danger");
        } finally {
            button.classList.remove("disabled");
            input.value = "";
        }
    }

    async function saveProfile(event) {
        event.preventDefault();
        const nickname = document.getElementById("profileNickname").value.trim();
        const phone = document.getElementById("profilePhone").value.trim();
        if (phone && !PHONE_PATTERN.test(phone)) {
            cmsToast("手机号格式不正确", "danger");
            return;
        }
        const button = document.getElementById("saveProfileBtn");
        button.disabled = true;
        try {
            const user = await cmsRequest("/api/profile", {
                method: "PUT",
                headers: {"Content-Type": "application/json"},
                body: JSON.stringify({nickname: nickname || null, phone: phone || null})
            });
            document.getElementById("profileNickname").value = user.nickname || "";
            document.getElementById("profilePhone").value = user.phone || "";
            refreshHeaderUser(user);
            cmsToast("个人信息已保存", "success");
        } catch (e) {
            cmsToast(e.message, "danger");
        } finally {
            button.disabled = false;
        }
    }

    async function changePassword(event) {
        event.preventDefault();
        const oldPassword = document.getElementById("oldPassword").value;
        const newPassword = document.getElementById("newPassword").value;
        const confirmPassword = document.getElementById("confirmPassword").value;
        if (!oldPassword) {
            cmsToast("请输入当前密码", "danger");
            return;
        }
        if (newPassword.length < 6 || newPassword.length > 64) {
            cmsToast("新密码长度需为 6~64 位", "danger");
            return;
        }
        if (newPassword !== confirmPassword) {
            cmsToast("两次输入的新密码不一致", "danger");
            return;
        }
        const button = document.getElementById("changePasswordBtn");
        button.disabled = true;
        try {
            await cmsRequest("/api/profile/password", {
                method: "PUT",
                headers: {"Content-Type": "application/json"},
                body: JSON.stringify({
                    oldPassword: oldPassword,
                    newPassword: newPassword,
                    confirmPassword: confirmPassword
                })
            });
            document.getElementById("passwordForm").reset();
            cmsToast("密码修改成功", "success");
        } catch (e) {
            cmsToast(e.message, "danger");
        } finally {
            button.disabled = false;
        }
    }

    document.addEventListener("DOMContentLoaded", function () {
        const avatarInput = document.getElementById("avatarFile");
        if (avatarInput) {
            avatarInput.addEventListener("change", function () {
                uploadAvatar(avatarInput);
            });
        }
        const profileForm = document.getElementById("profileForm");
        if (profileForm) {
            profileForm.addEventListener("submit", saveProfile);
        }
        const passwordForm = document.getElementById("passwordForm");
        if (passwordForm) {
            passwordForm.addEventListener("submit", changePassword);
        }
    });
})();
