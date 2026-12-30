package com.xinyuan.cms.storage;

import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import com.aliyun.oss.model.OSSObject;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.InputStream;

/**
 * 方案 2：阿里云 OSS 对象存储。
 * 配置全部走环境变量（application.properties 中映射）。
 */
@Component
public class OssFileStorageService implements FileStorageService {

    private static final Logger log = LoggerFactory.getLogger(OssFileStorageService.class);

    private final String endpoint;
    private final String bucket;
    private final String accessKeyId;
    private final String accessKeySecret;
    private final String prefix;

    private volatile OSS client;

    public OssFileStorageService(
            @Value("${app.storage.oss.endpoint:}") String endpoint,
            @Value("${app.storage.oss.bucket:}") String bucket,
            @Value("${app.storage.oss.access-key-id:}") String accessKeyId,
            @Value("${app.storage.oss.access-key-secret:}") String accessKeySecret,
            @Value("${app.storage.oss.prefix:contracts/}") String prefix) {
        this.endpoint = endpoint;
        this.bucket = bucket;
        this.accessKeyId = accessKeyId;
        this.accessKeySecret = accessKeySecret;
        this.prefix = prefix;
    }

    @Override
    public String type() {
        return "oss";
    }

    @Override
    public String store(InputStream inputStream, String key, String contentType, long size) {
        String objectKey = fullKey(key);
        try {
            getClient().putObject(bucket, objectKey, inputStream, null);
            return key;
        } catch (Exception e) {
            throw new StorageException("OSS 上传失败: " + objectKey, e);
        }
    }

    @Override
    public InputStream load(String key) {
        String objectKey = fullKey(key);
        try {
            OSSObject object = getClient().getObject(bucket, objectKey);
            return object.getObjectContent();
        } catch (Exception e) {
            throw new StorageException("OSS 读取失败: " + objectKey, e);
        }
    }

    @Override
    public void delete(String key) {
        String objectKey = fullKey(key);
        try {
            getClient().deleteObject(bucket, objectKey);
        } catch (Exception e) {
            log.error("OSS 删除失败: {}", objectKey, e);
            throw new StorageException("OSS 删除失败: " + objectKey, e);
        }
    }

    @Override
    public boolean exists(String key) {
        String objectKey = fullKey(key);
        try {
            return getClient().doesObjectExist(bucket, objectKey);
        } catch (Exception e) {
            log.warn("OSS 存在性检查失败: {}", objectKey, e);
            return false;
        }
    }

    private String fullKey(String key) {
        if (key == null || key.isBlank()) {
            throw new StorageException("存储 key 不能为空");
        }
        if (prefix == null || prefix.isBlank()) {
            return key;
        }
        return prefix.endsWith("/") ? prefix + key : prefix + "/" + key;
    }

    private OSS getClient() {
        if (client == null) {
            synchronized (this) {
                if (client == null) {
                    if (endpoint.isBlank() || bucket.isBlank() || accessKeyId.isBlank() || accessKeySecret.isBlank()) {
                        throw new StorageException("OSS 配置不完整，请设置 OSS_ENDPOINT/OSS_BUCKET/OSS_ACCESS_KEY_ID/OSS_ACCESS_KEY_SECRET");
                    }
                    client = new OSSClientBuilder().build(endpoint, accessKeyId, accessKeySecret);
                }
            }
        }
        return client;
    }

    @PreDestroy
    public void shutdown() {
        if (client != null) {
            client.shutdown();
        }
    }
}
