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

    int countByUsername(@Param("username") String username);

    int updateLastLoginTime(@Param("id") Long id);

    int updatePassword(@Param("id") Long id, @Param("passwordHash") String passwordHash);
}
