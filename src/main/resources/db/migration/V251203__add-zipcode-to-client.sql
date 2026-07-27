-- Add zip_code column to client table
ALTER TABLE client ADD COLUMN zip_code VARCHAR(5);

-- Update existing clients with zip_code extracted from name
-- Name format: A{zipCode}{clientCount}
-- Example: A123454 -> zipCode = 12345, count = 4
UPDATE client 
SET zip_code = SUBSTRING(name, 2, 5)
WHERE name LIKE 'A%' 
  AND LENGTH(name) > 6 
  AND SUBSTRING(name, 2, 5) ~ '^[0-9]{5}$';

-- For any remaining clients without zip_code (safety fallback)
UPDATE client 
SET zip_code = '00000'
WHERE zip_code IS NULL;