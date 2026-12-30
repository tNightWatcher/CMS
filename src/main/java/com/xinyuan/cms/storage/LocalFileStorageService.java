package com.xinyuan.cms.storage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

/**
 * 方案 1：本地磁盘存储。
 */
@Component
public class LocalFileStorageService implements FileStorageService {

    private static final Logger log = LoggerFactory.getLogger(LocalFileStorageService.class);

    private final Path basePath;

    public LocalFileStorageService(@Value("${app.storage.local.base-path:./data/uploads}") String basePath) {
        this.basePath = Paths.get(basePath).toAbsolutePath().normalize();
    }

    @Override
    public String type() {
        return "local";
    }

    @Override
    public String store(InputStream inputStream, String key, String contentType, long size) {
        try {
            Path target = resolveSafe(key);
            Files.createDirectories(target.getParent());
            Files.copy(inputStream, target, StandardCopyOption.REPLACE_EXISTING);
            return key;
        } catch (IOException e) {
            throw new StorageException("本地文件写入失败: " + key, e);
        }
    }

    @Override
    public InputStream load(String key) {
        try {
            return Files.newInputStream(resolveSafe(key));
        } catch (IOException e) {
            throw new StorageException("本地文件读取失败: " + key, e);
        }
    }

    @Override
    public void delete(String key) {
        try {
            Files.deleteIfExists(resolveSafe(key));
        } catch (IOException e) {
            log.error("本地文件删除失败: {}", key, e);
            throw new StorageException("本地文件删除失败: " + key, e);
        }
    }

    @Override
    public boolean exists(String key) {
        return Files.exists(resolveSafe(key));
    }

    /**
     * 解析并校验路径，防止路径穿越。
     */
    private Path resolveSafe(String key) {
        if (key == null || key.isBlank()) {
            throw new StorageException("存储 key 不能为空");
        }
        Path resolved = basePath.resolve(key).normalize();
        if (!resolved.startsWith(basePath)) {
            throw new StorageException("非法的存储路径: " + key);
        }
        return resolved;
    }
}
