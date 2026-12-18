package com.xinyuan.cms.dto;

import java.util.ArrayList;
import java.util.List;

/**
 * 发票批量导入结果。
 */
public class ImportResultVO {

    /** 有效数据行数（不含表头与合计行） */
    private int totalRows;
    /** 成功导入的发票数 */
    private int inserted;
    /** 跳过的发票数（重复/空号） */
    private int skipped;
    /** 失败的发票数 */
    private int failed;
    /** 成功导入的商品明细数 */
    private int itemInserted;
    /** 跳过的商品明细数 */
    private int itemSkipped;
    private List<ImportError> errors = new ArrayList<>();

    public static class ImportError {
        private String sheet;
        private int row;
        private String invoiceNo;
        private String reason;

        public ImportError() {
        }

        public ImportError(String sheet, int row, String invoiceNo, String reason) {
            this.sheet = sheet;
            this.row = row;
            this.invoiceNo = invoiceNo;
            this.reason = reason;
        }

        public String getSheet() {
            return sheet;
        }

        public void setSheet(String sheet) {
            this.sheet = sheet;
        }

        public int getRow() {
            return row;
        }

        public void setRow(int row) {
            this.row = row;
        }

        public String getInvoiceNo() {
            return invoiceNo;
        }

        public void setInvoiceNo(String invoiceNo) {
            this.invoiceNo = invoiceNo;
        }

        public String getReason() {
            return reason;
        }

        public void setReason(String reason) {
            this.reason = reason;
        }
    }

    public int getTotalRows() {
        return totalRows;
    }

    public void setTotalRows(int totalRows) {
        this.totalRows = totalRows;
    }

    public int getInserted() {
        return inserted;
    }

    public void setInserted(int inserted) {
        this.inserted = inserted;
    }

    public int getSkipped() {
        return skipped;
    }

    public void setSkipped(int skipped) {
        this.skipped = skipped;
    }

    public int getFailed() {
        return failed;
    }

    public void setFailed(int failed) {
        this.failed = failed;
    }

    public int getItemInserted() {
        return itemInserted;
    }

    public void setItemInserted(int itemInserted) {
        this.itemInserted = itemInserted;
    }

    public int getItemSkipped() {
        return itemSkipped;
    }

    public void setItemSkipped(int itemSkipped) {
        this.itemSkipped = itemSkipped;
    }

    public List<ImportError> getErrors() {
        return errors;
    }

    public void setErrors(List<ImportError> errors) {
        this.errors = errors;
    }
}
