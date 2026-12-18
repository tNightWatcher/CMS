package com.xinyuan.cms.mapper;

import com.xinyuan.cms.entity.ContractAttachment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 合同附件 Mapper。
 */
@Mapper
public interface ContractAttachmentMapper {

    int insert(ContractAttachment attachment);

    int update(ContractAttachment attachment);

    int deleteById(@Param("id") Long id);

    int deleteByContractId(@Param("contractId") Long contractId);

    int deleteByContractAndStatus(@Param("contractId") Long contractId,
                                  @Param("contractStatus") String contractStatus);

    ContractAttachment selectByContractAndStatus(@Param("contractId") Long contractId,
                                                 @Param("contractStatus") String contractStatus);

    List<ContractAttachment> selectByContractId(@Param("contractId") Long contractId);
}
