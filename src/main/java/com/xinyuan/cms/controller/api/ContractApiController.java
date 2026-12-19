package com.xinyuan.cms.controller.api;

import com.xinyuan.cms.common.BusinessException;
import com.xinyuan.cms.common.ErrorCode;
import com.xinyuan.cms.common.PageResult;
import com.xinyuan.cms.common.Result;
import com.xinyuan.cms.dto.ContractDTO;
import com.xinyuan.cms.dto.ContractParseVO;
import com.xinyuan.cms.entity.Contract;
import com.xinyuan.cms.entity.ContractAttachment;
import com.xinyuan.cms.enums.ContractStatus;
import com.xinyuan.cms.mapper.ContractMapper;
import com.xinyuan.cms.service.ContractParseService;
import com.xinyuan.cms.service.ContractService;
import com.xinyuan.cms.vo.ContractDetailVO;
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
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 合同管理 REST 接口（/api/contracts）。
 * <p>Controller 只做参数接收与结果转换，业务逻辑全部在 service 层。</p>
 */
@RestController
@RequestMapping("/api/contracts")
public class ContractApiController {

    private static final Logger log = LoggerFactory.getLogger(ContractApiController.class);

    /** 附件类型白名单：仅文档与图片，不含 xls/xlsx */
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

    private final ContractService contractService;
    private final ContractParseService contractParseService;
    private final org.springframework.core.env.Environment environment;

    public ContractApiController(ContractService contractService,
                                 ContractParseService contractParseService,
                                 org.springframework.core.env.Environment environment) {
        this.contractService = contractService;
        this.contractParseService = contractParseService;
        this.environment = environment;
    }

    /**
     * 2.1 合同列表（条件 AND 叠加）。
     */
    @GetMapping
    public Result<PageResult<Contract>> list(
            @RequestParam(required = false) String partyA,
            @RequestParam(required = false) String partyB,
            @RequestParam(required = false) BigDecimal totalAmountMin,
            @RequestParam(required = false) BigDecimal totalAmountMax,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate contractDateStart,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate contractDateEnd,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {

        ContractMapper.ContractQuery query = new ContractMapper.ContractQuery();
        query.setPartyA(trimToNull(partyA));
        query.setPartyB(trimToNull(partyB));
        query.setTotalAmountMin(totalAmountMin);
        query.setTotalAmountMax(totalAmountMax);
        query.setContractDateStart(contractDateStart);
        query.setContractDateEnd(contractDateEnd);
        query.setStatus(trimToNull(status));

        return Result.ok(contractService.page(query, page, size));
    }

    /**
     * 2.2 合同详情。
     */
    @GetMapping("/{id}")
    public Result<ContractDetailVO> detail(@PathVariable Long id) {
        return Result.ok(contractService.getDetail(id));
    }

    /**
     * 2.3 新增合同。
     */
    @PostMapping
    public Result<Contract> create(@Valid @RequestBody ContractDTO dto) {
        return Result.ok(contractService.create(dto));
    }

    /**
     * 2.4 编辑合同（允许任意状态切换/回退）。
     */
    @PutMapping("/{id}")
    public Result<Contract> update(@PathVariable Long id, @Valid @RequestBody ContractDTO dto) {
        return Result.ok(contractService.update(id, dto));
    }

    /**
     * 2.5 删除合同：若已关联发票则自动解绑，同时删除附件。
     */
    @DeleteMapping("/{id}")
    public Result<Map<String, Object>> delete(@PathVariable Long id) {
        String unlinkedInvoiceNo = contractService.delete(id);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("unlinkedInvoiceNo", unlinkedInvoiceNo);
        return Result.ok(data);
    }

    /**
     * 2.6 解析合同文件（只返回，不落库）。
     */
    @PostMapping("/parse")
    public Result<ContractParseVO> parse(@RequestParam("file") MultipartFile file) {
        return Result.ok(contractParseService.parse(file));
    }

    /**
     * 2.7 附件上传（按状态，同状态覆盖）。
     */
    @PostMapping("/{id}/attachments/{status}")
    public Result<ContractAttachment> uploadAttachment(@PathVariable Long id,
                                                       @PathVariable String status,
                                                       @RequestParam("file") MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请选择要上传的附件");
        }
        String originalName = file.getOriginalFilename();
        String ext = extensionOf(originalName);
        if (!ALLOWED_ATTACHMENT_EXT.contains(ext)) {
            log.warn("附件上传失败：类型不允许, contractId={}, status={}, filename={}", id, status, originalName);
            throw new BusinessException(ErrorCode.ATTACHMENT_TYPE_NOT_ALLOWED,
                    "附件类型不允许，仅支持 doc/docx/pdf 及常见图片格式");
        }
        long maxBytes = environment.getProperty("app.attachment.max-size-bytes", Long.class, 3145728L);
        if (file.getSize() > maxBytes) {
            log.warn("附件上传失败：大小超限, contractId={}, status={}, size={}, maxBytes={}",
                    id, status, file.getSize(), maxBytes);
            throw new BusinessException(ErrorCode.ATTACHMENT_TOO_LARGE, "附件大小不能超过 3M");
        }
        String contentType = CONTENT_TYPES.getOrDefault(ext, file.getContentType());
        try (InputStream in = file.getInputStream()) {
            ContractAttachment attachment = contractService.uploadAttachment(
                    id, status, originalName, contentType, in, file.getSize());
            return Result.ok(attachment);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("附件保存失败, contractId={}, status={}, filename={}", id, status, originalName, e);
            throw new BusinessException(ErrorCode.STORAGE_ERROR, "附件保存失败: " + e.getMessage());
        }
    }

    /**
     * 2.8 附件下载 / 预览。
     */
    @GetMapping("/{id}/attachments/{status}")
    public ResponseEntity<InputStreamResource> downloadAttachment(@PathVariable Long id,
                                                                  @PathVariable String status,
                                                                  @RequestParam(required = false, defaultValue = "false") boolean download) {
        ContractAttachment attachment = contractService.getAttachment(id, status);
        InputStream in = contractService.loadAttachment(attachment);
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
     * 2.9 附件删除。
     */
    @DeleteMapping("/{id}/attachments/{status}")
    public Result<Void> deleteAttachment(@PathVariable Long id, @PathVariable String status) {
        contractService.deleteAttachment(id, status);
        return Result.ok();
    }

    /**
     * 2.10 合同状态枚举。
     */
    @GetMapping("/statuses")
    public Result<List<Map<String, String>>> statuses() {
        List<Map<String, String>> list = new ArrayList<>();
        for (ContractStatus s : ContractStatus.values()) {
            Map<String, String> item = new LinkedHashMap<>();
            item.put("value", s.name());
            item.put("label", s.getLabel());
            list.add(item);
        }
        return Result.ok(list);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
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
}
