-- Create versions table
CREATE TABLE IF NOT EXISTS versions (
    id UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    version VARCHAR(100) NOT NULL,
    service_target service_target NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fire_threshold FLOAT8,
    smoke_threshold FLOAT8,
    person_threshold FLOAT8,
    plate_threshold FLOAT8
);

-- Create index on service_target for better query performance
CREATE INDEX IF NOT EXISTS idx_versions_service_target ON versions(service_target);

-- Create index on version for better query performance
CREATE INDEX IF NOT EXISTS idx_versions_version ON versions(version);

-- Create index on created_at for sorting and filtering
CREATE INDEX IF NOT EXISTS idx_versions_created_at ON versions(created_at);