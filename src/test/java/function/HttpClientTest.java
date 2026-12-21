package function;

import com.aliyun.credentials.AlibabaCloudCredentials;
import com.aliyun.credentials.provider.OIDCRoleArnCredentialProvider;
import org.junit.Assert;
import org.junit.Assume;
import org.junit.Test;

public class HttpClientTest {
    @Test
    public void exchangeGitHubTokenAndReuseSession() {
        Assume.assumeTrue("1".equals(System.getenv("SDK_OIDC_INTEGRATION")));
        OIDCRoleArnCredentialProvider provider = OIDCRoleArnCredentialProvider.builder()
                .roleArn(System.getenv("ALIBABA_CLOUD_ROLE_ARN"))
                .oidcProviderArn(System.getenv("ALIBABA_CLOUD_OIDC_PROVIDER_ARN"))
                .oidcTokenFilePath(System.getenv("ALIBABA_CLOUD_OIDC_TOKEN_FILE"))
                .roleSessionName(System.getenv("ALIBABA_CLOUD_ROLE_SESSION_NAME"))
                .build();
        try {
            AlibabaCloudCredentials credentials = provider.getCredentials();
            Assert.assertNotNull(credentials.getSecurityToken());
            Assert.assertNotNull(credentials.getAccessKeyId());
            Assert.assertNotNull(credentials.getAccessKeySecret());
            Assert.assertTrue(credentials.getSecurityToken().equals(provider.getCredentials().getSecurityToken()));
        } finally {
            provider.close();
        }
    }
}
