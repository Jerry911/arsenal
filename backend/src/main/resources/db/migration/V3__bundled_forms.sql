-- Official province forms bundled with Arsenal (see resources/forms) and per-form weapon settings.

-- How many weapons fit on one copy of the form; more weapons repeat the weapon pages (null: no limit)
ALTER TABLE form_template ADD COLUMN weapons_per_form INTEGER;
-- Pages (e.g. "2" or "1-2") that are repeated for every extra group of weapons (null: the whole form)
ALTER TABLE form_template ADD COLUMN weapon_pages VARCHAR(100);
-- Version of the bundled form this row was created from (null: uploaded by an administrator)
ALTER TABLE form_template ADD COLUMN bundled_version VARCHAR(50);
-- Set once an administrator changes the mapping or uploads another PDF: updates then leave the row alone
ALTER TABLE form_template ADD COLUMN customised BOOLEAN DEFAULT FALSE NOT NULL;

UPDATE form_template SET customised = TRUE WHERE pdf IS NOT NULL;
