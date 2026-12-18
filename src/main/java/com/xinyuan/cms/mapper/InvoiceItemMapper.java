package com.xinyuan.cms.mapper;

import com.xinyuan.cms.entity.InvoiceItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 发票商品明细子表 Mapper。
 */
@Mapper
public interface InvoiceItemMapper {

    int insert(InvoiceItem item);

    int batchInsert(@Param("items") List<InvoiceItem> items);

    int deleteByInvoiceId(@Param("invoiceId") Long invoiceId);

    int deleteByInvoiceNo(@Param("invoiceNo") String invoiceNo);

    List<InvoiceItem> selectByInvoiceId(@Param("invoiceId") Long invoiceId);
}
