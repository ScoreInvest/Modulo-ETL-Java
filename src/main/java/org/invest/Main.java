package org.invest;

import org.springframework.jdbc.core.JdbcTemplate;

public class Main {

    public static void main(String[] args) throws Exception {
        System.setProperty("log4j2.statusLoggerLevel", "OFF");

        if (args.length > 1
                || (args.length == 1 && !"verificar".equals(args[0]))) {
            System.err.println("Use: verificar");
            System.exit(2);
            return;
        }

        Log.registrar("INICIO", "-", "Verificação das cotações");

        JdbcTemplate jdbcTemplate = Conexao.conectar();

        ExportadorExcel exportador =
                new ExportadorExcel(jdbcTemplate);

        exportador.processarArquivo("cotacoes.xlsx", false);

        Log.registrar("FIM", "-", "Verificação encerrada");
    }
}