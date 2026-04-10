package com.example.demo.service;

import java.time.Duration;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CopyObjectRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Response;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Object;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

@Service
public class S3Service {

    private final S3Client s3;
    private final S3Presigner presigner;

    @Value("${aws.bucket.name}")
    private String bucket;

    public S3Service(
            @Value("${aws.region}") String region,
            @Value("${aws.accessKey}") String accessKey,
            @Value("${aws.secretKey}") String secretKey) {

        AwsBasicCredentials credentials = AwsBasicCredentials.create(accessKey, secretKey);
        var credProvider = StaticCredentialsProvider.create(credentials);
        var regionObj = software.amazon.awssdk.regions.Region.of(region);

        this.s3 = S3Client.builder()
                .region(regionObj)
                .credentialsProvider(credProvider)
                .build();

        this.presigner = S3Presigner.builder()
                .region(regionObj)
                .credentialsProvider(credProvider)
                .build();
    }

    // ── LIST ALL FILES (admin folder) ──────────────────────────
    public List<String> listFiles() {
        ListObjectsV2Response res = s3.listObjectsV2(
                ListObjectsV2Request.builder().bucket(bucket).build());
        return res.contents().stream()
                .map(S3Object::key)
                .filter(key -> !key.endsWith("/"))
                .collect(Collectors.toList());
    }

    // ── LIST FILES IN A SPECIFIC FOLDER ────────────────────────
    public List<String> listFilesInFolder(String prefix) {
        ListObjectsV2Response res = s3.listObjectsV2(
                ListObjectsV2Request.builder().bucket(bucket).prefix(prefix).build());
        return res.contents().stream()
                .map(S3Object::key)
                .filter(key -> !key.endsWith("/"))
                .collect(Collectors.toList());
    }

    // ── UPLOAD FILE (admin uploads to admin/ folder) ───────────
    public String uploadFile(MultipartFile file, String folderPrefix) throws Exception {
        String key = folderPrefix + file.getOriginalFilename();
        s3.putObject(
                PutObjectRequest.builder()
                        .bucket(bucket)
                        .key(key)
                        .contentType(file.getContentType())
                        .build(),
                RequestBody.fromBytes(file.getBytes()));
        return key;
    }

    // ── UPLOAD USER FILE TO TEMP FOLDER ────────────────────────
    public String uploadUserFile(MultipartFile file, String userEmail) throws Exception {
        String key = "pending-uploads/" + userEmail + "/" + file.getOriginalFilename();
        s3.putObject(
                PutObjectRequest.builder()
                        .bucket(bucket)
                        .key(key)
                        .contentType(file.getContentType())
                        .build(),
                RequestBody.fromBytes(file.getBytes()));
        return key;
    }

    // ── MOVE FILE (from temp to admin folder after approval) ───
    public String moveFile(String sourceKey, String destFolder) {
        String destKey = destFolder + sourceKey.substring(sourceKey.lastIndexOf('/') + 1);
        s3.copyObject(CopyObjectRequest.builder()
                .sourceBucket(bucket).sourceKey(sourceKey)
                .destinationBucket(bucket).destinationKey(destKey)
                .build());
        s3.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(sourceKey).build());
        return destKey;
    }

    // ── DELETE FILE ─────────────────────────────────────────────
    public void deleteFile(String key) {
        s3.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(key).build());
    }

    // ── GENERATE PRESIGNED DOWNLOAD URL (15 min expiry) ────────
    public String generatePresignedUrl(String key) {
        GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
                .signatureDuration(Duration.ofMinutes(15))
                .getObjectRequest(r -> r.bucket(bucket).key(key))
                .build();
        return presigner.presignGetObject(presignRequest).url().toString();
    }

    // ── DOWNLOAD FILE AS BYTES ──────────────────────────────────
    public byte[] downloadFile(String key) {
        ResponseBytes<GetObjectResponse> objectBytes = s3.getObjectAsBytes(
                GetObjectRequest.builder().bucket(bucket).key(key).build());
        return objectBytes.asByteArray();
    }

    // ── GET FILE SIZE ───────────────────────────────────────────
    public long getFileSize(String key) {
        HeadObjectResponse response = s3.headObject(
                HeadObjectRequest.builder().bucket(bucket).key(key).build());
        return response.contentLength();
    }
}