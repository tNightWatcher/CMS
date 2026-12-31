package com.xinyuan.cms.controller.api;

import com.xinyuan.cms.common.BusinessException;
import com.xinyuan.cms.common.ErrorCode;
import com.xinyuan.cms.common.PageResult;
import com.xinyuan.cms.common.Result;
import com.xinyuan.cms.dto.ImportResultVO;
import com.xinyuan.cms.dto.InvoiceDTO;
import com.xinyuan.cms.dto.LinkContractDTO;
import com.xinyuan.cms.entity.Invoice;
import com.xinyuan.cms.entity.InvoiceAttachment;
import com.xinyuan.cms.mapper.InvoiceMapper;
import com.xinyuan.cms.service.InvoiceImportService;
import com.xinyuan.cms.service.InvoiceService;
import com.xinyuan.cms.vo.ContractCandidateVO;
import com.xinyuan.cms.vo.InvoiceDetailVO;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.InputStreamResource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 发票管理 REST 接口（/api/invoices）。
 * <p>Controller 只做参数接收与结果转换，业务逻辑全部在 service 层。</p>
 */
@RestController
@RequestMapping("/api/invoices")
public class InvoiceApiController {

    private static final Logger log = LoggerFactory.getLogger(InvoiceApiController.class);

    /** 发票附件类型白名单：仅文档与图片（不含 Excel） */
    private static final Set<String> ALLOWED_ATTACHMENT_EXT =
            Set.of(".doc", ".docx", ".pdf", ".jpg", ".jpeg", ".png", ".gif", ".bmp", ".webp");

    private static final Map<String, String> CONTENT_TYPES = new LinkedHashMap<>();

    static {
        CONTENT_TYPES.put(".doc", "application/msword");
        CONTENT_TYPES.put(".docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document");
        CONTENT_TYPES.put(".pdf", "application/pdf");
        CONTENT_TYPES.put(".jpg", "image/jpeg");
        CONTENT_TYPES.put(".jpeg", "image/jpeg");
        CONTENT_TYPES.put(".png", "image/png");
        CONTENT_TYPES.put(".gif", "image/gif");
        CONTENT_TYPES.put(".bmp", "image/bmp");
        CONTENT_TYPES.put(".webp", "image/webp");
    }

    private final InvoiceService invoiceService;
    private final InvoiceImportService invoiceImportService;
    private final org.springframework.core.env.Environment environment;

    public InvoiceApiController(InvoiceService invoiceService,
                                InvoiceImportService invoiceImportService,
                                org.springframework.core.env.Environment environment) {
        this.invoiceService = invoiceService;
        this.invoiceImportService = invoiceImportService;
        this.environment = environment;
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
            @RequestParam(required = false) String contractStatus,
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
        query.setContractStatus(trimToNull(contractStatus));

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
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public Result<Invoice> create(@Valid @RequestBody InvoiceDTO dto) {
        return Result.ok(invoiceService.create(dto));
    }

    /**
     * 1.3.1 新增发票并同时上传首个附件（新增发票页选择文件时使用）。
     * 发票、商品明细、附件在同一事务中，任一失败整体回滚。
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<Invoice> createWithAttachment(@Valid @RequestPart("invoice") InvoiceDTO dto,
                                                @RequestPart("file") MultipartFile file) {
        String ext = validateAttachmentFile(file);
        String originalName = file.getOriginalFilename();
        String contentType = CONTENT_TYPES.getOrDefault(ext, file.getContentType());
        try (InputStream in = file.getInputStream()) {
            return Result.ok(invoiceService.createWithAttachment(
                    dto, originalName, contentType, in, file.getSize()));
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("新增发票并保存附件失败, filename={}", originalName, e);
            throw new BusinessException(ErrorCode.STORAGE_ERROR, "附件保存失败: " + e.getMessage());
        }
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
     * 1.7 发票侧添加一份合同关联；按模型 A 校验，不替换已有关系。
     */
    @PutMapping("/{id}/contract")
    public Result<Void> linkContract(@PathVariable Long id, @RequestBody LinkContractDTO dto) {
        invoiceService.linkContract(id, dto == null ? null : dto.getContractId());
        return Result.ok();
    }

    /**
     * 1.8 移除一条合同关联。
     */
    @DeleteMapping("/{id}/contract/{contractId}")
    public Result<Void> unlinkContract(@PathVariable Long id, @PathVariable Long contractId) {
        invoiceService.unlinkContract(id, contractId);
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

    /**
     * 1.10 上传/覆盖发票附件（每张发票至多一个附件，重复上传覆盖旧文件）。
     */
    @PostMapping("/{id}/attachment")
    public Result<InvoiceAttachment> uploadAttachment(@PathVariable Long id,
                                                      @RequestParam("file") MultipartFile file) {
        String ext = validateAttachmentFile(file);
        String originalName = file.getOriginalFilename();
        String contentType = CONTENT_TYPES.getOrDefault(ext, file.getContentType());
        try (InputStream in = file.getInputStream()) {
            InvoiceAttachment attachment = invoiceService.uploadAttachment(
                    id, originalName, contentType, in, file.getSize());
            return Result.ok(attachment);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("发票附件保存失败, invoiceId={}, filename={}", id, originalName, e);
            throw new BusinessException(ErrorCode.STORAGE_ERROR, "附件保存失败: " + e.getMessage());
        }
    }

    private String validateAttachmentFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请选择要上传的附件");
        }
        String originalName = file.getOriginalFilename();
        String ext = extensionOf(originalName);
        if (!ALLOWED_ATTACHMENT_EXT.contains(ext)) {
            log.warn("发票附件上传失败：类型不允许, filename={}", originalName);
            throw new BusinessException(ErrorCode.ATTACHMENT_TYPE_NOT_ALLOWED,
                    "附件类型不允许，仅支持 doc/docx/pdf 及常见图片格式");
        }
        long maxBytes = environment.getProperty("app.attachment.max-size-bytes", Long.class, 3145728L);
        if (file.getSize() > maxBytes) {
            log.warn("发票附件上传失败：大小超限, filename={}, size={}, maxBytes={}",
                    originalName, file.getSize(), maxBytes);
            throw new BusinessException(ErrorCode.ATTACHMENT_TOO_LARGE, "附件大小不能超过 3M");
        }
        return ext;
    }

    /**
     * 1.11 发票附件下载 / 预览。
     */
    @GetMapping("/{id}/attachment")
    public ResponseEntity<InputStreamResource> downloadAttachment(@PathVariable Long id,
                                                                  @RequestParam(required = false, defaultValue = "false") boolean download) {
        InvoiceAttachment attachment = invoiceService.getAttachment(id);
        InputStream in = invoiceService.loadAttachment(attachment);
        String filename = attachment.getOriginalName() == null ? "attachment" : attachment.getOriginalName();
        String encoded = URLEncoder.encode(filename, StandardCharsets.UTF_8).replace("+", "%20");
        String disposition = (download ? "attachment" : "inline") + "; filename*=UTF-8''" + encoded;
        MediaType mediaType;
        try {
            mediaType = attachment.getContentType() == null || attachment.getContentType().isBlank()
                    ? MediaType.APPLICATION_OCTET_STREAM
                    : MediaType.parseMediaType(attachment.getContentType());
        } catch (Exception e) {
            mediaType = MediaType.APPLICATION_OCTET_STREAM;
        }
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition)
                .body(new InputStreamResource(in));
    }

    /**
     * 1.12 删除发票附件。
     */
    @DeleteMapping("/{id}/attachment")
    public Result<Void> deleteAttachment(@PathVariable Long id) {
        invoiceService.deleteAttachment(id);
        return Result.ok();
    }

    private String extensionOf(String filename) {
        if (filename == null) {
            return "";
        }
        int dot = filename.lastIndexOf('.');
        if (dot < 0) {
            return "";
        }
        return filename.substring(dot).toLowerCase();
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
