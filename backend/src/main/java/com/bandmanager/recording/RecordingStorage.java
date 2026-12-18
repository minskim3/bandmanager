package com.bandmanager.recording;

import jakarta.annotation.PreDestroy;
import java.io.InputStream;
import java.net.URI;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/** NFR-4: 녹음 파일을 S3 비공개 버킷에 두고, 재생은 만료가 짧은 서명 URL로만 한다. */
@Component
class RecordingStorage {

	/** 1시간 녹음을 끝까지 들으며 위치를 옮겨도 끊기지 않을 만큼만 */
	static final Duration PLAY_URL_TTL = Duration.ofHours(1);

	private final String bucket;

	private final S3Client s3;

	private final S3Presigner presigner;

	RecordingStorage(@Value("${storage.bucket:}") String bucket, @Value("${storage.region}") String region,
			@Value("${storage.endpoint:}") String endpoint, @Value("${storage.access-key:}") String accessKey,
			@Value("${storage.secret-key:}") String secretKey) {
		this.bucket = bucket;
		AwsCredentialsProvider credentials = accessKey.isBlank() ? DefaultCredentialsProvider.builder().build()
				: StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKey, secretKey));
		S3ClientBuilder client = S3Client.builder().region(Region.of(region)).credentialsProvider(credentials);
		S3Presigner.Builder presigner = S3Presigner.builder().region(Region.of(region)).credentialsProvider(credentials);
		if (!endpoint.isBlank()) {
			// 로컬·테스트의 S3 호환 서버: 버킷을 경로에 넣고, 꼭 필요할 때만 체크섬을 쓴다
			client.endpointOverride(URI.create(endpoint))
				.forcePathStyle(true)
				.requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
				.responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED);
			presigner.endpointOverride(URI.create(endpoint))
				.serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build());
		}
		this.s3 = client.build();
		this.presigner = presigner.build();
	}

	void put(String key, InputStream content, long size, String contentType) {
		requireBucket();
		s3.putObject(request -> request.bucket(bucket).key(key).contentType(contentType).contentLength(size),
				RequestBody.fromInputStream(content, size));
	}

	void delete(String key) {
		requireBucket();
		s3.deleteObject(request -> request.bucket(bucket).key(key));
	}

	String playUrl(String key) {
		requireBucket();
		GetObjectRequest object = GetObjectRequest.builder().bucket(bucket).key(key).build();
		return presigner
			.presignGetObject(request -> request.signatureDuration(PLAY_URL_TTL).getObjectRequest(object))
			.url()
			.toString();
	}

	private void requireBucket() {
		if (bucket.isBlank()) {
			throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "지금은 녹음을 올리거나 들을 수 없어요");
		}
	}

	@PreDestroy
	void close() {
		s3.close();
		presigner.close();
	}

}
