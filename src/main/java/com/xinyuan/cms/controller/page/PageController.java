package com.xinyuan.cms.controller.page;

import com.xinyuan.cms.common.PageResult;
import com.xinyuan.cms.config.UiProperties;
import com.xinyuan.cms.dto.ContractDTO;
import com.xinyuan.cms.dto.InvoiceDTO;
import com.xinyuan.cms.dto.InvoiceItemDTO;
import com.xinyuan.cms.entity.Contract;
import com.xinyuan.cms.entity.Invoice;
import com.xinyuan.cms.enums.ContractStatus;
import com.xinyuan.cms.enums.MenuKey;
import com.xinyuan.cms.mapper.ContractMapper;
import com.xinyuan.cms.mapper.InvoiceMapper;
import com.xinyuan.cms.service.CompanyService;
import com.xinyuan.cms.service.ContractService;
import com.xinyuan.cms.service.InvoiceService;
import com.xinyuan.cms.service.MenuService;
import com.xinyuan.cms.service.MessageService;
import com.xinyuan.cms.vo.ContractDetailVO;
import com.xinyuan.cms.vo.InvoiceDetailVO;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * 页面控制器：只做「调用 service + 返回视图名」，不重复实现业务逻辑。
 * <p>页面只负责渲染；业务逻辑与接口层（/api/**）共用同一套 service。</p>
 */
@Controller
public class PageController {

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DATE_TIME_INPUT_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

    private final InvoiceService invoiceService;
    private final ContractService contractService;
    private final CompanyService companyService;
    private final MessageService messageService;
    private final MenuService menuService;
    private final UiProperties uiProperties;

    public PageController(InvoiceService invoiceService,
                          ContractService contractService,
                          CompanyService companyService,
                          MessageService messageService,
                          MenuService menuService,
                          UiProperties uiProperties) {
        this.invoiceService = invoiceService;
        this.contractService = contractService;
        this.companyService = companyService;
        this.messageService = messageService;
        this.menuService = menuService;
        this.uiProperties = uiProperties;
    }

    // ==================== 首页 ====================

    /**
     * 工作台外壳：左侧菜单 + 右侧页签区。
     * <p>首页「工作台」以固定的不可关闭页签形式展示，内容由 {@code /home} 通过页签 iframe 加载。</p>
     */
    @GetMapping("/")
    public String index(Model model) {
        prepareShell(model, MenuKey.DASHBOARD.getKey(), "工作台", "");
        return "index";
    }

    /**
     * 工作台首页（显式地址，便于从其它页面跳回）。
     */
    @GetMapping("/index")
    public String indexAlias(Model model) {
        return index(model);
    }

    /**
     * 工作台首页内容：作为「工作台」固定页签的 iframe 目标，
     * 仅返回内容区（不含左侧菜单 / 顶栏外壳），统计信息由 {@code /} 与本页共用 service 提供。
     */
    @GetMapping("/home")
    public String home(Model model) {
        model.addAttribute("invoiceTotal", invoiceService.countByCurrentCompany());
        model.addAttribute("contractTotal", contractService.countByCurrentCompany());
        model.addAttribute("linkedInvoiceCount", invoiceService.countLinkedByCurrentCompany());
        return "home";
    }

    // ==================== 页签框架入口 ====================

    /**
     * 页签入口页：/workspace 由工作台主框架承载，
     * 前端从 #cmsMaxTabs 读取页签上限，并按需打开页签。
     * 直接访问 /workspace?url=/invoices 时，自动打开对应业务页签。
     */
    @GetMapping("/workspace")
    public String workspace(@RequestParam(required = false) String url, Model model) {
        prepareShell(model, null, "工作台", "");
        model.addAttribute("initialUrl", url == null || url.isBlank() ? "" : url);
        return "workspace";
    }

    // ==================== 发票页面 ====================

    @GetMapping("/invoices")
    public String invoiceList(
            @RequestParam(required = false) String invoiceNo,
            @RequestParam(required = false) BigDecimal totalAmountMin,
            @RequestParam(required = false) BigDecimal totalAmountMax,
            @RequestParam(required = false) LocalDate invoiceDateStart,
            @RequestParam(required = false) LocalDate invoiceDateEnd,
            @RequestParam(required = false) String buyerName,
            @RequestParam(required = false) String sellerName,
            @RequestParam(required = false) String invoiceType,
            @RequestParam(required = false) String invoiceStatus,
            @RequestParam(required = false) String issuer,
            @RequestParam(required = false) String contractStatus,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            Model model) {

        InvoiceMapper.InvoiceQuery query = new InvoiceMapper.InvoiceQuery();
        query.setInvoiceNo(trimToNull(invoiceNo));
        query.setTotalAmountMin(totalAmountMin);
        query.setTotalAmountMax(totalAmountMax);
        query.setInvoiceDateStart(invoiceDateStart == null ? null : invoiceDateStart.atStartOfDay());
        query.setInvoiceDateEnd(invoiceDateEnd == null ? null : invoiceDateEnd.atTime(23, 59, 59));
        query.setBuyerName(trimToNull(buyerName));
        query.setSellerName(trimToNull(sellerName));
        query.setInvoiceType(trimToNull(invoiceType));
        query.setInvoiceStatus(trimToNull(invoiceStatus));
        query.setIssuer(trimToNull(issuer));
        query.setContractStatus(trimToNull(contractStatus));

        PageResult<Invoice> result = invoiceService.page(query, page, normalizeSize(size));

        model.addAttribute("page", result);
        model.addAttribute("totalPages", totalPages(result));
        model.addAttribute("q", query);
        model.addAttribute("invoiceNo", invoiceNo);
        model.addAttribute("totalAmountMin", totalAmountMin);
        model.addAttribute("totalAmountMax", totalAmountMax);
        model.addAttribute("invoiceDateStart", invoiceDateStart);
        model.addAttribute("invoiceDateEnd", invoiceDateEnd);
        model.addAttribute("buyerName", buyerName);
        model.addAttribute("sellerName", sellerName);
        model.addAttribute("invoiceType", invoiceType);
        model.addAttribute("invoiceStatus", invoiceStatus);
        model.addAttribute("issuer", issuer);
        model.addAttribute("contractStatus", contractStatus);
        prepareShell(model, MenuKey.INVOICE_LIST.getKey(), "发票管理", "查询、编辑与导入发票");
        return "invoice/list";
    }

    @GetMapping("/invoices/new")
    public String invoiceNew(Model model) {
        InvoiceDTO dto = new InvoiceDTO();
        dto.setIsPositive(Boolean.TRUE);
        model.addAttribute("invoice", dto);
        model.addAttribute("invoiceDateText", "");
        model.addAttribute("items", new ArrayList<InvoiceItemDTO>());
        model.addAttribute("editing", false);
        prepareShell(model, MenuKey.INVOICE_NEW.getKey(), "新增发票", "手工录入一张发票");
        return "invoice/form";
    }

    @GetMapping("/invoices/{id}/edit")
    public String invoiceEdit(@PathVariable Long id, Model model) {
        InvoiceDetailVO detail = invoiceService.getDetail(id);
        InvoiceDTO dto = new InvoiceDTO();
        dto.setInvoiceNo(detail.getInvoiceNo());
        dto.setInvoiceCode(detail.getInvoiceCode());
        dto.setInvoiceNumber(detail.getInvoiceNumber());
        dto.setSellerTaxNo(detail.getSellerTaxNo());
        dto.setSellerName(detail.getSellerName());
        dto.setBuyerTaxNo(detail.getBuyerTaxNo());
        dto.setBuyerName(detail.getBuyerName());
        dto.setInvoiceDate(detail.getInvoiceDate());
        dto.setAmount(detail.getAmount());
        dto.setTaxAmount(detail.getTaxAmount());
        dto.setTotalAmount(detail.getTotalAmount());
        dto.setInvoiceSource(detail.getInvoiceSource());
        dto.setInvoiceType(detail.getInvoiceType());
        dto.setInvoiceStatus(detail.getInvoiceStatus());
        dto.setIsPositive(detail.getIsPositive() == null ? null : detail.getIsPositive() == 1);
        dto.setRiskLevel(detail.getRiskLevel());
        dto.setIssuer(detail.getIssuer());
        dto.setRemark(detail.getRemark());

        List<InvoiceItemDTO> items = new ArrayList<>();
        if (detail.getItems() != null) {
            for (com.xinyuan.cms.entity.InvoiceItem it : detail.getItems()) {
                InvoiceItemDTO d = new InvoiceItemDTO();
                d.setTaxCategoryCode(it.getTaxCategoryCode());
                d.setSpecialBusinessType(it.getSpecialBusinessType());
                d.setGoodsName(it.getGoodsName());
                d.setSpecModel(it.getSpecModel());
                d.setUnit(it.getUnit());
                d.setQuantity(it.getQuantity());
                d.setUnitPrice(it.getUnitPrice());
                d.setAmount(it.getAmount());
                d.setTaxRate(it.getTaxRate());
                d.setTaxAmount(it.getTaxAmount());
                items.add(d);
            }
        }

        model.addAttribute("invoice", dto);
        model.addAttribute("invoiceDateText", detail.getInvoiceDate() == null
                ? "" : detail.getInvoiceDate().format(DATE_TIME_INPUT_FORMATTER));
        model.addAttribute("items", items);
        model.addAttribute("editing", true);
        model.addAttribute("invoiceId", id);
        model.addAttribute("detail", detail);
        model.addAttribute("contractStatusLabel",
                detail.getContract() == null ? "" : ContractStatus.labelOf(detail.getContract().getStatus()));
        prepareShell(model, MenuKey.INVOICE_LIST.getKey(), "编辑发票", "数电发票号码不可修改");
        return "invoice/form";
    }

    @PostMapping("/invoices/save")
    public String invoiceSave(@RequestParam(required = false) Long id,
                              @RequestParam String invoiceNo,
                              @RequestParam(required = false) String invoiceCode,
                              @RequestParam(required = false) String invoiceNumber,
                              @RequestParam(required = false) String sellerTaxNo,
                              @RequestParam(required = false) String sellerName,
                              @RequestParam(required = false) String buyerTaxNo,
                              @RequestParam(required = false) String buyerName,
                              @RequestParam(required = false) String invoiceDate,
                              @RequestParam(required = false) BigDecimal amount,
                              @RequestParam(required = false) BigDecimal taxAmount,
                              @RequestParam(required = false) BigDecimal totalAmount,
                              @RequestParam(required = false) String invoiceSource,
                              @RequestParam(required = false) String invoiceType,
                              @RequestParam(required = false) String invoiceStatus,
                              @RequestParam(required = false) String isPositive,
                              @RequestParam(required = false) String riskLevel,
                              @RequestParam(required = false) String issuer,
                              @RequestParam(required = false) String remark,
                              @RequestParam(required = false) List<String> itemGoodsName,
                              @RequestParam(required = false) List<String> itemSpecModel,
                              @RequestParam(required = false) List<String> itemUnit,
                              @RequestParam(required = false) List<String> itemQuantity,
                              @RequestParam(required = false) List<String> itemUnitPrice,
                              @RequestParam(required = false) List<String> itemAmount,
                              @RequestParam(required = false) List<String> itemTaxRate,
                              @RequestParam(required = false) List<String> itemTaxAmount,
                              @RequestParam(required = false) List<String> itemTaxCategoryCode,
                              @RequestParam(required = false) List<String> itemSpecialBusinessType) {

        InvoiceDTO dto = new InvoiceDTO();
        dto.setInvoiceNo(invoiceNo);
        dto.setInvoiceCode(trimToNull(invoiceCode));
        dto.setInvoiceNumber(trimToNull(invoiceNumber));
        dto.setSellerTaxNo(trimToNull(sellerTaxNo));
        dto.setSellerName(trimToNull(sellerName));
        dto.setBuyerTaxNo(trimToNull(buyerTaxNo));
        dto.setBuyerName(trimToNull(buyerName));
        dto.setInvoiceDate(parseDateTime(invoiceDate));
        dto.setAmount(amount);
        dto.setTaxAmount(taxAmount);
        dto.setTotalAmount(totalAmount);
        dto.setInvoiceSource(trimToNull(invoiceSource));
        dto.setInvoiceType(trimToNull(invoiceType));
        dto.setInvoiceStatus(trimToNull(invoiceStatus));
        dto.setIsPositive(parseBoolean(isPositive));
        dto.setRiskLevel(trimToNull(riskLevel));
        dto.setIssuer(trimToNull(issuer));
        dto.setRemark(trimToNull(remark));
        dto.setItems(buildItems(itemGoodsName, itemSpecModel, itemUnit, itemQuantity, itemUnitPrice,
                itemAmount, itemTaxRate, itemTaxAmount, itemTaxCategoryCode, itemSpecialBusinessType));

        if (id == null) {
            Invoice created = invoiceService.create(dto);
            return "redirect:/invoices/" + created.getId();
        } else {
            invoiceService.update(id, dto);
            return "redirect:/invoices/" + id;
        }
    }

    @GetMapping("/invoices/{id}")
    public String invoiceDetail(@PathVariable Long id, Model model) {
        InvoiceDetailVO detail = invoiceService.getDetail(id);
        model.addAttribute("invoice", detail);
        model.addAttribute("contractStatusLabel",
                detail.getContract() == null ? "" : ContractStatus.labelOf(detail.getContract().getStatus()));
        prepareShell(model, MenuKey.INVOICE_LIST.getKey(), "发票详情", "发票信息、商品明细与关联合同");
        return "invoice/detail";
    }

    @PostMapping("/invoices/{id}/delete")
    public String invoiceDelete(@PathVariable Long id) {
        invoiceService.delete(id);
        return "redirect:/invoices";
    }

    @PostMapping("/invoices/{id}/contract/link")
    public String invoiceLinkContract(@PathVariable Long id, @RequestParam Long contractId) {
        invoiceService.linkContract(id, contractId);
        return "redirect:/invoices/" + id;
    }

    @PostMapping("/invoices/{id}/contract/unlink")
    public String invoiceUnlinkContract(@PathVariable Long id) {
        invoiceService.unlinkContract(id);
        return "redirect:/invoices/" + id;
    }

    @GetMapping("/invoices/import")
    public String invoiceImportPage(Model model) {
        prepareShell(model, MenuKey.INVOICE_IMPORT.getKey(), "批量导入", "上传 Excel 批量导入发票");
        return "invoice/import";
    }

    // ==================== 合同页面 ====================

    @GetMapping("/contracts")
    public String contractList(
            @RequestParam(required = false) String partyA,
            @RequestParam(required = false) String partyB,
            @RequestParam(required = false) BigDecimal totalAmountMin,
            @RequestParam(required = false) BigDecimal totalAmountMax,
            @RequestParam(required = false) LocalDate contractDateStart,
            @RequestParam(required = false) LocalDate contractDateEnd,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String linkedInvoiceStatus,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            Model model) {

        ContractMapper.ContractQuery query = new ContractMapper.ContractQuery();
        query.setPartyA(trimToNull(partyA));
        query.setPartyB(trimToNull(partyB));
        query.setTotalAmountMin(totalAmountMin);
        query.setTotalAmountMax(totalAmountMax);
        query.setContractDateStart(contractDateStart);
        query.setContractDateEnd(contractDateEnd);
        query.setStatus(trimToNull(status));
        query.setLinkedInvoiceStatus(trimToNull(linkedInvoiceStatus));

        PageResult<Contract> result = contractService.page(query, page, normalizeSize(size));

        model.addAttribute("page", result);
        model.addAttribute("totalPages", totalPages(result));
        model.addAttribute("partyA", partyA);
        model.addAttribute("partyB", partyB);
        model.addAttribute("totalAmountMin", totalAmountMin);
        model.addAttribute("totalAmountMax", totalAmountMax);
        model.addAttribute("contractDateStart", contractDateStart);
        model.addAttribute("contractDateEnd", contractDateEnd);
        model.addAttribute("status", status);
        model.addAttribute("linkedInvoiceStatus", linkedInvoiceStatus);
        model.addAttribute("statuses", ContractStatus.values());
        prepareShell(model, MenuKey.CONTRACT_LIST.getKey(), "合同管理", "合同台账与盖章附件");
        return "contract/list";
    }

    @GetMapping("/contracts/new")
    public String contractNew(Model model) {
        model.addAttribute("contract", new ContractDTO());
        model.addAttribute("contractId", null);
        model.addAttribute("editing", false);
        model.addAttribute("statuses", ContractStatus.values());
        prepareShell(model, MenuKey.CONTRACT_NEW.getKey(), "新增合同", "上传合同文件自动解析并录入");
        return "contract/form";
    }

    @GetMapping("/contracts/{id}/edit")
    public String contractEdit(@PathVariable Long id, Model model) {
        ContractDetailVO detail = contractService.getDetail(id);
        ContractDTO dto = new ContractDTO();
        dto.setPartyA(detail.getPartyA());
        dto.setPartyB(detail.getPartyB());
        dto.setTotalAmount(detail.getTotalAmount());
        dto.setContractDate(detail.getContractDate());
        dto.setStatus(detail.getStatus());
        model.addAttribute("contract", dto);
        model.addAttribute("detail", detail);
        model.addAttribute("contractId", id);
        model.addAttribute("editing", true);
        model.addAttribute("statuses", ContractStatus.values());
        prepareShell(model, MenuKey.CONTRACT_LIST.getKey(), "编辑合同", "修改合同信息与状态");
        return "contract/form";
    }

    @PostMapping("/contracts/save")
    public String contractSave(@RequestParam(required = false) Long id,
                               @RequestParam String partyA,
                               @RequestParam String partyB,
                               @RequestParam BigDecimal totalAmount,
                               @RequestParam LocalDate contractDate,
                               @RequestParam(required = false) String status) {
        ContractDTO dto = new ContractDTO();
        dto.setPartyA(partyA);
        dto.setPartyB(partyB);
        dto.setTotalAmount(totalAmount);
        dto.setContractDate(contractDate);
        dto.setStatus(status);

        if (id == null) {
            Contract created = contractService.create(dto);
            return "redirect:/contracts/" + created.getId();
        } else {
            contractService.update(id, dto);
            return "redirect:/contracts/" + id;
        }
    }

    @GetMapping("/contracts/{id}")
    public String contractDetail(@PathVariable Long id, Model model) {
        ContractDetailVO detail = contractService.getDetail(id);
        model.addAttribute("contract", detail);
        model.addAttribute("statusLabel", ContractStatus.labelOf(detail.getStatus()));
        prepareShell(model, MenuKey.CONTRACT_LIST.getKey(), "合同详情", "合同信息、盖章附件与关联发票");
        return "contract/detail";
    }

    @PostMapping("/contracts/{id}/delete")
    public String contractDelete(@PathVariable Long id) {
        contractService.delete(id);
        return "redirect:/contracts";
    }

    // ==================== 辅助方法 ====================

    /**
     * 页签上限由配置项 app.ui.max-tabs 决定，所有页面都可读取。
     */
    @ModelAttribute("maxTabs")
    public int maxTabs() {
        return uiProperties.effectiveMaxTabs();
    }

    /**
     * 为工作台框架准备公共模型属性：左侧菜单、当前菜单高亮、页面标题。
     * 业务页面（iframe 内）只用于高亮与标题，主框架（index / workspace）还会渲染菜单。
     */
    private void prepareShell(Model model, String activeMenu, String pageTitle, String pageSubtitle) {
        model.addAttribute("menuGroups", menuService.buildMenuGroups(activeMenu));
        model.addAttribute("activeMenu", activeMenu);
        model.addAttribute("pageTitle", pageTitle);
        model.addAttribute("pageSubtitle", pageSubtitle);
        model.addAttribute("pageSizeMax", uiProperties.effectivePageSizeMax());
        model.addAttribute("myCompanies", companyService.listMyCompanies());
        model.addAttribute("unreadMessageCount", messageService.countUnread());
    }

    /**
     * 规范化分页条数：允许手动输入任意正整数（1 ~ pageSizeMax），
     * 非法值（≤0）回退默认条数，超过上限按上限处理。
     */
    private int normalizeSize(int size) {
        if (size < 1) {
            return uiProperties.effectivePageSizeDefault();
        }
        int max = uiProperties.effectivePageSizeMax();
        return Math.min(size, max);
    }

    private int totalPages(PageResult<?> page) {
        if (page.getSize() <= 0) {
            return 1;
        }
        long total = page.getTotal();
        int totalPages = (int) ((total + page.getSize() - 1) / page.getSize());
        return Math.max(totalPages, 1);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private Boolean parseBoolean(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return "true".equalsIgnoreCase(value) || "1".equals(value) || "是".equals(value);
    }

    private LocalDateTime parseDateTime(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String text = value.trim().replace(' ', 'T');
        try {
            if (text.length() == 10) {
                return LocalDate.parse(text).atStartOfDay();
            }
            if (text.length() == 16) {
                return LocalDateTime.parse(text, DATE_TIME_INPUT_FORMATTER);
            }
            return LocalDateTime.parse(text);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private BigDecimal parseDecimal(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(value.trim().replace(",", ""));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private List<InvoiceItemDTO> buildItems(List<String> goodsNames, List<String> specModels,
                                            List<String> units, List<String> quantities,
                                            List<String> unitPrices, List<String> amounts,
                                            List<String> taxRates, List<String> taxAmounts,
                                            List<String> taxCategoryCodes, List<String> specialBusinessTypes) {
        List<InvoiceItemDTO> items = new ArrayList<>();
        if (goodsNames == null || goodsNames.isEmpty()) {
            return items;
        }
        for (int i = 0; i < goodsNames.size(); i++) {
            String goodsName = goodsNames.get(i);
            if (goodsName == null || goodsName.isBlank()) {
                continue;
            }
            InvoiceItemDTO item = new InvoiceItemDTO();
            item.setGoodsName(goodsName.trim());
            item.setSpecModel(at(specModels, i));
            item.setUnit(at(units, i));
            item.setQuantity(parseDecimal(at(quantities, i)));
            item.setUnitPrice(parseDecimal(at(unitPrices, i)));
            item.setAmount(parseDecimal(at(amounts, i)));
            item.setTaxRate(at(taxRates, i));
            item.setTaxAmount(parseDecimal(at(taxAmounts, i)));
            item.setTaxCategoryCode(at(taxCategoryCodes, i));
            item.setSpecialBusinessType(at(specialBusinessTypes, i));
            items.add(item);
        }
        return items;
    }

    private String at(List<String> list, int index) {
        if (list == null || index >= list.size()) {
            return null;
        }
        String value = list.get(index);
        return value == null || value.isBlank() ? null : value.trim();
    }
}
