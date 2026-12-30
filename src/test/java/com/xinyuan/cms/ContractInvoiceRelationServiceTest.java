package com.xinyuan.cms;

import com.xinyuan.cms.common.BusinessException;
import com.xinyuan.cms.entity.Contract;
import com.xinyuan.cms.entity.Invoice;
import com.xinyuan.cms.mapper.ContractInvoiceRelationMapper;
import com.xinyuan.cms.mapper.ContractMapper;
import com.xinyuan.cms.mapper.InvoiceMapper;
import com.xinyuan.cms.mapper.CompanyMapper;
import com.xinyuan.cms.security.AuthContext;
import com.xinyuan.cms.service.ContractInvoiceRelationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 模型 A（单中心星形互斥）关联规则测试。
 */
@ExtendWith(MockitoExtension.class)
class ContractInvoiceRelationServiceTest {

    @Mock
    private ContractInvoiceRelationMapper relationMapper;
    @Mock
    private ContractMapper contractMapper;
    @Mock
    private InvoiceMapper invoiceMapper;
    @Mock
    private CompanyMapper companyMapper;
    @InjectMocks
    private ContractInvoiceRelationService relationService;

    @BeforeEach
    void setUp() {
        AuthContext.set(new AuthContext.CurrentUser(100L, "alice", "Alice", "tok",
                new AuthContext.CompanyContext(10L, "测试公司", "MEMBER", false)));
    }

    @AfterEach
    void tearDown() {
        AuthContext.clear();
    }

    @Test
    void link_shouldAllowOneToOne() {
        mockEntities(contract(1L, "100.00"), invoice(10L, "100.00"));
        when(relationMapper.exists(10L, 1L, 10L)).thenReturn(0);
        when(relationMapper.selectInvoiceIdsByContract(10L, 1L)).thenReturn(List.of());
        when(relationMapper.selectContractIdsByInvoice(10L, 10L)).thenReturn(List.of());

        relationService.link(1L, 10L);

        verify(relationMapper).insert(10L, 1L, 10L);
    }

    @Test
    void link_shouldAllowContractCenteredStarWhenExistingInvoicesAreLeaves() {
        mockEntities(contract(1L, "100.00"), invoice(10L, "40.00"));
        when(relationMapper.exists(10L, 1L, 10L)).thenReturn(0);
        when(relationMapper.selectInvoiceIdsByContract(10L, 1L)).thenReturn(List.of(11L));
        when(relationMapper.selectContractIdsByInvoice(10L, 10L)).thenReturn(List.of());
        when(relationMapper.countByInvoice(10L, 11L)).thenReturn(1);

        relationService.link(1L, 10L);

        verify(relationMapper).insert(10L, 1L, 10L);
    }

    @Test
    void link_shouldAllowInvoiceCenteredStarWhenExistingContractsAreLeaves() {
        mockEntities(contract(1L, "40.00"), invoice(10L, "100.00"));
        when(relationMapper.exists(10L, 1L, 10L)).thenReturn(0);
        when(relationMapper.selectInvoiceIdsByContract(10L, 1L)).thenReturn(List.of());
        when(relationMapper.selectContractIdsByInvoice(10L, 10L)).thenReturn(List.of(12L));
        when(relationMapper.countByContract(10L, 12L)).thenReturn(1);

        relationService.link(1L, 10L);

        verify(relationMapper).insert(10L, 1L, 10L);
    }

    @Test
    void link_shouldAllowNegativeAmounts() {
        mockEntities(contract(1L, "-100.00"), invoice(10L, "-60.00"));
        when(relationMapper.exists(10L, 1L, 10L)).thenReturn(0);
        when(relationMapper.selectInvoiceIdsByContract(10L, 1L)).thenReturn(List.of());
        when(relationMapper.selectContractIdsByInvoice(10L, 10L)).thenReturn(List.of());

        relationService.link(1L, 10L);

        verify(relationMapper).insert(10L, 1L, 10L);
    }

    @Test
    void link_shouldRejectWhenBothSidesAlreadyHaveLinks() {
        mockEntities(contract(1L, "100.00"), invoice(10L, "40.00"));
        when(relationMapper.exists(10L, 1L, 10L)).thenReturn(0);
        when(relationMapper.selectInvoiceIdsByContract(10L, 1L)).thenReturn(List.of(11L));
        when(relationMapper.selectContractIdsByInvoice(10L, 10L)).thenReturn(List.of(12L));

        BusinessException ex = assertThrows(BusinessException.class, () -> relationService.link(1L, 10L));

        assertEquals(40908, ex.getCode());
        verify(relationMapper, never()).insert(10L, 1L, 10L);
    }

    @Test
    void link_shouldRejectWhenExistingInvoiceAlreadyBelongsToAnotherContractCenter() {
        mockEntities(contract(1L, "100.00"), invoice(10L, "40.00"));
        when(relationMapper.exists(10L, 1L, 10L)).thenReturn(0);
        when(relationMapper.selectInvoiceIdsByContract(10L, 1L)).thenReturn(List.of(11L));
        when(relationMapper.selectContractIdsByInvoice(10L, 10L)).thenReturn(List.of());
        when(relationMapper.countByInvoice(10L, 11L)).thenReturn(2);

        BusinessException ex = assertThrows(BusinessException.class, () -> relationService.link(1L, 10L));

        assertEquals(40908, ex.getCode());
        verify(relationMapper, never()).insert(10L, 1L, 10L);
    }

    @Test
    void link_shouldRejectWhenExistingContractAlreadyBelongsToAnotherInvoiceCenter() {
        mockEntities(contract(1L, "40.00"), invoice(10L, "100.00"));
        when(relationMapper.exists(10L, 1L, 10L)).thenReturn(0);
        when(relationMapper.selectInvoiceIdsByContract(10L, 1L)).thenReturn(List.of());
        when(relationMapper.selectContractIdsByInvoice(10L, 10L)).thenReturn(List.of(12L));
        when(relationMapper.countByContract(10L, 12L)).thenReturn(2);

        BusinessException ex = assertThrows(BusinessException.class, () -> relationService.link(1L, 10L));

        assertEquals(40908, ex.getCode());
        verify(relationMapper, never()).insert(10L, 1L, 10L);
    }

    @Test
    void link_shouldRejectZeroOrNullAmounts() {
        mockEntities(contract(1L, "0.00"), invoice(10L, "100.00"));
        BusinessException contractZero = assertThrows(BusinessException.class,
                () -> relationService.link(1L, 10L));
        assertEquals(40907, contractZero.getCode());

        mockEntities(contract(1L, "100.00"), invoice(10L, null));
        BusinessException invoiceNull = assertThrows(BusinessException.class,
                () -> relationService.link(1L, 10L));
        assertEquals(40907, invoiceNull.getCode());
        verify(relationMapper, never()).insert(10L, 1L, 10L);
    }

    @Test
    void link_shouldRejectCrossCompanyInvoice() {
        Contract contract = contract(1L, "100.00");
        Invoice invoice = invoice(10L, "100.00");
        invoice.setCompanyId(20L);
        mockEntities(contract, invoice);
        BusinessException ex = assertThrows(BusinessException.class, () -> relationService.link(1L, 10L));
        assertEquals(40401, ex.getCode());
        verify(relationMapper, never()).insert(10L, 1L, 10L);
    }

    @Test
    void link_shouldBeIdempotentWhenAlreadyLinked() {
        mockEntities(contract(1L, "100.00"), invoice(10L, "100.00"));
        when(relationMapper.exists(10L, 1L, 10L)).thenReturn(1);
        relationService.link(1L, 10L);
        verify(relationMapper, never()).insert(10L, 1L, 10L);
    }

    @Test
    void linkUnavailableReason_shouldReturnNullForAllowedEdge() {
        Contract contract = contract(1L, "100.00");
        Invoice invoice = invoice(10L, "100.00");
        when(relationMapper.exists(10L, 1L, 10L)).thenReturn(0);
        when(relationMapper.selectInvoiceIdsByContract(10L, 1L)).thenReturn(List.of());
        when(relationMapper.selectContractIdsByInvoice(10L, 10L)).thenReturn(List.of());
        assertNull(relationService.linkUnavailableReason(contract, invoice));
    }

    @Test
    void unlink_shouldDeleteRelationAndRejectMissingRelation() {
        when(relationMapper.delete(10L, 1L, 10L)).thenReturn(1);
        relationService.unlink(1L, 10L);
        verify(relationMapper).delete(10L, 1L, 10L);

        when(relationMapper.delete(10L, 1L, 10L)).thenReturn(0);
        BusinessException ex = assertThrows(BusinessException.class, () -> relationService.unlink(1L, 10L));
        assertEquals(40401, ex.getCode());
    }

    private void mockEntities(Contract contract, Invoice invoice) {
        when(contractMapper.selectByIdForUpdate(contract.getId())).thenReturn(contract);
        when(invoiceMapper.selectByIdForUpdate(invoice.getId())).thenReturn(invoice);
    }

    private Contract contract(Long id, String amount) {
        Contract contract = new Contract();
        contract.setId(id);
        contract.setCompanyId(10L);
        contract.setTotalAmount(amount == null ? null : new BigDecimal(amount));
        return contract;
    }

    private Invoice invoice(Long id, String amount) {
        Invoice invoice = new Invoice();
        invoice.setId(id);
        invoice.setCompanyId(10L);
        invoice.setTotalAmount(amount == null ? null : new BigDecimal(amount));
        return invoice;
    }
}
