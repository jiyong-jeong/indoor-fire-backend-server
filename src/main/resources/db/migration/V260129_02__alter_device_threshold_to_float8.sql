-- Change device table threshold columns to FLOAT8
ALTER TABLE device
    ALTER COLUMN fire_threshold TYPE FLOAT8,
    ALTER COLUMN smoke_threshold TYPE FLOAT8,
    ALTER COLUMN person_threshold TYPE FLOAT8,
    ALTER COLUMN plate_threshold TYPE FLOAT8;