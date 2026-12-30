package com.xinyuan.cms.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import com.xinyuan.cms.enums.AssociationStatus;

/**
 * 合同表实体。
 */
public class Contract {

    private Long id;
    /** 甲方（卖方）名称 */
    private String partyA;
    /** 乙方（买方）名称 */
    private String partyB;
    /** 合同总金额 */
    private BigDecimal totalAmount;
    /** 合同日期（签订日期） */
    private LocalDate contractDate;
    /** 合同状态：INITIAL / ONE_SEALED / BOTH_SEALED */
    private String status;
    /** 所属用户 ID（数据隔离） */
    private Long companyId;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    /** 关联状态（查询派生字段，不落库） */
    private AssociationStatus associationStatus;
    /** 已关联发票数量（列表查询派生字段） */
    private Integer linkedCount;
    /** 已关联发票价税合计之和（列表查询派生字段） */
    private BigDecimal linkedTotal;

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

    public Long getCompanyId() {
        return companyId;
    }

    public void setCompanyId(Long companyId) {
        this.companyId = companyId;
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

    public AssociationStatus getAssociationStatus() {
        return associationStatus;
    }

    public void setAssociationStatus(AssociationStatus associationStatus) {
        this.associationStatus = associationStatus;
    }

    public Integer getLinkedCount() {
        return linkedCount;
    }

    public void setLinkedCount(Integer linkedCount) {
        this.linkedCount = linkedCount;
    }

    public BigDecimal getLinkedTotal() {
        return linkedTotal;
    }

    public void setLinkedTotal(BigDecimal linkedTotal) {
        this.linkedTotal = linkedTotal;
    }
}
