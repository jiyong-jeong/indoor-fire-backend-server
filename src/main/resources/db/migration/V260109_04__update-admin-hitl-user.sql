-- Delete existing admin user if exists
DELETE FROM hitl_users WHERE login_id = 'admin';
INSERT INTO "public"."hitl_users" ("id", "name", "description", "email", "phone", "role",
  "created_at", "updated_at", "login_id", "password", "salt", "is_active", "temp_password",
  "is_deleted", "deleted_at") VALUES
  ('f369007f-bff2-46ae-9421-3a361b935eea', 'admin', 'admin', NULL, NULL, 'ADMIN', '2026-01-08 
  12:44:49.655817', '2026-01-08 12:44:49.655843', 'admin', 'YWxjaGVyYS1hZG1pbjAhTVRjMk56ZzBNemc0T1RZMU5EZGlZakZtWW1VeExXWmpORFl0TkRjellpMWlNakZqTFRnNU1EVTRNR0k0TVdVMll3PT0=',
  'MTc2Nzg0Mzg4OTY1NDdiYjFmYmUxLWZjNDYtNDczYi1iMjFjLTg5MDU4MGI4MWU2Yw==', 't', NULL, 'f', NULL);