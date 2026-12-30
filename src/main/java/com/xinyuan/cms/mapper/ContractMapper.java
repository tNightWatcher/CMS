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

    Contract selectByIdForUpdate(@Param("id") Long id);

    long count(@Param("q") ContractQuery query);

    List<Contract> selectPage(@Param("q") ContractQuery query,
                              @Param("offset") int offset,
                              @Param("size") int size);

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
        /** 关联状态筛选：UNLINKED / PARTIAL / FULL */
        private String linkedInvoiceStatus;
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

        public Long getCompanyId() {
            return companyId;
        }

        public void setCompanyId(Long companyId) {
            this.companyId = companyId;
        }
    }
}
