package com.voltix;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public class Writer {

  public File writeFile(List<String> data) throws IOException {
    Path path = Files.createTempFile("file-", ".csv");

    try (
        FileOutputStream outputStream = new FileOutputStream(path.toFile(), false);
        OutputStreamWriter streamWriter = new OutputStreamWriter(outputStream, StandardCharsets.UTF_8);
        BufferedWriter bufferedWriter = new BufferedWriter(streamWriter);
    ) {
      String header = "id;timestamp;sequence;kwh";
      bufferedWriter.write(header);
      bufferedWriter.newLine();

      for (int i = 0; i < data.size(); i++) {
        bufferedWriter.write(data.get(i));
        if ((i + 1) % 4 == 0) {
          bufferedWriter.newLine();
        } else {
          bufferedWriter.write(";");
        }
      }

      bufferedWriter.flush();
      return path.toFile();
    } catch (Exception e) {
      System.out.printf("ERROR | %s | File Writer | %s%n", System.currentTimeMillis(), e.getMessage());
      StringWriter sw = new StringWriter();
      PrintWriter pw = new PrintWriter(sw);
      e.printStackTrace(pw);
      String stackTraceString = sw.toString();
      System.out.println(stackTraceString);
    }
    return null;
  }
}
