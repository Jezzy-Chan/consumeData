package com.acme.billing.domain.model.valueobject;

import com.acme.billing.domain.exception.InvalidBillingFlowException;
import java.io.Serializable;
import java.util.Objects;

/**
 * 上游业务身份值对象。
 *
 * <p>bizType 表示业务类别，bizId 表示上游业务唯一号，两者共同支撑追踪、对账和问题定位。</p>
 */
public final class BusinessIdentity implements Serializable {

    private static final long serialVersionUID = 1L;
    private static final int MAX_BIZ_TYPE_LENGTH = 64;
    private static final int MAX_BIZ_ID_LENGTH = 128;

    private final String bizType;
    private final String bizId;

    private BusinessIdentity(String bizType, String bizId) {
        this.bizType = requireText(bizType, "bizType", MAX_BIZ_TYPE_LENGTH);
        this.bizId = requireText(bizId, "bizId", MAX_BIZ_ID_LENGTH);
    }

    public static BusinessIdentity of(String bizType, String bizId) {
        return new BusinessIdentity(bizType, bizId);
    }

    public String getBizType() {
        return bizType;
    }

    public String getBizId() {
        return bizId;
    }

    private static String requireText(String value, String fieldName, int maxLength) {
        if (value == null || value.trim().isEmpty()) {
            throw new InvalidBillingFlowException(fieldName + " must not be blank");
        }
        String text = value.trim();
        if (text.length() > maxLength) {
            throw new InvalidBillingFlowException(fieldName + " length must be less than or equal to " + maxLength);
        }
        return text;
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) {
            return true;
        }
        if (!(object instanceof BusinessIdentity)) {
            return false;
        }
        BusinessIdentity that = (BusinessIdentity) object;
        return Objects.equals(bizType, that.bizType) && Objects.equals(bizId, that.bizId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(bizType, bizId);
    }

    @Override
    public String toString() {
        return "BusinessIdentity{"
                + "bizType='" + bizType + '\''
                + ", bizId='" + bizId + '\''
                + '}';
    }
}
