package com.xinyuan.cms;

import com.xinyuan.cms.common.BusinessException;
import com.xinyuan.cms.dto.InvoiceDTO;
import com.xinyuan.cms.entity.Contract;
import com.xinyuan.cms.entity.Invoice;
import com.xinyuan.cms.mapper.ContractMapper;
import com.xinyuan.cms.mapper.InvoiceItemMapper;
import com.xinyuan.cms.mapper.InvoiceMapper;
import com.xinyuan.cms.security.AuthContext;
import com.xinyuan.cms.service.ContractService;
import com.xinyuan.cms.service.InvoiceService;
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
import static org.mockito.ArgumentMatchers.argThat;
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

    @InjectMocks
    private InvoiceService invoiceService;

    @BeforeEach
    void setUp() {
        AuthContext.set(new AuthContext.CurrentUser(100L, "alice", "Alice", "tok"));
    }

    @AfterEach
    void tearDown() {
        AuthContext.clear();
    }

    @Test
    void create_shouldRejectDuplicateInvoiceNo() {
        InvoiceDTO dto = new InvoiceDTO();
        dto.setInvoiceNo("26112000004649568961");
        when(invoiceMapper.countByInvoiceNo("26112000004649568961")).thenReturn(1L);

        BusinessException ex = assertThrows(BusinessException.class, () -> invoiceService.create(dto));
        assertEquals(40901, ex.getCode());
        verify(invoiceMapper, never()).insert(any());
    }

    @Test
    void create_shouldInsertWhenInvoiceNoIsNew() {
        InvoiceDTO dto = new InvoiceDTO();
        dto.setInvoiceNo("26112000004649568961");
        dto.setTotalAmount(new BigDecimal("531622.00"));
        when(invoiceMapper.countByInvoiceNo("26112000004649568961")).thenReturn(0L);

        Invoice saved = invoiceService.create(dto);

        assertEquals("26112000004649568961", saved.getInvoiceNo());
        assertEquals(100L, saved.getUserId());
        verify(invoiceMapper).insert(any(Invoice.class));
    }

    @Test
    void update_shouldRejectChangingInvoiceNo() {
        Invoice existing = new Invoice();
        existing.setId(1L);
        existing.setInvoiceNo("OLD-NO");
        existing.setUserId(100L);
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
        invoice.setUserId(100L);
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
        invoice.setUserId(100L);
        when(invoiceMapper.selectById(1L)).thenReturn(invoice);

        Contract contract = new Contract();
        contract.setId(5L);
        contract.setInvoiceId(2L);
        contract.setUserId(100L);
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
        invoice.setUserId(100L);
        when(invoiceMapper.selectById(1L)).thenReturn(invoice);

        Contract contract = new Contract();
        contract.setId(5L);
        contract.setUserId(100L);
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
        other.setUserId(999L);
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

        assertEquals(100L, query.getUserId());
        verify(invoiceMapper).count(argThat(q -> Long.valueOf(100L).equals(q.getUserId())));
    }

    @Test
    void linkContract_shouldRejectOtherUsersContract() {
        Invoice invoice = new Invoice();
        invoice.setId(1L);
        invoice.setUserId(100L);
        when(invoiceMapper.selectById(1L)).thenReturn(invoice);

        Contract otherContract = new Contract();
        otherContract.setId(5L);
        otherContract.setUserId(999L);
        when(contractMapper.selectById(5L)).thenReturn(otherContract);

        BusinessException ex = assertThrows(BusinessException.class, () -> invoiceService.linkContract(1L, 5L));
        assertEquals(40401, ex.getCode());
        verify(invoiceMapper, never()).bindContract(any(), any());
    }
}
