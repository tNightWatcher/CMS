package com.xinyuan.cms.dto;

/**
 * 发票关联合同请求体。
 */
public class LinkContractDTO {

    private Long contractId;

    public Long getContractId() {
        return contractId;
    }

    public void setContractId(Long contractId) {
        this.contractId = contractId;
    }
}
