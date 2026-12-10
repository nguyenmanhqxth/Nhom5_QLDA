package qltv.com.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "r2")
public class R2Properties {

    private String accountId;
    private String endpoint;
    private String accessKey;
    private String secretKey;
    private String bucket;
    private String publicUrl;
    private String bookFolder = "books";
    private String avatarFolder = "avatars";

    public String getAccountId() { return accountId; }
    public void setAccountId(String accountId) { this.accountId = accountId; }

    public String getEndpoint() { return endpoint; }
    public void setEndpoint(String endpoint) { this.endpoint = endpoint; }

    public String getAccessKey() { return accessKey; }
    public void setAccessKey(String accessKey) { this.accessKey = accessKey; }

    public String getSecretKey() { return secretKey; }
    public void setSecretKey(String secretKey) { this.secretKey = secretKey; }

    public String getBucket() { return bucket; }
    public void setBucket(String bucket) { this.bucket = bucket; }

    public String getPublicUrl() { return publicUrl; }
    public void setPublicUrl(String publicUrl) { this.publicUrl = publicUrl; }

    public String getBookFolder() { return bookFolder; }
    public void setBookFolder(String bookFolder) { this.bookFolder = bookFolder; }

    public String getAvatarFolder() { return avatarFolder; }
    public void setAvatarFolder(String avatarFolder) { this.avatarFolder = avatarFolder; }

    public String resolveBookFolder() {
        return normalizeFolder(bookFolder, "books");
    }

    public String resolveAvatarFolder() {
        return normalizeFolder(avatarFolder, "avatars");
    }

    private String normalizeFolder(String rawFolder, String fallback) {
        String candidate = (rawFolder == null || rawFolder.isBlank()) ? fallback : rawFolder.trim();
        candidate = candidate.replace('\\', '/');
        while (candidate.startsWith("/")) {
            candidate = candidate.substring(1);
        }
        while (candidate.endsWith("/")) {
            candidate = candidate.substring(0, candidate.length() - 1);
        }
        if (bucket != null && !bucket.isBlank()) {
            String bucketPrefix = bucket.trim() + "/";
            if (candidate.startsWith(bucketPrefix)) {
                candidate = candidate.substring(bucketPrefix.length());
            }
        }
        return candidate.isBlank() ? fallback : candidate;
    }

    public String resolveEndpoint() {
        if (endpoint != null && !endpoint.isBlank()) {
            String trimmed = endpoint.trim();
            while (trimmed.endsWith("/")) {
                trimmed = trimmed.substring(0, trimmed.length() - 1);
            }
            if (bucket != null && !bucket.isBlank() && trimmed.endsWith("/" + bucket.trim())) {
                trimmed = trimmed.substring(0, trimmed.length() - bucket.trim().length() - 1);
            }
            return trimmed;
        }
        if (accountId != null && !accountId.isBlank()) {
            return "https://" + accountId.trim() + ".r2.cloudflarestorage.com";
        }
        return null;
    }

    public String resolvePublicUrl() {
        if (publicUrl == null || publicUrl.isBlank()) {
            return null;
        }
        String trimmed = publicUrl.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }

    public boolean isConfigured() {
        return resolveEndpoint() != null
            && accessKey != null && !accessKey.isBlank()
            && secretKey != null && !secretKey.isBlank()
            && bucket != null && !bucket.isBlank();
    }
}
