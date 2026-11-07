-- Esquema inicial (formulación del proyecto, sección 8)

CREATE TABLE jugador (
  id               INTEGER PRIMARY KEY AUTOINCREMENT,
  nombres          TEXT NOT NULL,
  apellidos        TEXT NOT NULL,
  documento        TEXT UNIQUE,
  fecha_nacimiento TEXT,                 -- ISO yyyy-MM-dd
  sexo             TEXT CHECK (sexo IN ('M', 'F')),
  club             TEXT,
  fide_id          TEXT,
  telefono         TEXT,
  activo           INTEGER NOT NULL DEFAULT 1,
  creado           TEXT NOT NULL DEFAULT (datetime('now', 'localtime'))
);

CREATE INDEX idx_jugador_apellidos ON jugador (apellidos, nombres);

CREATE TABLE rating (
  jugador_id       INTEGER NOT NULL REFERENCES jugador (id),
  modalidad        TEXT NOT NULL CHECK (modalidad IN ('CLASICO', 'RAPIDO', 'BLITZ')),
  elo              INTEGER,              -- NULL = sin rating
  partidas_jugadas INTEGER NOT NULL DEFAULT 0,
  elo_maximo       INTEGER,
  PRIMARY KEY (jugador_id, modalidad)
);

CREATE TABLE torneo (
  id            INTEGER PRIMARY KEY AUTOINCREMENT,
  nombre        TEXT NOT NULL,
  lugar         TEXT,
  fecha_inicio  TEXT NOT NULL,
  fecha_fin     TEXT,
  sistema       TEXT NOT NULL CHECK (sistema IN ('SUIZO', 'DOBLE_SUIZO', 'ROUND_ROBIN', 'DOBLE_ROUND_ROBIN')),
  modalidad     TEXT NOT NULL CHECK (modalidad IN ('CLASICO', 'RAPIDO', 'BLITZ')),
  ritmo         TEXT,                    -- p. ej. '15+10'
  rondas        INTEGER NOT NULL,
  valedero_elo  INTEGER NOT NULL DEFAULT 1,
  pts_victoria  REAL NOT NULL DEFAULT 1,
  pts_tablas    REAL NOT NULL DEFAULT 0.5,
  pts_derrota   REAL NOT NULL DEFAULT 0,
  pts_bye       REAL NOT NULL DEFAULT 1,
  desempates    TEXT NOT NULL,           -- lista ordenada, p. ej. 'BUCHHOLZ_C1,BUCHHOLZ,SB,PROGRESIVO'
  estado        TEXT NOT NULL DEFAULT 'BORRADOR'
                CHECK (estado IN ('BORRADOR', 'EN_CURSO', 'FINALIZADO', 'ELO_APLICADO'))
);

CREATE TABLE inscripcion (
  torneo_id        INTEGER NOT NULL REFERENCES torneo (id),
  jugador_id       INTEGER NOT NULL REFERENCES jugador (id),
  numero_salida    INTEGER,
  elo_al_inscribir INTEGER,              -- foto del Elo al inicio del torneo
  presente         INTEGER NOT NULL DEFAULT 0,   -- check-in del día (RF-22)
  estado           TEXT NOT NULL DEFAULT 'ACTIVO' CHECK (estado IN ('ACTIVO', 'RETIRADO')),
  PRIMARY KEY (torneo_id, jugador_id)
);

CREATE TABLE ronda (
  id        INTEGER PRIMARY KEY AUTOINCREMENT,
  torneo_id INTEGER NOT NULL REFERENCES torneo (id),
  numero    INTEGER NOT NULL,
  estado    TEXT NOT NULL DEFAULT 'EMPAREJADA' CHECK (estado IN ('EMPAREJADA', 'PUBLICADA', 'CERRADA')),
  UNIQUE (torneo_id, numero)
);

CREATE TABLE partida (
  id         INTEGER PRIMARY KEY AUTOINCREMENT,
  ronda_id   INTEGER NOT NULL REFERENCES ronda (id),
  mesa       INTEGER NOT NULL,
  blancas_id INTEGER NOT NULL REFERENCES jugador (id),
  negras_id  INTEGER REFERENCES jugador (id),       -- NULL = bye
  resultado  TEXT                                   -- NULL = pendiente; valores en domain.model.Resultado
);

CREATE TABLE rating_historial (
  id          INTEGER PRIMARY KEY AUTOINCREMENT,
  jugador_id  INTEGER NOT NULL REFERENCES jugador (id),
  torneo_id   INTEGER NOT NULL REFERENCES torneo (id),
  modalidad   TEXT NOT NULL,
  elo_antes   INTEGER,
  elo_despues INTEGER NOT NULL,
  partidas    INTEGER NOT NULL,
  puntos      REAL NOT NULL,
  k_aplicado  INTEGER,
  fecha       TEXT NOT NULL
);

CREATE TABLE configuracion (
  clave TEXT PRIMARY KEY,
  valor TEXT NOT NULL
);
