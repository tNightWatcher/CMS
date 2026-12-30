package com.xinyuan.cms.config;

import com.xinyuan.cms.service.FileCleanupService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 定时重试数据库提交后未清理成功的物理文件。
 */
@Component
public class FileCleanupScheduler {

    private static final Logger log = LoggerFactory.getLogger(FileCleanupScheduler.class);
    private final FileCleanupService cleanupService;

    public FileCleanupScheduler(FileCleanupService cleanupService) {
        this.cleanupService = cleanupService;
    }

    @Scheduled(fixedDelayString = "${app.storage.cleanup-interval-ms:60000}",
            initialDelayString = "${app.storage.cleanup-initial-delay-ms:60000}")
    public void retry() {
        try {
            cleanupService.retryDue(100);
        } catch (RuntimeException e) {
            log.warn("文件清理补偿任务执行失败", e);
        }
    }
}
