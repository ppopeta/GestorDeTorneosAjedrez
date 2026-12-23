-- 1.1.0: nivel del club por jugador (A, B, C… los define el árbitro en Configuración)
ALTER TABLE jugador ADD COLUMN nivel TEXT;

-- 1.1.0: byes con valor propio. puntos_bye = lo que vale ese bye en puntos del torneo (null = el normal);
-- bye_arbitro = 1 si lo puso el árbitro (bye a su criterio o puntos por rondas perdidas al entrar tarde),
-- 0 si lo dio el emparejador: solo estos cuentan como "ya tuvo bye".
ALTER TABLE partida ADD COLUMN puntos_bye REAL;
ALTER TABLE partida ADD COLUMN bye_arbitro INTEGER NOT NULL DEFAULT 0;
