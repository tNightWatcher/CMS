package com.xinyuan.cms.service;

import com.xinyuan.cms.common.BusinessException;
import com.xinyuan.cms.common.ErrorCode;
import com.xinyuan.cms.dto.ImportResultVO;
import com.xinyuan.cms.entity.Invoice;
import com.xinyuan.cms.entity.InvoiceItem;
import com.xinyuan.cms.mapper.InvoiceItemMapper;
import com.xinyuan.cms.mapper.InvoiceMapper;
import com.xinyuan.cms.security.CurrentCompany;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 发票 Excel 批量导入服务。
 * <ul>
 *   <li>支持 .xls / .xlsx</li>
 *   <li>读取 Sheet「发票基础信息」导入发票主表；读取「信息汇总表」导入商品明细</li>
 *   <li>按数电发票号码查重：已存在则整张跳过；同批次重复只取第一条</li>
 *   <li>跳过合计行、数电发票号码为空的行</li>
 *   <li>按 1000 行/批处理</li>
 * </ul>
 */
@Service
public class InvoiceImportService {

    private static final Logger log = LoggerFactory.getLogger(InvoiceImportService.class);

    private static final String SHEET_INVOICE = "发票基础信息";
    private static final String SHEET_ITEM = "信息汇总表";
    private static final int BATCH_SIZE = 1000;

    private final InvoiceMapper invoiceMapper;
    private final InvoiceItemMapper invoiceItemMapper;

    public InvoiceImportService(InvoiceMapper invoiceMapper, InvoiceItemMapper invoiceItemMapper) {
        this.invoiceMapper = invoiceMapper;
        this.invoiceItemMapper = invoiceItemMapper;
    }

    @Transactional
    public ImportResultVO importFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            log.warn("导入发票失败：未选择文件");
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请选择要导入的文件");
        }
        String filename = file.getOriginalFilename();
        String lower = filename == null ? "" : filename.toLowerCase();
        if (!lower.endsWith(".xls") && !lower.endsWith(".xlsx")) {
            log.warn("导入发票失败：文件类型不支持, filename={}", filename);
            throw new BusinessException(ErrorCode.BAD_REQUEST, "仅支持 .xls / .xlsx 文件");
        }

        ImportResultVO result = new ImportResultVO();
        try (InputStream in = file.getInputStream(); Workbook workbook = WorkbookFactory.create(in)) {
            Sheet invoiceSheet = workbook.getSheet(SHEET_INVOICE);
            if (invoiceSheet == null) {
                invoiceSheet = workbook.getSheetAt(0);
            }
            Sheet itemSheet = workbook.getSheet(SHEET_ITEM);

            // 1. 导入发票主表
            Map<String, Invoice> importedInvoices = importInvoices(invoiceSheet, result);

            // 2. 导入商品明细
            if (itemSheet != null) {
                importItems(itemSheet, importedInvoices, result);
            }
            log.info("发票批量导入完成, filename={}, totalRows={}, inserted={}, skipped={}, failed={}",
                    filename, result.getTotalRows(), result.getInserted(), result.getSkipped(), result.getFailed());
            return result;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("发票批量导入失败：Excel 解析异常, filename={}", filename, e);
            throw new BusinessException(ErrorCode.FILE_PARSE_FAILED, "Excel 解析失败: " + e.getMessage());
        }
    }

    private Map<String, Invoice> importInvoices(Sheet sheet, ImportResultVO result) {
        Map<String, Invoice> imported = new HashMap<>();
        if (sheet == null) {
            return imported;
        }
        Long companyId = CurrentCompany.requireCompanyId();
        Map<String, Integer> header = readHeader(sheet.getRow(0));
        Set<String> seenInBatch = new HashSet<>();
        List<Invoice> pendingBatch = new ArrayList<>();

        int lastRow = sheet.getLastRowNum();
        for (int r = 1; r <= lastRow; r++) {
            Row row = sheet.getRow(r);
            if (row == null || isBlankRow(row)) {
                continue;
            }
            String firstCell = getString(row, header, "序号");
            String invoiceNo = getString(row, header, "数电发票号码");
            // 跳过合计行
            if ("合计".equals(firstCell) || "合计行".equals(firstCell) || firstCell.contains("合计")) {
                continue;
            }
            if (invoiceNo == null || invoiceNo.isBlank()) {
                result.setTotalRows(result.getTotalRows() + 1);
                result.setSkipped(result.getSkipped() + 1);
                result.getErrors().add(new ImportResultVO.ImportError(sheet.getSheetName(), r + 1, null, "数电发票号码为空，跳过"));
                continue;
            }
            invoiceNo = invoiceNo.trim();
            result.setTotalRows(result.getTotalRows() + 1);

            // 同批次重复
            if (seenInBatch.contains(invoiceNo)) {
                result.setSkipped(result.getSkipped() + 1);
                result.getErrors().add(new ImportResultVO.ImportError(sheet.getSheetName(), r + 1, invoiceNo, "批次内重复，跳过"));
                continue;
            }
            // 库中已存在
            if (invoiceMapper.countByInvoiceNo(companyId, invoiceNo) > 0) {
                result.setSkipped(result.getSkipped() + 1);
                result.getErrors().add(new ImportResultVO.ImportError(sheet.getSheetName(), r + 1, invoiceNo, "数电发票号码已存在，跳过"));
                continue;
            }
            try {
                Invoice inv = new Invoice();
                inv.setInvoiceNo(invoiceNo);
                inv.setInvoiceCode(getString(row, header, "发票代码"));
                inv.setInvoiceNumber(getString(row, header, "发票号码"));
                inv.setSellerTaxNo(getString(row, header, "销方识别号"));
                inv.setSellerName(getString(row, header, "销方名称"));
                inv.setBuyerTaxNo(getString(row, header, "购方识别号"));
                inv.setBuyerName(getString(row, header, "购买方名称"));
                inv.setInvoiceDate(getDateTime(row, header, "开票日期"));
                inv.setAmount(getDecimal(row, header, "金额"));
                inv.setTaxAmount(getDecimal(row, header, "税额"));
                inv.setTotalAmount(getDecimal(row, header, "价税合计"));
                inv.setInvoiceSource(getString(row, header, "发票来源"));
                inv.setInvoiceType(getString(row, header, "发票票种"));
                inv.setInvoiceStatus(getString(row, header, "发票状态"));
                inv.setIsPositive(parseBoolean(getString(row, header, "是否正数发票")));
                inv.setRiskLevel(getString(row, header, "发票风险等级"));
                inv.setIssuer(getString(row, header, "开票人"));
                inv.setRemark(getString(row, header, "备注"));
                inv.setCompanyId(companyId);

                seenInBatch.add(invoiceNo);
                pendingBatch.add(inv);
                result.setInserted(result.getInserted() + 1);

                if (pendingBatch.size() >= BATCH_SIZE) {
                    flushInvoices(pendingBatch, imported);
                    pendingBatch.clear();
                }
            } catch (Exception e) {
                result.setInserted(result.getInserted() - 0);
                result.setFailed(result.getFailed() + 1);
                result.getErrors().add(new ImportResultVO.ImportError(sheet.getSheetName(), r + 1, invoiceNo, "字段解析失败: " + e.getMessage()));
            }
        }
        if (!pendingBatch.isEmpty()) {
            flushInvoices(pendingBatch, imported);
            pendingBatch.clear();
        }
        return imported;
    }

    private void flushInvoices(List<Invoice> batch, Map<String, Invoice> imported) {
        for (Invoice inv : batch) {
            try {
                invoiceMapper.insert(inv);
                imported.put(inv.getInvoiceNo(), inv);
            } catch (Exception e) {
                // 唯一索引冲突等
                imported.remove(inv.getInvoiceNo());
            }
        }
    }

    private void importItems(Sheet sheet, Map<String, Invoice> importedInvoices, ImportResultVO result) {
        if (sheet == null) {
            return;
        }
        Map<String, Integer> header = readHeader(sheet.getRow(0));
        List<InvoiceItem> batch = new ArrayList<>();
        int lastRow = sheet.getLastRowNum();
        for (int r = 1; r <= lastRow; r++) {
            Row row = sheet.getRow(r);
            if (row == null || isBlankRow(row)) {
                continue;
            }
            String invoiceNo = getString(row, header, "数电发票号码");
            if (invoiceNo == null || invoiceNo.isBlank()) {
                continue;
            }
            invoiceNo = invoiceNo.trim();
            Invoice parent = importedInvoices.get(invoiceNo);
            if (parent == null) {
                // 主表未导入（已存在/重复/失败），明细不重复导入
                result.setItemSkipped(result.getItemSkipped() + 1);
                continue;
            }
            InvoiceItem it = new InvoiceItem();
            it.setInvoiceId(parent.getId());
            it.setInvoiceNo(invoiceNo);
            it.setTaxCategoryCode(getString(row, header, "税收分类编码"));
            it.setSpecialBusinessType(getString(row, header, "特定业务类型"));
            it.setGoodsName(getString(row, header, "货物或应税劳务名称"));
            it.setSpecModel(getString(row, header, "规格型号"));
            it.setUnit(getString(row, header, "单位"));
            it.setQuantity(scale2(getDecimal(row, header, "数量")));
            it.setUnitPrice(getDecimal(row, header, "单价"));
            it.setAmount(getDecimal(row, header, "金额"));
            it.setTaxRate(getString(row, header, "税率"));
            it.setTaxAmount(getDecimal(row, header, "税额"));
            batch.add(it);
            result.setItemInserted(result.getItemInserted() + 1);
            if (batch.size() >= BATCH_SIZE) {
                invoiceItemMapper.batchInsert(batch);
                batch.clear();
            }
        }
        if (!batch.isEmpty()) {
            invoiceItemMapper.batchInsert(batch);
            batch.clear();
        }
    }

    // ==================== 单元格解析辅助 ====================

    /**
     * 数量只保留小数点后两位（四舍五入）；
     * 单价不做位数限制，按 Excel 实际值导入（受 DECIMAL(18,6) 列精度约束）。
     */
    private BigDecimal scale2(BigDecimal value) {
        return value == null ? null : value.setScale(2, RoundingMode.HALF_UP);
    }

    private Map<String, Integer> readHeader(Row headerRow) {
        Map<String, Integer> map = new HashMap<>();
        if (headerRow == null) {
            return map;
        }
        for (Cell cell : headerRow) {
            String name = cell.getStringCellValue();
            if (name != null) {
                map.put(name.trim(), cell.getColumnIndex());
            }
        }
        return map;
    }

    private boolean isBlankRow(Row row) {
        for (Cell cell : row) {
            if (cell.getCellType() != CellType.BLANK) {
                String v = getCellString(cell);
                if (v != null && !v.isBlank()) {
                    return false;
                }
            }
        }
        return true;
    }

    private String getString(Row row, Map<String, Integer> header, String name) {
        Integer col = header.get(name);
        if (col == null) {
            return null;
        }
        Cell cell = row.getCell(col);
        String v = getCellString(cell);
        if (v == null || v.isBlank()) {
            return null;
        }
        return v.trim();
    }

    private String getCellString(Cell cell) {
        if (cell == null) {
            return null;
        }
        CellType type = cell.getCellType();
        switch (type) {
            case STRING:
                return cell.getStringCellValue();
            case NUMERIC:
                if (DateUtil.isCellDateFormatted(cell)) {
                    return cell.getLocalDateTimeCellValue().toString();
                }
                double d = cell.getNumericCellValue();
                if (d == Math.floor(d)) {
                    return String.valueOf((long) d);
                }
                return BigDecimal.valueOf(d).toPlainString();
            case BOOLEAN:
                return String.valueOf(cell.getBooleanCellValue());
            case FORMULA:
                try {
                    return cell.getStringCellValue();
                } catch (Exception e) {
                    return String.valueOf(cell.getNumericCellValue());
                }
            default:
                return null;
        }
    }

    private BigDecimal getDecimal(Row row, Map<String, Integer> header, String name) {
        Integer col = header.get(name);
        if (col == null) {
            return null;
        }
        Cell cell = row.getCell(col);
        if (cell == null) {
            return null;
        }
        CellType type = cell.getCellType();
        if (type == CellType.NUMERIC) {
            return BigDecimal.valueOf(cell.getNumericCellValue());
        }
        String s = getCellString(cell);
        if (s == null || s.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(s.replace(",", "").trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private LocalDateTime getDateTime(Row row, Map<String, Integer> header, String name) {
        Integer col = header.get(name);
        if (col == null) {
            return null;
        }
        Cell cell = row.getCell(col);
        if (cell == null) {
            return null;
        }
        CellType type = cell.getCellType();
        if (type == CellType.NUMERIC) {
            if (DateUtil.isCellDateFormatted(cell)) {
                return cell.getLocalDateTimeCellValue();
            }
            Date date = DateUtil.getJavaDate(cell.getNumericCellValue());
            return LocalDateTime.ofInstant(date.toInstant(), ZoneId.systemDefault());
        }
        String s = getCellString(cell);
        if (s == null || s.isBlank()) {
            return null;
        }
        s = s.trim();
        try {
            return LocalDateTime.parse(s.replace(' ', 'T'));
        } catch (Exception e) {
            try {
                return LocalDate.parse(s).atStartOfDay();
            } catch (Exception ex) {
                return null;
            }
        }
    }

    private Integer parseBoolean(String s) {
        if (s == null) {
            return null;
        }
        String v = s.trim();
        if ("是".equals(v) || "1".equals(v) || "true".equalsIgnoreCase(v)) {
            return 1;
        }
        if ("否".equals(v) || "0".equals(v) || "false".equalsIgnoreCase(v)) {
            return 0;
        }
        return null;
    }
}
