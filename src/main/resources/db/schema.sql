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
    `contract_id`     BIGINT UNSIGNED DEFAULT NULL COMMENT '关联合同 ID（可空，唯一）',
    `user_id`         BIGINT UNSIGNED NOT NULL COMMENT '所属用户 ID（数据隔离）',
    `create_time`     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_invoice_no` (`invoice_no`),
    UNIQUE KEY `uk_invoice_contract` (`contract_id`),
    KEY `idx_invoice_user` (`user_id`),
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
    `invoice_id`    BIGINT UNSIGNED DEFAULT NULL COMMENT '关联发票 ID（可空，唯一）',
    `user_id`       BIGINT UNSIGNED NOT NULL COMMENT '所属用户 ID（数据隔离）',
    `create_time`   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建日期',
    `update_time`   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_contract_invoice` (`invoice_id`),
    KEY `idx_contract_user` (`user_id`),
    KEY `idx_contract_party_a` (`party_a`),
    KEY `idx_contract_party_b` (`party_b`),
    KEY `idx_contract_date` (`contract_date`),
    KEY `idx_contract_total_amount` (`total_amount`),
    KEY `idx_contract_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='合同表';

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
-- 5. 系统用户表（登录注册）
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
    `status`          TINYINT(1)      NOT NULL DEFAULT 1 COMMENT '状态：1 正常 / 0 禁用',
    `last_login_time` DATETIME        DEFAULT NULL COMMENT '最近登录时间',
    `create_time`     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_username` (`username`),
    UNIQUE KEY `uk_user_phone` (`phone`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='系统用户表';
