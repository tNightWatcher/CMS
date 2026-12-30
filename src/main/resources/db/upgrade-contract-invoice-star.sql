-- ============================================================
-- 已有数据库升级：合同-发票由一对一改为模型 A（单中心星形互斥）
-- 执行前：停止旧应用并备份数据库；执行后启动新版本应用。
-- 旧字段 contract.invoice_id / invoice.contract_id 暂时保留，不参与新版本读写，
-- 便于核对与回滚；稳定运行后再由运维单独下线。
-- ============================================================

SET NAMES utf8mb4;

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

-- 迁移异常清单：不修改旧金额，不静默丢弃关联。
CREATE TABLE IF NOT EXISTS `contract_invoice_migration_issue` (
    `id`              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    `contract_id`     BIGINT UNSIGNED DEFAULT NULL,
    `invoice_id`      BIGINT UNSIGNED DEFAULT NULL,
    `issue_type`      VARCHAR(32)     NOT NULL,
    `detail`          VARCHAR(500)    DEFAULT NULL,
    `create_time`     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_migration_issue_pair` (`contract_id`, `invoice_id`, `issue_type`),
    KEY `idx_migration_issue_type` (`issue_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='合同-发票关联迁移异常';

-- 汇总旧字段中单边/双边出现过的所有候选关联。
DROP TEMPORARY TABLE IF EXISTS `tmp_legacy_contract_invoice`;
CREATE TEMPORARY TABLE `tmp_legacy_contract_invoice` (
    `contract_id` BIGINT UNSIGNED NOT NULL,
    `invoice_id`  BIGINT UNSIGNED NOT NULL,
    PRIMARY KEY (`contract_id`, `invoice_id`)
) ENGINE=InnoDB;

INSERT IGNORE INTO `tmp_legacy_contract_invoice` (`contract_id`, `invoice_id`)
SELECT `id`, `invoice_id` FROM `contract` WHERE `invoice_id` IS NOT NULL
UNION
SELECT `contract_id`, `id` FROM `invoice` WHERE `contract_id` IS NOT NULL;

-- 记录需业务处理的异常：缺少一方、跨公司、单向/错配、金额为空或为 0。
INSERT IGNORE INTO `contract_invoice_migration_issue` (`contract_id`, `invoice_id`, `issue_type`, `detail`)
SELECT t.`contract_id`, t.`invoice_id`,
       CASE
           WHEN c.`id` IS NULL OR i.`id` IS NULL THEN 'MISSING_PARTY'
           WHEN c.`company_id` <> i.`company_id` THEN 'CROSS_COMPANY'
           WHEN c.`invoice_id` IS NULL OR i.`contract_id` IS NULL
                OR c.`invoice_id` <> i.`id` OR i.`contract_id` <> c.`id` THEN 'ONE_SIDED_OR_MISMATCH'
           WHEN c.`total_amount` IS NULL OR c.`total_amount` = 0
                OR i.`total_amount` IS NULL OR i.`total_amount` = 0 THEN 'AMOUNT_EMPTY_OR_ZERO'
           ELSE 'OTHER'
       END,
       LEFT(CONCAT('contract_amount=', COALESCE(CAST(c.`total_amount` AS CHAR), 'NULL'),
                   ', invoice_amount=', COALESCE(CAST(i.`total_amount` AS CHAR), 'NULL')), 500)
FROM `tmp_legacy_contract_invoice` t
LEFT JOIN `contract` c ON c.`id` = t.`contract_id`
LEFT JOIN `invoice` i ON i.`id` = t.`invoice_id`
WHERE NOT (
    c.`id` IS NOT NULL AND i.`id` IS NOT NULL
    AND c.`company_id` = i.`company_id`
    AND c.`invoice_id` IS NOT NULL AND i.`contract_id` IS NOT NULL
    AND c.`invoice_id` = i.`id` AND i.`contract_id` = c.`id`
    AND c.`total_amount` IS NOT NULL AND c.`total_amount` <> 0
    AND i.`total_amount` IS NOT NULL AND i.`total_amount` <> 0
);

-- 只迁移双方一致、同公司、金额非空且非 0 的旧一对一关联。
-- 新状态不落库，由视图按整组金额统一计算：相等 FULL，不等 PARTIAL。
INSERT IGNORE INTO `contract_invoice_relation` (`company_id`, `contract_id`, `invoice_id`)
SELECT c.`company_id`, c.`id`, i.`id`
FROM `contract` c
JOIN `invoice` i ON i.`id` = c.`invoice_id`
    AND i.`contract_id` = c.`id`
    AND i.`company_id` = c.`company_id`
WHERE c.`total_amount` IS NOT NULL AND c.`total_amount` <> 0
  AND i.`total_amount` IS NOT NULL AND i.`total_amount` <> 0;

DROP TEMPORARY TABLE IF EXISTS `tmp_legacy_contract_invoice`;

-- 核对建议（人工执行）：
-- SELECT COUNT(*) FROM contract_invoice_relation;
-- SELECT issue_type, COUNT(*) FROM contract_invoice_migration_issue GROUP BY issue_type;
-- SELECT association_status, COUNT(DISTINCT contract_id) FROM v_contract_invoice_association GROUP BY association_status;
-- SELECT association_status, COUNT(DISTINCT invoice_id) FROM v_contract_invoice_association GROUP BY association_status;
