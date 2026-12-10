package org.invest;

import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

public class S3Provider {

    private final AwsCredentialsProvider credentials;

    public S3Provider() {
        this.credentials = DefaultCredentialsProvider.create();
    }

    public S3Client getS3Client() {
        String regiao = System.getenv("AWS_REGION");
        return S3Client.builder()
                .region(regiao == null || regiao.isBlank() ? Region.US_EAST_1 : Region.of(regiao))
                .credentialsProvider(credentials)
                .build();
    }
}
