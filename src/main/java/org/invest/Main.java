package org.invest;

import org.springframework.jdbc.core.JdbcTemplate;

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

        Log.registrar("INICIO", "-", "Ação: " + acao);

        JdbcTemplate jdbcTemplate = Conexao.conectar();

        ExportadorExcel exportadorExcel =
                new ExportadorExcel(jdbcTemplate);

        // O log permanece no terminal e no TXT.
        // Não configura a gravação na tabela logs.
        exportadorExcel.processarArquivo(
                "cotacoes.xlsx",
                acao.equals("importar")
        );

        Log.registrar("FIM", "-", "Sistema encerrado");
    }
}
