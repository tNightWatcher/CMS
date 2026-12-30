package com.xinyuan.cms;

import com.xinyuan.cms.entity.FileCleanupTask;
import com.xinyuan.cms.mapper.FileCleanupTaskMapper;
import com.xinyuan.cms.service.FileCleanupService;
import com.xinyuan.cms.storage.FileStorageService;
import com.xinyuan.cms.storage.StorageException;
import com.xinyuan.cms.storage.StorageRouter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.PlatformTransactionManager;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 文件一致性补偿服务测试。
 */
@ExtendWith(MockitoExtension.class)
class FileCleanupServiceTest {

    @Mock
    private FileCleanupTaskMapper taskMapper;
    @Mock
    private StorageRouter storageRouter;
    @Mock
    private FileStorageService storage;
    @Mock
    private PlatformTransactionManager transactionManager;
    @InjectMocks
    private FileCleanupService cleanupService;

    @AfterEach
    void tearDown() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void scheduleDelete_shouldRemoveTaskAfterFileDeleted() {
        when(storageRouter.forType("local")).thenReturn(storage);
        doAnswer(invocation -> {
            FileCleanupTask task = invocation.getArgument(0);
            task.setId(1L);
            return 1;
        }).when(taskMapper).insert(any(FileCleanupTask.class));

        cleanupService.scheduleDelete("local", "invoices/old.pdf");

        verify(storage).delete("invoices/old.pdf");
        verify(taskMapper).deleteById(1L);
    }

    @Test
    void scheduleDelete_shouldPersistFailureWhenFileDeleteFails() {
        when(storageRouter.forType("local")).thenReturn(storage);
        doAnswer(invocation -> {
            FileCleanupTask task = invocation.getArgument(0);
            task.setId(2L);
            return 1;
        }).when(taskMapper).insert(any(FileCleanupTask.class));
        doThrow(new StorageException("disk error")).when(storage).delete("invoices/old.pdf");

        cleanupService.scheduleDelete("local", "invoices/old.pdf");

        verify(taskMapper).markFailure(eq(2L), contains("disk error"), any(LocalDateTime.class));
    }

    @Test
    void cleanupNewFileOnRollback_shouldDeleteNewFileAfterRollback() {
        when(storageRouter.forType("local")).thenReturn(storage);
        TransactionSynchronizationManager.initSynchronization();

        cleanupService.cleanupNewFileOnRollback("local", "avatars/new.png");
        List<TransactionSynchronization> synchronizations =
                new ArrayList<>(TransactionSynchronizationManager.getSynchronizations());
        synchronizations.forEach(sync -> sync.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));

        verify(storage).delete("avatars/new.png");
    }
}
