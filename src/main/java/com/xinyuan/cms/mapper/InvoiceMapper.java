package com.xinyuan.cms.mapper;

import com.xinyuan.cms.entity.Invoice;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 发票主表 Mapper。
 */
@Mapper
public interface InvoiceMapper {

    int insert(Invoice invoice);

    int update(Invoice invoice);

    int deleteById(@Param("id") Long id);

    Invoice selectById(@Param("id") Long id);

    Invoice selectByInvoiceNo(@Param("companyId") Long companyId, @Param("invoiceNo") String invoiceNo);

    long countByInvoiceNo(@Param("companyId") Long companyId, @Param("invoiceNo") String invoiceNo);

    long count(@Param("q") InvoiceQuery query);

    /**
     * 统计某公司已关联合同的发票数（工作台首页使用）。
     */
    long countLinkedByCompanyId(@Param("companyId") Long companyId);

    List<Invoice> selectPage(@Param("q") InvoiceQuery query,
                             @Param("offset") int offset,
                             @Param("size") int size);

    int bindContract(@Param("invoiceId") Long invoiceId, @Param("contractId") Long contractId);

    int unbindContract(@Param("invoiceId") Long invoiceId);

    /**
     * 发票多条件查询参数（AND 叠加，空值忽略）。
     */
    class InvoiceQuery {
        private String invoiceNo;
        private BigDecimal totalAmountMin;
        private BigDecimal totalAmountMax;
        private LocalDateTime invoiceDateStart;
        private LocalDateTime invoiceDateEnd;
        private String buyerName;
        private String sellerName;
        private String invoiceType;
        private String invoiceStatus;
        private String issuer;
        /** 关联合同筛选：NONE=未关联合同；LINKED=已关联合同 */
        private String contractStatus;
        /** 所属公司 ID（数据隔离，必填） */
        private Long companyId;

        public String getInvoiceNo() {
            return invoiceNo;
        }

        public void setInvoiceNo(String invoiceNo) {
            this.invoiceNo = invoiceNo;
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

        public LocalDateTime getInvoiceDateStart() {
            return invoiceDateStart;
        }

        public void setInvoiceDateStart(LocalDateTime invoiceDateStart) {
            this.invoiceDateStart = invoiceDateStart;
        }

        public LocalDateTime getInvoiceDateEnd() {
            return invoiceDateEnd;
        }

        public void setInvoiceDateEnd(LocalDateTime invoiceDateEnd) {
            this.invoiceDateEnd = invoiceDateEnd;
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

        public String getIssuer() {
            return issuer;
        }

        public void setIssuer(String issuer) {
            this.issuer = issuer;
        }

        public String getContractStatus() {
            return contractStatus;
        }

        public void setContractStatus(String contractStatus) {
            this.contractStatus = contractStatus;
        }

        public Long getCompanyId() {
            return companyId;
        }

        public void setCompanyId(Long companyId) {
            this.companyId = companyId;
        }
    }
}
