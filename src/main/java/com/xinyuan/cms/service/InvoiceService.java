package com.xinyuan.cms.service;

import com.xinyuan.cms.common.BusinessException;
import com.xinyuan.cms.common.ErrorCode;
import com.xinyuan.cms.dto.ContractDTO;
import com.xinyuan.cms.dto.InvoiceDTO;
import com.xinyuan.cms.dto.InvoiceItemDTO;
import com.xinyuan.cms.entity.Contract;
import com.xinyuan.cms.entity.Invoice;
import com.xinyuan.cms.entity.InvoiceAttachment;
import com.xinyuan.cms.entity.InvoiceItem;
import com.xinyuan.cms.enums.ContractStatus;
import com.xinyuan.cms.enums.AssociationStatus;
import com.xinyuan.cms.mapper.ContractMapper;
import com.xinyuan.cms.mapper.InvoiceAttachmentMapper;
import com.xinyuan.cms.mapper.InvoiceItemMapper;
import com.xinyuan.cms.mapper.InvoiceMapper;
import com.xinyuan.cms.security.CurrentCompany;
import com.xinyuan.cms.storage.FileStorageService;
import com.xinyuan.cms.storage.StorageRouter;
import com.xinyuan.cms.vo.ContractCandidateVO;
import com.xinyuan.cms.vo.ContractDetailVO;
import com.xinyuan.cms.vo.InvoiceDetailVO;
import com.xinyuan.cms.vo.InvoiceCandidateVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 发票业务服务：增删改查、导入、关联合同。
 */
@Service
public class InvoiceService {

    private static final Logger log = LoggerFactory.getLogger(InvoiceService.class);

    private final InvoiceMapper invoiceMapper;
    private final InvoiceItemMapper invoiceItemMapper;
    private final ContractService contractService;
    private final ContractInvoiceRelationService relationService;
    private final InvoiceAttachmentMapper invoiceAttachmentMapper;
    private final StorageRouter storageRouter;
    private final FileCleanupService fileCleanupService;

    public InvoiceService(InvoiceMapper invoiceMapper,
                          InvoiceItemMapper invoiceItemMapper,
                          ContractService contractService,
                          ContractInvoiceRelationService relationService,
                          InvoiceAttachmentMapper invoiceAttachmentMapper,
                          StorageRouter storageRouter,
                          FileCleanupService fileCleanupService) {
        this.invoiceMapper = invoiceMapper;
        this.invoiceItemMapper = invoiceItemMapper;
        this.contractService = contractService;
        this.relationService = relationService;
        this.invoiceAttachmentMapper = invoiceAttachmentMapper;
        this.storageRouter = storageRouter;
        this.fileCleanupService = fileCleanupService;
    }

    /**
     * 多条件分页查询（条件 AND 叠加）。
     */
    public com.xinyuan.cms.common.PageResult<Invoice> page(InvoiceMapper.InvoiceQuery query, int page, int size) {
        if (page < 1) {
            page = 1;
        }
        if (size < 1) {
            size = 20;
        }
        // 数据隔离：强制限定当前公司
        query.setCompanyId(CurrentCompany.requireCompanyId());
        long total = invoiceMapper.count(query);
        int offset = (page - 1) * size;
        List<Invoice> list = invoiceMapper.selectPage(query, offset, size);
        for (Invoice invoice : list) {
            if (invoice.getAssociationStatus() == null) {
                invoice.setAssociationStatus(AssociationStatus.UNLINKED);
            }
            if (invoice.getLinkedCount() == null) {
                invoice.setLinkedCount(0);
            }
            if (invoice.getLinkedTotal() == null) {
                invoice.setLinkedTotal(BigDecimal.ZERO);
            }
        }
        return com.xinyuan.cms.common.PageResult.of(list, total, page, size);
    }

    /**
     * 当前公司发票总数（工作台统计）。
     */
    public long countByCurrentCompany() {
        InvoiceMapper.InvoiceQuery q = new InvoiceMapper.InvoiceQuery();
        q.setCompanyId(CurrentCompany.requireCompanyId());
        return invoiceMapper.count(q);
    }

    /**
     * 当前公司已关联合同的发票数（工作台统计）。
     */
    public long countLinkedByCurrentCompany() {
        return invoiceMapper.countLinkedByCompanyId(CurrentCompany.requireCompanyId());
    }

    public Invoice getById(Long id) {
        Invoice invoice = invoiceMapper.selectById(id);
        if (invoice == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "发票不存在");
        }
        // 数据隔离：非当前公司数据视为不存在
        Long companyId = CurrentCompany.requireCompanyId();
        if (!companyId.equals(invoice.getCompanyId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "发票不存在");
        }
        return invoice;
    }

    public InvoiceDetailVO getDetail(Long id) {
        Invoice invoice = getById(id);
        InvoiceDetailVO vo = new InvoiceDetailVO();
        vo.setId(invoice.getId());
        vo.setInvoiceNo(invoice.getInvoiceNo());
        vo.setInvoiceCode(invoice.getInvoiceCode());
        vo.setInvoiceNumber(invoice.getInvoiceNumber());
        vo.setSellerTaxNo(invoice.getSellerTaxNo());
        vo.setSellerName(invoice.getSellerName());
        vo.setBuyerTaxNo(invoice.getBuyerTaxNo());
        vo.setBuyerName(invoice.getBuyerName());
        vo.setInvoiceDate(invoice.getInvoiceDate());
        vo.setAmount(invoice.getAmount());
        vo.setTaxAmount(invoice.getTaxAmount());
        vo.setTotalAmount(invoice.getTotalAmount());
        vo.setInvoiceSource(invoice.getInvoiceSource());
        vo.setInvoiceType(invoice.getInvoiceType());
        vo.setInvoiceStatus(invoice.getInvoiceStatus());
        vo.setIsPositive(invoice.getIsPositive());
        vo.setRiskLevel(invoice.getRiskLevel());
        vo.setIssuer(invoice.getIssuer());
        vo.setRemark(invoice.getRemark());
        vo.setCreateTime(invoice.getCreateTime());
        vo.setUpdateTime(invoice.getUpdateTime());
        vo.setItems(invoiceItemMapper.selectByInvoiceId(id));
        vo.setAttachment(invoiceAttachmentMapper.selectByInvoiceId(id));
        List<Contract> contracts = relationService.listContractsByInvoice(id);
        List<InvoiceDetailVO.ContractBrief> briefs = new ArrayList<>();
        BigDecimal linkedTotal = BigDecimal.ZERO;
        for (Contract contract : contracts) {
            InvoiceDetailVO.ContractBrief brief = new InvoiceDetailVO.ContractBrief();
            brief.setId(contract.getId());
            brief.setPartyA(contract.getPartyA());
            brief.setPartyB(contract.getPartyB());
            brief.setTotalAmount(contract.getTotalAmount());
            brief.setContractDate(contract.getContractDate());
            brief.setStatus(contract.getStatus());
            briefs.add(brief);
            if (contract.getTotalAmount() != null) {
                linkedTotal = linkedTotal.add(contract.getTotalAmount());
            }
        }
        vo.setContracts(briefs);
        vo.setLinkedContractCount(contracts.size());
        vo.setLinkedContractTotal(linkedTotal);
        vo.setAssociationStatus(relationService.invoiceStatus(id));
        return vo;
    }

    public List<InvoiceItem> getItems(Long invoiceId) {
        return invoiceItemMapper.selectByInvoiceId(invoiceId);
    }

    /**
     * 手动新增发票（数电发票号码唯一校验）。
     */
    @Transactional
    public Invoice create(InvoiceDTO dto) {
        String invoiceNo = dto.getInvoiceNo() == null ? null : dto.getInvoiceNo().trim();
        if (invoiceNo == null || invoiceNo.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "数电发票号码不能为空");
        }
        Long companyId = CurrentCompany.requireCompanyId();
        if (invoiceMapper.countByInvoiceNo(companyId, invoiceNo) > 0) {
            log.warn("新增发票失败：数电发票号码已存在, invoiceNo={}", invoiceNo);
            throw new BusinessException(ErrorCode.INVOICE_NO_DUPLICATE, "数电发票号码已存在: " + invoiceNo);
        }
        Invoice invoice = new Invoice();
        applyDto(invoice, dto);
        invoice.setInvoiceNo(invoiceNo);
        invoice.setCompanyId(companyId);
        invoiceMapper.insert(invoice);
        saveItems(invoice.getId(), invoiceNo, dto.getItems());
        log.info("新增发票成功, invoiceId={}, invoiceNo={}", invoice.getId(), invoiceNo);
        return invoice;
    }

    /**
     * 新增发票并同时保存首个附件。发票、明细、附件同一事务，附件失败则整体回滚。
     */
    @Transactional
    public Invoice createWithAttachment(InvoiceDTO dto, String originalName, String contentType,
                                        InputStream inputStream, long size) {
        Invoice invoice = create(dto);
        uploadAttachment(invoice.getId(), originalName, contentType, inputStream, size);
        return invoice;
    }

    /**
     * 编辑发票：数电发票号码不可修改，其余字段可改；商品明细整体替换。
     */
    @Transactional
    public Invoice update(Long id, InvoiceDTO dto) {
        Invoice existing = getById(id);
        String newNo = dto.getInvoiceNo() == null ? null : dto.getInvoiceNo().trim();
        if (newNo != null && !newNo.isEmpty() && !newNo.equals(existing.getInvoiceNo())) {
            log.warn("编辑发票失败：数电发票号码不可修改, invoiceId={}", id);
            throw new BusinessException(ErrorCode.INVOICE_NO_IMMUTABLE, "数电发票号码不可修改");
        }
        if (dto.getTotalAmount() == null || dto.getTotalAmount().signum() == 0) {
            relationService.lockForAssociationChange();
            if (relationService.hasContracts(id)) {
                throw new BusinessException(ErrorCode.ASSOCIATION_AMOUNT_INVALID,
                        "发票已关联合同，价税合计不能为空或0；请先解除全部关联");
            }
        }
        applyDto(existing, dto);
        invoiceMapper.update(existing);
        // 商品明细整体替换
        invoiceItemMapper.deleteByInvoiceId(id);
        saveItems(id, existing.getInvoiceNo(), dto.getItems());
        log.info("编辑发票成功, invoiceId={}, invoiceNo={}", id, existing.getInvoiceNo());
        return existing;
    }

    /**
     * 删除发票：解除其与合同的关联（若存在），删除商品明细与附件（记录 + 文件）。
     */
    @Transactional
    public void delete(Long id) {
        Invoice invoice = getById(id);
        relationService.removeAllByInvoice(id);
        InvoiceAttachment attachment = invoiceAttachmentMapper.selectByInvoiceId(id);
        if (attachment != null) {
            fileCleanupService.scheduleDelete(attachment.getStorageType(), attachment.getStorageKey());
            invoiceAttachmentMapper.deleteByInvoiceId(id);
        }
        invoiceItemMapper.deleteByInvoiceId(id);
        invoiceMapper.deleteById(id);
        log.info("删除发票成功, invoiceId={}, invoiceNo={}", id, invoice.getInvoiceNo());
    }

    /**
     * 上传/覆盖发票附件：每张发票至多一个附件，重复上传覆盖旧文件。
     */
    @Transactional
    public InvoiceAttachment uploadAttachment(Long invoiceId, String originalName,
                                              String contentType, InputStream inputStream, long size) {
        // getById 内含数据隔离校验：非本人发票视为不存在
        getById(invoiceId);
        FileStorageService storage = storageRouter.active();
        String key = buildAttachmentKey(invoiceId, originalName);

        InvoiceAttachment existing = invoiceAttachmentMapper.selectByInvoiceId(invoiceId);
        if (existing != null) {
            // 先写入新文件并登记回滚补偿，数据库更新成功后再调度旧文件清理
            String oldStorageType = existing.getStorageType();
            String oldStorageKey = existing.getStorageKey();
            storage.store(inputStream, key, contentType, size);
            fileCleanupService.cleanupNewFileOnRollback(storage.type(), key);
            existing.setOriginalName(originalName);
            existing.setStorageType(storage.type());
            existing.setStorageKey(key);
            existing.setFileSize(size);
            existing.setContentType(contentType);
            invoiceAttachmentMapper.update(existing);
            fileCleanupService.scheduleDelete(oldStorageType, oldStorageKey);
            log.info("覆盖上传发票附件成功, invoiceId={}, originalName={}, size={}",
                    invoiceId, originalName, size);
            return invoiceAttachmentMapper.selectByInvoiceId(invoiceId);
        }
        storage.store(inputStream, key, contentType, size);
        fileCleanupService.cleanupNewFileOnRollback(storage.type(), key);
        InvoiceAttachment attachment = new InvoiceAttachment();
        attachment.setInvoiceId(invoiceId);
        attachment.setOriginalName(originalName);
        attachment.setStorageType(storage.type());
        attachment.setStorageKey(key);
        attachment.setFileSize(size);
        attachment.setContentType(contentType);
        invoiceAttachmentMapper.insert(attachment);
        log.info("上传发票附件成功, invoiceId={}, originalName={}, size={}",
                invoiceId, originalName, size);
        return attachment;
    }

    public InvoiceAttachment getAttachment(Long invoiceId) {
        // 数据隔离：附件所属发票必须属于当前用户
        getById(invoiceId);
        InvoiceAttachment attachment = invoiceAttachmentMapper.selectByInvoiceId(invoiceId);
        if (attachment == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "附件不存在");
        }
        return attachment;
    }

    public InputStream loadAttachment(InvoiceAttachment attachment) {
        return storageRouter.forType(attachment.getStorageType()).load(attachment.getStorageKey());
    }

    @Transactional
    public void deleteAttachment(Long invoiceId) {
        // 数据隔离：附件所属发票必须属于当前用户
        getById(invoiceId);
        InvoiceAttachment attachment = invoiceAttachmentMapper.selectByInvoiceId(invoiceId);
        if (attachment == null) {
            return;
        }
        fileCleanupService.scheduleDelete(attachment.getStorageType(), attachment.getStorageKey());
        invoiceAttachmentMapper.deleteByInvoiceId(invoiceId);
        log.info("删除发票附件成功, invoiceId={}", invoiceId);
    }

    private String buildAttachmentKey(Long invoiceId, String originalName) {
        String ext = "";
        if (originalName != null) {
            int dot = originalName.lastIndexOf('.');
            if (dot >= 0) {
                ext = originalName.substring(dot).toLowerCase();
            }
        }
        return "invoice/" + invoiceId + "/" + System.currentTimeMillis() + ext;
    }

    /**
     * 发票侧添加一份合同关联（模型 A 校验由关联服务统一完成）。
     */
    @Transactional
    public void linkContract(Long invoiceId, Long contractId) {
        relationService.link(contractId, invoiceId);
    }

    /**
     * 发票侧移除一条合同关联。
     */
    @Transactional
    public void unlinkContract(Long invoiceId, Long contractId) {
        relationService.unlink(contractId, invoiceId);
    }

    /**
     * 发票编辑页候选合同：按金额、甲方、乙方、合同日期筛选，并标注已关联/是否符合模型 A。
     */
    public com.xinyuan.cms.common.PageResult<ContractCandidateVO> contractCandidates(
            BigDecimal totalAmountMin, BigDecimal totalAmountMax, String partyB, String partyA,
            LocalDate dateStart, LocalDate dateEnd, Long currentInvoiceId, int page, int size) {
        if (currentInvoiceId == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "缺少当前发票");
        }
        Invoice currentInvoice = getById(currentInvoiceId);
        ContractMapper.ContractQuery q = new ContractMapper.ContractQuery();
        q.setTotalAmountMin(totalAmountMin);
        q.setTotalAmountMax(totalAmountMax);
        q.setPartyB(partyB);
        q.setPartyA(partyA);
        q.setContractDateStart(dateStart);
        q.setContractDateEnd(dateEnd);
        // 候选列表仅显示当前公司的合同（contractService.page 内部会强制设置 companyId）
        com.xinyuan.cms.common.PageResult<Contract> contracts = contractService.page(q, page, size);
        Set<Long> currentLinked = new HashSet<>(
                relationService.findContractIdsByInvoice(currentInvoiceId));
        List<ContractCandidateVO> list = new ArrayList<>();
        for (Contract c : contracts.getList()) {
            boolean alreadyLinked = currentLinked.contains(c.getId());
            String reason = alreadyLinked
                    ? "已关联当前发票"
                    : relationService.linkUnavailableReason(c, currentInvoice);
            list.add(ContractCandidateVO.from(c, alreadyLinked, reason == null, reason));
        }
        return com.xinyuan.cms.common.PageResult.of(list, contracts.getTotal(), contracts.getPage(), contracts.getSize());
    }

    /**
     * 合同编辑页候选发票：按金额、购买方、销方筛选，并标注已关联/是否符合模型 A。
     */
    public com.xinyuan.cms.common.PageResult<InvoiceCandidateVO> invoiceCandidates(
            BigDecimal totalAmountMin, BigDecimal totalAmountMax, String buyerName, String sellerName,
            Long currentContractId, int page, int size) {
        if (currentContractId == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "缺少当前合同");
        }
        Contract currentContract = contractService.getById(currentContractId);
        InvoiceMapper.InvoiceQuery q = new InvoiceMapper.InvoiceQuery();
        q.setTotalAmountMin(totalAmountMin);
        q.setTotalAmountMax(totalAmountMax);
        q.setBuyerName(buyerName);
        q.setSellerName(sellerName);
        com.xinyuan.cms.common.PageResult<Invoice> invoices = page(q, page, size);
        Set<Long> currentLinked = new HashSet<>(
                relationService.findInvoiceIdsByContract(currentContractId));
        List<InvoiceCandidateVO> list = new ArrayList<>();
        for (Invoice invoice : invoices.getList()) {
            boolean alreadyLinked = currentLinked.contains(invoice.getId());
            String reason = alreadyLinked
                    ? "已关联当前合同"
                    : relationService.linkUnavailableReason(currentContract, invoice);
            list.add(InvoiceCandidateVO.from(invoice, alreadyLinked, reason == null, reason));
        }
        return com.xinyuan.cms.common.PageResult.of(list, invoices.getTotal(), invoices.getPage(), invoices.getSize());
    }

    /**
     * 保存商品明细（批量）。
     */
    public void saveItems(Long invoiceId, String invoiceNo, List<InvoiceItemDTO> items) {
        if (items == null || items.isEmpty()) {
            return;
        }
        List<InvoiceItem> entities = new ArrayList<>();
        for (InvoiceItemDTO d : items) {
            InvoiceItem it = new InvoiceItem();
            it.setInvoiceId(invoiceId);
            it.setInvoiceNo(invoiceNo);
            it.setTaxCategoryCode(d.getTaxCategoryCode());
            it.setSpecialBusinessType(d.getSpecialBusinessType());
            it.setGoodsName(d.getGoodsName());
            it.setSpecModel(d.getSpecModel());
            it.setUnit(d.getUnit());
            it.setQuantity(d.getQuantity());
            it.setUnitPrice(d.getUnitPrice());
            it.setAmount(d.getAmount());
            it.setTaxRate(d.getTaxRate());
            it.setTaxAmount(d.getTaxAmount());
            entities.add(it);
        }
        invoiceItemMapper.batchInsert(entities);
    }

    private void applyDto(Invoice invoice, InvoiceDTO dto) {
        invoice.setInvoiceCode(dto.getInvoiceCode());
        invoice.setInvoiceNumber(dto.getInvoiceNumber());
        invoice.setSellerTaxNo(dto.getSellerTaxNo());
        invoice.setSellerName(dto.getSellerName());
        invoice.setBuyerTaxNo(dto.getBuyerTaxNo());
        invoice.setBuyerName(dto.getBuyerName());
        invoice.setInvoiceDate(dto.getInvoiceDate());
        invoice.setAmount(dto.getAmount());
        invoice.setTaxAmount(dto.getTaxAmount());
        invoice.setTotalAmount(dto.getTotalAmount());
        invoice.setInvoiceSource(dto.getInvoiceSource());
        invoice.setInvoiceType(dto.getInvoiceType());
        invoice.setInvoiceStatus(dto.getInvoiceStatus());
        invoice.setIsPositive(dto.getIsPositive() == null ? null : (dto.getIsPositive() ? 1 : 0));
        invoice.setRiskLevel(dto.getRiskLevel());
        invoice.setIssuer(dto.getIssuer());
        invoice.setRemark(dto.getRemark());
    }
}
