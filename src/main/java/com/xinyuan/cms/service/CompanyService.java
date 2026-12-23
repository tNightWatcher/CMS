package com.xinyuan.cms.service;

import com.xinyuan.cms.common.BusinessException;
import com.xinyuan.cms.common.ErrorCode;
import com.xinyuan.cms.entity.Company;
import com.xinyuan.cms.entity.CompanyInvitation;
import com.xinyuan.cms.entity.CompanyMember;
import com.xinyuan.cms.entity.User;
import com.xinyuan.cms.entity.UserMessage;
import com.xinyuan.cms.mapper.CompanyInvitationMapper;
import com.xinyuan.cms.mapper.CompanyMapper;
import com.xinyuan.cms.mapper.CompanyMemberMapper;
import com.xinyuan.cms.mapper.UserMapper;
import com.xinyuan.cms.mapper.UserMessageMapper;
import com.xinyuan.cms.security.AuthContext;
import com.xinyuan.cms.security.CurrentUser;
import com.xinyuan.cms.vo.CompanyInvitationVO;
import com.xinyuan.cms.vo.CompanyMemberVO;
import com.xinyuan.cms.vo.CompanyVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 公司、成员与邀请服务。公司是业务数据归属与隔离边界。
 */
@Service
public class CompanyService {

    private static final Logger log = LoggerFactory.getLogger(CompanyService.class);

    public static final String ROLE_ADMIN = "ADMIN";
    public static final String ROLE_MEMBER = "MEMBER";
    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_DELETED = "DELETED";
    public static final String INVITATION_PENDING = "PENDING";
    public static final String INVITATION_ACCEPTED = "ACCEPTED";
    public static final String INVITATION_REJECTED = "REJECTED";
    public static final String INVITATION_CANCELED = "CANCELED";
    private static final int INVITATION_EXPIRE_DAYS = 7;

    private final CompanyMapper companyMapper;
    private final CompanyMemberMapper memberMapper;
    private final CompanyInvitationMapper invitationMapper;
    private final UserMapper userMapper;
    private final UserMessageMapper messageMapper;

    public CompanyService(CompanyMapper companyMapper,
                          CompanyMemberMapper memberMapper,
                          CompanyInvitationMapper invitationMapper,
                          UserMapper userMapper,
                          UserMessageMapper messageMapper) {
        this.companyMapper = companyMapper;
        this.memberMapper = memberMapper;
        this.invitationMapper = invitationMapper;
        this.userMapper = userMapper;
        this.messageMapper = messageMapper;
    }

    /**
     * 解析用户当前有效公司：上次所在公司 → 默认公司 → 其他有效公司。
     */
    @Transactional
    public CompanyVO resolveActiveCompany(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            return null;
        }
        CompanyVO active = null;
        if (user.getCurrentCompanyId() != null) {
            active = companyMapper.selectActiveCompanyForUser(user.getCurrentCompanyId(), userId);
        }
        if (active == null && user.getDefaultCompanyId() != null) {
            active = companyMapper.selectActiveCompanyForUser(user.getDefaultCompanyId(), userId);
            if (active != null) {
                userMapper.updateCurrentCompany(userId, active.getId());
            }
        }
        if (active == null) {
            List<CompanyVO> companies = companyMapper.selectActiveCompaniesForUser(userId);
            if (!companies.isEmpty()) {
                active = companies.get(0);
                userMapper.updateCurrentCompany(userId, active.getId());
            }
        }
        return active;
    }

    public AuthContext.CompanyContext resolveContext(Long userId) {
        CompanyVO company = resolveActiveCompany(userId);
        if (company == null) {
            return null;
        }
        return new AuthContext.CompanyContext(company.getId(), company.getName(), company.getRole(),
                Boolean.TRUE.equals(company.getDefaultCompany()));
    }

    public List<CompanyVO> listMyCompanies() {
        Long userId = CurrentUser.requireUserId();
        CompanyVO active = resolveActiveCompany(userId);
        List<CompanyVO> companies = companyMapper.selectActiveCompaniesForUser(userId);
        Long activeId = active == null ? null : active.getId();
        for (CompanyVO company : companies) {
            company.setCurrent(company.getId().equals(activeId));
        }
        return companies;
    }

    public CompanyVO getCompany(Long companyId) {
        Long userId = CurrentUser.requireUserId();
        CompanyVO company = companyMapper.selectActiveCompanyForUser(companyId, userId);
        if (company == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "公司不存在或无权访问");
        }
        CompanyVO active = resolveActiveCompany(userId);
        company.setCurrent(active != null && companyId.equals(active.getId()));
        return company;
    }

    /**
     * 创建普通公司：创建者自动成为管理员，并自动切换到新公司。
     */
    @Transactional
    public CompanyVO createCompany(String rawName) {
        Long userId = CurrentUser.requireUserId();
        String name = validateCompanyName(rawName);
        Company company = new Company();
        company.setName(name);
        company.setCreatedByUserId(userId);
        company.setDefaultCompany(false);
        company.setStatus(STATUS_ACTIVE);
        companyMapper.insert(company);

        CompanyMember admin = new CompanyMember();
        admin.setCompanyId(company.getId());
        admin.setUserId(userId);
        admin.setRole(ROLE_ADMIN);
        memberMapper.insert(admin);
        userMapper.updateCurrentCompany(userId, company.getId());
        log.info("创建公司成功, companyId={}, adminUserId={}", company.getId(), userId);
        CompanyVO vo = new CompanyVO();
        vo.setId(company.getId());
        vo.setName(name);
        vo.setDefaultCompany(false);
        vo.setStatus(STATUS_ACTIVE);
        vo.setRole(ROLE_ADMIN);
        vo.setMemberCount(1L);
        vo.setCurrent(true);
        return vo;
    }

    /**
     * 修改公司名称（默认公司与普通公司均可改名，名称不要求唯一）。
     */
    @Transactional
    public CompanyVO renameCompany(Long companyId, String rawName) {
        Long userId = CurrentUser.requireUserId();
        String name = validateCompanyName(rawName);
        Company company = lockActiveCompany(companyId);
        requireAdmin(company, userId);
        companyMapper.rename(companyId, name);
        log.info("修改公司名称成功, companyId={}, operatorUserId={}", companyId, userId);
        return companyMapper.selectActiveCompanyForUser(companyId, userId);
    }

    /**
     * 逻辑删除普通公司。默认公司不可删除。
     */
    @Transactional
    public void deleteCompany(Long companyId) {
        Long userId = CurrentUser.requireUserId();
        Company company = lockActiveCompany(companyId);
        requireAdmin(company, userId);
        if (Boolean.TRUE.equals(company.getDefaultCompany())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "默认公司不可删除");
        }
        List<Long> memberIds = memberMapper.selectUserIdsByCompanyId(companyId);
        companyMapper.logicalDelete(companyId, LocalDateTime.now());
        invitationMapper.cancelPendingByCompany(companyId);
        for (Long memberId : memberIds) {
            resolveActiveCompany(memberId);
        }
        log.info("逻辑删除公司成功, companyId={}, operatorUserId={}", companyId, userId);
    }

    public List<CompanyMemberVO> listMembers(Long companyId) {
        Company company = requireActiveCompany(companyId);
        Long userId = CurrentUser.requireUserId();
        if (memberMapper.selectByCompanyAndUser(companyId, userId) == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "公司不存在或无权访问");
        }
        List<CompanyMemberVO> members = memberMapper.selectMembersByCompanyId(company.getId());
        for (CompanyMemberVO member : members) {
            member.setFixedAdmin(Boolean.TRUE.equals(company.getDefaultCompany())
                    && member.getUserId().equals(company.getCreatedByUserId()));
        }
        return members;
    }

    /**
     * 管理员邀请已注册用户。对方接受邀请前不会成为成员。
     */
    @Transactional
    public CompanyInvitationVO inviteMember(Long companyId, String account) {
        Long adminId = CurrentUser.requireUserId();
        Company company = lockActiveCompany(companyId);
        requireAdmin(company, adminId);
        String key = account == null ? "" : account.trim();
        if (key.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请输入用户名或手机号");
        }
        invitationMapper.markExpired();
        User invitee = userMapper.selectByUsername(key);
        if (invitee == null) {
            invitee = userMapper.selectByPhone(key);
        }
        if (invitee == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "未找到该用户");
        }
        if (invitee.getStatus() != null && invitee.getStatus() == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该用户已被禁用，无法邀请");
        }
        if (memberMapper.selectByCompanyAndUser(companyId, invitee.getId()) != null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该用户已是公司成员");
        }
        if (invitationMapper.selectPending(companyId, invitee.getId()) != null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "已发送过邀请，请等待对方确认");
        }
        CompanyInvitation invitation = new CompanyInvitation();
        invitation.setCompanyId(companyId);
        invitation.setInviteeUserId(invitee.getId());
        invitation.setInviterUserId(adminId);
        invitation.setStatus(INVITATION_PENDING);
        invitation.setExpiresAt(LocalDateTime.now().plusDays(INVITATION_EXPIRE_DAYS));
        invitationMapper.insert(invitation);
        UserMessage message = new UserMessage();
        message.setRecipientUserId(invitee.getId());
        message.setType(MessageService.TYPE_COMPANY_INVITATION);
        message.setTitle(company.getName() + "邀请你加入");
        message.setContent("你收到来自「" + company.getName() + "」的公司邀请。");
        message.setBusinessType(MessageService.TYPE_COMPANY_INVITATION);
        message.setBusinessId(invitation.getId());
        messageMapper.insert(message);
        log.info("发送公司邀请成功, companyId={}, inviteeUserId={}", companyId, invitee.getId());
        return invitationMapper.selectVoById(invitation.getId());
    }

    public List<CompanyInvitationVO> listMyInvitations() {
        invitationMapper.markExpired();
        return invitationMapper.selectPendingByInvitee(CurrentUser.requireUserId());
    }

    public int countMyPendingInvitations() {
        return listMyInvitations().size();
    }

    public List<CompanyInvitationVO> listCompanyInvitations(Long companyId) {
        Company company = requireActiveCompany(companyId);
        requireAdmin(company, CurrentUser.requireUserId());
        invitationMapper.markExpired();
        return invitationMapper.selectPendingByCompany(companyId);
    }

    /**
     * 管理员取消尚未处理的邀请。
     */
    @Transactional
    public void cancelInvitation(Long companyId, Long invitationId) {
        Company company = lockActiveCompany(companyId);
        requireAdmin(company, CurrentUser.requireUserId());
        CompanyInvitation invitation = invitationMapper.selectById(invitationId);
        if (invitation == null || !companyId.equals(invitation.getCompanyId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "邀请不存在");
        }
        if (invitationMapper.updateStatus(invitationId, INVITATION_PENDING, INVITATION_CANCELED, null) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "邀请已处理或已失效");
        }
    }

    /**
     * 被邀请人接受或拒绝邀请。只有接受后才写入公司成员关系。
     */
    @Transactional
    public CompanyInvitationVO respondInvitation(Long invitationId, boolean accept) {
        Long userId = CurrentUser.requireUserId();
        invitationMapper.markExpired();
        CompanyInvitation invitation = invitationMapper.selectById(invitationId);
        if (invitation == null || !userId.equals(invitation.getInviteeUserId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "邀请不存在");
        }
        if (!INVITATION_PENDING.equals(invitation.getStatus())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "邀请已处理或已失效");
        }
        Company company = companyMapper.selectById(invitation.getCompanyId());
        if (company == null || !STATUS_ACTIVE.equals(company.getStatus())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "公司已不存在或已停用");
        }
        LocalDateTime now = LocalDateTime.now();
        String nextStatus = accept ? INVITATION_ACCEPTED : INVITATION_REJECTED;
        if (invitationMapper.updateStatus(invitationId, INVITATION_PENDING, nextStatus, now) == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "邀请已处理或已失效");
        }
        if (accept) {
            if (memberMapper.selectByCompanyAndUser(company.getId(), userId) != null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "你已经是该公司成员");
            }
            CompanyMember member = new CompanyMember();
            member.setCompanyId(company.getId());
            member.setUserId(userId);
            member.setRole(ROLE_MEMBER);
            memberMapper.insert(member);
            log.info("接受公司邀请, companyId={}, userId={}", company.getId(), userId);
        }
        messageMapper.markReadByBusiness(userId, MessageService.TYPE_COMPANY_INVITATION, invitationId, now);
        return invitationMapper.selectVoById(invitationId);
    }

    /**
     * 管理员移除普通成员。
     */
    @Transactional
    public void removeMember(Long companyId, Long targetUserId) {
        Long adminId = CurrentUser.requireUserId();
        Company company = lockActiveCompany(companyId);
        requireAdmin(company, adminId);
        CompanyMember target = memberMapper.selectByCompanyAndUser(companyId, targetUserId);
        if (target == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "成员不存在");
        }
        if (ROLE_ADMIN.equals(target.getRole())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "管理员不能被移除");
        }
        memberMapper.deleteById(target.getId());
        resolveActiveCompany(targetUserId);
        log.info("移除公司成员成功, companyId={}, targetUserId={}", companyId, targetUserId);
    }

    /**
     * 普通成员主动退出公司。
     */
    @Transactional
    public void leaveCompany(Long companyId) {
        Long userId = CurrentUser.requireUserId();
        Company company = lockActiveCompany(companyId);
        CompanyMember me = memberMapper.selectByCompanyAndUser(companyId, userId);
        if (me == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "公司不存在或你不是该公司成员");
        }
        if (ROLE_ADMIN.equals(me.getRole())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "管理员不能退出公司，请先转让管理员身份");
        }
        memberMapper.deleteById(me.getId());
        resolveActiveCompany(userId);
        log.info("退出公司成功, companyId={}, userId={}", companyId, userId);
    }

    /**
     * 管理员转让（仅普通公司）：原管理员降为成员，目标成员升为管理员。
     */
    @Transactional
    public CompanyVO transferAdmin(Long companyId, Long targetUserId) {
        Long adminId = CurrentUser.requireUserId();
        if (targetUserId == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请选择管理员接收人");
        }
        if (adminId.equals(targetUserId)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "不能转让给自己");
        }
        Company company = lockActiveCompany(companyId);
        CompanyMember currentAdmin = requireAdmin(company, adminId);
        if (Boolean.TRUE.equals(company.getDefaultCompany())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "默认公司的管理员不可转让");
        }
        CompanyMember target = memberMapper.selectByCompanyAndUser(companyId, targetUserId);
        if (target == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "目标用户不是本公司成员");
        }
        if (ROLE_ADMIN.equals(target.getRole())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "目标成员已经是管理员");
        }
        User targetUser = userMapper.selectById(targetUserId);
        if (targetUser == null || (targetUser.getStatus() != null && targetUser.getStatus() == 0)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "目标成员不可用");
        }
        memberMapper.updateRole(target.getId(), ROLE_ADMIN);
        memberMapper.updateRole(currentAdmin.getId(), ROLE_MEMBER);
        log.info("转让管理员成功, companyId={}, fromUserId={}, toUserId={}", companyId, adminId, targetUserId);
        return companyMapper.selectActiveCompanyForUser(companyId, adminId);
    }

    /**
     * 切换当前公司：必须是该公司的有效成员。
     */
    @Transactional
    public CompanyVO switchCompany(Long companyId) {
        Long userId = CurrentUser.requireUserId();
        if (companyId == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请选择要切换的公司");
        }
        CompanyVO company = companyMapper.selectActiveCompanyForUser(companyId, userId);
        if (company == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "公司不存在或你不是该公司成员");
        }
        userMapper.updateCurrentCompany(userId, companyId);
        company.setCurrent(true);
        return company;
    }

    public CompanyVO getCurrentCompany() {
        CompanyVO active = resolveActiveCompany(CurrentUser.requireUserId());
        if (active != null) {
            active.setCurrent(true);
        }
        return active;
    }

    private Company requireActiveCompany(Long companyId) {
        Company company = companyMapper.selectById(companyId);
        if (company == null || !STATUS_ACTIVE.equals(company.getStatus())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "公司不存在或无权访问");
        }
        return company;
    }

    private Company lockActiveCompany(Long companyId) {
        Company company = companyMapper.selectByIdForUpdate(companyId);
        if (company == null || !STATUS_ACTIVE.equals(company.getStatus())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "公司不存在或无权访问");
        }
        return company;
    }

    private CompanyMember requireAdmin(Company company, Long userId) {
        CompanyMember member = memberMapper.selectByCompanyAndUser(company.getId(), userId);
        if (member == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "公司不存在或无权访问");
        }
        if (!ROLE_ADMIN.equals(member.getRole())) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "仅公司管理员可以执行该操作");
        }
        return member;
    }

    private String validateCompanyName(String rawName) {
        String name = rawName == null ? "" : rawName.trim();
        if (name.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "公司名称不能为空");
        }
        if (name.length() > 128) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "公司名称不能超过 128 位");
        }
        return name;
    }
}
