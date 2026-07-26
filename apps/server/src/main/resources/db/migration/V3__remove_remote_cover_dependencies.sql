-- Keep the seeded learning catalog usable in offline classrooms and demos.
-- The client already has a local icon fallback for content cards.
UPDATE contents
SET cover_url = NULL
WHERE cover_url LIKE 'https://images.unsplash.com/%';
