package com.xinyuan.cms.vo;

import com.xinyuan.cms.entity.InvoiceAttachment;
import com.xinyuan.cms.entity.InvoiceItem;
import com.xinyuan.cms.enums.AssociationStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.ArrayList;

/**
 * 发票详情视图对象。
 */
public class InvoiceDetailVO {

    private Long id;
    private String invoiceNo;
    private String invoiceCode;
    private String invoiceNumber;
    private String sellerTaxNo;
    private String sellerName;
    private String buyerTaxNo;
    private String buyerName;
    private LocalDateTime invoiceDate;
    private BigDecimal amount;
    private BigDecimal taxAmount;
    private BigDecimal totalAmount;
    private String invoiceSource;
    private String invoiceType;
    private String invoiceStatus;
    private Integer isPositive;
    private String riskLevel;
    private String issuer;
    private String remark;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private List<InvoiceItem> items;
    private List<ContractBrief> contracts = new ArrayList<>();
    private AssociationStatus associationStatus = AssociationStatus.UNLINKED;
    private Integer linkedContractCount = 0;
    private BigDecimal linkedContractTotal = BigDecimal.ZERO;
    /** 发票附件（至多一个） */
    private InvoiceAttachment attachment;

    public static class ContractBrief {
        private Long id;
        private String partyA;
        private String partyB;
        private BigDecimal totalAmount;
        private java.time.LocalDate contractDate;
        private String status;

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

        public java.time.LocalDate getContractDate() {
            return contractDate;
        }

        public void setContractDate(java.time.LocalDate contractDate) {
            this.contractDate = contractDate;
        }

        public String getStatus() {
            return status;
        }

        public void setStatus(String status) {
            this.status = status;
        }
    }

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

    public String getInvoiceCode() {
        return invoiceCode;
    }

    public void setInvoiceCode(String invoiceCode) {
        this.invoiceCode = invoiceCode;
    }

    public String getInvoiceNumber() {
        return invoiceNumber;
    }

    public void setInvoiceNumber(String invoiceNumber) {
        this.invoiceNumber = invoiceNumber;
    }

    public String getSellerTaxNo() {
        return sellerTaxNo;
    }

    public void setSellerTaxNo(String sellerTaxNo) {
        this.sellerTaxNo = sellerTaxNo;
    }

    public String getSellerName() {
        return sellerName;
    }

    public void setSellerName(String sellerName) {
        this.sellerName = sellerName;
    }

    public String getBuyerTaxNo() {
        return buyerTaxNo;
    }

    public void setBuyerTaxNo(String buyerTaxNo) {
        this.buyerTaxNo = buyerTaxNo;
    }

    public String getBuyerName() {
        return buyerName;
    }

    public void setBuyerName(String buyerName) {
        this.buyerName = buyerName;
    }

    public LocalDateTime getInvoiceDate() {
        return invoiceDate;
    }

    public void setInvoiceDate(LocalDateTime invoiceDate) {
        this.invoiceDate = invoiceDate;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public BigDecimal getTaxAmount() {
        return taxAmount;
    }

    public void setTaxAmount(BigDecimal taxAmount) {
        this.taxAmount = taxAmount;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
    }

    public String getInvoiceSource() {
        return invoiceSource;
    }

    public void setInvoiceSource(String invoiceSource) {
        this.invoiceSource = invoiceSource;
    }

    public String getInvoiceType() {
        return invoiceType;
    }

    public void setInvoiceType(String invoiceType) {
        this.invoiceType = invoiceType;
    }

    public String getInvoiceStatus() {
        return invoiceStatus;
    }

    public void setInvoiceStatus(String invoiceStatus) {
        this.invoiceStatus = invoiceStatus;
    }

    public Integer getIsPositive() {
        return isPositive;
    }

    public void setIsPositive(Integer isPositive) {
        this.isPositive = isPositive;
    }

    public String getRiskLevel() {
        return riskLevel;
    }

    public void setRiskLevel(String riskLevel) {
        this.riskLevel = riskLevel;
    }

    public String getIssuer() {
        return issuer;
    }

    public void setIssuer(String issuer) {
        this.issuer = issuer;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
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

    public List<InvoiceItem> getItems() {
        return items;
    }

    public void setItems(List<InvoiceItem> items) {
        this.items = items;
    }

    public List<ContractBrief> getContracts() {
        return contracts;
    }

    public void setContracts(List<ContractBrief> contracts) {
        this.contracts = contracts == null ? new ArrayList<>() : contracts;
    }

    public AssociationStatus getAssociationStatus() {
        return associationStatus;
    }

    public void setAssociationStatus(AssociationStatus associationStatus) {
        this.associationStatus = associationStatus == null ? AssociationStatus.UNLINKED : associationStatus;
    }

    public Integer getLinkedContractCount() {
        return linkedContractCount;
    }

    public void setLinkedContractCount(Integer linkedContractCount) {
        this.linkedContractCount = linkedContractCount;
    }

    public BigDecimal getLinkedContractTotal() {
        return linkedContractTotal;
    }

    public void setLinkedContractTotal(BigDecimal linkedContractTotal) {
        this.linkedContractTotal = linkedContractTotal;
    }

    public InvoiceAttachment getAttachment() {
        return attachment;
    }

    public void setAttachment(InvoiceAttachment attachment) {
        this.attachment = attachment;
    }
}
