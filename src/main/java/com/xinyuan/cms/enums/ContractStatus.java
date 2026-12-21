package com.xinyuan.cms.enums;

/**
 * 合同状态枚举。允许任意切换（含回退）。
 */
public enum ContractStatus {

    INITIAL("未签订"),
    ONE_SEALED("单方签订"),
    BOTH_SEALED("双方签订");

    private final String label;

    ContractStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static boolean isValid(String value) {
        if (value == null) {
            return false;
        }
        for (ContractStatus s : values()) {
            if (s.name().equals(value)) {
                return true;
            }
        }
        return false;
    }

    public static String labelOf(String value) {
        for (ContractStatus s : values()) {
            if (s.name().equals(value)) {
                return s.label;
            }
        }
        return value;
    }
}
