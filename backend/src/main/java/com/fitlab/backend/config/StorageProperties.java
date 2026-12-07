package com.fitlab.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Local disk (fitlab.upload-dir) by default. Set fitlab.s3-bucket in prod so uploads
 * survive instance replacement; fitlab.public-base-url is the CDN/bucket URL images are served from.
 */
@ConfigurationProperties(prefix = "fitlab")
public class StorageProperties {

    private String uploadDir = System.getProperty("user.home") + "/fitlab-uploads";
    private String s3Bucket = "";
    private String s3Region = "us-east-1";
    private String publicBaseUrl = "";

    public String getUploadDir() { return uploadDir; }
    public void setUploadDir(String uploadDir) { this.uploadDir = uploadDir; }
    public String getS3Bucket() { return s3Bucket; }
    public void setS3Bucket(String s3Bucket) { this.s3Bucket = s3Bucket; }
    public String getS3Region() { return s3Region; }
    public void setS3Region(String s3Region) { this.s3Region = s3Region; }
    public String getPublicBaseUrl() { return publicBaseUrl; }
    public void setPublicBaseUrl(String publicBaseUrl) { this.publicBaseUrl = publicBaseUrl; }
}
