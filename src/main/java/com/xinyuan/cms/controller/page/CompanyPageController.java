package com.xinyuan.cms.controller.page;

import com.xinyuan.cms.service.CompanyService;
import com.xinyuan.cms.vo.CompanyVO;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * 公司中心与公司管理页面。
 */
@Controller
public class CompanyPageController {

    private final CompanyService companyService;

    public CompanyPageController(CompanyService companyService) {
        this.companyService = companyService;
    }

    @GetMapping("/companies")
    public String companyCenter(Model model) {
        model.addAttribute("pageTitle", "公司中心");
        model.addAttribute("companies", companyService.listMyCompanies());
        model.addAttribute("invitations", companyService.listMyInvitations());
        return "company/index";
    }

    /**
     * 当前公司管理入口：解析当前有效公司后跳转到对应的公司管理页。
     */
    @GetMapping("/companies/current")
    public String currentCompanyManagement() {
        CompanyVO current = companyService.getCurrentCompany();
        if (current == null) {
            return "redirect:/companies";
        }
        return "redirect:/companies/" + current.getId();
    }

    @GetMapping("/companies/{id}")
    public String companyDetail(@PathVariable Long id, Model model) {
        CompanyVO company = companyService.getCompany(id);
        model.addAttribute("company", company);
        model.addAttribute("members", companyService.listMembers(id));
        if (CompanyService.ROLE_ADMIN.equals(company.getRole())) {
            model.addAttribute("invitations", companyService.listCompanyInvitations(id));
        }
        model.addAttribute("pageTitle", company.getName() + " - 公司管理");
        return "company/detail";
    }
}
