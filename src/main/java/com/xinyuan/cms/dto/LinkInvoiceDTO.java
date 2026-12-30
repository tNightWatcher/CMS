package com.xinyuan.cms.dto;

import jakarta.validation.constraints.NotNull;

/**
 * 合同侧选择发票建立关联请求。
 */
public class LinkInvoiceDTO {

    @NotNull(message = "请选择要关联的发票")
    private Long invoiceId;

    public Long getInvoiceId() {
        return invoiceId;
    }

    public void setInvoiceId(Long invoiceId) {
        this.invoiceId = invoiceId;
    }
}
