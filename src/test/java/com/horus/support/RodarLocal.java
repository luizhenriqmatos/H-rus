package com.horus.support;

import com.horus.HorusApplication;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.springframework.boot.SpringApplication;

/**
 * Sobe o painel com um Postgres embutido, sem Docker. Só para olhar as telas na máquina de desenvolvimento:
 * {@code ./mvnw test-compile exec:java -Dexec.mainClass=com.horus.support.RodarLocal -Dexec.classpathScope=test}
 */
public final class RodarLocal {

    private RodarLocal() {}

    public static void main(String[] args) throws Exception {
        EmbeddedPostgres postgres = EmbeddedPostgres.builder().start();
        SpringApplication app = new SpringApplication(HorusApplication.class);
        app.setAdditionalProfiles("dev");
        app.run(
                "--spring.datasource.url=" + postgres.getJdbcUrl("postgres", "postgres"),
                "--spring.datasource.username=postgres",
                "--spring.datasource.password=postgres",
                "--server.port=" + System.getProperty("porta", "8080"),
                // Sem Mailpit rodando: e-mails só vão para o log
                "--horus.smtp.host=");
    }
}
