package mn.icsi437.file.manager.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.ObjectCannedACL;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.io.InputStream;

@Service
public class SpacesClient {

    private final S3Client s3;

    @Value("${spaces.bucket}")   private String bucket;
    @Value("${spaces.region}")   private String region;
    @Value("${spaces.endpoint}") private String endpoint;

    public SpacesClient(S3Client s3) {
        this.s3 = s3;
    }

    /**
     * Uploads a file to Spaces and returns its public URL.
     */
    public String upload(String key, InputStream content, long contentLength, String contentType)
            throws IOException {
        PutObjectRequest req = PutObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .contentType(contentType)
                .contentLength(contentLength)
                .acl(ObjectCannedACL.PUBLIC_READ)
                .build();

        s3.putObject(req, RequestBody.fromInputStream(content, contentLength));

        // Build the public URL. Format: https://<bucket>.<region>.digitaloceanspaces.com/<key>
        return String.format("https://%s.%s.digitaloceanspaces.com/%s", bucket, region, key);
    }
}