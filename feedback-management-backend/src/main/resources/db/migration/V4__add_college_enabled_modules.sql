-- ---------------------------------------------------------------------------
-- V4: Per-college module visibility for college admins
-- ---------------------------------------------------------------------------

ALTER TABLE colleges ADD COLUMN enabled_modules VARCHAR(500);

UPDATE colleges
SET enabled_modules = 'dashboard,forms,responses,analytics,reports'
WHERE enabled_modules IS NULL;
