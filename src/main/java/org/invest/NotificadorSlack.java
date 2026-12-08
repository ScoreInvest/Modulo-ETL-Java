package org.invest;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public class NotificadorSlack {

    public boolean enviarMensagem(String mensagem) {
        String webhook = System.getenv("SLACK_WEBHOOK_URL");

        if (webhook == null || webhook.isBlank()) {
            System.err.println("SLACK_WEBHOOK_URL não configurado.");
            return false;
        }

        String texto = mensagem
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");

        try {
            HttpClient cliente = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(5))
                    .build();

            HttpRequest requisicao = HttpRequest.newBuilder()
                    .uri(URI.create(webhook))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(
                            "{\"text\":\"" + texto + "\"}"
                    ))
                    .build();

            HttpResponse<String> resposta = cliente.send(
                    requisicao,
                    HttpResponse.BodyHandlers.ofString()
            );

            boolean enviado = resposta.statusCode() == 200
                    && "ok".equals(resposta.body().trim());

            System.out.println(enviado
                    ? "Slack aceitou a notificação."
                    : "Slack recusou a notificação. HTTP "
                    + resposta.statusCode());

            return enviado;

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println("Envio ao Slack interrompido.");
            return false;

        } catch (Exception e) {
            System.err.println(
                    "Falha no envio ao Slack: "
                            + e.getClass().getSimpleName()
            );
            return false;
        }
    }
}