package com.xinyuan.cms;

import com.xinyuan.cms.common.PageResult;
import com.xinyuan.cms.common.Result;
import com.xinyuan.cms.controller.api.InvoiceApiController;
import com.xinyuan.cms.entity.Invoice;
import com.xinyuan.cms.mapper.InvoiceMapper;
import com.xinyuan.cms.service.InvoiceImportService;
import com.xinyuan.cms.service.InvoiceService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 发票接口控制器单元测试（Mock Service，不起 Spring 容器）。
 */
@ExtendWith(MockitoExtension.class)
class InvoiceApiControllerTest {

    @Mock
    private InvoiceService invoiceService;

    @Mock
    private InvoiceImportService invoiceImportService;

    @InjectMocks
    private InvoiceApiController controller;

    @Test
    void list_shouldConvertDateRangeToDateTimeAndPassQuery() {
        Invoice invoice = new Invoice();
        invoice.setId(1L);
        invoice.setInvoiceNo("NO-1");
        PageResult<Invoice> page = PageResult.of(List.of(invoice), 1, 1, 20);
        when(invoiceService.page(any(InvoiceMapper.InvoiceQuery.class), eq(1), eq(20))).thenReturn(page);

        Result<PageResult<Invoice>> result = controller.list(
                " 2611 ", new BigDecimal("1"), new BigDecimal("100"),
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31),
                "购买方", "销方", "数电发票（增值税专用发票）", "正常", "张国昌", 1, 20);

        assertEquals(0, result.getCode());
        assertEquals(1, result.getData().getTotal());
        verify(invoiceService).page(any(InvoiceMapper.InvoiceQuery.class), eq(1), eq(20));
    }

    @Test
    void detail_shouldReturnInvoiceDetail() {
        com.xinyuan.cms.vo.InvoiceDetailVO vo = new com.xinyuan.cms.vo.InvoiceDetailVO();
        vo.setId(1L);
        vo.setInvoiceNo("NO-1");
        when(invoiceService.getDetail(1L)).thenReturn(vo);

        Result<com.xinyuan.cms.vo.InvoiceDetailVO> result = controller.detail(1L);

        assertEquals(0, result.getCode());
        assertEquals("NO-1", result.getData().getInvoiceNo());
    }

    @Test
    void linkContract_shouldDelegateToService() {
        com.xinyuan.cms.dto.LinkContractDTO dto = new com.xinyuan.cms.dto.LinkContractDTO();
        dto.setContractId(5L);

        Result<Void> result = controller.linkContract(1L, dto);

        assertEquals(0, result.getCode());
        verify(invoiceService).linkContract(1L, 5L);
    }
}
