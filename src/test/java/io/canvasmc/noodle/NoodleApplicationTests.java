package io.canvasmc.noodle;

import io.canvasmc.noodle.database.schema.SchemaInitializer;
import java.time.Duration;
import org.jooq.DSLContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@IntegrationTest
class NoodleApplicationTests {

    @Autowired
    private DSLContext dsl;

    // starting the context already created the schema once, every later start runs it against the existing one
    @Test
    void schemaInitializationIsRepeatable() {
        new SchemaInitializer(this.dsl).initialize().block(Duration.ofMinutes(1));
    }

}
