UPDATE learning_tasks
SET active = FALSE
WHERE active = TRUE;

UPDATE mentor_rooms
SET status = 'CANCELLED',
    updated_at = CURRENT_TIMESTAMP
WHERE status IN (
    'WAITING_FOR_NOVICE',
    'NOVICE_WORKING',
    'WAITING_FOR_MENTOR',
    'WAITING_FOR_NOVICE_CONFIRM'
);
