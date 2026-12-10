package qltv.com.service;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import qltv.com.config.R2Properties;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

import java.io.IOException;
import java.net.URI;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
public class R2StorageService {

    private static final Logger log = LoggerFactory.getLogger(R2StorageService.class);
    private static final long MAX_FILE_SIZE = 10L * 1024 * 1024; // 10 MB

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp", "gif", "svg");

    private static final Map<String, String> EXT_TO_CONTENT_TYPE = Map.of(
        "jpg", "image/jpeg",
        "jpeg", "image/jpeg",
        "png", "image/png",
        "webp", "image/webp",
        "gif", "image/gif",
        "svg", "image/svg+xml"
    );

    private static final Map<String, String> CONTENT_TYPE_TO_EXT = Map.of(
        "image/jpeg", "jpg",
        "image/jpg", "jpg",
        "image/png", "png",
        "image/webp", "webp",
        "image/gif", "gif",
        "image/svg+xml", "svg"
    );

    public record StoredObject(byte[] data, String contentType) {}

    private final R2Properties r2Properties;
    private volatile S3Client s3Client;
    private volatile boolean customClientInjected = false;

    @Autowired
    public R2StorageService(R2Properties r2Properties) {
        this.r2Properties = r2Properties;
    }

    public R2StorageService(R2Properties r2Properties, S3Client s3Client) {
        this.r2Properties = r2Properties;
        this.s3Client = s3Client;
        this.customClientInjected = s3Client != null;
    }

    public void setS3Client(S3Client s3Client) {
        this.s3Client = s3Client;
        this.customClientInjected = s3Client != null;
    }

    @PreDestroy
    public void close() {
        S3Client client = this.s3Client;
        if (client != null && !customClientInjected) {
            client.close();
        }
    }

    private S3Client getClient() {
        if (customClientInjected && s3Client != null) {
            return s3Client;
        }
        if (!r2Properties.isConfigured()) {
            throw new RuntimeException(
                "Chưa cấu hình Cloudflare R2! Vui lòng điền r2.account-id (hoặc r2.endpoint), "
                + "r2.access-key, r2.secret-key và r2.bucket trong application.properties.");
        }
        if (s3Client == null) {
            synchronized (this) {
                if (s3Client == null) {
                    s3Client = S3Client.builder()
                        .endpointOverride(URI.create(r2Properties.resolveEndpoint()))
                        .credentialsProvider(StaticCredentialsProvider.create(
                            AwsBasicCredentials.create(
                                r2Properties.getAccessKey().trim(),
                                r2Properties.getSecretKey().trim()
                            )
                        ))
                        .region(Region.of("auto"))
                        .serviceConfiguration(S3Configuration.builder()
                            .pathStyleAccessEnabled(true)
                            .chunkedEncodingEnabled(false)
                            .build())
                        .build();
                }
            }
        }
        return s3Client;
    }

    private String requireBucket() {
        String bucket = r2Properties.getBucket();
        if (bucket == null || bucket.isBlank()) {
            throw new RuntimeException("Chưa cấu hình tên bucket Cloudflare R2 (r2.bucket)!");
        }
        return bucket.trim();
    }

    private Set<String> allowedFolders() {
        return Set.of(r2Properties.resolveBookFolder(), r2Properties.resolveAvatarFolder());
    }

    private boolean isManagedKey(String key) {
        if (key == null || key.isBlank() || key.contains("..")) {
            return false;
        }
        for (String folder : allowedFolders()) {
            String prefix = folder + "/";
            if (key.startsWith(prefix) && key.length() > prefix.length()) {
                String rest = key.substring(prefix.length());
                if (rest.matches("[A-Za-z0-9._-]+")) {
                    return true;
                }
            }
        }
        return false;
    }

    public String uploadBookCover(MultipartFile file) {
        return uploadImage(file, r2Properties.resolveBookFolder());
    }

    public String uploadAvatar(MultipartFile file) {
        return uploadImage(file, r2Properties.resolveAvatarFolder());
    }

    public String uploadImage(MultipartFile file, String folder) {
        if (folder == null || folder.isBlank() || !allowedFolders().contains(folder)) {
            throw new IllegalArgumentException("Thư mục lưu trữ không hợp lệ: " + folder);
        }
        if (file == null || file.isEmpty()) {
            throw new RuntimeException("Vui lòng chọn file ảnh từ thiết bị!");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new RuntimeException("Kích thước ảnh không được vượt quá 10MB!");
        }

        String ext = resolveAndValidateExtension(file);
        String contentType = EXT_TO_CONTENT_TYPE.getOrDefault(ext, "image/jpeg");

        S3Client client = getClient();
        String bucket = requireBucket();
        String key = folder + "/" + UUID.randomUUID() + "." + ext;

        try {
            byte[] bytes = file.getBytes();
            PutObjectRequest putRequest = PutObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .contentType(contentType)
                .cacheControl("public, max-age=31536000, immutable")
                .build();
            client.putObject(putRequest, RequestBody.fromBytes(bytes));
        } catch (S3Exception e) {
            String msg = e.awsErrorDetails() != null && e.awsErrorDetails().errorMessage() != null
                ? e.awsErrorDetails().errorMessage()
                : e.getMessage();
            throw new RuntimeException("Không thể tải ảnh lên Cloudflare R2: " + msg, e);
        } catch (SdkException | IOException e) {
            throw new RuntimeException("Lỗi kết nối khi tải ảnh lên Cloudflare R2: " + e.getMessage(), e);
        }

        String publicUrl = r2Properties.resolvePublicUrl();
        if (publicUrl != null) {
            return publicUrl + "/" + key;
        }
        return "/media/" + key;
    }

    public Optional<StoredObject> downloadByKey(String rawKey) {
        if (rawKey == null || rawKey.isBlank()) {
            return Optional.empty();
        }
        String key = rawKey.startsWith("/") ? rawKey.substring(1) : rawKey;
        if (!isManagedKey(key)) {
            return Optional.empty();
        }
        if (!customClientInjected && !r2Properties.isConfigured()) {
            return Optional.empty();
        }
        try {
            ResponseBytes<GetObjectResponse> response = getClient().getObjectAsBytes(
                GetObjectRequest.builder()
                    .bucket(requireBucket())
                    .key(key)
                    .build()
            );
            String contentType = response.response().contentType();
            if (contentType == null || contentType.isBlank()) {
                String ext = extractExtension(key);
                contentType = EXT_TO_CONTENT_TYPE.getOrDefault(ext, "application/octet-stream");
            }
            return Optional.of(new StoredObject(response.asByteArray(), contentType));
        } catch (NoSuchKeyException e) {
            return Optional.empty();
        } catch (S3Exception e) {
            if (e.statusCode() == 404) {
                return Optional.empty();
            }
            log.warn("Không thể tải ảnh từ R2 (key={}): {}", key, e.getMessage());
            return Optional.empty();
        } catch (Exception e) {
            log.warn("Lỗi khi đọc ảnh từ R2 (key={}): {}", key, e.getMessage());
            return Optional.empty();
        }
    }

    public void deleteIfManaged(String imageUrl) {
        String key = extractManagedKey(imageUrl);
        if (key == null) {
            return;
        }
        if (!customClientInjected && !r2Properties.isConfigured()) {
            return;
        }
        try {
            getClient().deleteObject(DeleteObjectRequest.builder()
                .bucket(requireBucket())
                .key(key)
                .build());
        } catch (Exception e) {
            log.warn("Không thể xóa ảnh cũ trên R2 (key={}): {}", key, e.getMessage());
        }
    }

    String extractManagedKey(String imageUrl) {
        if (imageUrl == null || imageUrl.isBlank()) {
            return null;
        }
        String trimmed = imageUrl.trim();
        String key = null;
        if (trimmed.startsWith("/media/")) {
            key = trimmed.substring("/media/".length());
        } else {
            String publicUrl = r2Properties.resolvePublicUrl();
            if (publicUrl != null && trimmed.startsWith(publicUrl + "/")) {
                key = trimmed.substring(publicUrl.length() + 1);
            }
        }
        return isManagedKey(key) ? key : null;
    }

    private String resolveAndValidateExtension(MultipartFile file) {
        String contentType = file.getContentType();
        String normalizedMime = contentType == null
            ? ""
            : contentType.toLowerCase(Locale.ROOT).split(";")[0].trim();

        if (!normalizedMime.isEmpty()
            && !normalizedMime.equals("application/octet-stream")
            && !normalizedMime.startsWith("image/")) {
            throw new RuntimeException("Định dạng file không hợp lệ! Chỉ chấp nhận file ảnh (JPG, PNG, WEBP, GIF, SVG).");
        }

        String ext = extractExtension(file.getOriginalFilename());
        if (!ext.isEmpty()) {
            if (!ALLOWED_EXTENSIONS.contains(ext)) {
                throw new RuntimeException("Định dạng ảnh ." + ext + " không được hỗ trợ! Chỉ chấp nhận JPG, PNG, WEBP, GIF, SVG.");
            }
            return ext.equals("jpeg") ? "jpg" : ext;
        }

        String mappedExt = CONTENT_TYPE_TO_EXT.get(normalizedMime);
        if (mappedExt != null) {
            return mappedExt;
        }
        throw new RuntimeException("Không nhận diện được định dạng ảnh! Vui lòng chọn ảnh JPG, PNG, WEBP, GIF hoặc SVG.");
    }

    private String extractExtension(String filename) {
        if (filename == null || filename.isBlank()) {
            return "";
        }
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) {
            return "";
        }
        return filename.substring(dot + 1).toLowerCase(Locale.ROOT).trim();
    }
}
