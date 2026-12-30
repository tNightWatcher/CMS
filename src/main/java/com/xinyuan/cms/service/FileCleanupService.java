package com.xinyuan.cms.service;

import com.xinyuan.cms.entity.FileCleanupTask;
import com.xinyuan.cms.mapper.FileCleanupTaskMapper;
import com.xinyuan.cms.storage.StorageRouter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 文件与数据库一致性协调：
 * 1. 新文件写入后若数据库事务回滚，立即删除新文件，失败则进入补偿队列；
 * 2. 旧文件在数据库提交成功后才删除；删除失败写入持久化任务，由定时任务重试。
 */
@Service
public class FileCleanupService {

    private static final Logger log = LoggerFactory.getLogger(FileCleanupService.class);
    private static final int MAX_ERROR_LENGTH = 500;

    private final FileCleanupTaskMapper taskMapper;
    private final StorageRouter storageRouter;
    private final TransactionTemplate requiresNewTransaction;

    public FileCleanupService(FileCleanupTaskMapper taskMapper, StorageRouter storageRouter,
                              PlatformTransactionManager transactionManager) {
        this.taskMapper = taskMapper;
        this.storageRouter = storageRouter;
        this.requiresNewTransaction = new TransactionTemplate(transactionManager);
        this.requiresNewTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /**
     * 在当前数据库事务中登记旧文件清理任务；事务提交后立即尝试删除，失败则由定时任务重试。
     */
    public void scheduleDelete(String storageType, String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return;
        }
        FileCleanupTask task = newTask(storageType, storageKey);
        taskMapper.insert(task);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    processTask(task);
                }
            });
        } else {
            processTask(task);
        }
    }

    /**
     * 新文件已落盘、但尚未提交数据库时登记回滚补偿。
     */
    public void cleanupNewFileOnRollback(String storageType, String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return;
        }
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    cleanupNewFile(storageType, storageKey);
                }
            }
        });
    }

    /**
     * 定时重试补偿队列。
     */
    public void retryDue(int limit) {
        List<FileCleanupTask> tasks = taskMapper.selectDue(LocalDateTime.now(), Math.max(1, limit));
        for (FileCleanupTask task : tasks) {
            processTask(task);
        }
    }

    private void cleanupNewFile(String storageType, String storageKey) {
        try {
            storageRouter.forType(storageType).delete(storageKey);
            log.info("事务回滚，已清理新写入文件, storageType={}, key={}", storageType, storageKey);
        } catch (RuntimeException e) {
            log.warn("事务回滚后清理新文件失败，转入补偿队列, storageType={}, key={}", storageType, storageKey, e);
            try {
                FileCleanupTask task = newTask(storageType, storageKey);
                requiresNewTransaction.executeWithoutResult(status -> taskMapper.insert(task));
                processTask(task);
            } catch (RuntimeException persistError) {
                log.error("登记新文件回滚清理补偿任务失败, storageType={}, key={}", storageType, storageKey, persistError);
            }
        }
    }

    private void processTask(FileCleanupTask task) {
        try {
            storageRouter.forType(task.getStorageType()).delete(task.getStorageKey());
            // afterCommit 中仍绑定着已完成事务的连接，清理任务状态必须放入独立的新事务
            requiresNewTransaction.executeWithoutResult(status -> taskMapper.deleteById(task.getId()));
        } catch (RuntimeException e) {
            log.warn("清理旧文件失败，将稍后重试, taskId={}, storageType={}, key={}",
                    task.getId(), task.getStorageType(), task.getStorageKey(), e);
            int attempts = task.getAttempts() == null ? 0 : task.getAttempts();
            long delaySeconds = Math.min(3600L, 30L * (1L << Math.min(attempts, 6)));
            try {
                String error = errorMessage(e);
                LocalDateTime nextRetry = LocalDateTime.now().plusSeconds(delaySeconds);
                requiresNewTransaction.executeWithoutResult(status ->
                        taskMapper.markFailure(task.getId(), error, nextRetry));
            } catch (RuntimeException markError) {
                log.error("记录文件清理失败状态失败, taskId={}", task.getId(), markError);
            }
        }
    }

    private FileCleanupTask newTask(String storageType, String storageKey) {
        FileCleanupTask task = new FileCleanupTask();
        task.setStorageType(storageType == null || storageType.isBlank() ? "local" : storageType);
        task.setStorageKey(storageKey);
        return task;
    }

    private String errorMessage(RuntimeException e) {
        String message = e.getMessage();
        if (message == null || message.isBlank()) {
            message = e.getClass().getSimpleName();
        }
        return message.length() <= MAX_ERROR_LENGTH ? message : message.substring(0, MAX_ERROR_LENGTH);
    }
}
