package com.xinyuan.cms.mapper;

import com.xinyuan.cms.entity.Company;
import com.xinyuan.cms.vo.CompanyVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 公司 Mapper。
 */
@Mapper
public interface CompanyMapper {

    int insert(Company company);

    Company selectById(@Param("id") Long id);

    Company selectByIdForUpdate(@Param("id") Long id);

    CompanyVO selectActiveCompanyForUser(@Param("companyId") Long companyId, @Param("userId") Long userId);

    List<CompanyVO> selectActiveCompaniesForUser(@Param("userId") Long userId);

    int rename(@Param("id") Long id, @Param("name") String name);

    int logicalDelete(@Param("id") Long id, @Param("deletedAt") LocalDateTime deletedAt);
}
