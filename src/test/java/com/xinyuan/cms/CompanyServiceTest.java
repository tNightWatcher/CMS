package com.xinyuan.cms;

import com.xinyuan.cms.common.BusinessException;
import com.xinyuan.cms.common.ErrorCode;
import com.xinyuan.cms.entity.Company;
import com.xinyuan.cms.entity.CompanyInvitation;
import com.xinyuan.cms.entity.CompanyMember;
import com.xinyuan.cms.entity.User;
import com.xinyuan.cms.mapper.CompanyInvitationMapper;
import com.xinyuan.cms.mapper.CompanyMapper;
import com.xinyuan.cms.mapper.CompanyMemberMapper;
import com.xinyuan.cms.mapper.UserMapper;
import com.xinyuan.cms.mapper.UserMessageMapper;
import com.xinyuan.cms.security.AuthContext;
import com.xinyuan.cms.service.CompanyService;
import com.xinyuan.cms.vo.CompanyInvitationVO;
import com.xinyuan.cms.vo.CompanyVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 公司、成员、邀请和管理员转让规则测试。
 */
@ExtendWith(MockitoExtension.class)
class CompanyServiceTest {

    @Mock
    private CompanyMapper companyMapper;
    @Mock
    private CompanyMemberMapper memberMapper;
    @Mock
    private CompanyInvitationMapper invitationMapper;
    @Mock
    private UserMapper userMapper;
    @Mock
    private UserMessageMapper messageMapper;
    @InjectMocks
    private CompanyService companyService;

    @BeforeEach
    void setUp() {
        loginAs(100L);
    }

    @AfterEach
    void tearDown() {
        AuthContext.clear();
    }

    private void loginAs(Long userId) {
        AuthContext.set(new AuthContext.CurrentUser(userId, "user" + userId, "用户" + userId, "tok"));
    }

    @Test
    void resolveActiveCompany_shouldFallbackToDefaultCompany() {
        User user = user(100L, 50L, 80L);
        CompanyVO defaultCompany = companyVO(50L, "ADMIN", true, false);
        when(userMapper.selectById(100L)).thenReturn(user);
        when(companyMapper.selectActiveCompanyForUser(80L, 100L)).thenReturn(null);
        when(companyMapper.selectActiveCompanyForUser(50L, 100L)).thenReturn(defaultCompany);

        CompanyVO active = companyService.resolveActiveCompany(100L);

        assertNotNull(active);
        assertEquals(50L, active.getId());
        verify(userMapper).updateCurrentCompany(100L, 50L);
    }

    @Test
    void createCompany_shouldCreateAdminAndSwitchCurrentCompany() {
        when(companyMapper.insert(any(Company.class))).thenAnswer(invocation -> {
            Company company = invocation.getArgument(0);
            company.setId(80L);
            return 1;
        });
        when(memberMapper.insert(any(CompanyMember.class))).thenReturn(1);

        CompanyVO result = companyService.createCompany(" 新公司 ");

        assertEquals(80L, result.getId());
        assertEquals("新公司", result.getName());
        assertEquals("ADMIN", result.getRole());
        verify(companyMapper).insert(org.mockito.ArgumentMatchers.argThat(c ->
                "新公司".equals(c.getName()) && !Boolean.TRUE.equals(c.getDefaultCompany())
                        && "ACTIVE".equals(c.getStatus()) && Long.valueOf(100L).equals(c.getCreatedByUserId())));
        verify(memberMapper).insert(org.mockito.ArgumentMatchers.argThat(m ->
                Long.valueOf(80L).equals(m.getCompanyId()) && Long.valueOf(100L).equals(m.getUserId())
                        && "ADMIN".equals(m.getRole())));
        verify(userMapper).updateCurrentCompany(100L, 80L);
    }

    @Test
    void renameCompany_shouldAllowAdminAndAllowDuplicateName() {
        Company company = company(80L, false);
        CompanyMember admin = member(11L, 80L, 100L, "ADMIN");
        CompanyVO updated = companyVO(80L, "ADMIN", false, true);
        updated.setName("新名称");
        when(companyMapper.selectByIdForUpdate(80L)).thenReturn(company);
        when(memberMapper.selectByCompanyAndUser(80L, 100L)).thenReturn(admin);
        when(companyMapper.selectActiveCompanyForUser(80L, 100L)).thenReturn(updated);

        CompanyVO result = companyService.renameCompany(80L, " 新名称 ");

        assertEquals("新名称", result.getName());
        verify(companyMapper).rename(80L, "新名称");
    }

    @Test
    void renameCompany_shouldRejectOrdinaryMember() {
        when(companyMapper.selectByIdForUpdate(80L)).thenReturn(company(80L, false));
        when(memberMapper.selectByCompanyAndUser(80L, 100L)).thenReturn(member(11L, 80L, 100L, "MEMBER"));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> companyService.renameCompany(80L, "新名称"));
        assertEquals(ErrorCode.FORBIDDEN.getCode(), ex.getCode());
        verify(companyMapper, never()).rename(anyLong(), anyString());
    }

    @Test
    void deleteCompany_shouldRejectDefaultCompany() {
        when(companyMapper.selectByIdForUpdate(50L)).thenReturn(company(50L, true));
        when(memberMapper.selectByCompanyAndUser(50L, 100L)).thenReturn(member(11L, 50L, 100L, "ADMIN"));

        BusinessException ex = assertThrows(BusinessException.class, () -> companyService.deleteCompany(50L));
        assertEquals(ErrorCode.BAD_REQUEST.getCode(), ex.getCode());
        verify(companyMapper, never()).logicalDelete(anyLong(), any());
    }

    @Test
    void deleteCompany_shouldLogicallyDeleteAndFallbackMembers() {
        when(companyMapper.selectByIdForUpdate(80L)).thenReturn(company(80L, false));
        when(memberMapper.selectByCompanyAndUser(80L, 100L)).thenReturn(member(11L, 80L, 100L, "ADMIN"));
        when(memberMapper.selectUserIdsByCompanyId(80L)).thenReturn(List.of(100L));
        User user = user(100L, 50L, 80L);
        when(userMapper.selectById(100L)).thenReturn(user);
        when(companyMapper.selectActiveCompanyForUser(80L, 100L)).thenReturn(null);
        when(companyMapper.selectActiveCompanyForUser(50L, 100L)).thenReturn(companyVO(50L, "ADMIN", true, false));

        companyService.deleteCompany(80L);

        verify(companyMapper).logicalDelete(org.mockito.ArgumentMatchers.eq(80L), any(LocalDateTime.class));
        verify(invitationMapper).cancelPendingByCompany(80L);
        verify(userMapper).updateCurrentCompany(100L, 50L);
    }

    @Test
    void inviteMember_shouldCreatePendingInvitationOnly() {
        when(companyMapper.selectByIdForUpdate(80L)).thenReturn(company(80L, false));
        when(memberMapper.selectByCompanyAndUser(80L, 100L)).thenReturn(member(11L, 80L, 100L, "ADMIN"));
        User invitee = user(200L, 60L, 60L);
        invitee.setUsername("bob");
        when(userMapper.selectByUsername("bob")).thenReturn(invitee);
        when(memberMapper.selectByCompanyAndUser(80L, 200L)).thenReturn(null);
        when(invitationMapper.selectPending(80L, 200L)).thenReturn(null);
        when(invitationMapper.insert(any(CompanyInvitation.class))).thenAnswer(invocation -> {
            CompanyInvitation invitation = invocation.getArgument(0);
            invitation.setId(500L);
            return 1;
        });
        CompanyInvitationVO vo = new CompanyInvitationVO();
        vo.setId(500L);
        vo.setStatus("PENDING");
        when(invitationMapper.selectVoById(500L)).thenReturn(vo);

        CompanyInvitationVO created = companyService.inviteMember(80L, "bob");

        assertEquals("PENDING", created.getStatus());
        verify(invitationMapper).insert(org.mockito.ArgumentMatchers.argThat(inv ->
                Long.valueOf(80L).equals(inv.getCompanyId())
                        && Long.valueOf(200L).equals(inv.getInviteeUserId())
                        && "PENDING".equals(inv.getStatus()) && inv.getExpiresAt().isAfter(LocalDateTime.now())));
        verify(messageMapper).insert(org.mockito.ArgumentMatchers.argThat(msg ->
                Long.valueOf(200L).equals(msg.getRecipientUserId())
                        && Long.valueOf(500L).equals(msg.getBusinessId())
                        && "COMPANY_INVITATION".equals(msg.getType())
                        && msg.getReadAt() == null));
        verify(memberMapper, never()).insert(any());
    }

    @Test
    void acceptInvitation_shouldCreateMemberOnlyAfterAccept() {
        loginAs(200L);
        CompanyInvitation invitation = invitation(500L, 80L, 200L, "PENDING");
        when(invitationMapper.selectById(500L)).thenReturn(invitation);
        when(companyMapper.selectById(80L)).thenReturn(company(80L, false));
        when(invitationMapper.updateStatus(org.mockito.ArgumentMatchers.eq(500L),
                org.mockito.ArgumentMatchers.eq("PENDING"), org.mockito.ArgumentMatchers.eq("ACCEPTED"), any()))
                .thenReturn(1);
        when(memberMapper.selectByCompanyAndUser(80L, 200L)).thenReturn(null);
        CompanyInvitationVO vo = new CompanyInvitationVO();
        vo.setId(500L);
        vo.setStatus("ACCEPTED");
        when(invitationMapper.selectVoById(500L)).thenReturn(vo);

        CompanyInvitationVO result = companyService.respondInvitation(500L, true);

        assertEquals("ACCEPTED", result.getStatus());
        verify(memberMapper).insert(org.mockito.ArgumentMatchers.argThat(m ->
                Long.valueOf(80L).equals(m.getCompanyId()) && Long.valueOf(200L).equals(m.getUserId())
                        && "MEMBER".equals(m.getRole())));
        verify(messageMapper).markReadByBusiness(org.mockito.ArgumentMatchers.eq(200L),
                org.mockito.ArgumentMatchers.eq("COMPANY_INVITATION"),
                org.mockito.ArgumentMatchers.eq(500L), any());
    }

    @Test
    void rejectInvitation_shouldNotCreateMembership() {
        loginAs(200L);
        when(invitationMapper.selectById(500L)).thenReturn(invitation(500L, 80L, 200L, "PENDING"));
        when(companyMapper.selectById(80L)).thenReturn(company(80L, false));
        when(invitationMapper.updateStatus(org.mockito.ArgumentMatchers.eq(500L),
                org.mockito.ArgumentMatchers.eq("PENDING"), org.mockito.ArgumentMatchers.eq("REJECTED"), any()))
                .thenReturn(1);
        CompanyInvitationVO vo = new CompanyInvitationVO();
        vo.setStatus("REJECTED");
        when(invitationMapper.selectVoById(500L)).thenReturn(vo);

        companyService.respondInvitation(500L, false);

        verify(memberMapper, never()).insert(any());
    }

    @Test
    void transferAdmin_shouldBeRejectedForDefaultCompany() {
        when(companyMapper.selectByIdForUpdate(50L)).thenReturn(company(50L, true));
        when(memberMapper.selectByCompanyAndUser(50L, 100L)).thenReturn(member(11L, 50L, 100L, "ADMIN"));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> companyService.transferAdmin(50L, 200L));
        assertEquals(ErrorCode.BAD_REQUEST.getCode(), ex.getCode());
        verify(memberMapper, never()).updateRole(anyLong(), anyString());
    }

    @Test
    void transferAdmin_shouldMakeTargetAdminAndCurrentAdminMember() {
        when(companyMapper.selectByIdForUpdate(80L)).thenReturn(company(80L, false));
        CompanyMember admin = member(11L, 80L, 100L, "ADMIN");
        CompanyMember target = member(12L, 80L, 200L, "MEMBER");
        when(memberMapper.selectByCompanyAndUser(80L, 100L)).thenReturn(admin);
        when(memberMapper.selectByCompanyAndUser(80L, 200L)).thenReturn(target);
        when(userMapper.selectById(200L)).thenReturn(user(200L, 60L, 60L));
        when(companyMapper.selectActiveCompanyForUser(80L, 100L)).thenReturn(companyVO(80L, "MEMBER", false, false));

        CompanyVO result = companyService.transferAdmin(80L, 200L);

        assertEquals("MEMBER", result.getRole());
        verify(memberMapper).updateRole(12L, "ADMIN");
        verify(memberMapper).updateRole(11L, "MEMBER");
    }

    @Test
    void removeMember_shouldDeleteOnlyOrdinaryMember() {
        when(companyMapper.selectByIdForUpdate(80L)).thenReturn(company(80L, false));
        when(memberMapper.selectByCompanyAndUser(80L, 100L)).thenReturn(member(11L, 80L, 100L, "ADMIN"));
        CompanyMember target = member(12L, 80L, 200L, "MEMBER");
        when(memberMapper.selectByCompanyAndUser(80L, 200L)).thenReturn(target);
        when(userMapper.selectById(200L)).thenReturn(user(200L, 50L, 80L));
        when(companyMapper.selectActiveCompanyForUser(80L, 200L)).thenReturn(null);
        when(companyMapper.selectActiveCompanyForUser(50L, 200L)).thenReturn(companyVO(50L, "ADMIN", true, false));

        companyService.removeMember(80L, 200L);

        verify(memberMapper).deleteById(12L);
        verify(userMapper).updateCurrentCompany(200L, 50L);
    }

    @Test
    void leaveCompany_shouldRejectAdmin() {
        when(companyMapper.selectByIdForUpdate(50L)).thenReturn(company(50L, true));
        when(memberMapper.selectByCompanyAndUser(50L, 100L)).thenReturn(member(11L, 50L, 100L, "ADMIN"));

        BusinessException ex = assertThrows(BusinessException.class, () -> companyService.leaveCompany(50L));
        assertEquals(ErrorCode.BAD_REQUEST.getCode(), ex.getCode());
        verify(memberMapper, never()).deleteById(anyLong());
    }

    @Test
    void leaveCompany_shouldAllowOrdinaryMember() {
        when(companyMapper.selectByIdForUpdate(80L)).thenReturn(company(80L, false));
        when(memberMapper.selectByCompanyAndUser(80L, 100L)).thenReturn(member(12L, 80L, 100L, "MEMBER"));
        when(userMapper.selectById(100L)).thenReturn(user(100L, 50L, 80L));
        when(companyMapper.selectActiveCompanyForUser(80L, 100L)).thenReturn(null);
        when(companyMapper.selectActiveCompanyForUser(50L, 100L)).thenReturn(companyVO(50L, "ADMIN", true, false));

        companyService.leaveCompany(80L);

        verify(memberMapper).deleteById(12L);
        verify(userMapper).updateCurrentCompany(100L, 50L);
    }

    @Test
    void switchCompany_shouldRejectNonMember() {
        when(companyMapper.selectActiveCompanyForUser(80L, 100L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class, () -> companyService.switchCompany(80L));
        assertEquals(ErrorCode.NOT_FOUND.getCode(), ex.getCode());
        verify(userMapper, never()).updateCurrentCompany(anyLong(), anyLong());
    }

    @Test
    void switchCompany_shouldPersistCurrentCompanyForValidMember() {
        CompanyVO target = companyVO(80L, "MEMBER", false, false);
        when(companyMapper.selectActiveCompanyForUser(80L, 100L)).thenReturn(target);

        CompanyVO result = companyService.switchCompany(80L);

        assertEquals(true, result.getCurrent());
        verify(userMapper).updateCurrentCompany(100L, 80L);
    }

    private User user(Long id, Long defaultCompanyId, Long currentCompanyId) {
        User user = new User();
        user.setId(id);
        user.setUsername("user" + id);
        user.setDefaultCompanyId(defaultCompanyId);
        user.setCurrentCompanyId(currentCompanyId);
        user.setStatus(1);
        return user;
    }

    private Company company(Long id, boolean defaultCompany) {
        Company company = new Company();
        company.setId(id);
        company.setName(defaultCompany ? "默认公司" : "普通公司");
        company.setCreatedByUserId(100L);
        company.setDefaultCompany(defaultCompany);
        company.setStatus("ACTIVE");
        return company;
    }

    private CompanyMember member(Long id, Long companyId, Long userId, String role) {
        CompanyMember member = new CompanyMember();
        member.setId(id);
        member.setCompanyId(companyId);
        member.setUserId(userId);
        member.setRole(role);
        return member;
    }

    private CompanyVO companyVO(Long id, String role, boolean defaultCompany, boolean current) {
        CompanyVO vo = new CompanyVO();
        vo.setId(id);
        vo.setName(defaultCompany ? "默认公司" : "普通公司");
        vo.setRole(role);
        vo.setDefaultCompany(defaultCompany);
        vo.setStatus("ACTIVE");
        vo.setCurrent(current);
        return vo;
    }

    private CompanyInvitation invitation(Long id, Long companyId, Long inviteeUserId, String status) {
        CompanyInvitation invitation = new CompanyInvitation();
        invitation.setId(id);
        invitation.setCompanyId(companyId);
        invitation.setInviteeUserId(inviteeUserId);
        invitation.setStatus(status);
        invitation.setExpiresAt(LocalDateTime.now().plusDays(1));
        return invitation;
    }
}
