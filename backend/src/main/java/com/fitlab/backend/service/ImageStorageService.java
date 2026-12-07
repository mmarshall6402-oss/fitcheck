package com.fitlab.backend.service;

import com.fitlab.backend.config.StorageProperties;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/**
 * Stores uploaded images in S3 when fitlab.s3-bucket is set (prod), otherwise on local
 * disk served via /uploads/** (dev, see WebConfig). Callers only see the returned URL.
 */
@Service
public class ImageStorageService {

    private final Path uploadDir;
    private final String bucket;
    private final String baseUrl;
    private final S3Client s3;

    public ImageStorageService(StorageProperties props) {
        this.uploadDir = Path.of(props.getUploadDir());
        this.bucket = props.getS3Bucket();
        if (bucket.isBlank()) {
            this.s3 = null;
            this.baseUrl = "/uploads";
            try {
                Files.createDirectories(uploadDir);
            } catch (IOException e) {
                throw new UncheckedIOException("Could not create upload directory: " + uploadDir, e);
            }
        } else {
            // Credentials come from the default chain (EB instance profile in prod).
            this.s3 = S3Client.builder().region(Region.of(props.getS3Region())).build();
            this.baseUrl = props.getPublicBaseUrl().isBlank()
                    ? "https://" + bucket + ".s3." + props.getS3Region() + ".amazonaws.com"
                    : props.getPublicBaseUrl().replaceAll("/+$", "");
        }
    }

    /** Stores the file under the item's id (one photo per item, overwriting any previous one) and returns its public URL. */
    public String store(UUID itemId, MultipartFile file) {
        return storeAs(itemId.toString() + extensionOf(file.getOriginalFilename()), file);
    }

    /** Stores the file under a fresh random name (many per item allowed) and returns its public URL. */
    public String storeAttachment(MultipartFile file) {
        return storeAs(UUID.randomUUID() + extensionOf(file.getOriginalFilename()), file);
    }

    private String storeAs(String filename, MultipartFile file) {
        try {
            if (s3 != null) {
                s3.putObject(PutObjectRequest.builder().bucket(bucket).key("uploads/" + filename)
                                .contentType(file.getContentType()).build(),
                        RequestBody.fromInputStream(file.getInputStream(), file.getSize()));
                return baseUrl + "/uploads/" + filename;
            }
            Path target = uploadDir.resolve(filename).normalize();
            if (!target.getParent().equals(uploadDir)) {
                throw new IllegalArgumentException("Invalid file name");
            }
            file.transferTo(target);
            return baseUrl + "/" + filename;
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to store file " + filename, e);
        }
    }

    private String extensionOf(String originalFilename) {
        if (originalFilename == null) {
            return ".jpg";
        }
        int dot = originalFilename.lastIndexOf('.');
        // Only allow a short alphanumeric extension: the name becomes an S3 key / file path.
        String ext = dot >= 0 ? originalFilename.substring(dot) : "";
        return ext.matches("\\.[A-Za-z0-9]{1,5}") ? ext : ".jpg";
    }
}
