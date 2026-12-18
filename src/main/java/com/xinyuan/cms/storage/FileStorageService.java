package com.xinyuan.cms.storage;

import java.io.InputStream;

/**
 * 文件存储统一接口。
 * <p>提供本地磁盘（local）与阿里云 OSS（oss）两种实现，由配置开关 app.storage.type 切换，
 * 上层业务不感知具体实现。</p>
 */
public interface FileStorageService {

    /**
     * 存储类型标识：local / oss
     */
    String type();

    /**
     * 上传文件，返回存储 key（本地为相对路径，OSS 为 objectKey）。
     */
    String store(InputStream inputStream, String key, String contentType, long size);

    /**
     * 读取文件内容。
     */
    InputStream load(String key);

    /**
     * 删除文件（不存在时忽略）。
     */
    void delete(String key);

    /**
     * 判断文件是否存在。
     */
    boolean exists(String key);
}
