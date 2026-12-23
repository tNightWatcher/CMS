package com.xinyuan.cms.mapper;

import com.xinyuan.cms.entity.CompanyMember;
import com.xinyuan.cms.vo.CompanyMemberVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 公司成员 Mapper。
 */
@Mapper
public interface CompanyMemberMapper {

    int insert(CompanyMember member);

    CompanyMember selectByCompanyAndUser(@Param("companyId") Long companyId, @Param("userId") Long userId);

    List<CompanyMemberVO> selectMembersByCompanyId(@Param("companyId") Long companyId);

    int updateRole(@Param("id") Long id, @Param("role") String role);

    int deleteById(@Param("id") Long id);

    List<Long> selectUserIdsByCompanyId(@Param("companyId") Long companyId);
}
