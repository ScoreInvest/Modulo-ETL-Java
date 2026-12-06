package org.invest;

import org.springframework.jdbc.core.JdbcTemplate;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

import java.io.File;

public class Main {

    public static void main(String[] args) throws Exception {
        System.setProperty("log4j2.statusLoggerLevel", "OFF");

        String acao = args.length == 0 ? "verificar" : args[0];

        if (args.length > 1
                || !(acao.equals("verificar") || acao.equals("importar"))) {
            System.err.println("Use verificar ou importar.");
            System.exit(2);
            return;
        }

        boolean importar = acao.equals("importar");
        String caminho = "cotacoes.xlsx";

        Log.registrar("INICIO", "-", "Ação: " + acao);

        NotificadorSlack slack = null;

        if (importar) {
            slack = new NotificadorSlack();
            slack.enviarMensagem("Iniciando a importação das cotações");

            String nomeBucket = "s3-scoreinvest-teste2";

            try (S3Client s3Client = new S3Provider().getS3Client()) {
                try {
                    s3Client.createBucket(
                            CreateBucketRequest.builder()
                                    .bucket(nomeBucket)
                                    .build()
                    );

                    System.out.println("Bucket criado!");
                } catch (BucketAlreadyOwnedByYouException e) {
                    System.out.println("Bucket já existe, seguindo...");
                }

                s3Client.putObject(
                        PutObjectRequest.builder()
                                .bucket(nomeBucket)
                                .key("cotacoes.xlsx")
                                .build(),
                        RequestBody.fromFile(new File(caminho))
                );

                System.out.println("Planilha enviada para o S3!");

                for (S3Object objeto : s3Client.listObjects(
                        ListObjectsRequest.builder()
                                .bucket(nomeBucket)
                                .build()
                ).contents()) {
                    System.out.println("Objeto: " + objeto.key());
                }
            }
        }

        JdbcTemplate jdbcTemplate = Conexao.conectar();

        Log.registrar(
                "CONEXAO",
                "scoreinvest",
                "Conexão com o banco estabelecida"
        );

        ExportadorExcel exportadorExcel =
                new ExportadorExcel(jdbcTemplate);

        // Mantém os logs no terminal e no TXT.
        exportadorExcel.processarArquivo(caminho, importar);

        if (slack != null) {
            slack.enviarMensagem(
                    "A importação das cotações foi concluída."
            );
        }

        Log.registrar("FIM", "-", "Sistema encerrado");
    }
}
