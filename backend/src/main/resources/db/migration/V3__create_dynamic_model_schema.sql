-- V3: Create dynamic_model schema and tables
CREATE SCHEMA IF NOT EXISTS dynamic_model;

CREATE TABLE dynamic_model.entity_definition (
    id          UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    name        VARCHAR(100) UNIQUE NOT NULL,
    description TEXT,
    created_at  TIMESTAMP    NOT NULL DEFAULT NOW()
);

CREATE TABLE dynamic_model.attribute_definition (
    id             UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    entity_id      UUID         NOT NULL REFERENCES dynamic_model.entity_definition(id) ON DELETE CASCADE,
    attribute_name VARCHAR(100) NOT NULL,
    data_type      VARCHAR(20)  NOT NULL CHECK (data_type IN ('STRING','NUMBER','BOOLEAN','DATE')),
    required       BOOLEAN      NOT NULL DEFAULT FALSE,
    UNIQUE (entity_id, attribute_name)
);

CREATE TABLE dynamic_model.dynamic_record (
    id         UUID      PRIMARY KEY DEFAULT gen_random_uuid(),
    entity_id  UUID      NOT NULL REFERENCES dynamic_model.entity_definition(id) ON DELETE CASCADE,
    properties JSONB     NOT NULL DEFAULT '{}',
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);
