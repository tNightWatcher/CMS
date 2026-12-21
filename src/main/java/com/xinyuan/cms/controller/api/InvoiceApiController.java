package com.xinyuan.cms.controller.api;

import com.xinyuan.cms.common.PageResult;
import com.xinyuan.cms.common.Result;
import com.xinyuan.cms.dto.ImportResultVO;
import com.xinyuan.cms.dto.InvoiceDTO;
import com.xinyuan.cms.dto.LinkContractDTO;
import com.xinyuan.cms.entity.Invoice;
import com.xinyuan.cms.mapper.InvoiceMapper;
import com.xinyuan.cms.service.InvoiceImportService;
import com.xinyuan.cms.service.InvoiceService;
import com.xinyuan.cms.vo.ContractCandidateVO;
import com.xinyuan.cms.vo.InvoiceDetailVO;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 发票管理 REST 接口（/api/invoices）。
 * <p>Controller 只做参数接收与结果转换，业务逻辑全部在 service 层。</p>
 */
@RestController
@RequestMapping("/api/invoices")
public class InvoiceApiController {

    private final InvoiceService invoiceService;
    private final InvoiceImportService invoiceImportService;

    public InvoiceApiController(InvoiceService invoiceService, InvoiceImportService invoiceImportService) {
        this.invoiceService = invoiceService;
        this.invoiceImportService = invoiceImportService;
    }

    /**
     * 1.1 发票列表 / 多条件查询（条件 AND 叠加）。
     */
    @GetMapping
    public Result<PageResult<Invoice>> list(
            @RequestParam(required = false) String invoiceNo,
            @RequestParam(required = false) BigDecimal totalAmountMin,
            @RequestParam(required = false) BigDecimal totalAmountMax,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate invoiceDateStart,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate invoiceDateEnd,
            @RequestParam(required = false) String buyerName,
            @RequestParam(required = false) String sellerName,
            @RequestParam(required = false) String invoiceType,
            @RequestParam(required = false) String invoiceStatus,
            @RequestParam(required = false) String issuer,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {

        InvoiceMapper.InvoiceQuery query = new InvoiceMapper.InvoiceQuery();
        query.setInvoiceNo(trimToNull(invoiceNo));
        query.setTotalAmountMin(totalAmountMin);
        query.setTotalAmountMax(totalAmountMax);
        query.setInvoiceDateStart(invoiceDateStart == null ? null : invoiceDateStart.atStartOfDay());
        query.setInvoiceDateEnd(invoiceDateEnd == null ? null : invoiceDateEnd.atTime(23, 59, 59));
        query.setBuyerName(trimToNull(buyerName));
        query.setSellerName(trimToNull(sellerName));
        query.setInvoiceType(trimToNull(invoiceType));
        query.setInvoiceStatus(trimToNull(invoiceStatus));
        query.setIssuer(trimToNull(issuer));

        return Result.ok(invoiceService.page(query, page, size));
    }

    /**
     * 1.2 发票详情。
     */
    @GetMapping("/{id}")
    public Result<InvoiceDetailVO> detail(@PathVariable Long id) {
        return Result.ok(invoiceService.getDetail(id));
    }

    /**
     * 1.3 手动新增发票。
     */
    @PostMapping
    public Result<Invoice> create(@Valid @RequestBody InvoiceDTO dto) {
        return Result.ok(invoiceService.create(dto));
    }

    /**
     * 1.4 编辑发票（数电发票号码不可修改）。
     */
    @PutMapping("/{id}")
    public Result<Invoice> update(@PathVariable Long id, @Valid @RequestBody InvoiceDTO dto) {
        return Result.ok(invoiceService.update(id, dto));
    }

    /**
     * 1.5 删除发票（若已关联合同则解除关联，并删除商品明细）。
     */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        invoiceService.delete(id);
        return Result.ok();
    }

    /**
     * 1.6 批量导入（Excel：.xls / .xlsx）。
     */
    @PostMapping("/import")
    public Result<ImportResultVO> importExcel(@RequestParam("file") MultipartFile file) {
        return Result.ok(invoiceImportService.importFile(file));
    }

    /**
     * 1.7 关联合同（1:1）。
     */
    @PutMapping("/{id}/contract")
    public Result<Void> linkContract(@PathVariable Long id, @RequestBody LinkContractDTO dto) {
        invoiceService.linkContract(id, dto == null ? null : dto.getContractId());
        return Result.ok();
    }

    /**
     * 1.8 取消关联合同。
     */
    @DeleteMapping("/{id}/contract")
    public Result<Void> unlinkContract(@PathVariable Long id) {
        invoiceService.unlinkContract(id);
        return Result.ok();
    }

    /**
     * 1.9 可选合同列表（关联选择弹窗）。
     */
    @GetMapping("/contract-candidates")
    public Result<PageResult<ContractCandidateVO>> contractCandidates(
            @RequestParam(required = false) BigDecimal totalAmountMin,
            @RequestParam(required = false) BigDecimal totalAmountMax,
            @RequestParam(required = false) String partyB,
            @RequestParam(required = false) String partyA,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate contractDateStart,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate contractDateEnd,
            @RequestParam(required = false) Long currentInvoiceId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {

        return Result.ok(invoiceService.contractCandidates(
                totalAmountMin, totalAmountMax,
                trimToNull(partyB), trimToNull(partyA),
                contractDateStart, contractDateEnd,
                currentInvoiceId, page, size));
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
