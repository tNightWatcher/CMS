package com.xinyuan.cms.enums;

/**
 * 合同/发票关联状态：以整个单中心星形关联组为统一判定单位。
 */
public enum AssociationStatus {

    UNLINKED("未关联", "bg-secondary"),
    PARTIAL("部分关联", "bg-warning text-dark"),
    FULL("全部关联", "bg-success");

    private final String label;
    private final String badgeClass;

    AssociationStatus(String label, String badgeClass) {
        this.label = label;
        this.badgeClass = badgeClass;
    }

    public String getLabel() {
        return label;
    }

    /** 页面状态徽标样式，仅用于展示。 */
    public String getBadgeClass() {
        return badgeClass;
    }

    public static AssociationStatus fromCode(String value) {
        if (value == null) {
            return UNLINKED;
        }
        for (AssociationStatus status : values()) {
            if (status.name().equals(value)) {
                return status;
            }
        }
        return UNLINKED;
    }

    public static boolean isValidCode(String value) {
        if (value == null) {
            return false;
        }
        for (AssociationStatus status : values()) {
            if (status.name().equals(value)) {
                return true;
            }
        }
        return false;
    }
}
