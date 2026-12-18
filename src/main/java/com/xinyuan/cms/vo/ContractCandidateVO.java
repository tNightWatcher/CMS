package com.xinyuan.cms.vo;

import com.xinyuan.cms.entity.Contract;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 合同候选列表项（关联合同选择弹窗）。
 */
public class ContractCandidateVO {

    private Long id;
    private String partyA;
    private String partyB;
    private BigDecimal totalAmount;
    private LocalDate contractDate;
    private String status;
    /** 是否已被其他发票关联 */
    private boolean linked;
    private Long linkedInvoiceId;

    public static ContractCandidateVO from(Contract c, boolean linked) {
        ContractCandidateVO vo = new ContractCandidateVO();
        vo.setId(c.getId());
        vo.setPartyA(c.getPartyA());
        vo.setPartyB(c.getPartyB());
        vo.setTotalAmount(c.getTotalAmount());
        vo.setContractDate(c.getContractDate());
        vo.setStatus(c.getStatus());
        vo.setLinked(linked);
        vo.setLinkedInvoiceId(c.getInvoiceId());
        return vo;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getPartyA() {
        return partyA;
    }

    public void setPartyA(String partyA) {
        this.partyA = partyA;
    }

    public String getPartyB() {
        return partyB;
    }

    public void setPartyB(String partyB) {
        this.partyB = partyB;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
    }

    public LocalDate getContractDate() {
        return contractDate;
    }

    public void setContractDate(LocalDate contractDate) {
        this.contractDate = contractDate;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public boolean isLinked() {
        return linked;
    }

    public void setLinked(boolean linked) {
        this.linked = linked;
    }

    public Long getLinkedInvoiceId() {
        return linkedInvoiceId;
    }

    public void setLinkedInvoiceId(Long linkedInvoiceId) {
        this.linkedInvoiceId = linkedInvoiceId;
    }
}
