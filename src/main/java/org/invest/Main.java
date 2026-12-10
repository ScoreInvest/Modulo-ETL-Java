package org.invest;

import org.springframework.jdbc.core.JdbcTemplate;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class Main {

    public static void main(String[] args) throws Exception {
        System.setProperty("log4j2.statusLoggerLevel", "OFF");

        if (args.length > 1
                || (args.length == 1 && !"verificar".equals(args[0]))) {
            System.err.println("Use: verificar");
            System.exit(2);
            return;
        }

        String bucket = System.getenv("S3_BUCKET");
        if (bucket == null || bucket.isBlank()) {
            throw new IllegalStateException("Defina S3_BUCKET com o nome do bucket de cotações.");
        }

        String chave = System.getenv("S3_KEY");
        if (chave == null || chave.isBlank()) {
            chave = "cotacoes.xlsx";
        }

        Log.registrar("INICIO", "-", "Verificação das cotações");

        GetObjectRequest requisicao = GetObjectRequest.builder()
                .bucket(bucket)
                .key(chave)
                .build();

        Path pasta = Files.createTempDirectory("scoreinvest-");
        Path planilha = pasta.resolve("cotacoes.xlsx");
        try {
            Log.registrar("S3", "-", "Baixando s3://" + bucket + "/" + chave);
            try (S3Client s3 = new S3Provider().getS3Client()) {
                s3.getObject(requisicao, planilha);
            }
            Log.registrar("S3", "-", "Planilha baixada com sucesso");

            JdbcTemplate jdbcTemplate = Conexao.conectar();
            ExportadorExcel exportador = new ExportadorExcel(jdbcTemplate);
            exportador.processarArquivo(planilha.toString(), false);

            Log.registrar("FIM", "-", "Verificação encerrada");
        } finally {
            try {
                Files.deleteIfExists(planilha);
                Files.deleteIfExists(pasta);
            } catch (IOException erro) {
                System.err.println("Falha ao limpar os arquivos temporários: " + erro.getMessage());
            }
        }
    }
}
