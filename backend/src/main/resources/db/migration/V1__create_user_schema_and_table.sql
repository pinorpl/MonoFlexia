-- V1: Create user service schema and users table
CREATE SCHEMA IF NOT EXISTS user_service;

CREATE TABLE user_service.users (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    username      VARCHAR(50)  UNIQUE NOT NULL,
    email         VARCHAR(255) UNIQUE NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    roles         JSONB        NOT NULL DEFAULT '["USER","ADMIN"]',
    properties    JSONB        NOT NULL DEFAULT '{}',
    created_at    TIMESTAMP    NOT NULL DEFAULT NOW()
);
