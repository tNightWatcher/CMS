package com.xinyuan.cms.vo;

import com.xinyuan.cms.entity.Invoice;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 合同编辑页：发票候选列表项。
 */
public class InvoiceCandidateVO {

    private Long id;
    private String invoiceNo;
    private String buyerName;
    private String sellerName;
    private BigDecimal totalAmount;
    private LocalDateTime invoiceDate;
    /** 是否已与当前合同关联 */
    private boolean alreadyLinked;
    /** 是否可以在当前上下文继续添加关联 */
    private boolean selectable;
    /** 不可选时给页面的提示 */
    private String unavailableReason;
    private int linkedContractCount;

    public static InvoiceCandidateVO from(Invoice invoice, boolean alreadyLinked,
                                          boolean selectable, String unavailableReason) {
        InvoiceCandidateVO vo = new InvoiceCandidateVO();
        vo.setId(invoice.getId());
        vo.setInvoiceNo(invoice.getInvoiceNo());
        vo.setBuyerName(invoice.getBuyerName());
        vo.setSellerName(invoice.getSellerName());
        vo.setTotalAmount(invoice.getTotalAmount());
        vo.setInvoiceDate(invoice.getInvoiceDate());
        vo.setLinkedContractCount(invoice.getLinkedCount() == null ? 0 : invoice.getLinkedCount());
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

    public int getLinkedContractCount() {
        return linkedContractCount;
    }

    public void setLinkedContractCount(int linkedContractCount) {
        this.linkedContractCount = linkedContractCount;
    }
}
