package com.xinyuan.cms.mapper;

import com.xinyuan.cms.entity.FileCleanupTask;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 文件清理补偿任务 Mapper。
 */
@Mapper
public interface FileCleanupTaskMapper {

    int insert(FileCleanupTask task);

    List<FileCleanupTask> selectDue(@Param("now") LocalDateTime now, @Param("limit") int limit);

    int deleteById(@Param("id") Long id);

    int markFailure(@Param("id") Long id,
                    @Param("lastError") String lastError,
                    @Param("nextRetryTime") LocalDateTime nextRetryTime);
}
