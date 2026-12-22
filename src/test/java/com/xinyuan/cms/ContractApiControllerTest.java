package com.xinyuan.cms;

import com.xinyuan.cms.common.BusinessException;
import com.xinyuan.cms.common.Result;
import com.xinyuan.cms.controller.api.ContractApiController;
import com.xinyuan.cms.dto.ContractDTO;
import com.xinyuan.cms.entity.Contract;
import com.xinyuan.cms.entity.ContractAttachment;
import com.xinyuan.cms.service.ContractService;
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

    private ContractApiController controller() {
        MockEnvironment env = new MockEnvironment();
        env.setProperty("app.attachment.max-size-bytes", "3145728");
        return new ContractApiController(contractService, env);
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
    void delete_shouldReturnUnlinkedInvoiceNo() {
        when(contractService.delete(1L)).thenReturn("NO-1");

        Result<Map<String, Object>> result = controller().delete(1L);

        assertEquals(0, result.getCode());
        assertEquals("NO-1", result.getData().get("unlinkedInvoiceNo"));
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
}
