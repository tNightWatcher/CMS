package com.xinyuan.cms.service;

import com.xinyuan.cms.common.BusinessException;
import com.xinyuan.cms.common.ErrorCode;
import com.xinyuan.cms.dto.ContractDTO;
import com.xinyuan.cms.entity.Contract;
import com.xinyuan.cms.entity.ContractAttachment;
import com.xinyuan.cms.entity.Invoice;
import com.xinyuan.cms.enums.ContractStatus;
import com.xinyuan.cms.mapper.ContractAttachmentMapper;
import com.xinyuan.cms.mapper.ContractMapper;
import com.xinyuan.cms.mapper.InvoiceMapper;
import com.xinyuan.cms.security.CurrentCompany;
import com.xinyuan.cms.storage.FileStorageService;
import com.xinyuan.cms.storage.StorageRouter;
import com.xinyuan.cms.vo.ContractDetailVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.util.List;

/**
 * 合同业务服务：增删改查、附件管理、删除自动解绑。
 */
@Service
public class ContractService {

    private static final Logger log = LoggerFactory.getLogger(ContractService.class);

    private final ContractMapper contractMapper;
    private final ContractAttachmentMapper attachmentMapper;
    private final InvoiceMapper invoiceMapper;
    private final StorageRouter storageRouter;
    private final FileCleanupService fileCleanupService;

    public ContractService(ContractMapper contractMapper,
                           ContractAttachmentMapper attachmentMapper,
                           InvoiceMapper invoiceMapper,
                           StorageRouter storageRouter,
                           FileCleanupService fileCleanupService) {
        this.contractMapper = contractMapper;
        this.attachmentMapper = attachmentMapper;
        this.invoiceMapper = invoiceMapper;
        this.storageRouter = storageRouter;
        this.fileCleanupService = fileCleanupService;
    }

    public com.xinyuan.cms.common.PageResult<Contract> page(ContractMapper.ContractQuery query, int page, int size) {
        if (page < 1) {
            page = 1;
        }
        if (size < 1) {
            size = 20;
        }
        // 数据隔离：强制限定当前公司
        query.setCompanyId(CurrentCompany.requireCompanyId());
        long total = contractMapper.count(query);
        int offset = (page - 1) * size;
        List<Contract> list = contractMapper.selectPage(query, offset, size);
        return com.xinyuan.cms.common.PageResult.of(list, total, page, size);
    }

    /**
     * 当前公司合同总数（工作台统计）。
     */
    public long countByCurrentCompany() {
        ContractMapper.ContractQuery q = new ContractMapper.ContractQuery();
        q.setCompanyId(CurrentCompany.requireCompanyId());
        return contractMapper.count(q);
    }

    public Contract getById(Long id) {
        Contract contract = contractMapper.selectById(id);
        if (contract == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "合同不存在");
        }
        // 数据隔离：非当前公司数据视为不存在
        Long companyId = CurrentCompany.requireCompanyId();
        if (!companyId.equals(contract.getCompanyId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "合同不存在");
        }
        return contract;
    }

    public ContractDetailVO getDetail(Long id) {
        Contract contract = getById(id);
        ContractAttachment attachment = attachmentMapper.selectByContractId(id);
        ContractDetailVO vo = ContractDetailVO.from(contract, attachment);
        if (contract.getInvoiceId() != null) {
            Invoice invoice = invoiceMapper.selectById(contract.getInvoiceId());
            if (invoice != null) {
                ContractDetailVO.InvoiceBrief brief = new ContractDetailVO.InvoiceBrief();
                brief.setId(invoice.getId());
                brief.setInvoiceNo(invoice.getInvoiceNo());
                brief.setBuyerName(invoice.getBuyerName());
                brief.setSellerName(invoice.getSellerName());
                brief.setTotalAmount(invoice.getTotalAmount());
                brief.setInvoiceDate(invoice.getInvoiceDate());
                vo.setInvoice(brief);
            }
        }
        return vo;
    }

    /**
     * 合同侧选择发票关联（1:1）。已有旧发票时先解绑旧发票；若目标发票已关联其他合同则拒绝。
     */
    @Transactional
    public void linkInvoice(Long contractId, Long invoiceId) {
        Contract contract = getById(contractId);
        if (invoiceId == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请选择要关联的发票");
        }
        Invoice invoice = invoiceMapper.selectById(invoiceId);
        Long companyId = CurrentCompany.requireCompanyId();
        if (invoice == null || !companyId.equals(invoice.getCompanyId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "发票不存在");
        }
        if (invoice.getContractId() != null && !invoice.getContractId().equals(contractId)) {
            throw new BusinessException(ErrorCode.INVOICE_ALREADY_LINKED);
        }
        Long oldInvoiceId = contract.getInvoiceId();
        if (oldInvoiceId != null && !oldInvoiceId.equals(invoiceId)) {
            invoiceMapper.unbindContract(oldInvoiceId);
        }
        invoiceMapper.bindContract(invoiceId, contractId);
        contractMapper.bindInvoice(contractId, invoiceId);
        log.info("合同关联发票成功, contractId={}, invoiceId={}", contractId, invoiceId);
    }

    /**
     * 合同侧取消关联发票。
     */
    @Transactional
    public void unlinkInvoice(Long contractId) {
        Contract contract = getById(contractId);
        Long invoiceId = contract.getInvoiceId();
        if (invoiceId == null) {
            return;
        }
        invoiceMapper.unbindContract(invoiceId);
        contractMapper.unbindInvoice(contractId);
        log.info("合同取消关联发票成功, contractId={}, invoiceId={}", contractId, invoiceId);
    }

    @Transactional
    public Contract create(ContractDTO dto) {
        validate(dto, true);
        Contract contract = new Contract();
        contract.setPartyA(dto.getPartyA().trim());
        contract.setPartyB(dto.getPartyB().trim());
        contract.setTotalAmount(dto.getTotalAmount());
        contract.setContractDate(dto.getContractDate());
        contract.setStatus(normalizeStatus(dto.getStatus(), ContractStatus.INITIAL.name()));
        contract.setCompanyId(CurrentCompany.requireCompanyId());
        contractMapper.insert(contract);
        log.info("新增合同成功, contractId={}, partyA={}, partyB={}, totalAmount={}",
                contract.getId(), contract.getPartyA(), contract.getPartyB(), contract.getTotalAmount());
        return contract;
    }

    /**
     * 新增合同并同时保存首个附件。合同创建与附件入库同一事务，附件失败则整体回滚。
     */
    @Transactional
    public Contract createWithAttachment(ContractDTO dto, String originalName, String contentType,
                                         InputStream inputStream, long size) {
        Contract contract = create(dto);
        uploadAttachment(contract.getId(), originalName, contentType, inputStream, size);
        return contract;
    }

    @Transactional
    public Contract update(Long id, ContractDTO dto) {
        Contract existing = getById(id);
        validate(dto, false);
        existing.setPartyA(dto.getPartyA() == null ? existing.getPartyA() : dto.getPartyA().trim());
        existing.setPartyB(dto.getPartyB() == null ? existing.getPartyB() : dto.getPartyB().trim());
        if (dto.getTotalAmount() != null) {
            existing.setTotalAmount(dto.getTotalAmount());
        }
        if (dto.getContractDate() != null) {
            existing.setContractDate(dto.getContractDate());
        }
        if (dto.getStatus() != null && !dto.getStatus().isBlank()) {
            existing.setStatus(normalizeStatus(dto.getStatus(), existing.getStatus()));
        }
        contractMapper.update(existing);
        log.info("编辑合同成功, contractId={}, status={}", id, existing.getStatus());
        return existing;
    }

    /**
     * 删除合同：若已关联发票则自动解绑；同时删除该合同的所有附件（记录 + 文件）。
     *
     * @return 被解绑的发票号（无关联时为 null）
     */
    @Transactional
    public String delete(Long id) {
        Contract contract = getById(id);
        String unlinkedInvoiceNo = null;
        if (contract.getInvoiceId() != null) {
            Invoice invoice = invoiceMapper.selectById(contract.getInvoiceId());
            if (invoice != null) {
                unlinkedInvoiceNo = invoice.getInvoiceNo();
                invoiceMapper.unbindContract(invoice.getId());
            }
            contractMapper.unbindInvoice(id);
        }
        // 删除附件记录与文件
        List<ContractAttachment> attachments = attachmentMapper.selectAllByContractId(id);
        for (ContractAttachment a : attachments) {
            fileCleanupService.scheduleDelete(a.getStorageType(), a.getStorageKey());
        }
        attachmentMapper.deleteByContractId(id);
        contractMapper.deleteById(id);
        log.info("删除合同成功, contractId={}, unlinkedInvoiceNo={}", id, unlinkedInvoiceNo);
        return unlinkedInvoiceNo;
    }

    /**
     * 上传/覆盖合同附件（每份合同至多一个附件）。
     */
    @Transactional
    public ContractAttachment uploadAttachment(Long contractId, String originalName,
                                               String contentType, InputStream inputStream, long size) {
        // getById 内含数据隔离校验：非本人合同视为不存在
        Contract contract = getById(contractId);
        String attachmentStatus = normalizeStatus(contract.getStatus(), ContractStatus.INITIAL.name());
        FileStorageService storage = storageRouter.active();
        String key = buildKey(contractId, attachmentStatus, originalName);

        List<ContractAttachment> existingAttachments = attachmentMapper.selectAllByContractId(contractId);
        if (!existingAttachments.isEmpty()) {
            ContractAttachment existing = existingAttachments.get(0);
            // 兼容历史“按状态多附件”数据：保留首条并清理其余记录和文件
            for (int i = 1; i < existingAttachments.size(); i++) {
                ContractAttachment redundant = existingAttachments.get(i);
                fileCleanupService.scheduleDelete(redundant.getStorageType(), redundant.getStorageKey());
                attachmentMapper.deleteById(redundant.getId());
            }
            // 先写入新文件并登记回滚补偿，数据库更新成功后再调度旧文件清理
            String oldStorageType = existing.getStorageType();
            String oldStorageKey = existing.getStorageKey();
            storage.store(inputStream, key, contentType, size);
            fileCleanupService.cleanupNewFileOnRollback(storage.type(), key);
            existing.setContractStatus(attachmentStatus);
            existing.setOriginalName(originalName);
            existing.setStorageType(storage.type());
            existing.setStorageKey(key);
            existing.setFileSize(size);
            existing.setContentType(contentType);
            attachmentMapper.update(existing);
            fileCleanupService.scheduleDelete(oldStorageType, oldStorageKey);
            log.info("覆盖上传合同附件成功, contractId={}, status={}, originalName={}, size={}",
                    contractId, attachmentStatus, originalName, size);
            return attachmentMapper.selectByContractId(contractId);
        } else {
            storage.store(inputStream, key, contentType, size);
            fileCleanupService.cleanupNewFileOnRollback(storage.type(), key);
            ContractAttachment attachment = new ContractAttachment();
            attachment.setContractId(contractId);
            attachment.setContractStatus(attachmentStatus);
            attachment.setOriginalName(originalName);
            attachment.setStorageType(storage.type());
            attachment.setStorageKey(key);
            attachment.setFileSize(size);
            attachment.setContentType(contentType);
            attachmentMapper.insert(attachment);
            log.info("上传合同附件成功, contractId={}, status={}, originalName={}, size={}",
                    contractId, attachmentStatus, originalName, size);
            return attachment;
        }
    }

    public ContractAttachment getAttachment(Long contractId) {
        // 数据隔离：附件所属合同必须属于当前用户
        getById(contractId);
        ContractAttachment attachment = attachmentMapper.selectByContractId(contractId);
        if (attachment == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "附件不存在");
        }
        return attachment;
    }

    public InputStream loadAttachment(ContractAttachment attachment) {
        return storageRouter.forType(attachment.getStorageType()).load(attachment.getStorageKey());
    }

    @Transactional
    public void deleteAttachment(Long contractId) {
        // 数据隔离：附件所属合同必须属于当前用户
        getById(contractId);
        List<ContractAttachment> attachments = attachmentMapper.selectAllByContractId(contractId);
        for (ContractAttachment attachment : attachments) {
            fileCleanupService.scheduleDelete(attachment.getStorageType(), attachment.getStorageKey());
        }
        attachmentMapper.deleteByContractId(contractId);
        log.info("删除合同附件成功, contractId={}", contractId);
    }

    private void validate(ContractDTO dto, boolean create) {
        if (create) {
            if (dto.getPartyA() == null || dto.getPartyA().isBlank()) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "甲方不能为空");
            }
            if (dto.getPartyB() == null || dto.getPartyB().isBlank()) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "乙方不能为空");
            }
            if (dto.getTotalAmount() == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "合同总金额不能为空");
            }
            if (dto.getContractDate() == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "合同日期不能为空");
            }
        }
    }

    private String normalizeStatus(String status, String defaultValue) {
        if (status == null || status.isBlank()) {
            return defaultValue;
        }
        if (!ContractStatus.isValid(status)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "非法的合同状态: " + status);
        }
        return status;
    }

    private String buildKey(Long contractId, String status, String originalName) {
        String ext = "";
        if (originalName != null) {
            int dot = originalName.lastIndexOf('.');
            if (dot >= 0) {
                ext = originalName.substring(dot).toLowerCase();
            }
        }
        return "contract/" + contractId + "/" + status + "_" + System.currentTimeMillis() + ext;
    }
}
