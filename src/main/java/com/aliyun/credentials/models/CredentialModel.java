// This file is auto-generated, don't edit it. Thanks.
package com.aliyun.credentials.models;

import com.aliyun.credentials.AlibabaCloudCredentials;
import com.aliyun.credentials.api.ICredentials;
import com.aliyun.credentials.utils.StringUtils;
import com.aliyun.tea.*;

public class CredentialModel extends TeaModel implements AlibabaCloudCredentials, ICredentials {
    public String accessKeyId;
    public String accessKeySecret;
    public String securityToken;
    public String bearerToken;
    public String type;
    public String providerName;
    /**
     * Ordered source/action/type codes (for example "e,a,r,t") describing how
     * this snapshot was acquired. It belongs to the same acquisition as the
     * material fields above and stays empty for producers that cannot report
     * one, so every consumer has to keep its provider-name fallback.
     */
    public String credentialPath;
    public long expiration;

    private CredentialModel(Builder builder) {
        this.accessKeyId = builder.accessKeyId;
        this.accessKeySecret = builder.accessKeySecret;
        this.securityToken = builder.securityToken;
        this.bearerToken = builder.bearerToken;
        this.type = builder.type;
        this.providerName = builder.providerName;
        this.credentialPath = builder.credentialPath;
        this.expiration = builder.expiration;
    }

    public static Builder builder() {
        return new Builder();
    }

    public CredentialModel setAccessKeyId(String accessKeyId) {
        this.accessKeyId = accessKeyId;
        return this;
    }

    @Override
    public String getAccessKeyId() {
        return this.accessKeyId;
    }

    public CredentialModel setAccessKeySecret(String accessKeySecret) {
        this.accessKeySecret = accessKeySecret;
        return this;
    }

    @Override
    public String getAccessKeySecret() {
        return this.accessKeySecret;
    }

    public CredentialModel setSecurityToken(String securityToken) {
        this.securityToken = securityToken;
        return this;
    }

    @Override
    public String getSecurityToken() {
        return this.securityToken;
    }

    public CredentialModel setType(String type) {
        this.type = type;
        return this;
    }

    @Override
    public String getType() {
        return this.type;
    }

    public long getExpiration() {
        return this.expiration;
    }

    public CredentialModel setBearerToken(String bearerToken) {
        this.bearerToken = bearerToken;
        return this;
    }

    @Override
    public String getBearerToken() {
        return this.bearerToken;
    }

    @Override
    public String getProviderName() {
        return providerName;
    }

    /**
     * @return the acquisition path reported with this snapshot, or an empty
     * string when the producer could not report one.
     */
    public String getCredentialPath() {
        return credentialPath;
    }

    public CredentialModel setCredentialPath(String credentialPath) {
        this.credentialPath = credentialPath;
        return this;
    }

    /**
     * 对敏感信息进行模糊处理，保留首尾字符
     *
     * @param value 需要模糊处理的字符串
     * @return 模糊处理后的字符串
     */
    private String maskSensitiveValue(String value) {
        if (value == null || value.length() <= 6) {
            return "****";
        }

        int length = value.length();
        int prefixLength = Math.min(3, length / 4);
        int suffixLength = Math.min(3, length / 4);

        String prefix = value.substring(0, prefixLength);
        String suffix = value.substring(length - suffixLength);

        StringBuilder masked = new StringBuilder();
        masked.append(prefix);
        for (int i = 0; i < length - prefixLength - suffixLength; i++) {
            masked.append("*");
        }
        masked.append(suffix);

        return masked.toString();
    }

    @Override
    public String toString() {
        if (!StringUtils.isEmpty(bearerToken)) {
            return String.format("Credential(bearerToken=%s, providerName=%s)",
                    maskSensitiveValue(bearerToken),
                    providerName);
        }
        return String.format("Credential(accessKeyId=%s, accessKeySecret=%s, securityToken=%s, providerName=%s, expiration=%s)",
                maskSensitiveValue(accessKeyId),
                maskSensitiveValue(accessKeySecret),
                maskSensitiveValue(securityToken),
                providerName,
                expiration);
    }

    public static final class Builder {
        private String accessKeyId;
        private String accessKeySecret;
        private String securityToken;
        private String bearerToken;
        private String type;
        private String providerName;
        private String credentialPath;
        private long expiration;

        public Builder accessKeyId(String accessKeyId) {
            this.accessKeyId = accessKeyId;
            return this;
        }

        public Builder accessKeySecret(String accessKeySecret) {
            this.accessKeySecret = accessKeySecret;
            return this;
        }

        public Builder securityToken(String securityToken) {
            this.securityToken = securityToken;
            return this;
        }

        public Builder bearerToken(String bearerToken) {
            this.bearerToken = bearerToken;
            return this;
        }

        public Builder type(String type) {
            this.type = type;
            return this;
        }

        public Builder providerName(String providerName) {
            this.providerName = providerName;
            return this;
        }

        public Builder credentialPath(String credentialPath) {
            this.credentialPath = credentialPath;
            return this;
        }

        public Builder expiration(long expiration) {
            this.expiration = expiration;
            return this;
        }

        public CredentialModel build() {
            return new CredentialModel(this);
        }
    }

}