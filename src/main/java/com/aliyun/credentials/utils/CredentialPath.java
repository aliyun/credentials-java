package com.aliyun.credentials.utils;

/**
 * Encodes the acquisition path reported next to a credential snapshot.
 *
 * <p>Sources: p caller parameters, e environment variables, j JVM system
 * properties, s SDK profile, c CLI profile, i instance metadata, o OIDC file,
 * k RSA private key file, h HTTP credentials URI, x external process,
 * m mixed material, u unknown. Actions: f instance role, w OIDC exchange,
 * r AssumeRole, l CloudSSO, v OAuth, q RSA session key, g opaque upstream.
 * Types: a AK/SK, t STS, b Bearer, y RSA key pair, z unknown.</p>
 *
 * <p>Tokens are comma separated in acquisition order; the last token is the
 * final credential type. The whole field is "u" when nothing is known.</p>
 */
public final class CredentialPath {

    public static final String SOURCE_PARAMS = "p";
    public static final String SOURCE_ENV = "e";
    public static final String SOURCE_SYSTEM = "j";
    public static final String SOURCE_SDK_PROFILE = "s";
    public static final String SOURCE_CLI_PROFILE = "c";
    public static final String SOURCE_INSTANCE = "i";
    public static final String SOURCE_OIDC_FILE = "o";
    public static final String SOURCE_RSA_FILE = "k";
    public static final String SOURCE_URI = "h";
    public static final String SOURCE_EXTERNAL = "x";
    public static final String SOURCE_MATERIAL = "m";
    public static final String SOURCE_UNKNOWN = "u";

    public static final String ACTION_INSTANCE_ROLE = "f";
    public static final String ACTION_OIDC = "w";
    public static final String ACTION_ASSUME_ROLE = "r";
    public static final String ACTION_CLOUD_SSO = "l";
    public static final String ACTION_OAUTH = "v";
    public static final String ACTION_RSA = "q";
    public static final String ACTION_OPAQUE = "g";

    public static final String TYPE_AK = "a";
    public static final String TYPE_STS = "t";
    public static final String TYPE_BEARER = "b";
    public static final String TYPE_ID_TOKEN = "d";
    public static final String TYPE_RSA = "y";
    public static final String TYPE_UNKNOWN = "z";

    private CredentialPath() {
    }

    /**
     * Report whether the token is one of the known source codes.
     */
    public static boolean isKnownSource(String token) {
        return SOURCE_PARAMS.equals(token) || SOURCE_ENV.equals(token) || SOURCE_SYSTEM.equals(token)
                || SOURCE_SDK_PROFILE.equals(token) || SOURCE_CLI_PROFILE.equals(token)
                || SOURCE_INSTANCE.equals(token) || SOURCE_OIDC_FILE.equals(token)
                || SOURCE_RSA_FILE.equals(token) || SOURCE_URI.equals(token)
                || SOURCE_EXTERNAL.equals(token) || SOURCE_MATERIAL.equals(token)
                || SOURCE_UNKNOWN.equals(token);
    }

    /**
     * Report where the material came from when a provider accepts both
     * explicit parameters and environment fallbacks.
     *
     * @param explicit number of fields supplied by the caller
     * @param fromEnv  number of fields read from the environment
     */
    public static String materialSource(int explicit, int fromEnv) {
        if (fromEnv == 0) {
            return SOURCE_PARAMS;
        }
        if (explicit == 0) {
            return SOURCE_ENV;
        }
        return SOURCE_MATERIAL;
    }

    /**
     * Report the final material type this snapshot represents.
     */
    public static String materialType(String securityToken) {
        return StringUtils.isEmpty(securityToken) ? TYPE_AK : TYPE_STS;
    }

    /**
     * Encode a path whose material came directly from one known source.
     */
    public static String path(String source, String securityToken) {
        return source + "," + materialType(securityToken);
    }

    /**
     * Encode the path of a credential handed to a provider as parameters. The
     * type of the handed in snapshot decides the final type token; types this
     * helper cannot describe keep an empty path so consumers fall back to the
     * provider-name mapping.
     */
    public static String parameterPath(String type, String securityToken) {
        if (TYPE_BEARER.equals(type) || "bearer".equals(type)) {
            return SOURCE_PARAMS + "," + TYPE_BEARER;
        }
        if (TYPE_STS.equals(type) || "sts".equals(type) || !StringUtils.isEmpty(securityToken)) {
            return SOURCE_PARAMS + "," + TYPE_STS;
        }
        if (StringUtils.isEmpty(type) || "access_key".equals(type) || TYPE_AK.equals(type)) {
            return SOURCE_PARAMS + "," + TYPE_AK;
        }
        return "";
    }

    /**
     * Replace the source of an inner path with the outer source, keeping the
     * observed material and actions. It is used when a profile provider drills
     * into another provider: the profile is the real origin of the material
     * even though the inner provider read it.
     */
    public static String rewriteSource(String innerPath, String source) {
        if (StringUtils.isEmpty(innerPath)) {
            return "";
        }
        String[] tokens = innerPath.split(",", -1);
        if (tokens.length > 0 && isKnownSource(tokens[0])) {
            tokens[0] = source;
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < tokens.length; i++) {
                if (i > 0) {
                    sb.append(',');
                }
                sb.append(tokens[i]);
            }
            return sb.toString();
        }
        return source + "," + innerPath;
    }

    /**
     * Attribute profile-supplied parameters while retaining observed sources.
     */
    public static String fromProfile(String innerPath, String source, String securityToken) {
        if (StringUtils.isEmpty(innerPath)) {
            return path(source, securityToken);
        }
        if (innerPath.startsWith(SOURCE_PARAMS + ",")) {
            return source + innerPath.substring(SOURCE_PARAMS.length());
        }
        return innerPath;
    }

    /**
     * Append one action and the final credential type to an already ordered
     * path, preserving duplicates.
     */
    public static String appendAction(String path, String action, String typeCode) {
        String base = StringUtils.isEmpty(path) ? SOURCE_UNKNOWN : path;
        return base + "," + action + "," + typeCode;
    }
}
