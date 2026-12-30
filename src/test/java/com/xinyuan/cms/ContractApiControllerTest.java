package com.xinyuan.cms;

import com.xinyuan.cms.common.BusinessException;
import com.xinyuan.cms.common.PageResult;
import com.xinyuan.cms.common.Result;
import com.xinyuan.cms.controller.api.ContractApiController;
import com.xinyuan.cms.dto.ContractDTO;
import com.xinyuan.cms.dto.LinkInvoiceDTO;
import com.xinyuan.cms.entity.Contract;
import com.xinyuan.cms.entity.ContractAttachment;
import com.xinyuan.cms.entity.Invoice;
import com.xinyuan.cms.service.ContractService;
import com.xinyuan.cms.service.InvoiceService;
import com.xinyuan.cms.vo.InvoiceCandidateVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockMultipartFile;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 合同接口控制器单元测试。
 */
@ExtendWith(MockitoExtension.class)
class ContractApiControllerTest {

    @Mock
    private ContractService contractService;
    @Mock
    private InvoiceService invoiceService;

    private ContractApiController controller() {
        MockEnvironment env = new MockEnvironment();
        env.setProperty("app.attachment.max-size-bytes", "3145728");
        return new ContractApiController(contractService, invoiceService, env);
    }

    @Test
    void uploadAttachment_shouldRejectDisallowedExtension() {
        MockMultipartFile file = new MockMultipartFile("file", "data.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", new byte[10]);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> controller().uploadAttachment(1L, file));
        assertEquals(41501, ex.getCode());
        verify(contractService, never()).uploadAttachment(anyLong(), anyString(), anyString(), any(), anyLong());
    }

    @Test
    void uploadAttachment_shouldRejectOversizeFile() {
        byte[] big = new byte[3 * 1024 * 1024 + 1];
        MockMultipartFile file = new MockMultipartFile("file", "big.pdf", "application/pdf", big);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> controller().uploadAttachment(1L, file));
        assertEquals(41301, ex.getCode());
    }

    @Test
    void uploadAttachment_shouldDelegateForAllowedFile() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "contract.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document", new byte[10]);
        ContractAttachment attachment = new ContractAttachment();
        attachment.setOriginalName("contract.docx");
        attachment.setContractStatus("INITIAL");
        when(contractService.uploadAttachment(anyLong(), anyString(), anyString(), any(), anyLong()))
                .thenReturn(attachment);

        Result<ContractAttachment> result = controller().uploadAttachment(1L, file);

        assertEquals(0, result.getCode());
        assertEquals("contract.docx", result.getData().getOriginalName());
    }

    @Test
    void delete_shouldReturnUnlinkedInvoiceNos() {
        when(contractService.delete(1L)).thenReturn(java.util.List.of("NO-1"));

        Result<Map<String, Object>> result = controller().delete(1L);

        assertEquals(0, result.getCode());
        assertEquals(java.util.List.of("NO-1"), result.getData().get("unlinkedInvoiceNos"));
        assertEquals(1, result.getData().get("unlinkedInvoiceCount"));
    }

    @Test
    void deleteAttachment_shouldDelegateToService() {
        Result<Void> result = controller().deleteAttachment(1L);

        assertEquals(0, result.getCode());
        verify(contractService).deleteAttachment(1L);
    }

    @Test
    void statuses_shouldReturnThreeContractStatuses() {
        Result<java.util.List<Map<String, String>>> result = controller().statuses();

        assertEquals(3, result.getData().size());
        assertTrue(result.getData().stream().anyMatch(m -> "INITIAL".equals(m.get("value"))));
        assertTrue(result.getData().stream().anyMatch(m -> "BOTH_SEALED".equals(m.get("value"))));
    }

    @Test
    void create_shouldDelegateToService() {
        ContractDTO dto = new ContractDTO();
        dto.setPartyA("甲方");
        dto.setPartyB("乙方");
        dto.setTotalAmount(new BigDecimal("1.00"));
        dto.setContractDate(LocalDate.of(2026, 12, 20));
        Contract contract = new Contract();
        contract.setId(1L);
        contract.setStatus("INITIAL");
        when(contractService.create(any(ContractDTO.class))).thenReturn(contract);

        Result<Contract> result = controller().create(dto);

        assertEquals(0, result.getCode());
        assertEquals(1L, result.getData().getId());
    }

    @Test
    void createWithAttachment_shouldDelegateMetadataAndFile() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "contract.pdf", "application/pdf", new byte[16]);
        Contract created = new Contract();
        created.setId(55L);
        created.setStatus("BOTH_SEALED");
        when(contractService.createWithAttachment(any(ContractDTO.class), eq("contract.pdf"),
                eq("application/pdf"), any(), eq(16L))).thenReturn(created);

        Result<Contract> result = controller().createWithAttachment("甲方公司", "乙方公司",
                new BigDecimal("1200.00"), LocalDate.of(2026, 12, 30), "BOTH_SEALED", file);

        assertEquals(0, result.getCode());
        assertEquals(55L, result.getData().getId());
        org.mockito.ArgumentCaptor<ContractDTO> dtoCaptor = org.mockito.ArgumentCaptor.forClass(ContractDTO.class);
        verify(contractService).createWithAttachment(dtoCaptor.capture(), eq("contract.pdf"),
                eq("application/pdf"), any(), eq(16L));
        assertEquals("BOTH_SEALED", dtoCaptor.getValue().getStatus());
        assertEquals("甲方公司", dtoCaptor.getValue().getPartyA());
    }

    @Test
    void createWithAttachment_shouldRejectDisallowedFileBeforeCreatingContract() {
        MockMultipartFile file = new MockMultipartFile("file", "bad.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", new byte[10]);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> controller().createWithAttachment("甲方公司", "乙方公司",
                        new BigDecimal("100.00"), LocalDate.of(2026, 12, 30), "INITIAL", file));

        assertEquals(41501, ex.getCode());
        verify(contractService, never()).createWithAttachment(any(), anyString(), anyString(), any(), anyLong());
    }

    @Test
    void invoiceCandidates_shouldTrimCompanyFiltersAndDelegate() {
        InvoiceCandidateVO invoice = new InvoiceCandidateVO();
        invoice.setId(9L);
        invoice.setInvoiceNo("NO-9");
        when(invoiceService.invoiceCandidates(
                eq(new BigDecimal("100.00")), eq(new BigDecimal("500.00")),
                eq("购买方"), eq("销售方"), eq(77L), eq(2), eq(10)))
                .thenReturn(PageResult.of(java.util.List.of(invoice), 1, 2, 10));

        Result<PageResult<InvoiceCandidateVO>> result = controller().invoiceCandidates(
                new BigDecimal("100.00"), new BigDecimal("500.00"),
                "  购买方  ", "  销售方  ", 77L, 2, 10);

        assertEquals(0, result.getCode());
        assertEquals("NO-9", result.getData().getList().get(0).getInvoiceNo());
        verify(invoiceService).invoiceCandidates(
                eq(new BigDecimal("100.00")), eq(new BigDecimal("500.00")),
                eq("购买方"), eq("销售方"), eq(77L), eq(2), eq(10));
    }

    @Test
    void linkInvoice_shouldDelegateSelectedInvoice() {
        LinkInvoiceDTO dto = new LinkInvoiceDTO();
        dto.setInvoiceId(41L);

        Result<Void> result = controller().linkInvoice(3L, dto);

        assertEquals(0, result.getCode());
        verify(contractService).linkInvoice(3L, 41L);
    }

    @Test
    void unlinkInvoice_shouldDelegateToService() {
        Result<Void> result = controller().unlinkInvoice(3L, 41L);

        assertEquals(0, result.getCode());
        verify(contractService).unlinkInvoice(3L, 41L);
    }
}
