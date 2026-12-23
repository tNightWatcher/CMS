-- ============================================================
-- 已有数据库升级：公司协作与权限
-- 前置：已执行 upgrade-user-profile.sql；执行前请备份数据库。
-- 升级完成后，原每个用户的发票、合同归入其注册默认公司。
-- ============================================================

-- 1. 公司、成员、邀请表
CREATE TABLE IF NOT EXISTS `company` (
    `id`                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `name`                VARCHAR(128)    NOT NULL COMMENT '公司名称（不唯一）',
    `created_by_user_id`  BIGINT UNSIGNED NOT NULL COMMENT '创建人用户 ID（仅审计）',
    `default_company`     TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '是否注册默认公司',
    `status`              VARCHAR(16)     NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE / DELETED',
    `deleted_at`          DATETIME        DEFAULT NULL COMMENT '逻辑删除时间',
    `create_time`         DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`         DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_company_status` (`status`),
    KEY `idx_company_created_by` (`created_by_user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='公司表（名称不唯一）';

CREATE TABLE IF NOT EXISTS `company_member` (
    `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `company_id`  BIGINT UNSIGNED NOT NULL COMMENT '公司 ID',
    `user_id`     BIGINT UNSIGNED NOT NULL COMMENT '用户 ID',
    `role`        VARCHAR(16)     NOT NULL COMMENT '角色：ADMIN / MEMBER',
    `joined_at`   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '加入时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_company_member_company_user` (`company_id`, `user_id`),
    KEY `idx_company_member_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='公司成员关系表';

CREATE TABLE IF NOT EXISTS `company_invitation` (
    `id`               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `company_id`       BIGINT UNSIGNED NOT NULL COMMENT '公司 ID',
    `invitee_user_id`  BIGINT UNSIGNED NOT NULL COMMENT '被邀请用户 ID',
    `inviter_user_id`  BIGINT UNSIGNED NOT NULL COMMENT '邀请人用户 ID',
    `status`           VARCHAR(16)     NOT NULL DEFAULT 'PENDING' COMMENT '状态',
    `expires_at`       DATETIME        NOT NULL COMMENT '过期时间',
    `respond_time`     DATETIME        DEFAULT NULL COMMENT '响应时间',
    `create_time`      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '邀请时间',
    `update_time`      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_invitation_invitee_status` (`invitee_user_id`, `status`),
    KEY `idx_invitation_company_status` (`company_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='公司成员邀请表';

-- 2. 用户当前公司与默认公司
ALTER TABLE `sys_user`
    ADD COLUMN `default_company_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '注册时创建的默认公司 ID（不可变）' AFTER `avatar_storage_type`,
    ADD COLUMN `current_company_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '当前所在公司 ID' AFTER `default_company_id`,
    ADD KEY `idx_user_default_company` (`default_company_id`),
    ADD KEY `idx_user_current_company` (`current_company_id`);

-- 3. 为每个已有用户创建默认公司，并设其为唯一管理员
INSERT INTO `company` (`name`, `created_by_user_id`, `default_company`, `status`)
SELECT CONCAT(`username`, '的公司'), `id`, 1, 'ACTIVE'
FROM `sys_user`;

UPDATE `sys_user` u
JOIN `company` c ON c.`created_by_user_id` = u.`id` AND c.`default_company` = 1
SET u.`default_company_id` = c.`id`,
    u.`current_company_id` = c.`id`;

INSERT INTO `company_member` (`company_id`, `user_id`, `role`)
SELECT `id`, `created_by_user_id`, 'ADMIN'
FROM `company`
WHERE `default_company` = 1;

-- 4. 发票归属改为公司，并改为公司内发票号码唯一
ALTER TABLE `invoice`
    ADD COLUMN `company_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '所属公司 ID' AFTER `user_id`;

UPDATE `invoice` i
JOIN `sys_user` u ON u.`id` = i.`user_id`
SET i.`company_id` = u.`default_company_id`;

ALTER TABLE `invoice`
    MODIFY COLUMN `company_id` BIGINT UNSIGNED NOT NULL COMMENT '所属公司 ID（数据隔离）',
    DROP INDEX `uk_invoice_no`,
    DROP INDEX `idx_invoice_user`,
    ADD UNIQUE KEY `uk_invoice_company_no` (`company_id`, `invoice_no`),
    ADD KEY `idx_invoice_company` (`company_id`),
    DROP COLUMN `user_id`;

-- 5. 合同归属改为公司
ALTER TABLE `contract`
    ADD COLUMN `company_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '所属公司 ID' AFTER `user_id`;

UPDATE `contract` c
JOIN `sys_user` u ON u.`id` = c.`user_id`
SET c.`company_id` = u.`default_company_id`;

ALTER TABLE `contract`
    MODIFY COLUMN `company_id` BIGINT UNSIGNED NOT NULL COMMENT '所属公司 ID（数据隔离）',
    DROP INDEX `idx_contract_user`,
    ADD KEY `idx_contract_company` (`company_id`),
    DROP COLUMN `user_id`;
