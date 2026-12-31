package com.xinyuan.cms;

import com.xinyuan.cms.common.BusinessException;
import com.xinyuan.cms.common.PageResult;
import com.xinyuan.cms.common.Result;
import com.xinyuan.cms.controller.api.InvoiceApiController;
import com.xinyuan.cms.dto.InvoiceDTO;
import com.xinyuan.cms.entity.Invoice;
import com.xinyuan.cms.entity.InvoiceAttachment;
import com.xinyuan.cms.mapper.InvoiceMapper;
import com.xinyuan.cms.service.InvoiceImportService;
import com.xinyuan.cms.service.InvoiceService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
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

    @Mock
    private org.springframework.core.env.Environment environment;

    @InjectMocks
    private InvoiceApiController controller;

    private InvoiceApiController controller() {
        MockEnvironment env = new MockEnvironment();
        env.setProperty("app.attachment.max-size-bytes", "3145728");
        return new InvoiceApiController(invoiceService, invoiceImportService, env);
    }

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
                "购买方", "销方", "数电发票（增值税专用发票）", "正常", "张国昌", "FULL", 1, 20);

        assertEquals(0, result.getCode());
        assertEquals(1, result.getData().getTotal());
        org.mockito.ArgumentCaptor<InvoiceMapper.InvoiceQuery> queryCaptor =
                org.mockito.ArgumentCaptor.forClass(InvoiceMapper.InvoiceQuery.class);
        verify(invoiceService).page(queryCaptor.capture(), eq(1), eq(20));
        assertEquals("FULL", queryCaptor.getValue().getContractStatus());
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
    void createWithAttachment_shouldDelegateInvoiceAndFile() throws Exception {
        InvoiceDTO dto = new InvoiceDTO();
        dto.setInvoiceNo("NO-55");
        dto.setSellerName("销售方公司");
        MockMultipartFile file = new MockMultipartFile("file", "invoice.pdf", "application/pdf", new byte[16]);
        Invoice created = new Invoice();
        created.setId(55L);
        created.setInvoiceNo("NO-55");
        when(invoiceService.createWithAttachment(eq(dto), eq("invoice.pdf"), eq("application/pdf"),
                any(), eq(16L))).thenReturn(created);

        Result<Invoice> result = controller().createWithAttachment(dto, file);

        assertEquals(0, result.getCode());
        assertEquals(55L, result.getData().getId());
        verify(invoiceService).createWithAttachment(eq(dto), eq("invoice.pdf"), eq("application/pdf"),
                any(), eq(16L));
    }

    @Test
    void createWithAttachment_shouldRejectDisallowedFileBeforeCreatingInvoice() {
        InvoiceDTO dto = new InvoiceDTO();
        dto.setInvoiceNo("NO-55");
        MockMultipartFile file = new MockMultipartFile("file", "bad.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", new byte[10]);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> controller().createWithAttachment(dto, file));

        assertEquals(41501, ex.getCode());
        verify(invoiceService, never()).createWithAttachment(any(), anyString(), anyString(), any(), anyLong());
    }

    @Test
    void linkContract_shouldDelegateToService() {
        com.xinyuan.cms.dto.LinkContractDTO dto = new com.xinyuan.cms.dto.LinkContractDTO();
        dto.setContractId(5L);

        Result<Void> result = controller.linkContract(1L, dto);

        assertEquals(0, result.getCode());
        verify(invoiceService).linkContract(1L, 5L);
    }

    @Test
    void unlinkContract_shouldDelegateWithContractId() {
        Result<Void> result = controller.unlinkContract(1L, 5L);
        assertEquals(0, result.getCode());
        verify(invoiceService).unlinkContract(1L, 5L);
    }

    @Test
    void uploadAttachment_shouldRejectDisallowedExtension() {
        MockMultipartFile file = new MockMultipartFile("file", "data.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", new byte[10]);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> controller().uploadAttachment(1L, file));
        assertEquals(41501, ex.getCode());
        verify(invoiceService, never()).uploadAttachment(anyLong(), anyString(), anyString(), any(), anyLong());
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
        MockMultipartFile file = new MockMultipartFile("file", "invoice.pdf", "application/pdf", new byte[10]);
        InvoiceAttachment attachment = new InvoiceAttachment();
        attachment.setOriginalName("invoice.pdf");
        attachment.setInvoiceId(1L);
        when(invoiceService.uploadAttachment(anyLong(), anyString(), anyString(), any(), anyLong()))
                .thenReturn(attachment);

        Result<InvoiceAttachment> result = controller().uploadAttachment(1L, file);

        assertEquals(0, result.getCode());
        assertEquals("invoice.pdf", result.getData().getOriginalName());
        verify(invoiceService).uploadAttachment(eq(1L), eq("invoice.pdf"), eq("application/pdf"), any(), eq(10L));
    }

    @Test
    void downloadAttachment_shouldSetInlineDispositionByDefault() throws Exception {
        InvoiceAttachment attachment = new InvoiceAttachment();
        attachment.setOriginalName("发票.pdf");
        attachment.setContentType("application/pdf");
        when(invoiceService.getAttachment(1L)).thenReturn(attachment);
        when(invoiceService.loadAttachment(attachment))
                .thenReturn(new ByteArrayInputStream(new byte[] {1, 2, 3}));

        ResponseEntity<InputStreamResource> response = controller().downloadAttachment(1L, false);

        assertEquals("application/pdf", response.getHeaders().getContentType().toString());
        String disposition = response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION);
        assertTrue(disposition.startsWith("inline; filename*=UTF-8''"));
    }

    @Test
    void downloadAttachment_shouldSetAttachmentDispositionWhenDownload() throws Exception {
        InvoiceAttachment attachment = new InvoiceAttachment();
        attachment.setOriginalName("a.docx");
        attachment.setContentType(null);
        when(invoiceService.getAttachment(1L)).thenReturn(attachment);
        when(invoiceService.loadAttachment(attachment))
                .thenReturn(new ByteArrayInputStream(new byte[] {1}));

        ResponseEntity<InputStreamResource> response = controller().downloadAttachment(1L, true);

        String disposition = response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION);
        assertTrue(disposition.startsWith("attachment; filename*=UTF-8''a.docx"));
    }

    @Test
    void deleteAttachment_shouldDelegateToService() {
        Result<Void> result = controller().deleteAttachment(1L);

        assertEquals(0, result.getCode());
        verify(invoiceService).deleteAttachment(1L);
    }
}
