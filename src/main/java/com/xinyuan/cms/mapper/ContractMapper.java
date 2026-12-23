package com.xinyuan.cms.mapper;

import com.xinyuan.cms.entity.Contract;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 合同表 Mapper。
 */
@Mapper
public interface ContractMapper {

    int insert(Contract contract);

    int update(Contract contract);

    int deleteById(@Param("id") Long id);

    Contract selectById(@Param("id") Long id);

    Contract selectByInvoiceId(@Param("invoiceId") Long invoiceId);

    long count(@Param("q") ContractQuery query);

    List<Contract> selectPage(@Param("q") ContractQuery query,
                              @Param("offset") int offset,
                              @Param("size") int size);

    int bindInvoice(@Param("contractId") Long contractId, @Param("invoiceId") Long invoiceId);

    int unbindInvoice(@Param("contractId") Long contractId);

    /**
     * 合同查询参数（AND 叠加，空值忽略）。
     */
    class ContractQuery {
        private String partyA;
        private String partyB;
        private BigDecimal totalAmountMin;
        private BigDecimal totalAmountMax;
        private LocalDate contractDateStart;
        private LocalDate contractDateEnd;
        private String status;
        /** 关联发票筛选：NONE=未关联发票；LINKED=已关联发票 */
        private String linkedInvoiceStatus;
        /** 是否仅查询未被任何发票关联的合同（用于关联选择弹窗） */
        private Boolean onlyUnlinked;
        /** 当前发票 ID（用于候选列表：允许已关联当前发票的合同可选） */
        private Long currentInvoiceId;
        /** 所属公司 ID（数据隔离，必填） */
        private Long companyId;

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

        public BigDecimal getTotalAmountMin() {
            return totalAmountMin;
        }

        public void setTotalAmountMin(BigDecimal totalAmountMin) {
            this.totalAmountMin = totalAmountMin;
        }

        public BigDecimal getTotalAmountMax() {
            return totalAmountMax;
        }

        public void setTotalAmountMax(BigDecimal totalAmountMax) {
            this.totalAmountMax = totalAmountMax;
        }

        public LocalDate getContractDateStart() {
            return contractDateStart;
        }

        public void setContractDateStart(LocalDate contractDateStart) {
            this.contractDateStart = contractDateStart;
        }

        public LocalDate getContractDateEnd() {
            return contractDateEnd;
        }

        public void setContractDateEnd(LocalDate contractDateEnd) {
            this.contractDateEnd = contractDateEnd;
        }

        public String getStatus() {
            return status;
        }

        public void setStatus(String status) {
            this.status = status;
        }

        public String getLinkedInvoiceStatus() {
            return linkedInvoiceStatus;
        }

        public void setLinkedInvoiceStatus(String linkedInvoiceStatus) {
            this.linkedInvoiceStatus = linkedInvoiceStatus;
        }

        public Boolean getOnlyUnlinked() {
            return onlyUnlinked;
        }

        public void setOnlyUnlinked(Boolean onlyUnlinked) {
            this.onlyUnlinked = onlyUnlinked;
        }

        public Long getCurrentInvoiceId() {
            return currentInvoiceId;
        }

        public void setCurrentInvoiceId(Long currentInvoiceId) {
            this.currentInvoiceId = currentInvoiceId;
        }

        public Long getCompanyId() {
            return companyId;
        }

        public void setCompanyId(Long companyId) {
            this.companyId = companyId;
        }
    }
}
