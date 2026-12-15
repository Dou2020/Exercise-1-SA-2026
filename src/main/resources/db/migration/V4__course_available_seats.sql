-- El curso pasa a guardar directamente sus lugares disponibles. Asignar un curso resta un lugar en la misma
-- transacción que registra la asignación, y la base de datos impide que el cupo disponible sea negativo o que
-- supere el cupo total.
ALTER TABLE course ADD COLUMN available_seats INTEGER;

UPDATE course SET available_seats = capacity - enrolled_count;

ALTER TABLE course ALTER COLUMN available_seats SET NOT NULL;

ALTER TABLE course DROP CONSTRAINT ck_course_enrolled;
ALTER TABLE course DROP COLUMN enrolled_count;

ALTER TABLE course ADD CONSTRAINT ck_course_available_seats_not_negative CHECK (available_seats >= 0);
ALTER TABLE course ADD CONSTRAINT ck_course_available_seats_within_capacity CHECK (available_seats <= capacity);
