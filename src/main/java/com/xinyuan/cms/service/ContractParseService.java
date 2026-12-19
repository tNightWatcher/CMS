package com.xinyuan.cms.service;

import com.xinyuan.cms.common.BusinessException;
import com.xinyuan.cms.common.ErrorCode;
import com.xinyuan.cms.dto.ContractParseVO;
import org.apache.poi.hwpf.HWPFDocument;
import org.apache.poi.hwpf.extractor.WordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 合同文件解析服务：支持 .doc 与 .docx，解析甲方、乙方、合同总金额、合同日期（签订日期）。
 */
@Service
public class ContractParseService {

    private static final Logger log = LoggerFactory.getLogger(ContractParseService.class);

    private static final Pattern DATE_PATTERN = Pattern.compile("(\\d{4})\\s*年\\s*(\\d{1,2})\\s*月\\s*(\\d{1,2})\\s*日");
    private static final Pattern MONEY_PATTERN = Pattern.compile("[-+]?[0-9][0-9,]*\\.?[0-9]*");

    public ContractParseVO parse(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            log.warn("解析合同失败：未选择文件");
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请选择要解析的合同文件");
        }
        String filename = file.getOriginalFilename();
        String lower = filename == null ? "" : filename.toLowerCase();
        if (!lower.endsWith(".doc") && !lower.endsWith(".docx")) {
            log.warn("解析合同失败：文件类型不支持, filename={}", filename);
            throw new BusinessException(ErrorCode.BAD_REQUEST, "仅支持 .doc / .docx 文件");
        }
        try (InputStream in = file.getInputStream()) {
            if (lower.endsWith(".docx")) {
                return parseDocx(in);
            } else {
                return parseDoc(in);
            }
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("解析合同失败：文件解析异常, filename={}", filename, e);
            throw new BusinessException(ErrorCode.FILE_PARSE_FAILED, "合同文件解析失败: " + e.getMessage());
        }
    }

    // ==================== .docx ====================

    private ContractParseVO parseDocx(InputStream in) throws Exception {
        ContractParseVO vo = new ContractParseVO();
        try (XWPFDocument doc = new XWPFDocument(in)) {
            List<String> lines = new ArrayList<>();
            for (XWPFParagraph p : doc.getParagraphs()) {
                String text = p.getText();
                if (text != null && !text.isBlank()) {
                    lines.add(text);
                }
            }
            // 甲方 / 乙方
            for (String line : lines) {
                if (vo.getPartyA() == null && line.contains("甲方")) {
                    vo.setPartyA(extractParty(line, "甲方"));
                }
                if (vo.getPartyB() == null && line.contains("乙方") && !line.contains("乙方（盖章）") && !line.contains("乙方(盖章)")) {
                    vo.setPartyB(extractParty(line, "乙方"));
                }
            }
            // 合同日期：优先落款日期（日期：），其次条款中的签订日期
            vo.setContractDate(extractSignDate(lines));
            // 合同总金额：取标的物表格「合计」行
            for (XWPFTable table : doc.getTables()) {
                BigDecimal total = extractTotalFromTable(table);
                if (total != null) {
                    vo.setTotalAmount(total);
                    break;
                }
            }
        }
        addWarnings(vo);
        return vo;
    }

    // ==================== .doc ====================

    private ContractParseVO parseDoc(InputStream in) throws Exception {
        ContractParseVO vo = new ContractParseVO();
        try (HWPFDocument doc = new HWPFDocument(in); WordExtractor extractor = new WordExtractor(doc)) {
            String[] paragraphs = extractor.getParagraphText();
            List<String> lines = new ArrayList<>();
            for (String p : paragraphs) {
                if (p == null) {
                    continue;
                }
                String text = p.replace("\r", "").replace("\u0007", "").trim();
                if (!text.isEmpty()) {
                    lines.add(text);
                }
            }
            for (String line : lines) {
                if (vo.getPartyA() == null && line.contains("甲方")) {
                    vo.setPartyA(extractParty(line, "甲方"));
                }
                if (vo.getPartyB() == null && line.contains("乙方") && !line.contains("乙方（盖章）") && !line.contains("乙方(盖章)")) {
                    vo.setPartyB(extractParty(line, "乙方"));
                }
            }
            vo.setContractDate(extractSignDate(lines));
            // .doc 表格以制表符分隔，尝试从行中查找「合计」行金额
            for (String line : lines) {
                if (line.contains("合计") && !line.contains("合计（人民币）")) {
                    BigDecimal total = extractTotalFromTextLine(line);
                    if (total != null) {
                        vo.setTotalAmount(total);
                        break;
                    }
                }
            }
        }
        addWarnings(vo);
        return vo;
    }

    // ==================== 解析辅助 ====================

    private String extractParty(String line, String key) {
        // 形如：甲方 (卖方）: 北京顺兴鑫源食品有限公司  或 甲方（卖方）：xxx
        String s = line.replace("\u00a0", " ").trim();
        int idx = s.indexOf(key);
        if (idx < 0) {
            return null;
        }
        s = s.substring(idx + key.length());
        // 去掉括号说明，如 (卖方）/（卖方）
        s = s.replaceAll("^[（(][^）)]*[）)]", "");
        // 去掉冒号
        s = s.replaceFirst("^[：:\\s]+", "");
        s = s.trim();
        if (s.isEmpty()) {
            return null;
        }
        // 去掉落款中的「（盖章）」
        s = s.replaceAll("[（(]盖章[）)]", "").trim();
        return s.isEmpty() ? null : s;
    }

    private LocalDate extractSignDate(List<String> lines) {
        // 1. 落款「日期：xxxx年x月x日」
        for (String line : lines) {
            if (line.contains("日期")) {
                LocalDate d = parseDate(line);
                if (d != null) {
                    return d;
                }
            }
        }
        // 2. 条款中的「签订日期」
        for (String line : lines) {
            if (line.contains("签订")) {
                LocalDate d = parseDate(line);
                if (d != null) {
                    return d;
                }
            }
        }
        return null;
    }

    private LocalDate parseDate(String text) {
        if (text == null) {
            return null;
        }
        Matcher m = DATE_PATTERN.matcher(text);
        if (m.find()) {
            int y = Integer.parseInt(m.group(1));
            int mo = Integer.parseInt(m.group(2));
            int d = Integer.parseInt(m.group(3));
            try {
                return LocalDate.of(y, mo, d);
            } catch (Exception e) {
                return null;
            }
        }
        return null;
    }

    private BigDecimal extractTotalFromTable(XWPFTable table) {
        for (XWPFTableRow row : table.getRows()) {
            List<XWPFTableCell> cells = row.getTableCells();
            if (cells.isEmpty()) {
                continue;
            }
            String first = cells.get(0).getText();
            if (first != null && first.trim().equals("合计")) {
                // 取该行最后一个非空数值单元格
                for (int i = cells.size() - 1; i >= 0; i--) {
                    String text = cells.get(i).getText();
                    BigDecimal v = parseMoney(text);
                    if (v != null) {
                        return v;
                    }
                }
            }
        }
        return null;
    }

    private BigDecimal extractTotalFromTextLine(String line) {
        // 取行中最后一个数字
        Matcher m = MONEY_PATTERN.matcher(line);
        BigDecimal last = null;
        while (m.find()) {
            String s = m.group().replace(",", "");
            try {
                last = new BigDecimal(s);
            } catch (NumberFormatException ignored) {
            }
        }
        return last;
    }

    private BigDecimal parseMoney(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        Matcher m = MONEY_PATTERN.matcher(text.trim());
        if (m.find()) {
            try {
                return new BigDecimal(m.group().replace(",", ""));
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    private void addWarnings(ContractParseVO vo) {
        if (vo.getPartyA() == null || vo.getPartyA().isBlank()) {
            vo.getWarnings().add("未解析到甲方");
        }
        if (vo.getPartyB() == null || vo.getPartyB().isBlank()) {
            vo.getWarnings().add("未解析到乙方");
        }
        if (vo.getTotalAmount() == null) {
            vo.getWarnings().add("未解析到合同总金额（合计行）");
        }
        if (vo.getContractDate() == null) {
            vo.getWarnings().add("未解析到合同签订日期");
        }
    }
}
