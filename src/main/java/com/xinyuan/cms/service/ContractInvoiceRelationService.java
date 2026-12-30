package com.xinyuan.cms.service;

import com.xinyuan.cms.common.BusinessException;
import com.xinyuan.cms.common.ErrorCode;
import com.xinyuan.cms.entity.Contract;
import com.xinyuan.cms.entity.Invoice;
import com.xinyuan.cms.enums.AssociationStatus;
import com.xinyuan.cms.mapper.ContractInvoiceRelationMapper;
import com.xinyuan.cms.mapper.ContractMapper;
import com.xinyuan.cms.mapper.InvoiceMapper;
import com.xinyuan.cms.mapper.CompanyMapper;
import com.xinyuan.cms.security.CurrentCompany;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 合同-发票多对多关联（模型 A：单中心星形互斥）。
 * <p>允许 1:1、1 个合同多张发票、1 张发票多个合同；禁止相邻双方都拥有多条关联。
 * 关联状态由金额和整组关系计算，不单独存储。</p>
 */
@Service
public class ContractInvoiceRelationService {

    private static final Logger log = LoggerFactory.getLogger(ContractInvoiceRelationService.class);

    private final ContractInvoiceRelationMapper relationMapper;
    private final ContractMapper contractMapper;
    private final InvoiceMapper invoiceMapper;
    private final CompanyMapper companyMapper;

    public ContractInvoiceRelationService(ContractInvoiceRelationMapper relationMapper,
                                          ContractMapper contractMapper,
                                          InvoiceMapper invoiceMapper,
                                          CompanyMapper companyMapper) {
        this.relationMapper = relationMapper;
        this.contractMapper = contractMapper;
        this.invoiceMapper = invoiceMapper;
        this.companyMapper = companyMapper;
    }

    /**
     * 建立合同-发票关联。金额为空或为 0 禁止关联；负数和正数均按实际数值参与状态计算。
     */
    @Transactional
    public void link(Long contractId, Long invoiceId) {
        if (contractId == null || invoiceId == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "合同和发票不能为空");
        }
        Long companyId = CurrentCompany.requireCompanyId();
        // 公司级串行化：所有关联写入与金额清零校验先锁公司，避免并发绕过模型 A
        companyMapper.selectByIdForUpdate(companyId);
        // 再锁定双方记录，保持固定顺序
        Contract contract = contractMapper.selectByIdForUpdate(contractId);
        if (contract == null || !companyId.equals(contract.getCompanyId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "合同不存在");
        }
        Invoice invoice = invoiceMapper.selectByIdForUpdate(invoiceId);
        if (invoice == null || !companyId.equals(invoice.getCompanyId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "发票不存在");
        }
        String amountViolation = amountViolation(contract, invoice);
        if (amountViolation != null) {
            throw new BusinessException(ErrorCode.ASSOCIATION_AMOUNT_INVALID, amountViolation);
        }
        if (relationMapper.exists(companyId, contractId, invoiceId) > 0) {
            return;
        }
        String ruleViolation = ruleViolation(companyId, contractId, invoiceId);
        if (ruleViolation != null) {
            throw new BusinessException(ErrorCode.ASSOCIATION_MODEL_CONFLICT, ruleViolation);
        }

        relationMapper.insert(companyId, contractId, invoiceId);
        log.info("合同关联发票成功, contractId={}, invoiceId={}", contractId, invoiceId);
    }

    /**
     * 移除一条合同-发票关联；移除后关联组自动收缩，状态实时按剩余记录计算。
     */
    @Transactional
    public void unlink(Long contractId, Long invoiceId) {
        if (contractId == null || invoiceId == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "合同和发票不能为空");
        }
        Long companyId = CurrentCompany.requireCompanyId();
        companyMapper.selectByIdForUpdate(companyId);
        int removed = relationMapper.delete(companyId, contractId, invoiceId);
        if (removed == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "关联关系不存在");
        }
        log.info("合同取消关联发票成功, contractId={}, invoiceId={}", contractId, invoiceId);
    }

    public List<Invoice> listInvoicesByContract(Long contractId) {
        return relationMapper.selectInvoicesByContract(CurrentCompany.requireCompanyId(), contractId);
    }

    public List<Contract> listContractsByInvoice(Long invoiceId) {
        return relationMapper.selectContractsByInvoice(CurrentCompany.requireCompanyId(), invoiceId);
    }

    public List<Long> findInvoiceIdsByContract(Long contractId) {
        return relationMapper.selectInvoiceIdsByContract(CurrentCompany.requireCompanyId(), contractId);
    }

    public List<Long> findContractIdsByInvoice(Long invoiceId) {
        return relationMapper.selectContractIdsByInvoice(CurrentCompany.requireCompanyId(), invoiceId);
    }

    public boolean hasInvoices(Long contractId) {
        return relationMapper.countByContract(CurrentCompany.requireCompanyId(), contractId) > 0;
    }

    public boolean hasContracts(Long invoiceId) {
        return relationMapper.countByInvoice(CurrentCompany.requireCompanyId(), invoiceId) > 0;
    }

    public AssociationStatus contractStatus(Long contractId) {
        return relationMapper.selectContractStatus(CurrentCompany.requireCompanyId(), contractId);
    }

    public AssociationStatus invoiceStatus(Long invoiceId) {
        return relationMapper.selectInvoiceStatus(CurrentCompany.requireCompanyId(), invoiceId);
    }

    public void removeAllByContract(Long contractId) {
        relationMapper.deleteByContract(CurrentCompany.requireCompanyId(), contractId);
    }

    public void removeAllByInvoice(Long invoiceId) {
        relationMapper.deleteByInvoice(CurrentCompany.requireCompanyId(), invoiceId);
    }

    /**
     * 修改关联金额前锁定当前公司，与新增/移除关联串行执行。
     */
    public void lockForAssociationChange() {
        companyMapper.selectByIdForUpdate(CurrentCompany.requireCompanyId());
    }

    /**
     * 候选列表使用：返回不可关联原因；返回 null 表示可以添加关联。
     */
    public String linkUnavailableReason(Contract contract, Invoice invoice) {
        String amountReason = amountViolation(contract, invoice);
        if (amountReason != null) {
            return amountReason;
        }
        Long companyId = CurrentCompany.requireCompanyId();
        if (relationMapper.exists(companyId, contract.getId(), invoice.getId()) > 0) {
            return "已关联当前记录";
        }
        return ruleViolation(companyId, contract.getId(), invoice.getId());
    }

    private String amountViolation(Contract contract, Invoice invoice) {
        if (contract.getTotalAmount() == null || contract.getTotalAmount().signum() == 0) {
            return "合同总金额为空或为0，不能关联发票";
        }
        if (invoice.getTotalAmount() == null || invoice.getTotalAmount().signum() == 0) {
            return "发票价税合计为空或为0，不能关联合同";
        }
        return null;
    }

    /**
     * 校验模型 A。添加一条边只会改变合同和发票两个节点的度数：
     * - 新增边两端若原都有邻居，会连接两个中心，禁止；
     * - 合同将拥有多张发票时，其原关联发票必须原本就是该合同的专属叶子；
     * - 发票将拥有多份合同时，其原关联合同必须原本就是该发票的专属叶子。
     */
    private String ruleViolation(Long companyId, Long contractId, Long invoiceId) {
        List<Long> existingInvoiceIds = relationMapper.selectInvoiceIdsByContract(companyId, contractId);
        List<Long> existingContractIds = relationMapper.selectContractIdsByInvoice(companyId, invoiceId);
        int invoiceCount = existingInvoiceIds.size();
        int contractCount = existingContractIds.size();

        if (invoiceCount > 0 && contractCount > 0) {
            return "合同与发票均已存在其他关联，不符合单中心星形关联规则";
        }
        if (invoiceCount > 0) {
            for (Long existingInvoiceId : existingInvoiceIds) {
                if (relationMapper.countByInvoice(companyId, existingInvoiceId) > 1) {
                    return "该合同已关联多张发票，所选发票不能同时关联其他合同";
                }
            }
        }
        if (contractCount > 0) {
            for (Long existingContractId : existingContractIds) {
                if (relationMapper.countByContract(companyId, existingContractId) > 1) {
                    return "该发票已关联多份合同，所选合同不能同时关联其他发票";
                }
            }
        }
        return null;
    }
}
