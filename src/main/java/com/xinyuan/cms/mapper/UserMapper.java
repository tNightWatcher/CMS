package com.xinyuan.cms.mapper;

import com.xinyuan.cms.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 系统用户 Mapper。
 */
@Mapper
public interface UserMapper {

    int insert(User user);

    User selectById(@Param("id") Long id);

    User selectByUsername(@Param("username") String username);

    User selectByPhone(@Param("phone") String phone);

    int countByUsername(@Param("username") String username);

    int countByPhoneExcludingUser(@Param("phone") String phone, @Param("excludeUserId") Long excludeUserId);

    int updateLastLoginTime(@Param("id") Long id);

    int updateProfile(@Param("id") Long id, @Param("nickname") String nickname, @Param("phone") String phone);

    int updateAvatar(@Param("id") Long id,
                     @Param("avatarType") String avatarType,
                     @Param("avatarKey") String avatarKey,
                     @Param("avatarStorageType") String avatarStorageType);

    int updateCurrentCompany(@Param("id") Long id, @Param("companyId") Long companyId);

    int updateRegistrationCompany(@Param("id") Long id,
                                  @Param("defaultCompanyId") Long defaultCompanyId,
                                  @Param("currentCompanyId") Long currentCompanyId);

    int updatePassword(@Param("id") Long id, @Param("passwordHash") String passwordHash);
}
