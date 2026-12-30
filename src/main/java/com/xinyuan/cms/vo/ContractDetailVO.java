package com.xinyuan.cms.vo;

import com.xinyuan.cms.entity.Contract;
import com.xinyuan.cms.entity.ContractAttachment;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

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
    private Long invoiceId;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private ContractAttachment attachment;
    private InvoiceBrief invoice;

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
        vo.setInvoiceId(c.getInvoiceId());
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

    public Long getInvoiceId() {
        return invoiceId;
    }

    public void setInvoiceId(Long invoiceId) {
        this.invoiceId = invoiceId;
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

    public InvoiceBrief getInvoice() {
        return invoice;
    }

    public void setInvoice(InvoiceBrief invoice) {
        this.invoice = invoice;
    }
}
