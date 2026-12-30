-- ============================================================
-- 已有数据库升级：文件更新顺序与一致性补偿
-- 前置：已执行 upgrade-message-center.sql；执行前请备份数据库。
-- ============================================================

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
