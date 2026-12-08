package org.invest;

import com.mysql.cj.jdbc.MysqlDataSource;
import org.springframework.jdbc.core.JdbcTemplate;

public class Conexao {

    public static JdbcTemplate conectar() {
        String host = System.getenv()
                .getOrDefault("DB_HOST", "ctr-userdata");

        String porta = System.getenv()
                .getOrDefault("DB_PORT", "3306");

        String usuario = System.getenv()
                .getOrDefault("DB_USER", "root");

        String senha = System.getenv("DB_PASSWORD");

        if (senha == null || senha.isBlank()) {
            throw new IllegalStateException(
                    "DB_PASSWORD não configurado."
            );
        }

        MysqlDataSource dataSource = new MysqlDataSource();

        dataSource.setURL(
                "jdbc:mysql://" + host + ":" + porta
                        + "/scoreinvest"
                        + "?allowPublicKeyRetrieval=true&useSSL=false"
        );

        dataSource.setUser(usuario);
        dataSource.setPassword(senha);

        return new JdbcTemplate(dataSource);
    }
}