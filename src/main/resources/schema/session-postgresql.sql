-- The tables of Spring Session, which are not entities and so not created by Hibernate. This is the schema that
-- ships with spring-session-jdbc for PostgreSQL with the names changed to carry the noodle_ prefix, and made
-- repeatable since it runs on every start.
CREATE TABLE IF NOT EXISTS noodle_session (
    primary_id CHAR(36) NOT NULL,
    session_id CHAR(36) NOT NULL,
    creation_time BIGINT NOT NULL,
    last_access_time BIGINT NOT NULL,
    max_inactive_interval INT NOT NULL,
    expiry_time BIGINT NOT NULL,
    principal_name VARCHAR(100),
    CONSTRAINT noodle_session_pk PRIMARY KEY (primary_id)
);

CREATE UNIQUE INDEX IF NOT EXISTS noodle_session_ix1 ON noodle_session (session_id);
CREATE INDEX IF NOT EXISTS noodle_session_ix2 ON noodle_session (expiry_time);
CREATE INDEX IF NOT EXISTS noodle_session_ix3 ON noodle_session (principal_name);

CREATE TABLE IF NOT EXISTS noodle_session_attributes (
    session_primary_id CHAR(36) NOT NULL,
    attribute_name VARCHAR(200) NOT NULL,
    attribute_bytes BYTEA NOT NULL,
    CONSTRAINT noodle_session_attributes_pk PRIMARY KEY (session_primary_id, attribute_name),
    CONSTRAINT noodle_session_attributes_fk FOREIGN KEY (session_primary_id)
        REFERENCES noodle_session (primary_id) ON DELETE CASCADE
);
