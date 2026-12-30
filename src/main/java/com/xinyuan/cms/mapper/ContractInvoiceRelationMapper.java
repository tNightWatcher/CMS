package com.xinyuan.cms.mapper;

import com.xinyuan.cms.entity.Contract;
import com.xinyuan.cms.entity.Invoice;
import com.xinyuan.cms.enums.AssociationStatus;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 合同-发票关联表 Mapper（模型 A：单中心星形互斥）。
 */
@Mapper
public interface ContractInvoiceRelationMapper {

    int insert(@Param("companyId") Long companyId,
               @Param("contractId") Long contractId,
               @Param("invoiceId") Long invoiceId);

    int delete(@Param("companyId") Long companyId,
               @Param("contractId") Long contractId,
               @Param("invoiceId") Long invoiceId);

    int deleteByContract(@Param("companyId") Long companyId, @Param("contractId") Long contractId);

    int deleteByInvoice(@Param("companyId") Long companyId, @Param("invoiceId") Long invoiceId);

    int exists(@Param("companyId") Long companyId,
               @Param("contractId") Long contractId,
               @Param("invoiceId") Long invoiceId);

    int countByContract(@Param("companyId") Long companyId, @Param("contractId") Long contractId);

    int countByInvoice(@Param("companyId") Long companyId, @Param("invoiceId") Long invoiceId);

    List<Long> selectContractIdsByInvoice(@Param("companyId") Long companyId,
                                          @Param("invoiceId") Long invoiceId);

    List<Long> selectInvoiceIdsByContract(@Param("companyId") Long companyId,
                                          @Param("contractId") Long contractId);

    List<Invoice> selectInvoicesByContract(@Param("companyId") Long companyId,
                                           @Param("contractId") Long contractId);

    List<Contract> selectContractsByInvoice(@Param("companyId") Long companyId,
                                            @Param("invoiceId") Long invoiceId);

    AssociationStatus selectContractStatus(@Param("companyId") Long companyId,
                                           @Param("contractId") Long contractId);

    AssociationStatus selectInvoiceStatus(@Param("companyId") Long companyId,
                                          @Param("invoiceId") Long invoiceId);
}
