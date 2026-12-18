package com.xinyuan.cms.storage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 存储方案路由：按配置开关 app.storage.type（local|oss）选择当前存储实现。
 * <p>新上传的附件走当前开关对应的方案；读取历史附件时按附件记录中的 storageType 选择实现。</p>
 */
@Component
public class StorageRouter {

    private final FileStorageService local;
    private final FileStorageService oss;
    private final String activeType;

    public StorageRouter(LocalFileStorageService local,
                         OssFileStorageService oss,
                         @Value("${app.storage.type:local}") String activeType) {
        this.local = local;
        this.oss = oss;
        this.activeType = activeType == null ? "local" : activeType.trim().toLowerCase();
    }

    /**
     * 当前生效的存储方案（用于新上传）。
     */
    public FileStorageService active() {
        return "oss".equals(activeType) ? oss : local;
    }

    /**
     * 按附件记录中的 storageType 选择实现（用于读取/删除历史附件）。
     */
    public FileStorageService forType(String storageType) {
        if ("oss".equalsIgnoreCase(storageType)) {
            return oss;
        }
        return local;
    }

    public String activeType() {
        return activeType;
    }
}
