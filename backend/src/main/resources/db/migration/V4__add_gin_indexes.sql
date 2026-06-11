-- V4: Add GIN indexes for JSONB columns in dynamic_model
CREATE INDEX IF NOT EXISTS idx_dynamic_record_properties
    ON dynamic_model.dynamic_record USING GIN (properties jsonb_path_ops);

CREATE INDEX IF NOT EXISTS idx_dynamic_record_entity_id
    ON dynamic_model.dynamic_record (entity_id);

CREATE INDEX IF NOT EXISTS idx_attribute_entity_id
    ON dynamic_model.attribute_definition (entity_id);
