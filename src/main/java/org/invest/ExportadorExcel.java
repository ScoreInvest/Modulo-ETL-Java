package org.invest;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.List;

public class ExportadorExcel extends Exportador<List<List<Object>>> {

    private static final int MAX_INSERCOES = 1000;

    public ExportadorExcel(JdbcTemplate jdbcTemplate) {
        super(jdbcTemplate);
    }

    @Override
    public void exportar(List<List<Object>> dados) {

        String sql = """
            INSERT INTO cotacoes (
                data_cotacao,
                ticker,
                preco_abertura,
                preco_fechamento,
                preco_maximo,
                preco_minimo,
                volume
            )
            VALUES (?, ?, ?, ?, ?, ?, ?)
            """;

        int inseridos = 0;
        int erros = 0;

        for (int i = 1; i < dados.size(); i++) {

            if (inseridos >= MAX_INSERCOES) {
                Log.registrar("LIMITE", "cotacoes",
                        "Limite de " + MAX_INSERCOES +
                                " inserções atingido, importação interrompida");
                break;
            }

            List<Object> linha = dados.get(i);

            try {
                if (linha.size() < 7) {
                    throw new IllegalArgumentException(
                            "Linha " + (i + 1) +
                                    " possui menos de 7 colunas."
                    );
                }

                String dataTexto = linha.get(0).toString().trim();
                LocalDate data = LocalDate.parse(
                        dataTexto.substring(0, 10)
                );

                String ticker = linha.get(1).toString().trim();

                BigDecimal abertura = decimal(linha.get(2));
                BigDecimal fechamento = decimal(linha.get(3));
                BigDecimal maxima = decimal(linha.get(4));
                BigDecimal minima = decimal(linha.get(5));
                BigDecimal volume = decimal(linha.get(6));

                jdbcTemplate.update(
                        sql,
                        Date.valueOf(data),
                        ticker,
                        abertura,
                        fechamento,
                        maxima,
                        minima,
                        volume
                );

                inseridos++;

                Log.registrar("INSERT", "cotacoes",
                        "ticker=" + ticker + ", data=" + data);

            } catch (DuplicateKeyException e) {

                erros++;

                Log.registrar("ERRO", "cotacoes",
                        "Linha " + (i + 1) +
                                ": cotação já cadastrada");

            } catch (Exception e) {

                erros++;

                Log.registrar("ERRO", "cotacoes",
                        "Linha " + (i + 1) + ": " + e.getMessage());
            }
        }

        Log.registrar("IMPORTACAO", "cotacoes",
                inseridos + " inserido(s), " + erros + " erro(s)");
    }

    // Mantém compatibilidade com a chamada antiga.
    public void importar(List<List<Object>> dados) {
        exportar(dados);
    }

    private BigDecimal decimal(Object valor) {

        String texto = valor.toString()
                .trim()
                .replace(",", ".");

        return new BigDecimal(texto);
    }


    public void verificarNovasCotacoes(List<List<Object>> dados) {
    java.util.Set<String> cadastradas = new java.util.HashSet<>();

    jdbcTemplate.query(
            "SELECT data_cotacao, ticker FROM cotacoes",
            (org.springframework.jdbc.core.RowCallbackHandler) rs -> {
                String chave = rs.getDate("data_cotacao")
                        + "|" + rs.getString("ticker").trim()
                        .toUpperCase(java.util.Locale.ROOT);

                cadastradas.add(chave);
            }
    );

    java.util.Set<String> verificadas = new java.util.HashSet<>();
    int novas = 0;

    for (int i = 1; i < dados.size(); i++) {
        List<Object> linha = dados.get(i);

        LocalDate data = LocalDate.parse(
                linha.get(0).toString().trim().substring(0, 10)
        );

        String ticker = linha.get(1).toString().trim()
                .toUpperCase(java.util.Locale.ROOT);

        String chave = data + "|" + ticker;

        if (verificadas.add(chave) && !cadastradas.contains(chave)) {
            novas++;
        }
    }

    Log.registrar(
            "VERIFICACAO",
            "cotacoes",
            novas == 0
                    ? "Nenhuma cotação nova encontrada."
                    : novas + " cotação(ões) nova(s) encontrada(s)."
    );
    }

public void processarArquivo(
        String caminho,
        boolean importar
) throws Exception {

    // Contadores: lidas, novas, inseridas e repetidas no arquivo.
    int[] contadores = new int[4];

    java.util.Set<String> verificadas = new java.util.HashSet<>();

    String consulta = """
            SELECT 1
            FROM cotacoes
            WHERE data_cotacao = ? AND ticker = ?
            LIMIT 1
            """;

    String insercao = """
            INSERT INTO cotacoes (
                data_cotacao,
                ticker,
                preco_abertura,
                preco_fechamento,
                preco_maximo,
                preco_minimo,
                volume
            )
            VALUES (?, ?, ?, ?, ?, ?, ?)
            """;

    // Reutiliza a mesma conexão e os mesmos comandos durante a leitura.
    try (
            java.sql.Connection conexao =
                    jdbcTemplate.getDataSource().getConnection();

            java.sql.PreparedStatement buscar =
                    conexao.prepareStatement(consulta);

            java.sql.PreparedStatement inserir =
                    conexao.prepareStatement(insercao)
    ) {
        LeitorExcel.percorrer(caminho, linha -> {
            contadores[0]++;

            try {
                LocalDate data = LocalDate.parse(
                        linha.get(0).trim().substring(0, 10)
                );

                String ticker = linha.get(1).trim()
                        .toUpperCase(java.util.Locale.ROOT);

                if (ticker.isEmpty() || ticker.length() > 20) {
                    throw new IllegalArgumentException("Ticker inválido.");
                }

                String chave = data + "|" + ticker;

                // Guarda apenas as chaves, sem acumular as linhas do Excel.
                if (!verificadas.add(chave)) {
                    contadores[3]++;
                    return;
                }

                buscar.setDate(1, Date.valueOf(data));
                buscar.setString(2, ticker);

                boolean existe;

                try (java.sql.ResultSet resultado = buscar.executeQuery()) {
                    existe = resultado.next();
                }

                if (!existe) {
                    contadores[1]++;

                    // Mantém o limite original de 1.000 inserções.
                    if (importar && contadores[2] < 1000) {
                        inserir.setDate(1, Date.valueOf(data));
                        inserir.setString(2, ticker);
                        inserir.setBigDecimal(3, decimal(linha.get(2)));
                        inserir.setBigDecimal(4, decimal(linha.get(3)));
                        inserir.setBigDecimal(5, decimal(linha.get(4)));
                        inserir.setBigDecimal(6, decimal(linha.get(5)));
                        inserir.setBigDecimal(7, decimal(linha.get(6)));

                        try {
                            inserir.executeUpdate();
                            contadores[2]++;

                        } catch (java.sql.SQLException e) {
                            // Se outra execução inseriu a mesma cotação,
                            // confirma sua existência antes de ignorar.
                            buscar.setDate(1, Date.valueOf(data));
                            buscar.setString(2, ticker);

                            try (java.sql.ResultSet resultado =
                                         buscar.executeQuery()) {

                                if (!resultado.next()) {
                                    throw e;
                                }
                            }

                            contadores[1]--;
                        }
                    }
                }

                if (contadores[0] % 5000 == 0) {
                    System.out.println(
                            "Progresso: " + contadores[0]
                                    + " linhas analisadas..."
                    );
                }

            } catch (Exception e) {
                throw new IllegalStateException(
                        "Falha na linha de dados "
                                + contadores[0] + ".",
                        e
                );
            }
        });
    }

    if (importar) {
        Log.registrar(
                "IMPORTACAO",
                "cotacoes",
                contadores[2] + " cotação(ões) inserida(s). "
                        + (contadores[1] - contadores[2])
                        + " nova(s) pendente(s) pelo limite."
        );
    } else {
        Log.registrar(
                "VERIFICACAO",
                "cotacoes",
                contadores[1] == 0
                        ? "Nenhuma cotação nova encontrada."
                        : contadores[1]
                                + " cotação(ões) nova(s) encontrada(s)."
        );
    }

    System.out.println(
            "Linhas analisadas: " + contadores[0]
                    + " | Repetidas no arquivo: " + contadores[3]
    );

    notificarConclusao(
            contadores[0],
            contadores[1],
            contadores[3]
    );
}

    private void notificarConclusao(
            int lidas,
            int novas,
            int repetidas
    ) {
        try {
            String sql = """
                SELECT DISTINCT TRIM(n.canal) AS canal
                FROM user_core.configuracao_notificacao n
                JOIN user_core.usuario u
                    ON u.id_usuario = n.id_usuario
                JOIN user_core.empresa e
                    ON e.id_empresa = u.id_empresa
                WHERE n.tipo_alerta = 'EXECUCAO_ETL'
                  AND n.ativo = 1
                  AND u.ativo = 1
                  AND e.ativo = 1
                  AND TRIM(n.canal) <> ''
                ORDER BY canal
                """;

            java.util.List<String> canais =
                    jdbcTemplate.queryForList(sql, String.class);

            if (canais.isEmpty()) {
                System.out.println(
                        "Nenhuma configuração de notificação ativa."
                );
                return;
            }

            String mensagem = "ScoreInvest — Verificação concluída"
                    + "\nCanais informados nas configurações: "
                    + String.join(", ", canais)
                    + "\nLinhas analisadas: " + lidas
                    + "\nNovas cotações encontradas: " + novas
                    + "\nRepetidas no arquivo: " + repetidas;

            new NotificadorSlack().enviarMensagem(mensagem);

        } catch (Exception e) {
            System.err.println(
                    "Verificação concluída, mas houve falha na notificação: "
                            + e.getClass().getSimpleName()
            );
        }
    }

}

