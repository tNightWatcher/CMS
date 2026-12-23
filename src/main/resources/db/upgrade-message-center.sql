-- ============================================================
-- 已有数据库升级：消息中心
-- 前置：已执行 upgrade-company-collaboration.sql；执行前请备份数据库。
-- ============================================================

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

-- 将当前已有的邀请历史补成消息；待处理邀请保持未读，已处理记录视为已读
INSERT INTO `user_message` (
    `recipient_user_id`, `type`, `title`, `content`, `business_type`, `business_id`,
    `read_at`, `create_time`
)
SELECT i.`invitee_user_id`,
       'COMPANY_INVITATION',
       CONCAT(c.`name`, '邀请你加入'),
       CONCAT('你收到来自「', c.`name`, '」的公司邀请。'),
       'COMPANY_INVITATION',
       i.`id`,
       CASE WHEN i.`status` = 'PENDING' THEN NULL ELSE COALESCE(i.`respond_time`, i.`update_time`, NOW()) END,
       i.`create_time`
FROM `company_invitation` i
JOIN `company` c ON c.`id` = i.`company_id`;
