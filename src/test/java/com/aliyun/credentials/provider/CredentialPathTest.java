package com.aliyun.credentials.provider;

import com.aliyun.credentials.exception.CredentialException;
import com.aliyun.credentials.http.CompatibleUrlConnClient;
import com.aliyun.credentials.http.FormatType;
import com.aliyun.credentials.http.HttpRequest;
import com.aliyun.credentials.http.HttpResponse;
import com.aliyun.credentials.models.CredentialModel;
import com.aliyun.credentials.utils.AuthConstant;
import com.aliyun.credentials.utils.AuthUtils;
import com.aliyun.credentials.utils.CredentialPath;
import com.aliyun.credentials.utils.ProviderName;
import org.junit.Assert;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.mockito.ArgumentMatchers;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Production vectors for the credentialPath contract (workitem 60475). Every
 * vector runs the real provider with a mocked transport, so no cloud call is
 * made.
 */
public class CredentialPathTest {

    private static final String ROLE_ARN = "acs:ram::1234567890123456:role/demo";
    private static final String STS_BODY = "{\"Credentials\":{\"Expiration\":\"2099-12-12T1:1:1Z\","
            + "\"AccessKeyId\":\"ak\",\"AccessKeySecret\":\"sk\",\"SecurityToken\":\"token\"}}";
    private static final String IMDS_BODY = "{\"Code\":\"Success\",\"AccessKeyId\":\"ak\",\"AccessKeySecret\":\"sk\","
            + "\"SecurityToken\":\"token\",\"Expiration\":\"2099-12-12T1:1:1Z\"}";

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    private static CompatibleUrlConnClient stsTransport(String body) {
        CompatibleUrlConnClient client = mock(CompatibleUrlConnClient.class);
        HttpResponse response = new HttpResponse("test");
        response.setResponseCode(200);
        response.setHttpContent(body.getBytes(), "UTF-8", FormatType.JSON);
        when(client.syncInvoke(ArgumentMatchers.<HttpRequest>any())).thenReturn(response);
        return client;
    }

    private static CredentialModel staticCredential(String securityToken) {
        return CredentialModel.builder()
                .accessKeyId("ak")
                .accessKeySecret("sk")
                .securityToken(securityToken)
                .type(securityToken == null ? AuthConstant.ACCESS_KEY : AuthConstant.STS)
                .providerName(securityToken == null ? ProviderName.STATIC_AK : ProviderName.STATIC_STS)
                .build();
    }

    private static void clearEnvironmentMaterial() {
        AuthUtils.setEnvironmentAccessKeyId(null);
        AuthUtils.setEnvironmentAccessKeySecret(null);
        AuthUtils.setEnvironmentSecurityToken(null);
    }

    @Test
    public void staticParametersReportParamSource() {
        CredentialModel ak = StaticCredentialsProvider.builder()
                .credential(staticCredential(null))
                .build()
                .getCredentials();
        Assert.assertEquals("p,a", ak.getCredentialPath());

        CredentialModel sts = StaticCredentialsProvider.builder()
                .credential(staticCredential("token"))
                .build()
                .getCredentials();
        Assert.assertEquals("p,t", sts.getCredentialPath());

        CredentialModel bearer = StaticCredentialsProvider.builder()
                .credential(CredentialModel.builder().bearerToken("b").type(AuthConstant.BEARER).build())
                .build()
                .getCredentials();
        Assert.assertEquals("p,b", bearer.getCredentialPath());

        // A snapshot that already reports a path keeps it.
        CredentialModel given = staticCredential(null).setCredentialPath("e,a");
        Assert.assertEquals("e,a", StaticCredentialsProvider.builder().credential(given).build()
                .getCredentials().getCredentialPath());

        // Types the helper cannot describe leave the field empty on purpose.
        CredentialModel custom = CredentialModel.builder().type("custom").build();
        Assert.assertTrue(com.aliyun.credentials.utils.StringUtils.isEmpty(
                StaticCredentialsProvider.builder().credential(custom).build()
                        .getCredentials().getCredentialPath()));
    }

    @Test
    public void staticMaterialDistinguishesParametersEnvironmentAndMixed() {
        try {
            AuthUtils.setEnvironmentAccessKeyId("env-ak");
            AuthUtils.setEnvironmentAccessKeySecret("env-sk");
            AuthUtils.setEnvironmentSecurityToken(null);

            CredentialModel mixed = StaticCredentialsProvider.builder()
                    .accessKeyId("param-ak")
                    .build()
                    .getCredentials();
            Assert.assertEquals("m,a", mixed.getCredentialPath());
            Assert.assertEquals("param-ak", mixed.getAccessKeyId());
            Assert.assertEquals("env-sk", mixed.getAccessKeySecret());

            CredentialModel params = StaticCredentialsProvider.builder()
                    .accessKeyId("param-ak")
                    .accessKeySecret("param-sk")
                    .build()
                    .getCredentials();
            Assert.assertEquals("p,a", params.getCredentialPath());

            CredentialModel paramsSts = StaticCredentialsProvider.builder()
                    .accessKeyId("param-ak")
                    .accessKeySecret("param-sk")
                    .securityToken("param-token")
                    .build()
                    .getCredentials();
            Assert.assertEquals("p,t", paramsSts.getCredentialPath());
            Assert.assertEquals("param-token", paramsSts.getSecurityToken());

            CredentialModel explicitToken = StaticCredentialsProvider.builder()
                    .securityToken("param-token")
                    .build()
                    .getCredentials();
            Assert.assertEquals("m,t", explicitToken.getCredentialPath());
            Assert.assertEquals("env-ak", explicitToken.getAccessKeyId());
            Assert.assertEquals("env-sk", explicitToken.getAccessKeySecret());
            Assert.assertEquals("param-token", explicitToken.getSecurityToken());

            AuthUtils.setEnvironmentSecurityToken("env-token");
            CredentialModel mixedSts = StaticCredentialsProvider.builder()
                    .accessKeyId("param-ak")
                    .accessKeySecret("param-sk")
                    .build()
                    .getCredentials();
            Assert.assertEquals("m,t", mixedSts.getCredentialPath());
            Assert.assertEquals(ProviderName.STATIC_STS, mixedSts.getProviderName());
        } finally {
            clearEnvironmentMaterial();
        }

        // An empty builder still reports nothing.
        Assert.assertNull(StaticCredentialsProvider.builder().build().getCredentials());
        try {
            StaticCredentialsProvider.builder().accessKeyId("").build().getCredentials();
            Assert.fail();
        } catch (CredentialException e) {
            Assert.assertEquals("AccessKeyId cannot be empty.", e.getMessage());
        }
        try {
            StaticCredentialsProvider.builder().accessKeySecret("sk").build().getCredentials();
            Assert.fail();
        } catch (CredentialException e) {
            Assert.assertEquals("AccessKeyId cannot be empty.", e.getMessage());
        }
        try {
            StaticCredentialsProvider.builder().accessKeyId("ak").accessKeySecret("").securityToken("t")
                    .build().getCredentials();
            Assert.fail();
        } catch (CredentialException e) {
            Assert.assertEquals("AccessKeySecret cannot be empty.", e.getMessage());
        }
    }

    @Test
    public void environmentProviderReportsMaterialType() {
        try {
            AuthUtils.setEnvironmentAccessKeyId("ak");
            AuthUtils.setEnvironmentAccessKeySecret("sk");
            AuthUtils.setEnvironmentSecurityToken(null);
            Assert.assertEquals("e,a", new EnvironmentVariableCredentialsProvider().getCredentials()
                    .getCredentialPath());

            AuthUtils.setEnvironmentSecurityToken("token");
            Assert.assertEquals("e,t", new EnvironmentVariableCredentialsProvider().getCredentials()
                    .getCredentialPath());
        } finally {
            clearEnvironmentMaterial();
        }
    }

    @Test
    public void instanceMetadataReportsInstanceRole() {
        ECSMetadataServiceCredentialsFetcher fetcher = new ECSMetadataServiceCredentialsFetcher("role");
        CredentialModel credential = fetcher.fetch(stsTransport(IMDS_BODY)).value();
        Assert.assertEquals("i,f,t", credential.getCredentialPath());
    }

    @Test
    public void legacyOidcReportsTheFileItActuallyUses() throws Exception {
        Path tokenFile = folder.newFile("legacy-oidc.token").toPath();
        Files.write(tokenFile, "file-token".getBytes(StandardCharsets.UTF_8));
        try {
            AuthUtils.setEnvironmentOIDCToken("env-token");
            AuthUtils.setEnvironmentOIDCTokenFilePath(tokenFile.toString());

            OIDCRoleArnCredentialProvider explicit = new OIDCRoleArnCredentialProvider(
                    ROLE_ARN, "provider-arn", tokenFile.toString());
            CredentialModel explicitCredential = explicit.createCredential(stsTransport(STS_BODY)).value();
            Assert.assertEquals("file-token", explicit.getOIDCToken());
            Assert.assertEquals("p,o,w,t", explicitCredential.getCredentialPath());

            OIDCRoleArnCredentialProvider fallback = new OIDCRoleArnCredentialProvider(
                    ROLE_ARN, "provider-arn", null);
            CredentialModel fallbackCredential = fallback.createCredential(stsTransport(STS_BODY)).value();
            Assert.assertEquals("file-token", fallback.getOIDCToken());
            Assert.assertEquals("e,o,w,t", fallbackCredential.getCredentialPath());
        } finally {
            AuthUtils.setEnvironmentOIDCToken(null);
            AuthUtils.setEnvironmentOIDCTokenFilePath(null);
        }
    }

    @Test
    public void oidcTokenSourceIsRecordedWhenTheProviderIsBuilt() throws Exception {
        Path tokenFile = folder.newFile("oidc.token").toPath();
        Files.write(tokenFile, "file-token".getBytes(StandardCharsets.UTF_8));
        try {
            AuthUtils.setEnvironmentOIDCToken(null);
            AuthUtils.setEnvironmentOIDCTokenFilePath(null);

            OIDCRoleArnCredentialProvider params = OIDCRoleArnCredentialProvider.builder()
                    .oidcToken("explicit-token")
                    .oidcProviderArn("provider-arn")
                    .roleArn(ROLE_ARN)
                    .build();
            Assert.assertEquals("p,w,t", params.createCredential(stsTransport(STS_BODY)).value()
                    .getCredentialPath());

            OIDCRoleArnCredentialProvider paramsFile = OIDCRoleArnCredentialProvider.builder()
                    .oidcTokenFilePath(tokenFile.toString())
                    .oidcProviderArn("provider-arn")
                    .roleArn(ROLE_ARN)
                    .build();
            Assert.assertEquals("p,o,w,t", paramsFile.createCredential(stsTransport(STS_BODY)).value()
                    .getCredentialPath());

            AuthUtils.setEnvironmentOIDCToken("env-token");
            OIDCRoleArnCredentialProvider envToken = OIDCRoleArnCredentialProvider.builder()
                    .oidcProviderArn("provider-arn")
                    .roleArn(ROLE_ARN)
                    .build();
            Assert.assertEquals("e,w,t", envToken.createCredential(stsTransport(STS_BODY)).value()
                    .getCredentialPath());

            AuthUtils.setEnvironmentOIDCToken(null);
            AuthUtils.setEnvironmentOIDCTokenFilePath(tokenFile.toString());
            OIDCRoleArnCredentialProvider envFile = OIDCRoleArnCredentialProvider.builder()
                    .oidcProviderArn("provider-arn")
                    .roleArn(ROLE_ARN)
                    .build();
            Assert.assertEquals("e,o,w,t", envFile.createCredential(stsTransport(STS_BODY)).value()
                    .getCredentialPath());
        } finally {
            AuthUtils.setEnvironmentOIDCToken(null);
            AuthUtils.setEnvironmentOIDCTokenFilePath(null);
        }
    }

    @Test
    public void assumeRoleAppendsItsActionToTheInnerPath() {
        try {
            AuthUtils.setEnvironmentAccessKeyId("ak");
            AuthUtils.setEnvironmentAccessKeySecret("sk");
            AuthUtils.setEnvironmentSecurityToken(null);

            RamRoleArnCredentialProvider fromAk = RamRoleArnCredentialProvider.builder()
                    .credentialsProvider(new EnvironmentVariableCredentialsProvider())
                    .roleArn(ROLE_ARN)
                    .build();
            Assert.assertEquals("e,a,r,t", fromAk.createCredential(stsTransport(STS_BODY)).value()
                    .getCredentialPath());
            fromAk.close();

            AuthUtils.setEnvironmentSecurityToken("token");
            RamRoleArnCredentialProvider fromSts = RamRoleArnCredentialProvider.builder()
                    .credentialsProvider(new EnvironmentVariableCredentialsProvider())
                    .roleArn(ROLE_ARN)
                    .build();
            Assert.assertEquals("e,t,r,t", fromSts.createCredential(stsTransport(STS_BODY)).value()
                    .getCredentialPath());
            fromSts.close();

            // A second AssumeRole keeps every observed action in order.
            CredentialModel firstHop = CredentialModel.builder()
                    .accessKeyId("ak")
                    .accessKeySecret("sk")
                    .securityToken("token")
                    .type(AuthConstant.STS)
                    .providerName("ram_role_arn/env")
                    .credentialPath("e,a,r,t")
                    .build();
            RamRoleArnCredentialProvider secondHop = RamRoleArnCredentialProvider.builder()
                    .credentialsProvider(new FixedCredentialsProvider(firstHop))
                    .roleArn(ROLE_ARN)
                    .build();
            Assert.assertEquals("e,a,r,t,r,t", secondHop.createCredential(stsTransport(STS_BODY)).value()
                    .getCredentialPath());
            secondHop.close();

            // An inner provider without a path still reports the unknown source.
            CredentialModel unknownInner = CredentialModel.builder()
                    .accessKeyId("ak")
                    .accessKeySecret("sk")
                    .type(AuthConstant.ACCESS_KEY)
                    .providerName("custom")
                    .build();
            RamRoleArnCredentialProvider unknown = RamRoleArnCredentialProvider.builder()
                    .credentialsProvider(new FixedCredentialsProvider(unknownInner))
                    .roleArn(ROLE_ARN)
                    .build();
            Assert.assertEquals("u,r,t", unknown.createCredential(stsTransport(STS_BODY)).value()
                    .getCredentialPath());
            unknown.close();
        } finally {
            clearEnvironmentMaterial();
        }
    }

    @Test
    public void cliProfileRewritesTheFirstToken() throws Exception {
        // The wrapper composes with the paths the inner providers produce.
        CLIProfileCredentialsProvider cli = CLIProfileCredentialsProvider.builder().build();
        Assert.assertEquals("c,a", cli.wrapCredential(staticCredential(null)).getCredentialPath());
        Assert.assertEquals("c,t", cli.wrapCredential(staticCredential("token")).getCredentialPath());
        CredentialModel assumed = staticCredential("token").setCredentialPath("p,t,r,t");
        Assert.assertEquals("c,t,r,t", cli.wrapCredential(assumed).getCredentialPath());
        CredentialModel nested = staticCredential("token").setCredentialPath("p,a,r,t,r,t");
        Assert.assertEquals("c,a,r,t,r,t", cli.wrapCredential(nested).getCredentialPath());
        CredentialModel noPath = staticCredential(null).setCredentialPath("");
        Assert.assertEquals("c,a", cli.wrapCredential(noPath).getCredentialPath());

        // A CLI profile that holds static keys is read end to end from disk.
        Path home = folder.newFolder("home").toPath();
        Path aliyun = Files.createDirectory(home.resolve(".aliyun"));
        Files.write(aliyun.resolve("config.json"),
                ("{\"current\":\"dev\",\"profiles\":[{\"name\":\"dev\",\"mode\":\"AK\","
                        + "\"access_key_id\":\"ak\",\"access_key_secret\":\"sk\"}]}")
                        .getBytes(StandardCharsets.UTF_8));
        String originalHome = System.getProperty("user.home");
        try {
            System.setProperty("user.home", home.toString());
            cli = CLIProfileCredentialsProvider.builder().profileName("dev").build();
            Assert.assertEquals("c,a", cli.getCredentials().getCredentialPath());
        } finally {
            System.setProperty("user.home", originalHome);
            cli.close();
        }
    }

    @Test
    public void sdkProfileRewritesTheFirstToken() throws Exception {
        ProfileCredentialsProvider profile = new ProfileCredentialsProvider();
        Map<String, String> client = new HashMap<String, String>();
        client.put(AuthConstant.INI_TYPE, AuthConstant.ACCESS_KEY);
        client.put(AuthConstant.INI_ACCESS_KEY_ID, "ak");
        client.put(AuthConstant.INI_ACCESS_KEY_IDSECRET, "sk");

        java.lang.reflect.Method createCredential = ProfileCredentialsProvider.class.getDeclaredMethod(
                "createCredential", Map.class, CredentialsProviderFactory.class);
        createCredential.setAccessible(true);
        CredentialModel credential = (CredentialModel) createCredential.invoke(profile, client,
                new CredentialsProviderFactory());
        Assert.assertEquals("s,a", credential.getCredentialPath());
    }

    @Test
    public void defaultProviderKeepsTheInnerPath() {
        try {
            DefaultCredentialsProvider.addCredentialsProvider(new FixedCredentialsProvider(
                    staticCredential(null).setCredentialPath("e,a")));
            CredentialModel credential = new DefaultCredentialsProvider().getCredentials();
            Assert.assertEquals("default/" + ProviderName.STATIC_AK, credential.getProviderName());
            Assert.assertEquals("e,a", credential.getCredentialPath());
        } finally {
            DefaultCredentialsProvider.clearCredentialsProvider();
        }
    }

    @Test
    public void helpersCoverSourcesActionsAndTypes() {
        Assert.assertEquals("p", CredentialPath.materialSource(2, 0));
        Assert.assertEquals("e", CredentialPath.materialSource(0, 2));
        Assert.assertEquals("m", CredentialPath.materialSource(1, 1));
        Assert.assertEquals("a", CredentialPath.materialType(null));
        Assert.assertEquals("t", CredentialPath.materialType("token"));
        Assert.assertEquals("p,a", CredentialPath.path("p", null));
        Assert.assertEquals("p,t", CredentialPath.path("p", "token"));

        Assert.assertEquals("p,b", CredentialPath.parameterPath("bearer", null));
        Assert.assertEquals("p,b", CredentialPath.parameterPath("b", null));
        Assert.assertEquals("p,a", CredentialPath.parameterPath("access_key", null));
        Assert.assertEquals("p,a", CredentialPath.parameterPath("a", null));
        Assert.assertEquals("p,a", CredentialPath.parameterPath(null, null));
        Assert.assertEquals("p,t", CredentialPath.parameterPath("sts", null));
        Assert.assertEquals("p,t", CredentialPath.parameterPath("t", null));
        Assert.assertEquals("p,t", CredentialPath.parameterPath("custom", "token"));

        for (String source : new String[]{"p", "e", "j", "s", "c", "i", "o", "k", "h", "x", "m", "u"}) {
            Assert.assertTrue(source, CredentialPath.isKnownSource(source));
            Assert.assertEquals(source, "c,a", CredentialPath.rewriteSource(source + ",a", "c"));
        }
        Assert.assertFalse(CredentialPath.isKnownSource("q"));
        Assert.assertFalse(CredentialPath.isKnownSource(null));

        Assert.assertEquals("", CredentialPath.rewriteSource("", "c"));
        Assert.assertEquals("", CredentialPath.rewriteSource(null, "s"));
        Assert.assertEquals("c,a", CredentialPath.rewriteSource("p,a", "c"));
        Assert.assertEquals("s,zz,a", CredentialPath.rewriteSource("zz,a", "s"));
        Assert.assertEquals("c,o,w,t", CredentialPath.fromProfile("p,o,w,t", "c", null));
        Assert.assertEquals("s,t", CredentialPath.fromProfile("", "s", "token"));
        Assert.assertEquals("s,a", CredentialPath.fromProfile(null, "s", null));
        Assert.assertEquals("m,t", CredentialPath.fromProfile("m,t", "c", "token"));
        Assert.assertEquals("i,f,t", CredentialPath.fromProfile("i,f,t", "c", "token"));
        Assert.assertEquals("e,w,t", CredentialPath.fromProfile("e,w,t", "c", "token"));

        Assert.assertEquals("u,r,t", CredentialPath.appendAction(null, "r", "t"));
        Assert.assertEquals("e,a,r,t", CredentialPath.appendAction("e,a", "r", "t"));
    }

    @Test
    public void opaqueAndSessionProducersReportTheirPaths() throws Exception {
        Map<String, String> payload = new HashMap<String, String>();
        payload.put("Code", "Success");
        payload.put("AccessKeyId", "ak");
        payload.put("AccessKeySecret", "sk");
        payload.put("SecurityToken", "token");
        payload.put("Expiration", "2099-12-12T1:1:1Z");
        String body = new com.google.gson.Gson().toJson(payload);

        URLCredentialProvider uri = URLCredentialProvider.builder()
                .credentialsURI("http://localhost/credentials")
                .build();
        Assert.assertEquals("h,t", uri.getNewSessionCredentials(stsTransport(body)).value().getCredentialPath());

        RsaKeyPairCredentialProvider rsa = RsaKeyPairCredentialProvider.builder()
                .publicKeyId("public")
                .privateKey("private")
                .build();
        HttpResponse rsaResponse = new HttpResponse("test");
        rsaResponse.setResponseCode(200);
        rsaResponse.setHttpContent(("{\"SessionAccessKey\":{\"SessionAccessKeyId\":\"ak\","
                + "\"SessionAccessKeySecret\":\"sk\",\"Expiration\":\"2099-12-12T1:1:1Z\"}}")
                .getBytes(), "UTF-8", FormatType.JSON);
        CompatibleUrlConnClient rsaClient = mock(CompatibleUrlConnClient.class);
        when(rsaClient.syncInvoke(any(HttpRequest.class))).thenReturn(rsaResponse);
        Assert.assertEquals("p,q,a", rsa.createCredential(rsaClient).value().getCredentialPath());
        Path keyFile = Files.createTempFile("credential-path-rsa", ".pem");
        try {
            Files.write(keyFile, "private".getBytes(StandardCharsets.UTF_8));
            RsaKeyPairCredentialProvider fileRsa = RsaKeyPairCredentialProvider.builder()
                    .publicKeyId("public").privateKeyFile(keyFile.toString()).build();
            Assert.assertEquals("k,q,a", fileRsa.createCredential(rsaClient).value().getCredentialPath());
        } finally {
            Files.deleteIfExists(keyFile);
        }
    }

    /**
     * Provider returning an already acquired snapshot, used to model the inner
     * provider of a wrapper without another acquisition.
     */
    static final class FixedCredentialsProvider implements AlibabaCloudCredentialsProvider {
        private final CredentialModel credential;

        FixedCredentialsProvider(CredentialModel credential) {
            this.credential = credential;
        }

        @Override
        public CredentialModel getCredentials() {
            return this.credential;
        }

        @Override
        public String getProviderName() {
            return this.credential.getProviderName();
        }

        @Override
        public void close() {
        }
    }
}
