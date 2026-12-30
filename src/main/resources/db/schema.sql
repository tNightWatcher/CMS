-- ============================================================
-- 合同管理平台 数据库建表脚本
-- 数据库：MySQL 8.4 LTS，字符集 utf8mb4，引擎 InnoDB
-- 依据：docs/设计/2026-12-17-数据库表结构设计.md
-- ============================================================

SET NAMES utf8mb4;

-- ------------------------------------------------------------
-- 1. 发票主表
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `invoice` (
    `id`              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `invoice_no`      VARCHAR(32)     NOT NULL COMMENT '数电发票号码（唯一，不可修改）',
    `invoice_code`    VARCHAR(32)     DEFAULT NULL COMMENT '发票代码（数电票为空）',
    `invoice_number`  VARCHAR(32)     DEFAULT NULL COMMENT '发票号码（数电票为空）',
    `seller_tax_no`   VARCHAR(64)     DEFAULT NULL COMMENT '销方识别号',
    `seller_name`     VARCHAR(255)    DEFAULT NULL COMMENT '销方名称',
    `buyer_tax_no`    VARCHAR(64)     DEFAULT NULL COMMENT '购方识别号',
    `buyer_name`      VARCHAR(255)    DEFAULT NULL COMMENT '购买方名称',
    `invoice_date`    DATETIME        DEFAULT NULL COMMENT '开票日期',
    `amount`          DECIMAL(18,2)   DEFAULT NULL COMMENT '金额（不含税）',
    `tax_amount`      DECIMAL(18,2)   DEFAULT NULL COMMENT '税额',
    `total_amount`    DECIMAL(18,2)   DEFAULT NULL COMMENT '价税合计（含税）',
    `invoice_source`  VARCHAR(64)     DEFAULT NULL COMMENT '发票来源',
    `invoice_type`    VARCHAR(64)     DEFAULT NULL COMMENT '发票票种',
    `invoice_status`  VARCHAR(64)     DEFAULT NULL COMMENT '发票状态',
    `is_positive`     TINYINT(1)      DEFAULT NULL COMMENT '是否正数发票：1 是 / 0 否',
    `risk_level`      VARCHAR(32)     DEFAULT NULL COMMENT '发票风险等级',
    `issuer`          VARCHAR(64)     DEFAULT NULL COMMENT '开票人',
    `remark`          VARCHAR(1000)   DEFAULT NULL COMMENT '备注',
    `company_id`      BIGINT UNSIGNED NOT NULL COMMENT '所属公司 ID（数据隔离）',
    `create_time`     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_invoice_company_no` (`company_id`, `invoice_no`),
    KEY `idx_invoice_company` (`company_id`),
    KEY `idx_invoice_date` (`invoice_date`),
    KEY `idx_buyer_name` (`buyer_name`),
    KEY `idx_total_amount` (`total_amount`),
    KEY `idx_invoice_type` (`invoice_type`),
    KEY `idx_invoice_status` (`invoice_status`),
    KEY `idx_issuer` (`issuer`),
    KEY `idx_seller_name` (`seller_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='发票主表（一行一张发票）';

-- ------------------------------------------------------------
-- 2. 发票商品明细子表
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `invoice_item` (
    `id`                    BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `invoice_id`            BIGINT UNSIGNED NOT NULL COMMENT '所属发票 ID',
    `invoice_no`            VARCHAR(32)     NOT NULL COMMENT '数电发票号码（冗余）',
    `tax_category_code`     VARCHAR(32)     DEFAULT NULL COMMENT '税收分类编码',
    `special_business_type` VARCHAR(64)     DEFAULT NULL COMMENT '特定业务类型',
    `goods_name`            VARCHAR(255)    DEFAULT NULL COMMENT '货物或应税劳务名称',
    `spec_model`            VARCHAR(255)    DEFAULT NULL COMMENT '规格型号',
    `unit`                  VARCHAR(32)     DEFAULT NULL COMMENT '单位',
    `quantity`              DECIMAL(18,6)   DEFAULT NULL COMMENT '数量（可为负，红冲）',
    `unit_price`            DECIMAL(18,6)   DEFAULT NULL COMMENT '单价',
    `amount`                DECIMAL(18,2)   DEFAULT NULL COMMENT '金额',
    `tax_rate`              VARCHAR(16)     DEFAULT NULL COMMENT '税率（按原始文本）',
    `tax_amount`            DECIMAL(18,2)   DEFAULT NULL COMMENT '税额',
    `create_time`           DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_item_invoice_id` (`invoice_id`),
    KEY `idx_item_invoice_no` (`invoice_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='发票商品明细子表（一行一个商品）';

-- ------------------------------------------------------------
-- 2.1 发票附件表（每张发票至多一个附件，重复上传覆盖）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `invoice_attachment` (
    `id`              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `invoice_id`      BIGINT UNSIGNED NOT NULL COMMENT '所属发票 ID',
    `original_name`   VARCHAR(255)    NOT NULL COMMENT '原文件名',
    `storage_type`    VARCHAR(16)     NOT NULL DEFAULT 'local' COMMENT '存储方式：local/oss',
    `storage_key`     VARCHAR(512)    NOT NULL COMMENT '存储路径/对象 Key',
    `file_size`       BIGINT          NOT NULL COMMENT '文件大小（字节）',
    `content_type`    VARCHAR(128)    DEFAULT NULL COMMENT 'MIME 类型',
    `upload_time`     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '上传时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_invoice_attachment_invoice` (`invoice_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='发票附件表（每张发票至多一个附件）';

-- ------------------------------------------------------------
-- 3. 合同表
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `contract` (
    `id`            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `party_a`       VARCHAR(255)    NOT NULL COMMENT '甲方（卖方）名称',
    `party_b`       VARCHAR(255)    NOT NULL COMMENT '乙方（买方）名称',
    `total_amount`  DECIMAL(18,2)   NOT NULL COMMENT '合同总金额',
    `contract_date` DATE            NOT NULL COMMENT '合同日期（签订日期）',
    `status`        VARCHAR(32)     NOT NULL DEFAULT 'INITIAL' COMMENT '合同状态：INITIAL/ONE_SEALED/BOTH_SEALED',
    `company_id`    BIGINT UNSIGNED NOT NULL COMMENT '所属公司 ID（数据隔离）',
    `create_time`   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建日期',
    `update_time`   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_contract_company` (`company_id`),
    KEY `idx_contract_party_a` (`party_a`),
    KEY `idx_contract_party_b` (`party_b`),
    KEY `idx_contract_date` (`contract_date`),
    KEY `idx_contract_total_amount` (`total_amount`),
    KEY `idx_contract_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='合同表';

-- ------------------------------------------------------------
-- 3.1 合同-发票关联表（模型 A：单中心星形互斥，可 1:1 / 1 合同多发票 / 1 发票多合同）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `contract_invoice_relation` (
    `id`           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `company_id`   BIGINT UNSIGNED NOT NULL COMMENT '所属公司 ID（数据隔离，关联双方必须一致）',
    `contract_id`  BIGINT UNSIGNED NOT NULL COMMENT '合同 ID',
    `invoice_id`   BIGINT UNSIGNED NOT NULL COMMENT '发票 ID',
    `create_time`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '建立关联时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_relation_contract_invoice` (`contract_id`, `invoice_id`),
    KEY `idx_relation_company` (`company_id`),
    KEY `idx_relation_invoice` (`invoice_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='合同-发票关联关系（不保存派生状态）';

-- 关联组统一状态视图：
-- 单中心星形组以中心为判定单位；关联金额不一致时整组记录均为 PARTIAL。
CREATE OR REPLACE VIEW `v_contract_invoice_association` AS
SELECT
    r.`company_id`,
    r.`contract_id`,
    r.`invoice_id`,
    CASE
        WHEN cagg.`invoice_count` >= 2 THEN
            CASE WHEN c.`total_amount` = cagg.`invoice_sum` THEN 'FULL' ELSE 'PARTIAL' END
        WHEN iagg.`contract_count` >= 2 THEN
            CASE WHEN i.`total_amount` = iagg.`contract_sum` THEN 'FULL' ELSE 'PARTIAL' END
        WHEN c.`total_amount` = i.`total_amount` THEN 'FULL'
        ELSE 'PARTIAL'
    END AS `association_status`
FROM `contract_invoice_relation` r
JOIN `contract` c ON c.`id` = r.`contract_id` AND c.`company_id` = r.`company_id`
JOIN `invoice` i ON i.`id` = r.`invoice_id` AND i.`company_id` = r.`company_id`
JOIN (
    SELECT r2.`contract_id`, COUNT(*) AS `invoice_count`, SUM(i2.`total_amount`) AS `invoice_sum`
    FROM `contract_invoice_relation` r2
    JOIN `invoice` i2 ON i2.`id` = r2.`invoice_id`
    GROUP BY r2.`contract_id`
) cagg ON cagg.`contract_id` = r.`contract_id`
JOIN (
    SELECT r3.`invoice_id`, COUNT(*) AS `contract_count`, SUM(c3.`total_amount`) AS `contract_sum`
    FROM `contract_invoice_relation` r3
    JOIN `contract` c3 ON c3.`id` = r3.`contract_id`
    GROUP BY r3.`invoice_id`
) iagg ON iagg.`invoice_id` = r.`invoice_id`;

-- ------------------------------------------------------------
-- 4. 合同附件表（每份合同至多一个附件，重复上传覆盖）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `contract_attachment` (
    `id`              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `contract_id`     BIGINT UNSIGNED NOT NULL COMMENT '所属合同 ID',
    `contract_status` VARCHAR(32)     NOT NULL COMMENT '上传时的合同状态：INITIAL/ONE_SEALED/BOTH_SEALED',
    `original_name`   VARCHAR(255)    NOT NULL COMMENT '原文件名',
    `storage_type`    VARCHAR(16)     NOT NULL DEFAULT 'local' COMMENT '存储方式：local/oss',
    `storage_key`     VARCHAR(512)    NOT NULL COMMENT '存储路径/对象 Key',
    `file_size`       BIGINT          NOT NULL COMMENT '文件大小（字节）',
    `content_type`    VARCHAR(128)    DEFAULT NULL COMMENT 'MIME 类型',
    `upload_time`     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '上传时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_attachment_contract` (`contract_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='合同附件表（每份合同至多一个附件）';

-- ------------------------------------------------------------
-- 5. 公司、成员、邀请
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `company` (
    `id`                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `name`                VARCHAR(128)    NOT NULL COMMENT '公司名称（不唯一）',
    `created_by_user_id`  BIGINT UNSIGNED NOT NULL COMMENT '创建人用户 ID（仅审计，不参与权限）',
    `default_company`     TINYINT(1)      NOT NULL DEFAULT 0 COMMENT '是否注册时创建的默认公司：1 是 / 0 否',
    `status`              VARCHAR(16)     NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE 正常 / DELETED 已逻辑删除',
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
    `role`        VARCHAR(16)     NOT NULL COMMENT '公司内角色：ADMIN 管理员 / MEMBER 普通成员',
    `joined_at`   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '加入时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_company_member_company_user` (`company_id`, `user_id`),
    KEY `idx_company_member_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='公司成员关系表';

CREATE TABLE IF NOT EXISTS `company_invitation` (
    `id`               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `company_id`       BIGINT UNSIGNED NOT NULL COMMENT '公司 ID',
    `invitee_user_id`  BIGINT UNSIGNED NOT NULL COMMENT '被邀请用户 ID',
    `inviter_user_id`  BIGINT UNSIGNED NOT NULL COMMENT '邀请人用户 ID（管理员）',
    `status`           VARCHAR(16)     NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING/ACCEPTED/REJECTED/CANCELED/EXPIRED',
    `expires_at`       DATETIME        NOT NULL COMMENT '过期时间',
    `respond_time`     DATETIME        DEFAULT NULL COMMENT '响应时间',
    `create_time`      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '邀请时间',
    `update_time`      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_invitation_invitee_status` (`invitee_user_id`, `status`),
    KEY `idx_invitation_company_status` (`company_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='公司成员邀请表';

-- ------------------------------------------------------------
-- 6. 站内消息表（当前承载收到的公司邀请，后续扩展系统通知）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `user_message` (
    `id`                 BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `recipient_user_id`  BIGINT UNSIGNED NOT NULL COMMENT '接收用户 ID',
    `type`               VARCHAR(32)     NOT NULL COMMENT '消息类型：COMPANY_INVITATION / SYSTEM 等',
    `title`              VARCHAR(160)    NOT NULL COMMENT '消息标题',
    `content`            VARCHAR(1000)   DEFAULT NULL COMMENT '消息内容',
    `business_type`      VARCHAR(32)     DEFAULT NULL COMMENT '关联业务类型，如 COMPANY_INVITATION',
    `business_id`        BIGINT UNSIGNED DEFAULT NULL COMMENT '关联业务主键，如邀请 ID',
    `action_url`         VARCHAR(512)    DEFAULT NULL COMMENT '可选站内跳转地址（由后端可信生成）',
    `read_at`            DATETIME        DEFAULT NULL COMMENT '已读时间，NULL 表示未读',
    `create_time`        DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    KEY `idx_message_recipient_read` (`recipient_user_id`, `read_at`, `create_time`),
    KEY `idx_message_business` (`business_type`, `business_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户站内消息表';

-- ------------------------------------------------------------
-- 7. 文件清理补偿任务表（数据库提交后异步删除物理文件；失败后定时重试）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `file_cleanup_task` (
    `id`               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `storage_type`     VARCHAR(16)     NOT NULL COMMENT '存储方式：local / oss',
    `storage_key`      VARCHAR(512)    NOT NULL COMMENT '待清理的存储 Key',
    `attempts`         INT             NOT NULL DEFAULT 0 COMMENT '已重试次数',
    `last_error`       VARCHAR(500)    DEFAULT NULL COMMENT '最近一次失败原因',
    `next_retry_time`  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '下次重试时间',
    `create_time`      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_file_cleanup_retry` (`next_retry_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='文件一致性补偿清理任务';

-- ------------------------------------------------------------
-- 8. 系统用户表（登录注册）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_user` (
    `id`              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `username`        VARCHAR(64)     NOT NULL COMMENT '登录账号',
    `password_hash`   VARCHAR(100)    NOT NULL COMMENT '密码哈希（BCrypt）',
    `nickname`        VARCHAR(64)     DEFAULT NULL COMMENT '昵称/显示名',
    `phone`           VARCHAR(20)     DEFAULT NULL COMMENT '手机号（唯一，可用于登录）',
    `avatar_type`     VARCHAR(16)     NOT NULL DEFAULT 'default' COMMENT '头像类型：default 系统默认 / upload 用户上传',
    `avatar_key`      VARCHAR(512)    DEFAULT NULL COMMENT '默认头像编号或上传头像的存储 Key',
    `avatar_storage_type` VARCHAR(16) DEFAULT NULL COMMENT '上传头像的存储方式：local / oss',
    `default_company_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '注册时创建的默认公司 ID（不可变）',
    `current_company_id` BIGINT UNSIGNED DEFAULT NULL COMMENT '当前所在公司 ID',
    `status`          TINYINT(1)      NOT NULL DEFAULT 1 COMMENT '状态：1 正常 / 0 禁用',
    `last_login_time` DATETIME        DEFAULT NULL COMMENT '最近登录时间',
    `create_time`     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_username` (`username`),
    UNIQUE KEY `uk_user_phone` (`phone`),
    KEY `idx_user_default_company` (`default_company_id`),
    KEY `idx_user_current_company` (`current_company_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='系统用户表';
