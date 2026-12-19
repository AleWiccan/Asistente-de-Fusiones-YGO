-- =====================================================================
--  build-images.sql · añade a fusion.db la columna cards.img (clave de
--  la imagen disponible para cada carta) a partir de imgkeys.txt
--  Ejecutar: sqlite3.exe fusion.db ".read android/tools/build-images.sql"
-- =====================================================================
.bail on

CREATE TABLE IF NOT EXISTS imgkeys(pwd TEXT PRIMARY KEY);
.import --skip 0 D:/Programas/Servidor/htdocs/ygobd/android/tools/imgkeys.txt imgkeys

ALTER TABLE cards ADD COLUMN img TEXT;

UPDATE cards SET img = (
  SELECT v.password FROM variants v
   WHERE v.canonical = cards.id
     AND v.password IS NOT NULL AND TRIM(v.password) <> ''
     AND v.password IN (SELECT pwd FROM imgkeys)
   ORDER BY CASE WHEN v.game = 'YFM' THEN 0 ELSE 1 END
   LIMIT 1
);

INSERT OR REPLACE INTO meta(k,v) VALUES
  ('img_keys',  (SELECT COUNT(*) FROM imgkeys)),
  ('cards_img', (SELECT COUNT(*) FROM cards WHERE img IS NOT NULL));

CREATE INDEX IF NOT EXISTS idx_cards_img ON cards(img);

DROP TABLE imgkeys;
VACUUM;
