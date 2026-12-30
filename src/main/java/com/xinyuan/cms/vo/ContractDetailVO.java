package com.xinyuan.cms.vo;

import com.xinyuan.cms.entity.Contract;
import com.xinyuan.cms.entity.ContractAttachment;
import com.xinyuan.cms.enums.AssociationStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 合同详情视图对象。
 */
public class ContractDetailVO {

    private Long id;
    private String partyA;
    private String partyB;
    private BigDecimal totalAmount;
    private LocalDate contractDate;
    private String status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private ContractAttachment attachment;
    private List<InvoiceBrief> invoices = new ArrayList<>();
    private AssociationStatus associationStatus = AssociationStatus.UNLINKED;
    private Integer linkedInvoiceCount = 0;
    private BigDecimal linkedInvoiceTotal = BigDecimal.ZERO;

    public static class InvoiceBrief {
        private Long id;
        private String invoiceNo;
        private String buyerName;
        private String sellerName;
        private BigDecimal totalAmount;
        private LocalDateTime invoiceDate;

        public Long getId() {
            return id;
        }

        public void setId(Long id) {
            this.id = id;
        }

        public String getInvoiceNo() {
            return invoiceNo;
        }

        public void setInvoiceNo(String invoiceNo) {
            this.invoiceNo = invoiceNo;
        }

        public String getBuyerName() {
            return buyerName;
        }

        public void setBuyerName(String buyerName) {
            this.buyerName = buyerName;
        }

        public String getSellerName() {
            return sellerName;
        }

        public void setSellerName(String sellerName) {
            this.sellerName = sellerName;
        }

        public BigDecimal getTotalAmount() {
            return totalAmount;
        }

        public void setTotalAmount(BigDecimal totalAmount) {
            this.totalAmount = totalAmount;
        }

        public LocalDateTime getInvoiceDate() {
            return invoiceDate;
        }

        public void setInvoiceDate(LocalDateTime invoiceDate) {
            this.invoiceDate = invoiceDate;
        }
    }

    public static ContractDetailVO from(Contract c, ContractAttachment attachment) {
        ContractDetailVO vo = new ContractDetailVO();
        vo.setId(c.getId());
        vo.setPartyA(c.getPartyA());
        vo.setPartyB(c.getPartyB());
        vo.setTotalAmount(c.getTotalAmount());
        vo.setContractDate(c.getContractDate());
        vo.setStatus(c.getStatus());
        vo.setCreateTime(c.getCreateTime());
        vo.setUpdateTime(c.getUpdateTime());
        vo.setAttachment(attachment);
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

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public LocalDateTime getUpdateTime() {
        return updateTime;
    }

    public void setUpdateTime(LocalDateTime updateTime) {
        this.updateTime = updateTime;
    }

    public ContractAttachment getAttachment() {
        return attachment;
    }

    public void setAttachment(ContractAttachment attachment) {
        this.attachment = attachment;
    }

    public List<InvoiceBrief> getInvoices() {
        return invoices;
    }

    public void setInvoices(List<InvoiceBrief> invoices) {
        this.invoices = invoices == null ? new ArrayList<>() : invoices;
    }

    public AssociationStatus getAssociationStatus() {
        return associationStatus;
    }

    public void setAssociationStatus(AssociationStatus associationStatus) {
        this.associationStatus = associationStatus == null ? AssociationStatus.UNLINKED : associationStatus;
    }

    public Integer getLinkedInvoiceCount() {
        return linkedInvoiceCount;
    }

    public void setLinkedInvoiceCount(Integer linkedInvoiceCount) {
        this.linkedInvoiceCount = linkedInvoiceCount;
    }

    public BigDecimal getLinkedInvoiceTotal() {
        return linkedInvoiceTotal;
    }

    public void setLinkedInvoiceTotal(BigDecimal linkedInvoiceTotal) {
        this.linkedInvoiceTotal = linkedInvoiceTotal;
    }
}
