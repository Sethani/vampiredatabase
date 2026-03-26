ALTER TABLE index_tag
    ADD COLUMN badge_filename TEXT;

UPDATE index_tag
SET badge_filename = CASE lower(name)
    WHEN 'anarch' THEN 'Anarch.webp'
    WHEN 'ancilla' THEN 'Ancilla.webp'
    WHEN 'antediluvian' THEN 'Antediluvian.webp'
    WHEN 'assamite' THEN 'Assamite.webp'
    WHEN 'berlin' THEN 'Berlin.svg'
    WHEN 'brujah' THEN 'Brujah.webp'
    WHEN 'camarilla' THEN 'Camarilla.webp'
    WHEN 'elder' THEN 'Elder.webp'
    WHEN 'gangrel' THEN 'Gangrel.webp'
    WHEN 'ghoul' THEN 'Ghoul.webp'
    WHEN 'giovanni' THEN 'Giovanni.webp'
    WHEN 'haarlem' THEN 'Haarlem.svg'
    WHEN 'lasombra' THEN 'Lasombra.webp'
    WHEN 'malkavian' THEN 'Malkavian.webp'
    WHEN 'methuselah' THEN 'Methuselah.webp'
    WHEN 'neonate' THEN 'Neonate.webp'
    WHEN 'nosferatu' THEN 'Nosferatu.webp'
    WHEN 'ravnos' THEN 'Ravnos.webp'
    WHEN 'sabbat' THEN 'Sabbat.webp'
    WHEN 'settites' THEN 'Settites.webp'
    WHEN 'toreador' THEN 'Toreador.webp'
    WHEN 'tremere' THEN 'Tremere.webp'
    WHEN 'tzimisce' THEN 'Tzimisce.webp'
    WHEN 'utrecht' THEN 'Utrecht.svg'
    WHEN 'ventrue' THEN 'Ventrue.webp'
    ELSE badge_filename
END
WHERE lower(name) IN (
    'anarch', 'ancilla', 'antediluvian', 'assamite', 'berlin', 'brujah', 'camarilla', 'elder',
    'gangrel', 'ghoul', 'giovanni', 'haarlem', 'lasombra', 'malkavian', 'methuselah', 'neonate',
    'nosferatu', 'ravnos', 'sabbat', 'settites', 'toreador', 'tremere', 'tzimisce', 'utrecht', 'ventrue'
);
