package com.xinyuan.cms;

import com.xinyuan.cms.security.AuthContext;
import com.xinyuan.cms.entity.Contract;
import com.xinyuan.cms.dto.ContractDTO;
import com.xinyuan.cms.enums.ContractStatus;
import com.xinyuan.cms.service.MenuService;
import com.xinyuan.cms.vo.ContractDetailVO;
import com.xinyuan.cms.vo.CompanyInvitationVO;
import com.xinyuan.cms.vo.CompanyMemberVO;
import com.xinyuan.cms.vo.CompanyVO;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 轻量模板渲染测试，不启动 Spring 容器与数据库。
 */
class TemplateRenderTest {

    @Test
    void companyCenterTemplate_shouldRenderWithoutErrors() {
        Map<String, Object> variables = baseVariables("公司中心");
        CompanyVO company = company();
        variables.put("companies", List.of(company));
        String html = render("company/index", variables, "/companies");

        assertTrue(html.contains("公司中心"));
        assertTrue(html.contains("盛源食品有限公司"));
        assertTrue(html.contains("company.js"));
        assertFalse(html.contains("公司名称 / ID"));
    }

    @Test
    void companyManagementTemplate_shouldRenderAdminActions() {
        Map<String, Object> variables = baseVariables("盛源食品有限公司 - 公司管理");
        variables.put("currentUser", new AuthContext.CurrentUser(100L, "alice", "Alice", "13800138000",
                "/api/profile/avatar?v=x", "tok",
                new AuthContext.CompanyContext(10L, "盛源食品有限公司", "ADMIN", false)));
        variables.put("company", company());
        CompanyMemberVO member = new CompanyMemberVO();
        member.setUserId(200L);
        member.setUsername("zhangsan");
        member.setNickname("张三");
        member.setRole("MEMBER");
        member.setJoinedAt(LocalDateTime.now());
        variables.put("members", List.of(member));
        variables.put("invitations", List.of());

        String html = render("company/detail", variables, "/companies/10");

        assertTrue(html.contains("盛源食品有限公司"));
        assertTrue(html.contains("邀请成员"));
        assertTrue(html.contains("转让管理员"));
        assertTrue(html.contains("删除公司"));
        assertTrue(html.contains("张三"));
        assertFalse(html.contains("公司 ID"));
    }

    @Test
    void workspaceShell_shouldRenderCompanySwitcherAndMessageCenterMenu() {
        Map<String, Object> variables = baseVariables("工作台");
        variables.put("pageSubtitle", "");
        variables.put("maxTabs", 20);
        variables.put("menuGroups", new MenuService().buildMenuGroups(null));
        variables.put("unreadMessageCount", 2);
        variables.put("myCompanies", List.of(company()));
        AuthContext.CurrentUser user = new AuthContext.CurrentUser(100L, "alice", "Alice", "13800138000",
                "/api/profile/avatar?v=x", "tok",
                new AuthContext.CompanyContext(10L, "盛源食品有限公司", "ADMIN", false));
        variables.put("currentUser", user);

        String html = render("index", variables, "/");

        assertTrue(html.contains("data-company-option"));
        assertTrue(html.contains("盛源食品有限公司"));
        assertTrue(html.contains("headerCreateCompanyModal"));
        assertTrue(html.contains("data-message-unread-count"));
        assertTrue(html.contains("data-current-user-name"));
        assertTrue(html.contains("公司管理"));
        assertTrue(html.contains("公司中心"));
        assertTrue(html.contains("当前公司管理"));
        assertTrue(html.contains("data-sidebar-message-count"));
        assertTrue(html.contains("消息中心"));
        assertFalse(html.contains("ID <span"));
        assertFalse(html.contains("· ID"));
    }

    @Test
    void messageCenterTemplate_shouldRenderFiltersAndMessageScript() {
        Map<String, Object> variables = baseVariables("消息中心");

        String html = render("message/index", variables, "/messages");

        assertTrue(html.contains("消息中心"));
        assertTrue(html.contains("data-message-filter=\"all\""));
        assertTrue(html.contains("data-message-filter=\"unread\""));
        assertTrue(html.contains("message.js"));
        assertTrue(html.contains("全部标为已读"));
    }

    @Test
    void contractEditTemplate_shouldRenderInvoiceSelectionAndUnlinkActions() {
        Map<String, Object> variables = baseVariables("编辑合同");
        Contract contract = new Contract();
        contract.setId(3L);
        contract.setPartyA("甲方公司");
        contract.setPartyB("乙方公司");
        contract.setTotalAmount(new BigDecimal("1200.00"));
        contract.setContractDate(LocalDate.of(2026, 12, 30));
        contract.setStatus("INITIAL");
        ContractDetailVO detail = ContractDetailVO.from(contract, null);
        ContractDetailVO.InvoiceBrief invoice = new ContractDetailVO.InvoiceBrief();
        invoice.setId(41L);
        invoice.setInvoiceNo("NO-41");
        invoice.setBuyerName("购买方公司");
        invoice.setSellerName("销售方公司");
        invoice.setTotalAmount(new BigDecimal("1200.00"));
        invoice.setInvoiceDate(LocalDateTime.of(2026, 12, 30, 10, 0));
        detail.setInvoice(invoice);
        variables.put("editing", true);
        variables.put("contractId", 3L);
        variables.put("contract", contract);
        variables.put("statuses", List.of(ContractStatus.values()));
        variables.put("detail", detail);
        variables.put("csrfToken", "csrf-test");

        String html = render("contract/form", variables, "/contracts/3");

        assertTrue(html.contains("更换发票"));
        assertTrue(html.contains("取消关联"));
        assertTrue(html.contains("openInvoiceCandidates(3)"));
        assertTrue(html.contains("unlinkContractInvoice(3)"));
        assertTrue(html.contains("选择关联发票"));
        assertTrue(html.contains("价税合计下限"));
        assertTrue(html.contains("购买方名称"));
        assertTrue(html.contains("销售方名称"));
        assertTrue(html.contains("销售方公司"));
        assertTrue(html.contains("NO-41"));
    }

    @Test
    void contractNewTemplate_shouldRenderAttachmentBoxAndStatusSelect() {
        Map<String, Object> variables = baseVariables("新增合同");
        ContractDTO contract = new ContractDTO();
        contract.setStatus("INITIAL");
        variables.put("editing", false);
        variables.put("contractId", null);
        variables.put("contract", contract);
        variables.put("statuses", List.of(ContractStatus.values()));
        variables.put("csrfToken", "csrf-test");

        String html = render("contract/form", variables, "/contracts/new");

        assertTrue(html.contains("合同附件（每份合同至多一个）"));
        assertTrue(html.contains("id=\"newContractAttachment\""));
        assertTrue(html.contains("合同状态"));
        assertTrue(html.contains("保存合同时一并上传"));
        assertEquals(1, html.split("id=\"status\"", -1).length - 1);
        assertFalse(html.contains("openInvoiceCandidates(3)"));
    }

    private Map<String, Object> baseVariables(String pageTitle) {
        Map<String, Object> variables = new HashMap<>();
        variables.put("pageTitle", pageTitle);
        variables.put("assetVersion", "test");
        return variables;
    }

    private CompanyVO company() {
        CompanyVO company = new CompanyVO();
        company.setId(10L);
        company.setName("盛源食品有限公司");
        company.setRole("ADMIN");
        company.setDefaultCompany(false);
        company.setStatus("ACTIVE");
        company.setMemberCount(1L);
        company.setCurrent(true);
        return company;
    }

    private String render(String template, Map<String, Object> variables, String uri) {
        SpringTemplateEngine engine = new SpringTemplateEngine();
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode("HTML");
        resolver.setCharacterEncoding("UTF-8");
        engine.setTemplateResolver(resolver);

        MockServletContext servletContext = new MockServletContext();
        MockHttpServletRequest request = new MockHttpServletRequest(servletContext);
        request.setRequestURI(uri);
        MockHttpServletResponse response = new MockHttpServletResponse();
        JakartaServletWebApplication application = JakartaServletWebApplication.buildApplication(servletContext);
        WebContext context = new WebContext(application.buildExchange(request, response), Locale.CHINA, variables);
        return engine.process(template, context);
    }
}
