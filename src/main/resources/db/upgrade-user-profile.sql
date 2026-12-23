-- ============================================================
-- 已有数据库升级：个人信息（手机号、头像）
-- 仅用于升级旧的 sys_user 表；全新数据库直接执行 schema.sql 即可。
-- 执行前请备份数据库。
-- ============================================================

ALTER TABLE `sys_user`
    ADD COLUMN `phone` VARCHAR(20) DEFAULT NULL COMMENT '手机号（唯一，可用于登录）' AFTER `nickname`,
    ADD COLUMN `avatar_type` VARCHAR(16) NOT NULL DEFAULT 'default' COMMENT '头像类型：default 系统默认 / upload 用户上传' AFTER `phone`,
    ADD COLUMN `avatar_key` VARCHAR(512) DEFAULT NULL COMMENT '默认头像编号或上传头像的存储 Key' AFTER `avatar_type`,
    ADD COLUMN `avatar_storage_type` VARCHAR(16) DEFAULT NULL COMMENT '上传头像的存储方式：local / oss' AFTER `avatar_key`,
    ADD UNIQUE KEY `uk_user_phone` (`phone`);

-- 老用户随机分配一个内置默认头像（001 ~ 100）
UPDATE `sys_user`
SET `avatar_type` = 'default',
    `avatar_key` = LPAD(FLOOR(1 + RAND() * 100), 3, '0')
WHERE `avatar_key` IS NULL;
