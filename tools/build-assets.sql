-- =====================================================================
--  build-assets.sql  ·  Genera fusion.db (base normalizada para la app)
--  Origen: data/YFM.db (site DB)   Destino: android/app/src/main/assets/fusion.db
--  Ejecutar: sqlite3.exe data/YFM.db ".read android/tools/build-assets.sql"
--  Requiere que el fichero destino NO exista (se crea de cero).
-- =====================================================================
.bail on

ATTACH DATABASE 'D:/Programas/Servidor/htdocs/ygobd/android/app/src/main/assets/fusion.db' AS out;

BEGIN;

-- ---------------------------------------------------------------------
-- 1) cardmap: cada una de las 2132 cartas -> id canonico
--    canonico = CardID de YFM homonimo si existe; si no, su propio CardID
-- ---------------------------------------------------------------------
CREATE TABLE out.cardmap(
  id        INTEGER PRIMARY KEY,
  canonical INTEGER,
  game      TEXT NOT NULL,
  name      TEXT,
  name_key  TEXT
);

INSERT INTO out.cardmap(id, canonical, game, name, name_key)
SELECT c.CardID,
       (SELECT MIN(y.CardID) FROM Cards y
         WHERE y.Game='YFM' AND LOWER(TRIM(y.CardName)) = LOWER(TRIM(c.CardName))),
       c.Game, c.CardName, LOWER(TRIM(c.CardName))
FROM Cards c;

UPDATE out.cardmap SET canonical = id WHERE canonical IS NULL;

-- ---------------------------------------------------------------------
-- 2) uniq: una fila por nombre -> ids de la variante en cada juego
-- ---------------------------------------------------------------------
CREATE TABLE out.uniq AS
SELECT canonical,
       MIN(CASE WHEN game='YFM' THEN id END) AS y_id,
       MIN(CASE WHEN game='FL'  THEN id END) AS f_id
FROM out.cardmap
GROUP BY canonical;

-- ---------------------------------------------------------------------
-- 3) cards: una fila por nombre (1453). Datos de la variante YFM si existe.
-- ---------------------------------------------------------------------
CREATE TABLE out.cards(
  id          INTEGER PRIMARY KEY,
  name        TEXT NOT NULL,
  name_key    TEXT NOT NULL,
  description TEXT,
  type        TEXT,
  attribute   TEXT,
  level       INTEGER,
  attack      INTEGER,
  defense     INTEGER,
  star1       TEXT,
  star2       TEXT,
  password    TEXT,
  games       TEXT NOT NULL,
  v_yfm       INTEGER,
  v_fl        INTEGER
);

INSERT INTO out.cards(id,name,name_key,description,type,attribute,level,attack,defense,
                      star1,star2,password,games,v_yfm,v_fl)
SELECT c.CardID,
       COALESCE(NULLIF(TRIM(c.CardName),''), 'Carta '||c.CardID),
       LOWER(TRIM(c.CardName)),
       c.Description, c.CardType, c.Attribute,
       c.Level, c.Attack, c.Defense, c.GuardianStar1, c.GuardianStar2, c.Password,
       CASE WHEN u.y_id IS NOT NULL AND u.f_id IS NOT NULL THEN 'YFM,FL'
            WHEN u.y_id IS NOT NULL THEN 'YFM' ELSE 'FL' END,
       u.y_id, u.f_id
FROM Cards c
JOIN out.uniq u ON u.canonical = c.CardID;

-- ---------------------------------------------------------------------
-- 4) variants: las 2132 filas originales con su canonico (para comparar
--    estadisticas entre juegos cuando difieren)
-- ---------------------------------------------------------------------
CREATE TABLE out.variants(
  id          INTEGER PRIMARY KEY,
  canonical   INTEGER NOT NULL,
  game        TEXT NOT NULL,
  name        TEXT,
  description TEXT,
  type        TEXT,
  attribute   TEXT,
  level       INTEGER,
  attack      INTEGER,
  defense     INTEGER,
  star1       TEXT,
  star2       TEXT,
  password    TEXT
);

INSERT INTO out.variants
SELECT c.CardID, m.canonical, c.Game, c.CardName, c.Description, c.CardType, c.Attribute,
       c.Level, c.Attack, c.Defense, c.GuardianStar1, c.GuardianStar2, c.Password
FROM Cards c JOIN out.cardmap m ON m.id = c.CardID;

-- ---------------------------------------------------------------------
-- 5) fusiones: normalizadas por canonico y unificadas por juego
--    bits: 1=YFM, 2=FL, 3=ambos
-- ---------------------------------------------------------------------
CREATE TABLE out.f_base AS
SELECT CASE WHEN a.canonical <= b.canonical THEN a.canonical ELSE b.canonical END AS m1,
       CASE WHEN a.canonical <= b.canonical THEN b.canonical ELSE a.canonical END AS m2,
       r.canonical AS result,
       CASE WHEN f.Games='YFM,FL' THEN 3 WHEN f.Games='YFM' THEN 1 ELSE 2 END AS bits
FROM Fusions f
JOIN out.cardmap a ON a.id = f.Material1
JOIN out.cardmap b ON b.id = f.Material2
JOIN out.cardmap r ON r.id = CAST(f.Result AS INTEGER)
WHERE f.Result IS NOT NULL AND TRIM(f.Result) <> '' AND CAST(f.Result AS INTEGER) <> 0;

CREATE TABLE out.fy AS SELECT DISTINCT m1,m2,result FROM out.f_base WHERE bits & 1;
CREATE TABLE out.ff AS SELECT DISTINCT m1,m2,result FROM out.f_base WHERE bits & 2;

CREATE TABLE out.fusions(
  m1     INTEGER NOT NULL,
  m2     INTEGER NOT NULL,
  result INTEGER NOT NULL,
  games  TEXT NOT NULL
);

-- resultado igual en ambos juegos -> una sola fila 'YFM,FL'
INSERT INTO out.fusions
SELECT y.m1, y.m2, y.result,
       CASE WHEN f.m1 IS NOT NULL THEN 'YFM,FL' ELSE 'YFM' END
FROM out.fy y
LEFT JOIN out.ff f ON f.m1=y.m1 AND f.m2=y.m2 AND f.result=y.result;

-- resultados exclusivos de FL
INSERT INTO out.fusions
SELECT f.m1, f.m2, f.result, 'FL'
FROM out.ff f
LEFT JOIN out.fy y ON y.m1=f.m1 AND y.m2=f.m2 AND y.result=f.result
WHERE y.m1 IS NULL;

-- ---------------------------------------------------------------------
-- 6) equipos
-- ---------------------------------------------------------------------
CREATE TABLE out.equipping(
  equip    INTEGER NOT NULL,
  equipped INTEGER NOT NULL
);

INSERT INTO out.equipping
SELECT DISTINCT a.canonical, b.canonical
FROM Equipping e
JOIN out.cardmap a ON a.id = e.EquipID
JOIN out.cardmap b ON b.id = e.EquippedID;

-- ---------------------------------------------------------------------
-- 7) indices
-- ---------------------------------------------------------------------
CREATE INDEX out.idx_cards_name_key ON cards(name_key);
CREATE INDEX out.idx_cards_games    ON cards(games);
CREATE INDEX out.idx_f_m1           ON fusions(m1);
CREATE INDEX out.idx_f_m2           ON fusions(m2);
CREATE INDEX out.idx_f_result       ON fusions(result);
CREATE INDEX out.idx_f_games        ON fusions(games);
CREATE INDEX out.idx_eq_equip       ON equipping(equip);
CREATE INDEX out.idx_eq_equipped    ON equipping(equipped);

-- ---------------------------------------------------------------------
-- 8) metadatos
-- ---------------------------------------------------------------------
CREATE TABLE out.meta(k TEXT PRIMARY KEY, v TEXT);

INSERT INTO out.meta(k,v) VALUES
  ('schema',        '1'),
  ('generated',     datetime('now')),
  ('src_cards',     (SELECT COUNT(*) FROM Cards)),
  ('src_fusions',   (SELECT COUNT(*) FROM Fusions)),
  ('cards',         (SELECT COUNT(*) FROM out.cards)),
  ('fusions',       (SELECT COUNT(*) FROM out.fusions));

COMMIT;

DROP TABLE out.f_base;
DROP TABLE out.fy;
DROP TABLE out.ff;

VACUUM out;

DETACH DATABASE out;
