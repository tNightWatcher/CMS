package com.xinyuan.cms.controller.api;

import com.xinyuan.cms.common.Result;
import com.xinyuan.cms.dto.CompanyNameDTO;
import com.xinyuan.cms.dto.InviteMemberDTO;
import com.xinyuan.cms.dto.SwitchCompanyDTO;
import com.xinyuan.cms.dto.TransferAdminDTO;
import com.xinyuan.cms.service.CompanyService;
import com.xinyuan.cms.vo.CompanyInvitationVO;
import com.xinyuan.cms.vo.CompanyMemberVO;
import com.xinyuan.cms.vo.CompanyVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 公司、成员与邀请接口（/api/companies）。
 */
@RestController
@RequestMapping("/api/companies")
public class CompanyApiController {

    private final CompanyService companyService;

    public CompanyApiController(CompanyService companyService) {
        this.companyService = companyService;
    }

    @GetMapping
    public Result<List<CompanyVO>> myCompanies() {
        return Result.ok(companyService.listMyCompanies());
    }

    @GetMapping("/current")
    public Result<CompanyVO> currentCompany() {
        return Result.ok(companyService.getCurrentCompany());
    }

    @PostMapping
    public Result<CompanyVO> create(@Valid @RequestBody CompanyNameDTO dto) {
        return Result.ok(companyService.createCompany(dto.getName()));
    }

    @PutMapping("/current")
    public Result<CompanyVO> switchCompany(@Valid @RequestBody SwitchCompanyDTO dto) {
        return Result.ok(companyService.switchCompany(dto.getCompanyId()));
    }

    @GetMapping("/{id}")
    public Result<CompanyVO> detail(@PathVariable Long id) {
        return Result.ok(companyService.getCompany(id));
    }

    @PutMapping("/{id}")
    public Result<CompanyVO> rename(@PathVariable Long id, @Valid @RequestBody CompanyNameDTO dto) {
        return Result.ok(companyService.renameCompany(id, dto.getName()));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        companyService.deleteCompany(id);
        return Result.ok();
    }

    @GetMapping("/{id}/members")
    public Result<List<CompanyMemberVO>> members(@PathVariable Long id) {
        return Result.ok(companyService.listMembers(id));
    }

    @DeleteMapping("/{id}/members/{userId}")
    public Result<Void> removeMember(@PathVariable Long id, @PathVariable Long userId) {
        companyService.removeMember(id, userId);
        return Result.ok();
    }

    @DeleteMapping("/{id}/membership")
    public Result<Void> leave(@PathVariable Long id) {
        companyService.leaveCompany(id);
        return Result.ok();
    }

    @PutMapping("/{id}/admin")
    public Result<CompanyVO> transferAdmin(@PathVariable Long id, @Valid @RequestBody TransferAdminDTO dto) {
        return Result.ok(companyService.transferAdmin(id, dto.getUserId()));
    }

    @GetMapping("/{id}/invitations")
    public Result<List<CompanyInvitationVO>> companyInvitations(@PathVariable Long id) {
        return Result.ok(companyService.listCompanyInvitations(id));
    }

    @PostMapping("/{id}/invitations")
    public Result<CompanyInvitationVO> invite(@PathVariable Long id, @Valid @RequestBody InviteMemberDTO dto) {
        return Result.ok(companyService.inviteMember(id, dto.getAccount()));
    }

    @DeleteMapping("/{id}/invitations/{invitationId}")
    public Result<Void> cancelInvitation(@PathVariable Long id, @PathVariable Long invitationId) {
        companyService.cancelInvitation(id, invitationId);
        return Result.ok();
    }

    @GetMapping("/invitations/mine")
    public Result<List<CompanyInvitationVO>> myInvitations() {
        return Result.ok(companyService.listMyInvitations());
    }

    @PostMapping("/invitations/{invitationId}/accept")
    public Result<CompanyInvitationVO> acceptInvitation(@PathVariable Long invitationId) {
        return Result.ok(companyService.respondInvitation(invitationId, true));
    }

    @PostMapping("/invitations/{invitationId}/reject")
    public Result<CompanyInvitationVO> rejectInvitation(@PathVariable Long invitationId) {
        return Result.ok(companyService.respondInvitation(invitationId, false));
    }
}
