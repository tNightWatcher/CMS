package com.xinyuan.cms.mapper;

import com.xinyuan.cms.entity.CompanyInvitation;
import com.xinyuan.cms.vo.CompanyInvitationVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 公司邀请 Mapper。
 */
@Mapper
public interface CompanyInvitationMapper {

    int insert(CompanyInvitation invitation);

    CompanyInvitation selectById(@Param("id") Long id);

    CompanyInvitationVO selectVoById(@Param("id") Long id);

    CompanyInvitation selectPending(@Param("companyId") Long companyId, @Param("inviteeUserId") Long inviteeUserId);

    List<CompanyInvitationVO> selectPendingByInvitee(@Param("inviteeUserId") Long inviteeUserId);

    List<CompanyInvitationVO> selectPendingByCompany(@Param("companyId") Long companyId);

    int updateStatus(@Param("id") Long id, @Param("fromStatus") String fromStatus,
                     @Param("toStatus") String toStatus, @Param("respondTime") LocalDateTime respondTime);

    int markExpired();

    int cancelPendingByCompany(@Param("companyId") Long companyId);
}
