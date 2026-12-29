package io.canvasmc.noodle.configuration;

import io.canvasmc.noodle.database.schema.SchemaInitializer;
import io.r2dbc.spi.ConnectionFactory;
import java.time.Duration;
import org.jooq.DSLContext;
import org.jooq.SQLDialect;
import org.jooq.conf.Settings;
import org.jooq.impl.DSL;
import org.jspecify.annotations.NullMarked;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@NullMarked
public class DatabaseConfiguration {

    private static final Duration SCHEMA_INITIALIZATION_TIMEOUT = Duration.ofMinutes(2);

    static {
        System.setProperty("org.jooq.no-logo", System.getProperty("org.jooq.no-logo", "true"));
        System.setProperty("org.jooq.no-tips", System.getProperty("org.jooq.no-tips", "true"));
    }

    /**
     * The jOOQ context over the pooled R2DBC connection factory.
     *
     * <p>The schema is created here, before the context is handed out, so everything that uses the context sees a
     * complete schema.</p>
     */
    @Bean
    public DSLContext dslContext(final ConnectionFactory connectionFactory) {
        final Settings settings = new Settings()
                .withRenderSchema(false)
                .withExecuteLogging(false);
        final DSLContext dsl = DSL.using(connectionFactory, SQLDialect.POSTGRES, settings);
        new SchemaInitializer(dsl).initialize().block(SCHEMA_INITIALIZATION_TIMEOUT);
        return dsl;
    }

}
