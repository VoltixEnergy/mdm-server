package com.voltix;

import com.voltix.client.S3Provider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.PrintStream;
import java.net.*;
import java.nio.ByteBuffer;
import java.util.*;
import java.util.zip.CRC32;

// -[X] TODO: fazer um Dockerfile e docker-compose.yml para subir em uma EC2
//   -> [] TODO: configurar docker volumes para o sistema de log
// -[] TODO: fazer sistema de log para, posteriormente, um agente (.py) fazer a coleta
// -[X] TODO: fazer mais validações em relação ao pacote, a fim de uma simulação mais factível
// -[X] TODO: fazer sistema persistência de dados recebidos, seja database (PostgreSQL ou MySQL) ou data lake (S3), a fim
//  de uma simulação mais factível

// referência: https://www.youtube.com/watch?v=yre19cIpYrQ
public class Mdm {

  public static void main(String[] args) {
    int PORT = 9999;
    int LIMIT_TO_SEND = 4 * 100 * 300; // em média 3min (2 senders a 0.01s) e 1.4mb
    String BUCKET_NAME = "grupo3-simulador-mdm";
    String BUCKET_PREFIX = "raw/";

    List<String> packets = new ArrayList<String>();

    // HashMap criado para fazer a validação da sequência
    HashMap<Integer, Integer> idSeqHash = new HashMap<>();

    try {
      PrintStream fileOut = new PrintStream(new File("output.log"));

      System.setOut(fileOut);
      System.setErr(fileOut);

    } catch (FileNotFoundException e) {
      System.err.printf("ERROR | %s | message=Não foi possível criar o arquivo de log%n", System.currentTimeMillis());
    }

    // try-with-resources
    try (DatagramSocket socket = new DatagramSocket(PORT)) {
      System.out.printf("INFO | %s | message=Servidor está sendo executado na porta: %d%n", System.currentTimeMillis(), PORT);

      // buffer com 1024 bytes de espaço, é maior do que os 28 bytes que vão ser recebidos para evitar conflitos futuros
      byte[] buffer = new byte[1024];

      while (true) {
        long threadTimestamp = System.currentTimeMillis();

        // receive bloqueia a thread até um novo pacote ser recebido
        DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
        socket.receive(packet);

        // pega dos dados, iniciando até o índice 0 até o tamanho do pacote
        ByteBuffer byteBuffer = ByteBuffer.wrap(packet.getData(), 0, packet.getLength());

        // pega apenas o corpo do pacote, sem o CRC
        byte[] body = new byte[packet.getLength() - 4];
        byteBuffer.get(body);

        // pega o crc recebido em int e com o "& 0xFFFFFFFFL" converte para long sem sinal
        long crcReceived = byteBuffer.getInt() & 0xFFFFFFFFL;

        // calcula o CRC-32 do corpo do pacote
        CRC32 crc = new CRC32();
        crc.update(body);

        // faz a validação entre o CRC enviado e o CRC do corpo do pacote recebido
        if (crc.getValue() != crcReceived) {
          System.out.printf("WARN | %s | message=CRC inválido, descartado | r=%s c=%s%n", threadTimestamp, crcReceived, crc.getValue());
          continue;
        }

        // novo ByteBuffer para extrair as informações do corpo do pacote
        ByteBuffer byteBufferBody = ByteBuffer.wrap(body);

        // capturando todas as informações do corpo do pacote
        int id = byteBufferBody.getInt();
        int seq = byteBufferBody.getInt();
        double ts = byteBufferBody.getDouble();
        double kwh = byteBufferBody.getDouble();

        long packetTimestampMs = (long) (ts * 1000);

        if (!idSeqHash.containsKey(id))
          idSeqHash.put(id, 0);

        if (idSeqHash.get(id) == seq) {
          System.out.printf("WARN | %s | message=Pacote repetido, descartado | id=%d seq=%d kWh=%.5f ts=%s%n", threadTimestamp, id, seq, kwh, packetTimestampMs);
          continue;
        } else if (idSeqHash.get(id) > seq) {
          System.out.printf("WARN | %s | message=Pacote fora de ordem, descartado | id=%d seq=%d kWh=%.5f ts=%s%n", threadTimestamp, id, seq, kwh, packetTimestampMs);
          idSeqHash.put(id, seq);
          continue;
        } else if (idSeqHash.get(id) != seq -1) {
          System.out.printf("WARN | %s | message=%d pacotes foram perdidos | id=%d seq=%d kWh=%.5f ts=%s%n", threadTimestamp, seq - 1 - idSeqHash.get(id), id, seq, kwh, packetTimestampMs);
        }

        idSeqHash.put(id, seq);

        packets.add("" + id);
        packets.add("" + ts);
        packets.add("" + seq);
        packets.add("" + kwh);

        if (packets.size() >= LIMIT_TO_SEND) {
          Writer writer = new Writer();
          File file = writer.writeFile(packets);
          packets = new ArrayList<>();

          String fileName = BUCKET_PREFIX + System.currentTimeMillis() + "_" + UUID.randomUUID() + ".csv";

          PutObjectRequest putObjectRequest = PutObjectRequest.builder()
              .bucket(BUCKET_NAME)
              .key(fileName)
              .build();

          S3Client s3Client = new S3Provider().getS3Client();

          s3Client.putObject(putObjectRequest, RequestBody.fromFile(file));
          System.out.printf("INFO | %s | message=Dados enviados ao Bucket%n", System.currentTimeMillis());

        }
      }
    } catch (Exception e){
      System.out.printf("ERROR | %s | message=%s%n", System.currentTimeMillis(), e.getMessage());
      e.printStackTrace();
    }
  }

}
