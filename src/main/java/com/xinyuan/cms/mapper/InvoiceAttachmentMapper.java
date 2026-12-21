package com.xinyuan.cms.mapper;

import com.xinyuan.cms.entity.InvoiceAttachment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 发票附件 Mapper（每张发票至多一个附件）。
 */
@Mapper
public interface InvoiceAttachmentMapper {

    int insert(InvoiceAttachment attachment);

    int update(InvoiceAttachment attachment);

    int deleteByInvoiceId(@Param("invoiceId") Long invoiceId);

    InvoiceAttachment selectByInvoiceId(@Param("invoiceId") Long invoiceId);
}
