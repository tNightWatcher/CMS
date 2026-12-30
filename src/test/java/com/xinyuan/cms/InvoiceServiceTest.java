package com.xinyuan.cms;

import com.xinyuan.cms.common.BusinessException;
import com.xinyuan.cms.dto.InvoiceDTO;
import com.xinyuan.cms.entity.Contract;
import com.xinyuan.cms.entity.Invoice;
import com.xinyuan.cms.entity.InvoiceAttachment;
import com.xinyuan.cms.mapper.ContractMapper;
import com.xinyuan.cms.mapper.InvoiceAttachmentMapper;
import com.xinyuan.cms.mapper.InvoiceItemMapper;
import com.xinyuan.cms.mapper.InvoiceMapper;
import com.xinyuan.cms.security.AuthContext;
import com.xinyuan.cms.service.ContractService;
import com.xinyuan.cms.service.FileCleanupService;
import com.xinyuan.cms.service.InvoiceService;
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

/**
 * 发票服务单元测试（不依赖数据库，使用 Mock 的 Mapper）。
 */
@ExtendWith(MockitoExtension.class)
class InvoiceServiceTest {

    @Mock
    private InvoiceMapper invoiceMapper;

    @Mock
    private InvoiceItemMapper invoiceItemMapper;

    @Mock
    private ContractMapper contractMapper;

    @Mock
    private ContractService contractService;

    @Mock
    private InvoiceAttachmentMapper invoiceAttachmentMapper;

    @Mock
    private StorageRouter storageRouter;

    @Mock
    private FileCleanupService fileCleanupService;

    @InjectMocks
    private InvoiceService invoiceService;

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
    void create_shouldRejectDuplicateInvoiceNo() {
        InvoiceDTO dto = new InvoiceDTO();
        dto.setInvoiceNo("26112000004649568961");
        when(invoiceMapper.countByInvoiceNo(10L, "26112000004649568961")).thenReturn(1L);

        BusinessException ex = assertThrows(BusinessException.class, () -> invoiceService.create(dto));
        assertEquals(40901, ex.getCode());
        verify(invoiceMapper, never()).insert(any());
    }

    @Test
    void create_shouldInsertWhenInvoiceNoIsNew() {
        InvoiceDTO dto = new InvoiceDTO();
        dto.setInvoiceNo("26112000004649568961");
        dto.setTotalAmount(new BigDecimal("531622.00"));
        when(invoiceMapper.countByInvoiceNo(10L, "26112000004649568961")).thenReturn(0L);

        Invoice saved = invoiceService.create(dto);

        assertEquals("26112000004649568961", saved.getInvoiceNo());
        assertEquals(10L, saved.getCompanyId());
        verify(invoiceMapper).insert(any(Invoice.class));
    }

    @Test
    void createWithAttachment_shouldCreateInvoiceAndUploadFirstAttachment() {
        InvoiceDTO dto = new InvoiceDTO();
        dto.setInvoiceNo("NEW-NO-55");
        dto.setTotalAmount(new BigDecimal("1200.00"));
        when(invoiceMapper.countByInvoiceNo(10L, "NEW-NO-55")).thenReturn(0L);
        java.util.concurrent.atomic.AtomicReference<Invoice> savedRef =
                new java.util.concurrent.atomic.AtomicReference<>();
        org.mockito.Mockito.doAnswer(invocation -> {
            Invoice saved = invocation.getArgument(0);
            saved.setId(55L);
            savedRef.set(saved);
            return 1;
        }).when(invoiceMapper).insert(any(Invoice.class));
        when(invoiceMapper.selectById(55L)).thenAnswer(invocation -> savedRef.get());
        when(storageRouter.active()).thenReturn(localStorage);
        when(invoiceAttachmentMapper.selectByInvoiceId(55L)).thenReturn(null);

        Invoice created = invoiceService.createWithAttachment(dto, "发票附件.pdf", "application/pdf",
                java.io.InputStream.nullInputStream(), 2048L);

        assertEquals(55L, created.getId());
        assertEquals("NEW-NO-55", created.getInvoiceNo());
        org.mockito.ArgumentCaptor<InvoiceAttachment> captor =
                org.mockito.ArgumentCaptor.forClass(InvoiceAttachment.class);
        verify(invoiceAttachmentMapper).insert(captor.capture());
        assertEquals("发票附件.pdf", captor.getValue().getOriginalName());
        assertEquals(55L, captor.getValue().getInvoiceId());
        verify(localStorage).store(any(), argThat(key -> key.startsWith("invoice/55/")),
                eq("application/pdf"), eq(2048L));
        verify(fileCleanupService).cleanupNewFileOnRollback(eq("local"), anyString());
    }

    @Test
    void update_shouldRejectChangingInvoiceNo() {
        Invoice existing = new Invoice();
        existing.setId(1L);
        existing.setInvoiceNo("OLD-NO");
        existing.setCompanyId(10L);
        when(invoiceMapper.selectById(1L)).thenReturn(existing);

        InvoiceDTO dto = new InvoiceDTO();
        dto.setInvoiceNo("NEW-NO");

        BusinessException ex = assertThrows(BusinessException.class, () -> invoiceService.update(1L, dto));
        assertEquals(40902, ex.getCode());
        verify(invoiceMapper, never()).update(any());
    }

    @Test
    void delete_shouldUnbindContractBeforeDeleting() {
        Invoice invoice = new Invoice();
        invoice.setId(1L);
        invoice.setInvoiceNo("NO-1");
        invoice.setContractId(9L);
        invoice.setCompanyId(10L);
        when(invoiceMapper.selectById(1L)).thenReturn(invoice);

        invoiceService.delete(1L);

        verify(contractMapper).unbindInvoice(9L);
        verify(invoiceItemMapper).deleteByInvoiceId(1L);
        verify(invoiceMapper).deleteById(1L);
    }

    @Test
    void linkContract_shouldRejectContractAlreadyLinkedToAnotherInvoice() {
        Invoice invoice = new Invoice();
        invoice.setId(1L);
        invoice.setInvoiceNo("NO-1");
        invoice.setCompanyId(10L);
        when(invoiceMapper.selectById(1L)).thenReturn(invoice);

        Contract contract = new Contract();
        contract.setId(5L);
        contract.setInvoiceId(2L);
        contract.setCompanyId(10L);
        when(contractMapper.selectById(5L)).thenReturn(contract);

        BusinessException ex = assertThrows(BusinessException.class, () -> invoiceService.linkContract(1L, 5L));
        assertEquals(40903, ex.getCode());
        verify(invoiceMapper, never()).bindContract(any(), any());
    }

    @Test
    void linkContract_shouldBindBothSides() {
        Invoice invoice = new Invoice();
        invoice.setId(1L);
        invoice.setInvoiceNo("NO-1");
        invoice.setCompanyId(10L);
        when(invoiceMapper.selectById(1L)).thenReturn(invoice);

        Contract contract = new Contract();
        contract.setId(5L);
        contract.setCompanyId(10L);
        when(contractMapper.selectById(5L)).thenReturn(contract);

        invoiceService.linkContract(1L, 5L);

        verify(invoiceMapper).bindContract(1L, 5L);
        verify(contractMapper).bindInvoice(5L, 1L);
    }

    @Test
    void getById_shouldHideOtherUsersInvoice() {
        Invoice other = new Invoice();
        other.setId(1L);
        other.setInvoiceNo("NO-OTHER");
        other.setCompanyId(20L);
        when(invoiceMapper.selectById(1L)).thenReturn(other);

        BusinessException ex = assertThrows(BusinessException.class, () -> invoiceService.getById(1L));
        assertEquals(40401, ex.getCode());
    }

    @Test
    void page_shouldForceCurrentUserIdIntoQuery() {
        InvoiceMapper.InvoiceQuery query = new InvoiceMapper.InvoiceQuery();
        when(invoiceMapper.count(any(InvoiceMapper.InvoiceQuery.class))).thenReturn(0L);
        when(invoiceMapper.selectPage(any(InvoiceMapper.InvoiceQuery.class), anyInt(), anyInt()))
                .thenReturn(java.util.List.of());

        invoiceService.page(query, 1, 20);

        assertEquals(10L, query.getCompanyId());
        verify(invoiceMapper).count(argThat(q -> Long.valueOf(10L).equals(q.getCompanyId())));
    }

    @Test
    void invoiceCandidates_shouldApplyAmountAndCompanyFiltersAndForceCurrentCompany() {
        BigDecimal min = new BigDecimal("100.00");
        BigDecimal max = new BigDecimal("500.00");
        when(invoiceMapper.count(any(InvoiceMapper.InvoiceQuery.class))).thenReturn(0L);
        when(invoiceMapper.selectPage(any(InvoiceMapper.InvoiceQuery.class), anyInt(), anyInt()))
                .thenReturn(java.util.List.of());

        invoiceService.invoiceCandidates(min, max, "购买方公司", "销售方公司", 1, 10);

        org.mockito.ArgumentCaptor<InvoiceMapper.InvoiceQuery> captor =
                org.mockito.ArgumentCaptor.forClass(InvoiceMapper.InvoiceQuery.class);
        verify(invoiceMapper).count(captor.capture());
        InvoiceMapper.InvoiceQuery query = captor.getValue();
        assertEquals(10L, query.getCompanyId());
        assertEquals(min, query.getTotalAmountMin());
        assertEquals(max, query.getTotalAmountMax());
        assertEquals("购买方公司", query.getBuyerName());
        assertEquals("销售方公司", query.getSellerName());
    }

    @Test
    void linkContract_shouldRejectOtherUsersContract() {
        Invoice invoice = new Invoice();
        invoice.setId(1L);
        invoice.setCompanyId(10L);
        when(invoiceMapper.selectById(1L)).thenReturn(invoice);

        Contract otherContract = new Contract();
        otherContract.setId(5L);
        otherContract.setCompanyId(20L);
        when(contractMapper.selectById(5L)).thenReturn(otherContract);

        BusinessException ex = assertThrows(BusinessException.class, () -> invoiceService.linkContract(1L, 5L));
        assertEquals(40401, ex.getCode());
        verify(invoiceMapper, never()).bindContract(any(), any());
    }

    @Test
    void delete_shouldDeleteAttachmentFileAndRecord() {
        Invoice invoice = new Invoice();
        invoice.setId(1L);
        invoice.setInvoiceNo("NO-1");
        invoice.setCompanyId(10L);
        when(invoiceMapper.selectById(1L)).thenReturn(invoice);
        InvoiceAttachment attachment = new InvoiceAttachment();
        attachment.setStorageType("local");
        attachment.setStorageKey("invoice/1/old.pdf");
        when(invoiceAttachmentMapper.selectByInvoiceId(1L)).thenReturn(attachment);
        invoiceService.delete(1L);

        verify(fileCleanupService).scheduleDelete("local", "invoice/1/old.pdf");
        verify(invoiceAttachmentMapper).deleteByInvoiceId(1L);
        verify(invoiceMapper).deleteById(1L);
    }

    @Test
    void uploadAttachment_shouldInsertWhenNoExistingAttachment() {
        Invoice invoice = new Invoice();
        invoice.setId(1L);
        invoice.setCompanyId(10L);
        when(invoiceMapper.selectById(1L)).thenReturn(invoice);
        when(storageRouter.active()).thenReturn(localStorage);
        when(invoiceAttachmentMapper.selectByInvoiceId(1L)).thenReturn(null);

        InvoiceAttachment saved = invoiceService.uploadAttachment(1L, "发票.pdf", "application/pdf",
                java.io.InputStream.nullInputStream(), 1024L);

        assertEquals("发票.pdf", saved.getOriginalName());
        assertEquals("local", saved.getStorageType());
        assertEquals(1024L, saved.getFileSize());
        verify(localStorage).store(any(), anyString(), eq("application/pdf"), eq(1024L));
        verify(fileCleanupService).cleanupNewFileOnRollback(eq("local"), anyString());
        verify(invoiceAttachmentMapper).insert(any(InvoiceAttachment.class));
        verify(invoiceAttachmentMapper, never()).update(any());
    }

    @Test
    void uploadAttachment_shouldOverwriteExistingRecordAndDeleteOldFile() {
        Invoice invoice = new Invoice();
        invoice.setId(1L);
        invoice.setCompanyId(10L);
        when(invoiceMapper.selectById(1L)).thenReturn(invoice);
        when(storageRouter.active()).thenReturn(localStorage);
        when(localStorage.type()).thenReturn("local");

        InvoiceAttachment existing = new InvoiceAttachment();
        existing.setId(11L);
        existing.setInvoiceId(1L);
        existing.setOriginalName("old.pdf");
        existing.setStorageType("local");
        existing.setStorageKey("invoice/1/old.pdf");
        when(invoiceAttachmentMapper.selectByInvoiceId(1L)).thenReturn(existing);
        invoiceService.uploadAttachment(1L, "new.png", "image/png",
                java.io.InputStream.nullInputStream(), 2048L);

        verify(fileCleanupService).scheduleDelete("local", "invoice/1/old.pdf");
        verify(fileCleanupService).cleanupNewFileOnRollback(eq("local"), anyString());
        verify(invoiceAttachmentMapper).update(any(InvoiceAttachment.class));
        verify(invoiceAttachmentMapper, never()).insert(any());
        assertEquals("new.png", existing.getOriginalName());
        assertEquals(2048L, existing.getFileSize());
    }

    @Test
    void uploadAttachment_shouldRejectOtherUsersInvoice() {
        Invoice other = new Invoice();
        other.setId(1L);
        other.setCompanyId(20L);
        when(invoiceMapper.selectById(1L)).thenReturn(other);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> invoiceService.uploadAttachment(1L, "a.pdf", "application/pdf",
                        java.io.InputStream.nullInputStream(), 10L));
        assertEquals(40401, ex.getCode());
        verify(invoiceAttachmentMapper, never()).insert(any());
    }

    @Test
    void getAttachment_shouldThrowWhenMissing() {
        Invoice invoice = new Invoice();
        invoice.setId(1L);
        invoice.setCompanyId(10L);
        when(invoiceMapper.selectById(1L)).thenReturn(invoice);
        when(invoiceAttachmentMapper.selectByInvoiceId(1L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class, () -> invoiceService.getAttachment(1L));
        assertEquals(40401, ex.getCode());
    }

    @Test
    void deleteAttachment_shouldDeleteFileAndRecord() {
        Invoice invoice = new Invoice();
        invoice.setId(1L);
        invoice.setCompanyId(10L);
        when(invoiceMapper.selectById(1L)).thenReturn(invoice);
        InvoiceAttachment attachment = new InvoiceAttachment();
        attachment.setStorageType("local");
        attachment.setStorageKey("invoice/1/a.pdf");
        when(invoiceAttachmentMapper.selectByInvoiceId(1L)).thenReturn(attachment);
        invoiceService.deleteAttachment(1L);

        verify(fileCleanupService).scheduleDelete("local", "invoice/1/a.pdf");
        verify(invoiceAttachmentMapper).deleteByInvoiceId(1L);
    }
}
