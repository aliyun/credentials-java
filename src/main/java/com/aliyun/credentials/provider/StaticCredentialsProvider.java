package com.aliyun.credentials.provider;

import com.aliyun.credentials.exception.CredentialException;
import com.aliyun.credentials.models.CredentialModel;
import com.aliyun.credentials.utils.AuthConstant;
import com.aliyun.credentials.utils.AuthUtils;
import com.aliyun.credentials.utils.CredentialPath;
import com.aliyun.credentials.utils.ProviderName;
import com.aliyun.credentials.utils.StringUtils;

public class StaticCredentialsProvider implements AlibabaCloudCredentialsProvider {
    /**
     * Snapshot handed in by the caller. Its material is always reported as
     * caller parameters.
     */
    private CredentialModel credential;
    /**
     * Optional material read with an environment fallback, mirroring the
     * static AK/STS providers of the other SDK languages.
     */
    private String accessKeyId;
    private String accessKeySecret;
    private String securityToken;

    private StaticCredentialsProvider(Builder builder) {
        this.credential = builder.credential;
        this.accessKeyId = builder.accessKeyId;
        this.accessKeySecret = builder.accessKeySecret;
        this.securityToken = builder.securityToken;
    }

    public static Builder builder() {
        return new Builder();
    }

    @Override
    public CredentialModel getCredentials() {
        if (this.credential != null) {
            if (StringUtils.isEmpty(this.credential.getCredentialPath())) {
                this.credential.setCredentialPath(
                        CredentialPath.parameterPath(this.credential.getType(), this.credential.getSecurityToken()));
            }
            return this.credential;
        }
        if (this.accessKeyId == null && this.accessKeySecret == null && this.securityToken == null) {
            return null;
        }
        return materialCredential();
    }

    /**
     * Build the snapshot from parameters that fall back to environment
     * variables, reporting whether the material came from parameters,
     * environment variables or both.
     */
    private CredentialModel materialCredential() {
        int explicit = 0;
        int fromEnv = 0;

        String resolvedAccessKeyId = this.accessKeyId;
        if (StringUtils.isEmpty(resolvedAccessKeyId)) {
            resolvedAccessKeyId = AuthUtils.getEnvironmentAccessKeyId();
            fromEnv++;
        } else {
            explicit++;
        }
        if (StringUtils.isEmpty(resolvedAccessKeyId)) {
            throw new CredentialException("AccessKeyId cannot be empty.");
        }

        String resolvedAccessKeySecret = this.accessKeySecret;
        if (StringUtils.isEmpty(resolvedAccessKeySecret)) {
            resolvedAccessKeySecret = AuthUtils.getEnvironmentAccessKeySecret();
            fromEnv++;
        } else {
            explicit++;
        }
        if (StringUtils.isEmpty(resolvedAccessKeySecret)) {
            throw new CredentialException("AccessKeySecret cannot be empty.");
        }

        String resolvedSecurityToken = this.securityToken;
        if (StringUtils.isEmpty(resolvedSecurityToken)) {
            resolvedSecurityToken = AuthUtils.getEnvironmentSecurityToken();
            if (!StringUtils.isEmpty(resolvedSecurityToken)) {
                fromEnv++;
            }
        } else {
            explicit++;
        }

        boolean sts = !StringUtils.isEmpty(resolvedSecurityToken);
        return CredentialModel.builder()
                .accessKeyId(resolvedAccessKeyId)
                .accessKeySecret(resolvedAccessKeySecret)
                .securityToken(resolvedSecurityToken)
                .type(sts ? AuthConstant.STS : AuthConstant.ACCESS_KEY)
                .providerName(sts ? ProviderName.STATIC_STS : ProviderName.STATIC_AK)
                .credentialPath(CredentialPath.path(CredentialPath.materialSource(explicit, fromEnv),
                        resolvedSecurityToken))
                .build();
    }

    public static final class Builder {
        private CredentialModel credential;
        private String accessKeyId;
        private String accessKeySecret;
        private String securityToken;

        public Builder credential(CredentialModel credential) {
            this.credential = credential;
            return this;
        }

        /**
         * Access key id supplied by the caller; an empty value falls back to
         * the environment.
         */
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

        public StaticCredentialsProvider build() {
            return new StaticCredentialsProvider(this);
        }
    }

    @Override
    public String getProviderName() {
        return this.credential != null ? this.credential.getProviderName() : null;
    }

    @Override
    public void close() {
    }
}
