package com.xinyuan.cms.vo;

import com.xinyuan.cms.entity.Contract;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 发票编辑页：合同候选列表项。
 */
public class ContractCandidateVO {

    private Long id;
    private String partyA;
    private String partyB;
    private BigDecimal totalAmount;
    private LocalDate contractDate;
    private String status;
    /** 是否已与当前发票关联 */
    private boolean alreadyLinked;
    /** 是否可以在当前上下文继续添加关联 */
    private boolean selectable;
    /** 不可选时给页面的提示 */
    private String unavailableReason;
    private int linkedInvoiceCount;

    public static ContractCandidateVO from(Contract contract, boolean alreadyLinked,
                                           boolean selectable, String unavailableReason) {
        ContractCandidateVO vo = new ContractCandidateVO();
        vo.setId(contract.getId());
        vo.setPartyA(contract.getPartyA());
        vo.setPartyB(contract.getPartyB());
        vo.setTotalAmount(contract.getTotalAmount());
        vo.setContractDate(contract.getContractDate());
        vo.setStatus(contract.getStatus());
        vo.setLinkedInvoiceCount(contract.getLinkedCount() == null ? 0 : contract.getLinkedCount());
        vo.setAlreadyLinked(alreadyLinked);
        vo.setSelectable(selectable);
        vo.setUnavailableReason(unavailableReason);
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

    public boolean isAlreadyLinked() {
        return alreadyLinked;
    }

    public void setAlreadyLinked(boolean alreadyLinked) {
        this.alreadyLinked = alreadyLinked;
    }

    public boolean isSelectable() {
        return selectable;
    }

    public void setSelectable(boolean selectable) {
        this.selectable = selectable;
    }

    public String getUnavailableReason() {
        return unavailableReason;
    }

    public void setUnavailableReason(String unavailableReason) {
        this.unavailableReason = unavailableReason;
    }

    public int getLinkedInvoiceCount() {
        return linkedInvoiceCount;
    }

    public void setLinkedInvoiceCount(int linkedInvoiceCount) {
        this.linkedInvoiceCount = linkedInvoiceCount;
    }
}
