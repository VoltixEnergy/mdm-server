package com.voltix.client;

import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

import java.io.PrintWriter;
import java.io.StringWriter;

public class S3Provider {

  private final AwsCredentialsProvider credentials;

  public S3Provider() {
    this.credentials = DefaultCredentialsProvider.create();
  }

  public S3Client getS3Client() {
    try {
      return S3Client.builder()
          .region(Region.US_EAST_1)
          .credentialsProvider(credentials)
          .build();

    } catch (Exception e) {
      System.out.printf("ERROR | %s | S3 Client | %s%n", System.currentTimeMillis(), e.getMessage());
      StringWriter sw = new StringWriter();
      PrintWriter pw = new PrintWriter(sw);
      e.printStackTrace(pw);
      String stackTraceString = sw.toString();
      System.out.println(stackTraceString);
    }

    return null;
  }
}
