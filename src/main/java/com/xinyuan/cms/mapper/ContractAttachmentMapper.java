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

    ContractAttachment selectByContractId(@Param("contractId") Long contractId);

    List<ContractAttachment> selectAllByContractId(@Param("contractId") Long contractId);
}
