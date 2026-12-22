package com.xinyuan.cms.entity;

import java.time.LocalDateTime;

/**
 * 合同附件实体（每份合同至多一个附件）。
 */
public class ContractAttachment {

    private Long id;
    private Long contractId;
    /** 上传时的合同状态：INITIAL / ONE_SEALED / BOTH_SEALED */
    private String contractStatus;
    private String originalName;
    /** 存储方式：local / oss */
    private String storageType;
    /** 存储路径/对象 Key */
    private String storageKey;
    /** 文件大小（字节） */
    private Long fileSize;
    private String contentType;
    private LocalDateTime uploadTime;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getContractId() {
        return contractId;
    }

    public void setContractId(Long contractId) {
        this.contractId = contractId;
    }

    public String getContractStatus() {
        return contractStatus;
    }

    public void setContractStatus(String contractStatus) {
        this.contractStatus = contractStatus;
    }

    public String getOriginalName() {
        return originalName;
    }

    public void setOriginalName(String originalName) {
        this.originalName = originalName;
    }

    public String getStorageType() {
        return storageType;
    }

    public void setStorageType(String storageType) {
        this.storageType = storageType;
    }

    public String getStorageKey() {
        return storageKey;
    }

    public void setStorageKey(String storageKey) {
        this.storageKey = storageKey;
    }

    public Long getFileSize() {
        return fileSize;
    }

    public void setFileSize(Long fileSize) {
        this.fileSize = fileSize;
    }

    public String getContentType() {
        return contentType;
    }

    public void setContentType(String contentType) {
        this.contentType = contentType;
    }

    public LocalDateTime getUploadTime() {
        return uploadTime;
    }

    public void setUploadTime(LocalDateTime uploadTime) {
        this.uploadTime = uploadTime;
    }
}
