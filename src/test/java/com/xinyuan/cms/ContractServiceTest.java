package com.xinyuan.cms;

import com.xinyuan.cms.common.BusinessException;
import com.xinyuan.cms.dto.ContractDTO;
import com.xinyuan.cms.entity.Contract;
import com.xinyuan.cms.entity.ContractAttachment;
import com.xinyuan.cms.entity.Invoice;
import com.xinyuan.cms.mapper.ContractAttachmentMapper;
import com.xinyuan.cms.mapper.ContractMapper;
import com.xinyuan.cms.mapper.InvoiceMapper;
import com.xinyuan.cms.security.AuthContext;
import com.xinyuan.cms.service.ContractService;
import com.xinyuan.cms.service.ContractInvoiceRelationService;
import com.xinyuan.cms.service.FileCleanupService;
import com.xinyuan.cms.enums.AssociationStatus;
import com.xinyuan.cms.vo.ContractDetailVO;
import com.xinyuan.cms.storage.FileStorageService;
import com.xinyuan.cms.storage.StorageRouter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doAnswer;

/**
 * 合同服务单元测试。
 */
@ExtendWith(MockitoExtension.class)
class ContractServiceTest {

    @Mock
    private ContractMapper contractMapper;

    @Mock
    private ContractAttachmentMapper attachmentMapper;

    @Mock
    private InvoiceMapper invoiceMapper;

    @Mock
    private StorageRouter storageRouter;

    @Mock
    private FileCleanupService fileCleanupService;
    @Mock
    private ContractInvoiceRelationService relationService;

    @InjectMocks
    private ContractService contractService;

    private FileStorageService localStorage;

    @BeforeEach
    void setUp() {
        localStorage = mock(FileStorageService.class);
        org.mockito.Mockito.lenient().when(localStorage.type()).thenReturn("local");
        AuthContext.set(new AuthContext.CurrentUser(100L, "alice", "Alice", "tok",
                new AuthContext.CompanyContext(10L, "测试公司", "MEMBER", false)));
    }

    @AfterEach
    void tearDown() {
        AuthContext.clear();
    }

    @Test
    void create_shouldDefaultStatusToInitial() {
        ContractDTO dto = new ContractDTO();
        dto.setPartyA("甲方公司");
        dto.setPartyB("乙方公司");
        dto.setTotalAmount(new BigDecimal("100.00"));
        dto.setContractDate(LocalDate.of(2026, 12, 20));

        Contract saved = contractService.create(dto);

        assertEquals("INITIAL", saved.getStatus());
        assertEquals(10L, saved.getCompanyId());
        verify(contractMapper).insert(any(Contract.class));
    }

    @Test
    void create_shouldRejectMissingPartyA() {
        ContractDTO dto = new ContractDTO();
        dto.setPartyB("乙方公司");
        dto.setTotalAmount(new BigDecimal("100.00"));
        dto.setContractDate(LocalDate.of(2026, 12, 20));

        BusinessException ex = assertThrows(BusinessException.class, () -> contractService.create(dto));
        assertEquals(40001, ex.getCode());
        verify(contractMapper, never()).insert(any());
    }

    @Test
    void createWithAttachment_shouldCreateContractAndUploadFirstAttachmentInOneCall() {
        ContractDTO dto = new ContractDTO();
        dto.setPartyA("甲方公司");
        dto.setPartyB("乙方公司");
        dto.setTotalAmount(new BigDecimal("1200.00"));
        dto.setContractDate(LocalDate.of(2026, 12, 30));
        dto.setStatus("BOTH_SEALED");
        java.util.concurrent.atomic.AtomicReference<Contract> savedRef =
                new java.util.concurrent.atomic.AtomicReference<>();
        doAnswer(invocation -> {
            Contract saved = invocation.getArgument(0);
            saved.setId(55L);
            savedRef.set(saved);
            return 1;
        }).when(contractMapper).insert(any(Contract.class));
        when(contractMapper.selectById(55L)).thenAnswer(invocation -> savedRef.get());
        when(storageRouter.active()).thenReturn(localStorage);
        when(attachmentMapper.selectAllByContractId(55L)).thenReturn(java.util.List.of());

        Contract created = contractService.createWithAttachment(dto, "合同附件.pdf", "application/pdf",
                java.io.InputStream.nullInputStream(), 2048L);

        assertEquals(55L, created.getId());
        assertEquals("BOTH_SEALED", created.getStatus());
        org.mockito.ArgumentCaptor<ContractAttachment> attachmentCaptor =
                org.mockito.ArgumentCaptor.forClass(ContractAttachment.class);
        verify(attachmentMapper).insert(attachmentCaptor.capture());
        assertEquals("合同附件.pdf", attachmentCaptor.getValue().getOriginalName());
        assertEquals("BOTH_SEALED", attachmentCaptor.getValue().getContractStatus());
        verify(localStorage).store(any(), argThat(key -> key.startsWith("contract/55/BOTH_SEALED_")),
                eq("application/pdf"), eq(2048L));
    }

    @Test
    void delete_shouldRemoveRelationsAndDeleteAttachments() {
        Contract contract = new Contract();
        contract.setId(3L);
        contract.setCompanyId(10L);
        when(contractMapper.selectById(3L)).thenReturn(contract);

        Invoice invoice = new Invoice();
        invoice.setId(7L);
        invoice.setInvoiceNo("NO-7");
        when(relationService.listInvoicesByContract(3L)).thenReturn(java.util.List.of(invoice));

        ContractAttachment att = new ContractAttachment();
        att.setStorageType("local");
        att.setStorageKey("contract/3/INITIAL_1.docx");
        when(attachmentMapper.selectAllByContractId(3L)).thenReturn(java.util.List.of(att));
        java.util.List<String> unlinkedInvoiceNos = contractService.delete(3L);

        assertEquals(java.util.List.of("NO-7"), unlinkedInvoiceNos);
        verify(relationService).removeAllByContract(3L);
        verify(fileCleanupService).scheduleDelete("local", "contract/3/INITIAL_1.docx");
        verify(attachmentMapper).deleteByContractId(3L);
        verify(contractMapper).deleteById(3L);
    }

    @Test
    void delete_shouldReturnEmptyWhenNoInvoiceLinked() {
        Contract contract = new Contract();
        contract.setId(3L);
        contract.setCompanyId(10L);
        when(contractMapper.selectById(3L)).thenReturn(contract);
        when(attachmentMapper.selectAllByContractId(3L)).thenReturn(java.util.List.of());
        when(relationService.listInvoicesByContract(3L)).thenReturn(java.util.List.of());

        java.util.List<String> unlinkedInvoiceNos = contractService.delete(3L);

        assertEquals(java.util.List.of(), unlinkedInvoiceNos);
        verify(relationService).removeAllByContract(3L);
    }

    @Test
    void uploadAttachment_shouldInsertWhenNoExistingAttachment() {
        Contract contract = new Contract();
        contract.setId(3L);
        contract.setCompanyId(10L);
        contract.setStatus("INITIAL");
        when(contractMapper.selectById(3L)).thenReturn(contract);
        when(storageRouter.active()).thenReturn(localStorage);
        when(localStorage.type()).thenReturn("local");
        when(attachmentMapper.selectAllByContractId(3L)).thenReturn(java.util.List.of());

        ContractAttachment saved = contractService.uploadAttachment(3L, "a.docx", "application/msword",
                java.io.InputStream.nullInputStream(), 10L);

        assertEquals("INITIAL", saved.getContractStatus());
        assertEquals("a.docx", saved.getOriginalName());
        verify(attachmentMapper).insert(argThat(a -> "INITIAL".equals(a.getContractStatus())
                && "a.docx".equals(a.getOriginalName())));
        verify(attachmentMapper, never()).update(any());
    }

    @Test
    void uploadAttachment_shouldOverwriteExistingRecordAndDeleteOldFile() throws Exception {
        Contract contract = new Contract();
        contract.setId(3L);
        contract.setCompanyId(10L);
        contract.setStatus("ONE_SEALED");
        when(contractMapper.selectById(3L)).thenReturn(contract);
        when(storageRouter.active()).thenReturn(localStorage);
        when(localStorage.type()).thenReturn("local");

        ContractAttachment existing = new ContractAttachment();
        existing.setId(11L);
        existing.setContractId(3L);
        existing.setContractStatus("INITIAL");
        existing.setStorageType("local");
        existing.setStorageKey("contract/3/INITIAL_old.docx");
        when(attachmentMapper.selectAllByContractId(3L)).thenReturn(java.util.List.of(existing));
        when(attachmentMapper.selectByContractId(3L)).thenReturn(existing);

        contractService.uploadAttachment(3L, "new.docx", "application/msword",
                java.io.InputStream.nullInputStream(), 100L);

        verify(fileCleanupService).scheduleDelete("local", "contract/3/INITIAL_old.docx");
        verify(fileCleanupService).cleanupNewFileOnRollback(eq("local"), anyString());
        verify(localStorage).store(any(), argThat(key -> key.startsWith("contract/3/ONE_SEALED_")),
                org.mockito.ArgumentMatchers.eq("application/msword"), org.mockito.ArgumentMatchers.eq(100L));
        verify(attachmentMapper).update(argThat(a -> "ONE_SEALED".equals(a.getContractStatus())
                && a.getStorageKey().startsWith("contract/3/ONE_SEALED_")));
        verify(attachmentMapper, never()).insert(any());
    }

    @Test
    void uploadAttachment_shouldKeepOnlyOneAttachmentWhenLegacyDataHasMultiple() {
        Contract contract = new Contract();
        contract.setId(3L);
        contract.setCompanyId(10L);
        contract.setStatus("BOTH_SEALED");
        when(contractMapper.selectById(3L)).thenReturn(contract);
        when(storageRouter.active()).thenReturn(localStorage);
        when(localStorage.type()).thenReturn("local");
        ContractAttachment first = new ContractAttachment();
        first.setId(11L);
        first.setStorageType("local");
        first.setStorageKey("contract/3/INITIAL_old.docx");
        ContractAttachment second = new ContractAttachment();
        second.setId(12L);
        second.setStorageType("local");
        second.setStorageKey("contract/3/ONE_SEALED_old.docx");
        when(attachmentMapper.selectAllByContractId(3L)).thenReturn(java.util.List.of(first, second));
        when(attachmentMapper.selectByContractId(3L)).thenReturn(first);

        contractService.uploadAttachment(3L, "new.docx", "application/msword",
                java.io.InputStream.nullInputStream(), 100L);

        verify(fileCleanupService).scheduleDelete("local", "contract/3/INITIAL_old.docx");
        verify(fileCleanupService).scheduleDelete("local", "contract/3/ONE_SEALED_old.docx");
        verify(attachmentMapper).deleteById(12L);
        verify(attachmentMapper).update(first);
        verify(attachmentMapper, never()).insert(any());
    }

    @Test
    void update_shouldAllowStatusRollback() {
        Contract existing = new Contract();
        existing.setId(3L);
        existing.setStatus("BOTH_SEALED");
        existing.setPartyA("甲方");
        existing.setPartyB("乙方");
        existing.setCompanyId(10L);
        when(contractMapper.selectById(3L)).thenReturn(existing);

        ContractDTO dto = new ContractDTO();
        dto.setStatus("INITIAL");

        Contract updated = contractService.update(3L, dto);

        assertEquals("INITIAL", updated.getStatus());
        verify(contractMapper).update(existing);
    }

    @Test
    void getById_shouldHideOtherUsersContract() {
        Contract other = new Contract();
        other.setId(3L);
        other.setCompanyId(20L);
        when(contractMapper.selectById(3L)).thenReturn(other);

        BusinessException ex = assertThrows(BusinessException.class, () -> contractService.getById(3L));
        assertEquals(40401, ex.getCode());
    }

    @Test
    void getDetail_shouldReturnInvoiceListGroupStatusAndTotals() {
        Contract contract = new Contract();
        contract.setId(3L);
        contract.setCompanyId(10L);
        contract.setTotalAmount(new BigDecimal("1000.00"));
        when(contractMapper.selectById(3L)).thenReturn(contract);
        when(attachmentMapper.selectByContractId(3L)).thenReturn(null);
        Invoice first = new Invoice();
        first.setId(41L);
        first.setInvoiceNo("NO-41");
        first.setTotalAmount(new BigDecimal("600.00"));
        Invoice second = new Invoice();
        second.setId(42L);
        second.setInvoiceNo("NO-42");
        second.setTotalAmount(new BigDecimal("400.00"));
        when(relationService.listInvoicesByContract(3L)).thenReturn(java.util.List.of(first, second));
        when(relationService.contractStatus(3L)).thenReturn(AssociationStatus.FULL);

        ContractDetailVO detail = contractService.getDetail(3L);

        assertEquals(2, detail.getInvoices().size());
        assertEquals(1000L, detail.getLinkedInvoiceTotal().longValue());
        assertEquals(AssociationStatus.FULL, detail.getAssociationStatus());
        assertEquals("NO-41", detail.getInvoices().get(0).getInvoiceNo());
    }

    @Test
    void page_shouldForceCurrentUserIdIntoQuery() {
        ContractMapper.ContractQuery query = new ContractMapper.ContractQuery();
        when(contractMapper.count(any(ContractMapper.ContractQuery.class))).thenReturn(0L);
        when(contractMapper.selectPage(any(ContractMapper.ContractQuery.class), anyInt(), anyInt()))
                .thenReturn(java.util.List.of());

        contractService.page(query, 1, 20);

        assertEquals(10L, query.getCompanyId());
        verify(contractMapper).count(argThat(q -> Long.valueOf(10L).equals(q.getCompanyId())));
    }

    @Test
    void getAttachment_shouldRejectOtherUsersContract() {
        Contract other = new Contract();
        other.setId(3L);
        other.setCompanyId(20L);
        when(contractMapper.selectById(3L)).thenReturn(other);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> contractService.getAttachment(3L));
        assertEquals(40401, ex.getCode());
    }

    @Test
    void linkInvoice_shouldDelegateToRelationService() {
        contractService.linkInvoice(3L, 41L);
        verify(relationService).link(3L, 41L);
    }

    @Test
    void unlinkInvoice_shouldDelegateToRelationService() {
        contractService.unlinkInvoice(3L, 41L);
        verify(relationService).unlink(3L, 41L);
    }

    @Test
    void update_zeroTotalWhenLinked_shouldReject() {
        Contract contract = new Contract();
        contract.setId(3L);
        contract.setCompanyId(10L);
        contract.setTotalAmount(new BigDecimal("100.00"));
        when(contractMapper.selectById(3L)).thenReturn(contract);
        when(relationService.hasInvoices(3L)).thenReturn(true);
        ContractDTO dto = new ContractDTO();
        dto.setTotalAmount(BigDecimal.ZERO);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> contractService.update(3L, dto));
        assertEquals(40907, ex.getCode());
        verify(contractMapper, never()).update(any());
    }
}
