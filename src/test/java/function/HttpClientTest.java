package function;

import com.aliyun.credentials.AlibabaCloudCredentials;
import com.aliyun.credentials.Client;
import com.aliyun.credentials.models.Config;
import com.aliyun.credentials.models.CredentialModel;
import com.aliyun.credentials.provider.OIDCRoleArnCredentialProvider;
import com.aliyun.credentials.provider.RamRoleArnCredentialProvider;
import com.aliyun.credentials.utils.AuthConstant;
import org.junit.Assert;
import org.junit.Assume;
import org.junit.Test;

public class HttpClientTest {
    private static final String EXTERNAL_ID = "for-test";
    // The provider refreshes 15 minutes before expiry. Keep a cacheable session for the reuse assertions.
    private static final int DURATION_SECONDS = 1800;

    @Test
    public void exchangeGitHubTokenAndAssumeTestRole() {
        Assume.assumeTrue("1".equals(System.getenv("SDK_OIDC_INTEGRATION")));
        String sourceRole = required("ALIBABA_CLOUD_ROLE_ARN");
        String targetRole = required("SDK_CI_TARGET_ROLE_ARN");
        String session = required("ALIBABA_CLOUD_ROLE_SESSION_NAME");
        Assert.assertFalse("A distinct target role is required", sourceRole.equalsIgnoreCase(targetRole));

        OIDCRoleArnCredentialProvider oidc = OIDCRoleArnCredentialProvider.builder()
                .roleArn(sourceRole)
                .oidcProviderArn(required("ALIBABA_CLOUD_OIDC_PROVIDER_ARN"))
                .oidcTokenFilePath(required("ALIBABA_CLOUD_OIDC_TOKEN_FILE"))
                .roleSessionName(session)
                .build();
        try {
            CredentialModel source = oidc.getCredentials();
            assertSession(source, AuthConstant.OIDC_ROLE_ARN);
            assertCached(source, oidc.getCredentials());
            assumeWithProvider(oidc, source, targetRole, session + "-provider");
            assumeWithConfig(source, targetRole, session + "-client");
        } finally {
            oidc.close();
        }
    }

    private void assumeWithProvider(OIDCRoleArnCredentialProvider oidc, CredentialModel source,
                                    String role, String session) {
        RamRoleArnCredentialProvider provider = RamRoleArnCredentialProvider.builder()
                .credentialsProvider(oidc)
                .roleArn(role)
                .roleSessionName(session)
                .durationSeconds(DURATION_SECONDS)
                .externalId(EXTERNAL_ID)
                .build();
        try {
            CredentialModel target = provider.getCredentials();
            assertChainedSession(source, target);
            Assert.assertEquals("ram_role_arn/oidc_role_arn", target.getProviderName());
            assertCached(target, provider.getCredentials());
        } finally {
            provider.close();
        }
    }

    @SuppressWarnings("deprecation")
    private void assumeWithConfig(CredentialModel source, String role, String session) {
        Config config = new Config();
        config.type = AuthConstant.RAM_ROLE_ARN;
        config.accessKeyId = source.getAccessKeyId();
        config.accessKeySecret = source.getAccessKeySecret();
        config.securityToken = source.getSecurityToken();
        config.roleArn = role;
        config.roleSessionName = session;
        config.roleSessionExpiration = DURATION_SECONDS;
        config.externalId = EXTERNAL_ID;
        Client client = new Client(config);
        CredentialModel target = client.getCredential();
        assertChainedSession(source, target);
        Assert.assertEquals("ram_role_arn/static_sts", target.getProviderName());
        Assert.assertTrue(target.getAccessKeyId().equals(client.getAccessKeyId()));
        Assert.assertTrue(target.getAccessKeySecret().equals(client.getAccessKeySecret()));
        Assert.assertTrue(target.getSecurityToken().equals(client.getSecurityToken()));
        assertCached(target, client.getCredential());
    }

    private static String required(String name) {
        String value = System.getenv(name);
        Assert.assertTrue("Missing " + name, value != null && !value.isEmpty());
        return value;
    }

    private static void assertSession(AlibabaCloudCredentials credentials, String type) {
        Assert.assertEquals(type, credentials.getType());
        Assert.assertTrue(credentials.getAccessKeyId() != null && !credentials.getAccessKeyId().isEmpty());
        Assert.assertTrue(credentials.getAccessKeySecret() != null && !credentials.getAccessKeySecret().isEmpty());
        Assert.assertTrue(credentials.getSecurityToken() != null && !credentials.getSecurityToken().isEmpty());
    }

    // Boolean assertions keep credential values out of JUnit failure messages.
    private static void assertChainedSession(AlibabaCloudCredentials source, AlibabaCloudCredentials target) {
        assertSession(target, AuthConstant.RAM_ROLE_ARN);
        Assert.assertFalse(source.getAccessKeyId().equals(target.getAccessKeyId()));
        Assert.assertFalse(source.getSecurityToken().equals(target.getSecurityToken()));
    }

    private static void assertCached(AlibabaCloudCredentials first, AlibabaCloudCredentials next) {
        Assert.assertTrue(first.getAccessKeyId().equals(next.getAccessKeyId()));
        Assert.assertTrue(first.getAccessKeySecret().equals(next.getAccessKeySecret()));
        Assert.assertTrue(first.getSecurityToken().equals(next.getSecurityToken()));
    }
}
